package mx.itch.eventoitch.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import mx.itch.eventoitch.dto.ReporteForm;
import mx.itch.eventoitch.exception.RecursoNoEncontradoException;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Agenda;
import mx.itch.eventoitch.model.Asistencia;
import mx.itch.eventoitch.model.Categoria;
import mx.itch.eventoitch.model.EstadoDisponibilidad;
import mx.itch.eventoitch.model.EstadoInscripcion;
import mx.itch.eventoitch.model.Espacio;
import mx.itch.eventoitch.model.Evento;
import mx.itch.eventoitch.model.Reporte;
import mx.itch.eventoitch.model.TipoReporte;
import mx.itch.eventoitch.model.Usuario;
import mx.itch.eventoitch.repository.AgendaRepository;
import mx.itch.eventoitch.repository.AsistenciaRepository;
import mx.itch.eventoitch.repository.CategoriaRepository;
import mx.itch.eventoitch.repository.InscripcionRepository;
import mx.itch.eventoitch.repository.ReporteRepository;

/**
 * Módulo de Reportes: agrega métricas y guarda el resultado (JSON) en datosResumen.
 * Los filtros de fecha de un reporte pueden ser pasadas (es una consulta histórica).
 */
@Service
public class ReporteService {

    private static final String COLOR_BASE = "#0D6EFD";
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ReporteRepository repo;
    private final AgendaRepository agendaRepo;
    private final InscripcionRepository inscripcionRepo;
    private final AsistenciaRepository asistenciaRepo;
    private final CategoriaRepository categoriaRepo;
    private final ObjectMapper mapper;
    private final Clock clock;

    public ReporteService(ReporteRepository repo, AgendaRepository agendaRepo, InscripcionRepository inscripcionRepo,
            AsistenciaRepository asistenciaRepo, CategoriaRepository categoriaRepo, ObjectMapper mapper,
            Clock clock) {
        this.repo = repo;
        this.agendaRepo = agendaRepo;
        this.inscripcionRepo = inscripcionRepo;
        this.asistenciaRepo = asistenciaRepo;
        this.categoriaRepo = categoriaRepo;
        this.mapper = mapper;
        this.clock = clock;
    }

    public List<Reporte> listar() {
        return repo.findByEstatusOrderByFechaGeneracionDesc(1);
    }

    public Reporte obtener(Long id) {
        return repo.findById(id).filter(Reporte::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Reporte no encontrado"));
    }

    public Map<String, Object> resumen(Reporte r) {
        try {
            return mapper.readValue(r.getDatosResumen(), new TypeReference<Map<String, Object>>() { });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("El resumen del reporte está dañado", e);
        }
    }

    @Transactional
    public void eliminar(Long id) {
        Reporte r = obtener(id);
        r.setEstatus(0);
        repo.save(r);
    }

    @Transactional
    public Reporte generar(ReporteForm f) {
        LocalDate desde = f.getDesde() != null ? f.getDesde() : LocalDate.of(2000, 1, 1);
        LocalDate hasta = f.getHasta() != null ? f.getHasta() : LocalDate.of(2100, 12, 31);
        if (desde.isAfter(hasta)) {
            throw new ReglaNegocioException("hasta", "La fecha final debe ser igual o posterior a la inicial");
        }
        Categoria categoria = null;
        if (f.getCategoriaId() != null) {
            categoria = categoriaRepo.findById(f.getCategoriaId()).orElse(null);
        }
        final Long categoriaId = categoria == null ? null : categoria.getId();

        List<Agenda> agendas = agendaRepo.findByEstatusAndFechaBetween(1, desde, hasta).stream()
                .filter(a -> a.getEstadoDisponibilidad() == EstadoDisponibilidad.RESERVADO && a.getEvento().isActivo())
                .filter(a -> categoriaId == null || a.getEvento().getCategoria().getId().equals(categoriaId))
                .toList();
        LocalDateTime ini = desde.atStartOfDay();
        LocalDateTime fin = hasta.plusDays(1).atStartOfDay();

        List<String> columnas;
        int columnaBarra;
        List<Map<String, Object>> filas = new ArrayList<>();

        switch (f.getTipoReporte()) {
        case EVENTOS_POR_CATEGORIA -> {
            columnas = List.of("Eventos", "Sesiones");
            columnaBarra = 0;
            Map<Long, List<Agenda>> porCategoria = agendas.stream().collect(Collectors.groupingBy(
                    a -> a.getEvento().getCategoria().getId(), LinkedHashMap::new, Collectors.toList()));
            for (List<Agenda> grupo : porCategoria.values()) {
                Categoria c = grupo.get(0).getEvento().getCategoria();
                long eventos = grupo.stream().map(a -> a.getEvento().getId()).distinct().count();
                filas.add(fila(c.getNombre(), c.getColorIdentificador(), eventos, grupo.size()));
            }
        }
        case ASISTENCIA_POR_EVENTO -> {
            columnas = List.of("Cupo", "Inscritos", "Asistentes", "% asistencia");
            columnaBarra = 2;
            Map<Long, Evento> eventos = new LinkedHashMap<>();
            agendas.forEach(a -> eventos.putIfAbsent(a.getEvento().getId(), a.getEvento()));
            for (Evento e : eventos.values()) {
                long inscritos = inscripcionRepo.countByEventoIdAndEstadoAndEstatus(e.getId(),
                        EstadoInscripcion.INSCRITO, 1);
                long asistentes = asistenciaRepo.findByEventoIdAndEstatusOrderByFechaHoraEntradaDesc(e.getId(), 1)
                        .stream().filter(Asistencia::isAsistio)
                        .filter(a -> !a.getFechaHoraEntrada().isBefore(ini) && a.getFechaHoraEntrada().isBefore(fin))
                        .map(a -> a.getEstudiante().getId()).distinct().count();
                long porcentaje = inscritos == 0 ? 0 : Math.round(asistentes * 100.0 / inscritos);
                filas.add(fila(e.getTitulo(), e.getCategoria().getColorIdentificador(), e.getCupoMaximo(), inscritos,
                        asistentes, porcentaje));
            }
        }
        case OCUPACION_ESPACIOS -> {
            columnas = List.of("Sesiones", "Horas reservadas");
            columnaBarra = 1;
            Map<Long, List<Agenda>> porEspacio = agendas.stream().collect(
                    Collectors.groupingBy(a -> a.getEspacio().getId(), LinkedHashMap::new, Collectors.toList()));
            for (List<Agenda> grupo : porEspacio.values()) {
                Espacio esp = grupo.get(0).getEspacio();
                long minutos = grupo.stream().mapToLong(a -> Duration.between(a.getHoraInicio(), a.getHoraFin()).toMinutes()).sum();
                filas.add(fila(esp.getNombre(), COLOR_BASE, grupo.size(), Math.round(minutos / 6.0) / 10.0));
            }
        }
        case PARTICIPACION_ESTUDIANTES -> {
            columnas = List.of("Asistencias", "Eventos distintos");
            columnaBarra = 0;
            List<Asistencia> asistencias = asistenciaRepo
                    .findByEstatusAndFechaHoraEntradaBetweenOrderByFechaHoraEntradaDesc(1, ini, fin).stream()
                    .filter(Asistencia::isAsistio)
                    .filter(a -> categoriaId == null || a.getEvento().getCategoria().getId().equals(categoriaId))
                    .toList();
            Map<Long, List<Asistencia>> porEstudiante = asistencias.stream()
                    .collect(Collectors.groupingBy(a -> a.getEstudiante().getId(), LinkedHashMap::new,
                            Collectors.toList()));
            porEstudiante.values().stream().sorted(Comparator.comparingInt((List<Asistencia> l) -> l.size()).reversed())
                    .limit(10).forEach(grupo -> {
                        Usuario u = grupo.get(0).getEstudiante();
                        long distintos = grupo.stream().map(a -> a.getEvento().getId()).distinct().count();
                        filas.add(fila(u.getNombreCompleto(), COLOR_BASE, grupo.size(), distintos));
                    });
        }
        default -> throw new ReglaNegocioException("tipoReporte", "Tipo de reporte no soportado");
        }

        double maximo = 1;
        for (Map<String, Object> fila : filas) {
            @SuppressWarnings("unchecked")
            List<Object> valores = (List<Object>) fila.get("valores");
            maximo = Math.max(maximo, ((Number) valores.get(columnaBarra)).doubleValue());
        }
        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("columnas", columnas);
        resumen.put("columnaBarra", columnaBarra);
        resumen.put("maximo", maximo);
        resumen.put("filas", filas);

        Reporte r = new Reporte();
        r.setTipoReporte(f.getTipoReporte());
        r.setParametrosFiltro(descripcionFiltros(f, categoria));
        r.setFechaGeneracion(LocalDateTime.now(clock));
        try {
            r.setDatosResumen(mapper.writeValueAsString(resumen));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo guardar el resumen del reporte", e);
        }
        return repo.save(r);
    }

    private Map<String, Object> fila(String etiqueta, String color, Object... valores) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("etiqueta", etiqueta);
        m.put("color", color);
        m.put("valores", Arrays.asList(valores));
        return m;
    }

    private String descripcionFiltros(ReporteForm f, Categoria categoria) {
        List<String> partes = new ArrayList<>();
        if (f.getDesde() != null) {
            partes.add("Desde " + FECHA.format(f.getDesde()));
        }
        if (f.getHasta() != null) {
            partes.add("Hasta " + FECHA.format(f.getHasta()));
        }
        if (categoria != null) {
            partes.add("Categoría: " + categoria.getNombre());
        }
        return partes.isEmpty() ? "Sin filtros" : String.join(" · ", partes);
    }
}
