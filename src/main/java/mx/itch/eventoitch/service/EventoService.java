package mx.itch.eventoitch.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mx.itch.eventoitch.dto.CambioUbicacionForm;
import mx.itch.eventoitch.dto.EventoForm;
import mx.itch.eventoitch.dto.ReprogramarForm;
import mx.itch.eventoitch.exception.RecursoNoEncontradoException;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Agenda;
import mx.itch.eventoitch.model.Categoria;
import mx.itch.eventoitch.model.Espacio;
import mx.itch.eventoitch.model.EstadoDisponibilidad;
import mx.itch.eventoitch.model.EstadoEvento;
import mx.itch.eventoitch.model.EstadoInscripcion;
import mx.itch.eventoitch.model.Evento;
import mx.itch.eventoitch.model.TipoUsuario;
import mx.itch.eventoitch.model.Usuario;
import mx.itch.eventoitch.repository.AgendaRepository;
import mx.itch.eventoitch.repository.CategoriaRepository;
import mx.itch.eventoitch.repository.EspacioRepository;
import mx.itch.eventoitch.repository.EventoRepository;
import mx.itch.eventoitch.repository.Filtros;
import mx.itch.eventoitch.repository.InscripcionRepository;
import mx.itch.eventoitch.repository.UsuarioRepository;

@Service
public class EventoService {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    /** Estados en los que el evento sigue "vivo". */
    private static final Set<EstadoEvento> ABIERTOS = EnumSet.of(EstadoEvento.PROGRAMADO, EstadoEvento.EN_RIESGO,
            EstadoEvento.MANTENIDO, EstadoEvento.REPROGRAMADO, EstadoEvento.CAMBIO_UBICACION);

    private final EventoRepository repo;
    private final CategoriaRepository categoriaRepo;
    private final EspacioRepository espacioRepo;
    private final UsuarioRepository usuarioRepo;
    private final AgendaRepository agendaRepo;
    private final InscripcionRepository inscripcionRepo;
    private final AgendaService agendaService;
    private final QrService qrService;
    private final NotificacionService notificacionService;
    private final Clock clock;

    public EventoService(EventoRepository repo, CategoriaRepository categoriaRepo, EspacioRepository espacioRepo,
            UsuarioRepository usuarioRepo, AgendaRepository agendaRepo, InscripcionRepository inscripcionRepo,
            AgendaService agendaService, QrService qrService, NotificacionService notificacionService,
            Clock clock) {
        this.repo = repo;
        this.categoriaRepo = categoriaRepo;
        this.espacioRepo = espacioRepo;
        this.usuarioRepo = usuarioRepo;
        this.agendaRepo = agendaRepo;
        this.inscripcionRepo = inscripcionRepo;
        this.agendaService = agendaService;
        this.qrService = qrService;
        this.notificacionService = notificacionService;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ consultas

    public List<Evento> listar() {
        return repo.findByEstatusOrderByTituloAsc(1);
    }

    /** Búsqueda de eventos con JPA (Specifications): título o descripción, categoría y estado. */
    public List<Evento> buscar(String q, Long categoriaId, EstadoEvento estado) {
        String patron = Filtros.contiene(q);
        Specification<Evento> spec = (e, query, cb) -> cb.equal(e.get("estatus"), 1);
        if (patron != null) {
            spec = spec.and((e, query, cb) -> cb.or(
                    cb.like(cb.lower(e.<String>get("titulo")), patron, Filtros.ESCAPE),
                    cb.like(cb.lower(e.<String>get("descripcion")), patron, Filtros.ESCAPE)));
        }
        if (categoriaId != null) {
            spec = spec.and((e, query, cb) -> cb.equal(e.get("categoria").get("id"), categoriaId));
        }
        if (estado != null) {
            spec = spec.and((e, query, cb) -> cb.equal(e.get("estado"), estado));
        }
        return repo.findAll(spec, Sort.by("titulo"));
    }

    public Evento obtener(Long id) {
        return repo.findById(id).filter(Evento::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Evento no encontrado"));
    }

    public EventoForm aFormulario(Long id) {
        Evento e = obtener(id);
        EventoForm f = new EventoForm();
        f.setId(e.getId());
        f.setTitulo(e.getTitulo());
        f.setDescripcion(e.getDescripcion());
        f.setCategoriaId(e.getCategoria().getId());
        f.setEspacioId(e.getEspacio().getId());
        f.setOrganizadorId(e.getOrganizador().getId());
        f.setCupoMaximo(e.getCupoMaximo());
        f.setPorcentajeAsistenciaMinima(e.getPorcentajeAsistenciaMinima());
        f.setEsAlAireLibre(e.isEsAlAireLibre());
        return f;
    }

    /** Eventos activos que pueden recibir inscripciones y aún tienen alguna sesión por terminar. */
    public List<Evento> inscribibles() {
        LocalDateTime ahora = LocalDateTime.now(clock);
        return repo.findByEstatusAndEstadoIn(1, ABIERTOS).stream()
                .filter(e -> e.proximaSesion(ahora) != null).toList();
    }

    /** Se puede finalizar manualmente cuando la última sesión es de hoy o anterior. */
    public boolean puedeFinalizar(Evento e) {
        LocalDate ultima = e.getUltimaFecha();
        return e.isAbierto() && ultima != null && !ultima.isAfter(LocalDate.now(clock));
    }

    // ------------------------------------------------------------------ alta / edición

    /** Escenario 1: registra el evento con su primera fecha, validando que el espacio esté disponible. */
    @Transactional
    public Evento crear(EventoForm f) {
        if (f.getFecha() == null) {
            throw new ReglaNegocioException("fecha", "La fecha es obligatoria");
        }
        if (f.getHoraInicio() == null) {
            throw new ReglaNegocioException("horaInicio", "La hora de inicio es obligatoria");
        }
        Categoria categoria = categoriaActiva(f.getCategoriaId());
        Espacio espacio = espacioActivo(f.getEspacioId());
        Usuario organizador = organizadorActivo(f.getOrganizadorId());
        validarCupo(f.getCupoMaximo(), espacio);

        String titulo = f.getTitulo().trim();
        Optional<Evento> existente = repo.findByTituloIgnoreCase(titulo);
        Evento e;
        if (existente.isPresent()) {
            e = existente.get();
            if (e.isActivo()) {
                throw new ReglaNegocioException("titulo",
                        "Ya existe un evento con ese título. Si se repite, agrega una nueva fecha desde su agenda");
            }
            e.setEstatus(1); // reactivación de un evento eliminado
            inscripcionRepo.archivarPorEvento(e.getId());
        } else {
            e = new Evento();
        }
        asignarDatos(e, f, titulo, categoria, espacio, organizador);
        e.setEstado(EstadoEvento.PROGRAMADO);
        repo.save(e);
        // Valida disponibilidad del espacio y registra la primera fecha (si falla, se revierte todo)
        agendaService.crear(e, espacio, f.getFecha(), f.getHoraInicio(),
                AgendaService.finPorDefecto(f.getHoraInicio(), f.getHoraFin()));
        return e;
    }

    @Transactional
    public Evento actualizar(EventoForm f) {
        Evento e = obtener(f.getId());
        Categoria categoria = categoriaActiva(f.getCategoriaId());
        Espacio espacio = espacioActivo(f.getEspacioId());
        Usuario organizador = organizadorActivo(f.getOrganizadorId());
        validarCupo(f.getCupoMaximo(), espacio);
        String titulo = f.getTitulo().trim();
        Optional<Evento> otro = repo.findByTituloIgnoreCase(titulo);
        if (otro.isPresent() && !otro.get().getId().equals(e.getId())) {
            throw new ReglaNegocioException("titulo", otro.get().isActivo()
                    ? "Ya existe un evento con ese título"
                    : "Existe un evento eliminado con ese título. Regístralo de nuevo para reactivarlo");
        }
        asignarDatos(e, f, titulo, categoria, espacio, organizador);
        return repo.save(e);
    }

    private void asignarDatos(Evento e, EventoForm f, String titulo, Categoria categoria, Espacio espacio,
            Usuario organizador) {
        e.setTitulo(titulo);
        e.setDescripcion(f.getDescripcion().trim());
        e.setCategoria(categoria);
        e.setEspacio(espacio);
        e.setOrganizador(organizador);
        e.setCupoMaximo(f.getCupoMaximo());
        e.setPorcentajeAsistenciaMinima(f.getPorcentajeAsistenciaMinima());
        e.setEsAlAireLibre(f.isEsAlAireLibre() || espacio.isEsAlAireLibre());
    }

    /** Eliminación lógica (estatus 0). Un evento con inscritos debe cancelarse antes. */
    @Transactional
    public void eliminar(Long id) {
        Evento e = obtener(id);
        if (e.isAbierto() && inscripcionRepo.countByEventoIdAndEstadoAndEstatus(id, EstadoInscripcion.INSCRITO, 1) > 0) {
            throw new ReglaNegocioException(
                    "El evento tiene personas inscritas. Cancélalo primero para avisarles y después elimínalo");
        }
        for (Agenda a : agendaRepo.findByEventoIdAndEstatusOrderByFechaAscHoraInicioAsc(id, 1)) {
            if (!a.getFecha().isBefore(LocalDate.now(clock))) {
                a.setEstadoDisponibilidad(EstadoDisponibilidad.LIBERADO);
            }
        }
        e.setEstatus(0);
        repo.save(e);
    }

    // ------------------------------------------------------------------ decisiones del organizador

    /** Decisión: mantener el evento aunque exista riesgo climático. */
    @Transactional
    public void mantener(Long id) {
        Evento e = obtener(id);
        if (e.getEstado() != EstadoEvento.EN_RIESGO) {
            throw new ReglaNegocioException("Solo se puede mantener un evento que está en riesgo");
        }
        e.setEstado(EstadoEvento.MANTENIDO);
        repo.save(e);
    }

    /** Decisión: cancelar. Libera los espacios futuros y avisa a los inscritos. */
    @Transactional
    public int cancelar(Long id, String motivo) {
        Evento e = obtener(id);
        exigirAbierto(e);
        LocalDate hoy = LocalDate.now(clock);
        for (Agenda a : agendaRepo.findByEventoIdAndEstatusOrderByFechaAscHoraInicioAsc(id, 1)) {
            if (!a.getFecha().isBefore(hoy) && a.getEstadoDisponibilidad() == EstadoDisponibilidad.RESERVADO) {
                a.setEstadoDisponibilidad(EstadoDisponibilidad.LIBERADO);
            }
        }
        e.setEstado(EstadoEvento.CANCELADO);
        repo.save(e);
        return notificacionService.notificarInscritos(e, "Evento cancelado: " + e.getTitulo(),
                "Lamentamos informarte que el evento \"" + e.getTitulo() + "\" fue cancelado." + motivoTexto(motivo));
    }

    /** Decisión: cambiar la ubicación de todas las sesiones futuras. */
    @Transactional
    public int cambiarUbicacion(Long id, CambioUbicacionForm f) {
        Evento e = obtener(id);
        exigirAbierto(e);
        Espacio nuevo = espacioRepo.findById(f.getEspacioId()).filter(Espacio::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("El espacio seleccionado no existe"));
        if (nuevo.getId().equals(e.getEspacio().getId())) {
            throw new ReglaNegocioException("Selecciona un espacio distinto al actual");
        }
        if (e.getCupoMaximo() > nuevo.getCapacidad()) {
            throw new ReglaNegocioException("El espacio \"" + nuevo.getNombre() + "\" tiene capacidad para "
                    + nuevo.getCapacidad() + " personas y el cupo del evento es de " + e.getCupoMaximo());
        }
        LocalDateTime ahora = LocalDateTime.now(clock);
        List<Agenda> futuras = agendaRepo.findByEventoIdAndEstatusOrderByFechaAscHoraInicioAsc(id, 1).stream()
                .filter(a -> a.getEstadoDisponibilidad() == EstadoDisponibilidad.RESERVADO && a.getFin().isAfter(ahora))
                .toList();
        if (futuras.isEmpty()) {
            throw new ReglaNegocioException("El evento no tiene sesiones próximas que mover");
        }
        for (Agenda a : futuras) {
            agendaService.validarHorario(nuevo, a.getFecha(), a.getHoraInicio(), a.getHoraFin(), a.getId());
        }
        for (Agenda a : futuras) {
            a.setEspacio(nuevo);
        }
        e.setEspacio(nuevo);
        e.setEsAlAireLibre(nuevo.isEsAlAireLibre());
        e.setEstado(EstadoEvento.CAMBIO_UBICACION);
        repo.save(e);
        return notificacionService.notificarInscritos(e, "Cambio de ubicación: " + e.getTitulo(),
                "El evento \"" + e.getTitulo() + "\" cambió de ubicación. Nuevo lugar: " + nuevo.getNombre()
                        + " (" + nuevo.getUbicacionFisica() + ")." + motivoTexto(f.getMotivo()));
    }

    /** Decisión: reprogramar una sesión (nueva fecha y horario en el mismo espacio). */
    @Transactional
    public int reprogramar(Long id, ReprogramarForm f) {
        Evento e = obtener(id);
        exigirAbierto(e);
        Agenda a = agendaRepo.findById(f.getAgendaId())
                .filter(x -> x.isActivo() && x.getEvento().getId().equals(id)
                        && x.getEstadoDisponibilidad() == EstadoDisponibilidad.RESERVADO)
                .orElseThrow(() -> new ReglaNegocioException("La sesión seleccionada no pertenece al evento"));
        if (a.getFin().isBefore(LocalDateTime.now(clock))) {
            throw new ReglaNegocioException("Esa sesión ya terminó y no se puede reprogramar");
        }
        agendaService.validarDiaHabil(f.getNuevaFecha());
        agendaService.validarHorario(a.getEspacio(), f.getNuevaFecha(), f.getHoraInicio(), f.getHoraFin(), a.getId());
        LocalDate fechaAnterior = a.getFecha();
        a.setFecha(f.getNuevaFecha());
        a.setHoraInicio(f.getHoraInicio());
        a.setHoraFin(f.getHoraFin());
        e.setEstado(EstadoEvento.REPROGRAMADO);
        repo.save(e);
        qrService.recalcularExpiracion(e);
        return notificacionService.notificarInscritos(e, "Evento reprogramado: " + e.getTitulo(),
                "La sesión del " + FECHA.format(fechaAnterior) + " del evento \"" + e.getTitulo()
                        + "\" fue reprogramada para el " + FECHA.format(f.getNuevaFecha()) + " de "
                        + HORA.format(f.getHoraInicio()) + " a " + HORA.format(f.getHoraFin()) + " en "
                        + a.getEspacio().getNombre() + "." + motivoTexto(f.getMotivo()));
    }

    @Transactional
    public void finalizar(Long id) {
        Evento e = obtener(id);
        exigirAbierto(e);
        if (!puedeFinalizar(e)) {
            throw new ReglaNegocioException("Aún hay sesiones programadas en fechas futuras");
        }
        e.setEstado(EstadoEvento.FINALIZADO);
        repo.save(e);
    }

    /** Tarea programada: marca como FINALIZADO los eventos cuya última sesión ya terminó. */
    @Transactional
    public int finalizarVencidos() {
        LocalDateTime ahora = LocalDateTime.now(clock);
        int total = 0;
        for (Evento e : repo.findByEstatusAndEstadoIn(1, ABIERTOS)) {
            Optional<Agenda> ultima = agendaRepo
                    .findFirstByEventoIdAndEstatusAndEstadoDisponibilidadOrderByFechaDescHoraFinDesc(e.getId(), 1,
                            EstadoDisponibilidad.RESERVADO);
            if (ultima.isPresent() && ultima.get().getFin().isBefore(ahora)) {
                e.setEstado(EstadoEvento.FINALIZADO);
                repo.save(e);
                total++;
            }
        }
        return total;
    }

    // ------------------------------------------------------------------ utilidades

    private void exigirAbierto(Evento e) {
        if (!e.isAbierto()) {
            throw new ReglaNegocioException("El evento ya está cancelado o finalizado");
        }
    }

    private String motivoTexto(String motivo) {
        return motivo == null || motivo.isBlank() ? "" : " Motivo: " + motivo.trim();
    }

    private void validarCupo(Integer cupo, Espacio espacio) {
        if (cupo != null && espacio.getCapacidad() != null && cupo > espacio.getCapacidad()) {
            throw new ReglaNegocioException("cupoMaximo", "El cupo no puede superar la capacidad del espacio ("
                    + espacio.getCapacidad() + ")");
        }
    }

    private Categoria categoriaActiva(Long id) {
        return categoriaRepo.findById(id).filter(Categoria::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("categoriaId", "La categoría seleccionada no existe"));
    }

    private Espacio espacioActivo(Long id) {
        return espacioRepo.findById(id).filter(Espacio::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("espacioId", "El espacio seleccionado no existe"));
    }

    private Usuario organizadorActivo(Long id) {
        return usuarioRepo.findById(id)
                .filter(u -> u.isActivo() && (u.getTipoUsuario() == TipoUsuario.ORGANIZADOR
                        || u.getTipoUsuario() == TipoUsuario.ADMINISTRADOR))
                .orElseThrow(() -> new ReglaNegocioException("organizadorId", "El organizador seleccionado no existe"));
    }
}
