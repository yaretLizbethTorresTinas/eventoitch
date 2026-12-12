package mx.itch.eventoitch.api;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import mx.itch.eventoitch.exception.RecursoNoEncontradoException;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Agenda;
import mx.itch.eventoitch.model.Asistencia;
import mx.itch.eventoitch.model.Espacio;
import mx.itch.eventoitch.model.EstadoInscripcion;
import mx.itch.eventoitch.model.Evento;
import mx.itch.eventoitch.model.Inscripcion;
import mx.itch.eventoitch.model.Usuario;
import mx.itch.eventoitch.repository.AsistenciaRepository;
import mx.itch.eventoitch.repository.InscripcionRepository;
import mx.itch.eventoitch.repository.UsuarioRepository;
import mx.itch.eventoitch.service.AsistenciaService;
import mx.itch.eventoitch.service.EspacioService;
import mx.itch.eventoitch.service.EventoService;

/**
 * Datos JSON para los formularios: al elegir un registro existente (evento, espacio, estudiante) los demás campos
 * se completan con sus atributos. También recibe el código leído por el escáner de QR.
 */
@RestController
@RequestMapping("/api")
@Transactional(readOnly = true)
public class ApiController {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final EventoService eventoService;
    private final EspacioService espacioService;
    private final UsuarioRepository usuarioRepo;
    private final InscripcionRepository inscripcionRepo;
    private final AsistenciaRepository asistenciaRepo;
    private final AsistenciaService asistenciaService;
    private final Clock clock;

    public ApiController(EventoService eventoService, EspacioService espacioService, UsuarioRepository usuarioRepo,
            InscripcionRepository inscripcionRepo, AsistenciaRepository asistenciaRepo,
            AsistenciaService asistenciaService, Clock clock) {
        this.eventoService = eventoService;
        this.espacioService = espacioService;
        this.usuarioRepo = usuarioRepo;
        this.inscripcionRepo = inscripcionRepo;
        this.asistenciaRepo = asistenciaRepo;
        this.asistenciaService = asistenciaService;
        this.clock = clock;
    }

    /** Atributos del evento y sus sesiones vigentes (para agenda, inscripción, clima y plantillas). */
    @GetMapping("/eventos/{id}")
    public Map<String, Object> evento(@PathVariable Long id) {
        Evento e = eventoService.obtener(id);
        LocalDateTime ahora = LocalDateTime.now(clock);
        long inscritos = inscripcionRepo.countByEventoIdAndEstadoAndEstatus(id, EstadoInscripcion.INSCRITO, 1);
        long espera = inscripcionRepo.countByEventoIdAndEstadoAndEstatus(id, EstadoInscripcion.EN_LISTA_ESPERA, 1);

        List<Agenda> vigentes = e.getAgendasVigentes();
        List<Map<String, Object>> sesiones = new ArrayList<>();
        for (Agenda a : vigentes) {
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("id", a.getId());
            s.put("fecha", a.getFecha().toString());
            s.put("fechaTexto", FECHA.format(a.getFecha()));
            s.put("horaInicio", HORA.format(a.getHoraInicio()));
            s.put("horaFin", HORA.format(a.getHoraFin()));
            s.put("espacioId", a.getEspacio().getId());
            s.put("espacio", a.getEspacio().getNombre());
            s.put("pasada", a.getFin().isBefore(ahora));
            sesiones.add(s);
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("titulo", e.getTitulo());
        m.put("descripcion", e.getDescripcion());
        m.put("categoriaId", e.getCategoria().getId());
        m.put("categoria", e.getCategoria().getNombre());
        m.put("color", e.getCategoria().getColorIdentificador());
        m.put("espacioId", e.getEspacio().getId());
        m.put("espacio", e.getEspacio().getNombre());
        m.put("capacidad", e.getEspacio().getCapacidad());
        m.put("organizadorId", e.getOrganizador().getId());
        m.put("organizador", e.getOrganizador().getNombreCompleto());
        m.put("cupoMaximo", e.getCupoMaximo());
        m.put("esAlAireLibre", e.isEsAlAireLibre());
        m.put("estado", e.getEstado().name());
        m.put("estadoEtiqueta", e.getEstado().getEtiqueta());
        m.put("abierto", e.isAbierto());
        m.put("inscritos", inscritos);
        m.put("enEspera", espera);
        m.put("lugaresDisponibles", Math.max(0, e.getCupoMaximo() - inscritos));
        m.put("sesiones", sesiones);
        // Horario y espacio de la última sesión: se ofrecen como valores iniciales al agregar otra fecha
        m.put("ultimaSesion", sesiones.isEmpty() ? null : sesiones.get(sesiones.size() - 1));
        return m;
    }

    @GetMapping("/espacios/{id}")
    public Map<String, Object> espacio(@PathVariable Long id) {
        Espacio e = espacioService.obtener(id);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("nombre", e.getNombre());
        m.put("tipo", e.getTipo().getEtiqueta());
        m.put("capacidad", e.getCapacidad());
        m.put("esAlAireLibre", e.isEsAlAireLibre());
        m.put("ubicacionFisica", e.getUbicacionFisica());
        m.put("estado", e.getEstado().name());
        m.put("estadoEtiqueta", e.getEstado().getEtiqueta());
        m.put("foto", e.getFotoLugar());
        return m;
    }

    @GetMapping("/usuarios/{id}")
    public Map<String, Object> usuario(@PathVariable Long id) {
        Usuario u = usuarioRepo.findById(id).filter(Usuario::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("nombreCompleto", u.getNombreCompleto());
        m.put("numeroControlRfc", u.getNumeroControlRfc());
        m.put("email", u.getEmail());
        m.put("telefono", u.getTelefono());
        m.put("tipo", u.getTipoUsuario().getEtiqueta());
        return m;
    }

    /** Personas inscritas (confirmadas) de un evento, con su asistencia: registro manual y constancias. */
    @GetMapping("/eventos/{id}/inscritos")
    public List<Map<String, Object>> inscritos(@PathVariable Long id) {
        eventoService.obtener(id);
        LocalDate hoy = LocalDate.now(clock);
        List<Map<String, Object>> lista = new ArrayList<>();
        for (Inscripcion i : inscripcionRepo.findByEventoIdAndEstadoAndEstatusOrderByFechaInscripcionAsc(id,
                EstadoInscripcion.INSCRITO, 1)) {
            Usuario u = i.getEstudiante();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("inscripcionId", i.getId());
            m.put("estudianteId", u.getId());
            m.put("nombre", u.getNombreCompleto());
            m.put("numeroControl", u.getNumeroControlRfc());
            m.put("asistencias", asistenciaRepo
                    .findByEventoIdAndEstudianteIdAndEstatusAndAsistio(id, u.getId(), 1, true).size());
            m.put("asistioHoy", asistenciaRepo.existsByInscripcionIdAndEstatusAndFechaHoraEntradaBetween(
                    i.getId(), 1, hoy.atStartOfDay(), hoy.plusDays(1).atStartOfDay()));
            lista.add(m);
        }
        return lista;
    }

    /** Recibe el código leído por la cámara o el lector: {"codigo": "...", "eventoId": 1 (opcional)}. */
    @PostMapping("/asistencias/qr")
    @Transactional
    public ResponseEntity<Map<String, Object>> registrarQr(@RequestBody Map<String, Object> cuerpo) {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        try {
            Object codigo = cuerpo.get("codigo");
            Object evento = cuerpo.get("eventoId");
            Long eventoId = evento == null || evento.toString().isBlank() ? null : Long.valueOf(evento.toString());
            Asistencia a = asistenciaService.registrarPorQr(codigo == null ? null : codigo.toString(), eventoId);
            respuesta.put("ok", true);
            respuesta.put("mensaje", "Acceso registrado");
            respuesta.put("estudiante", a.getEstudiante().getNombreCompleto());
            respuesta.put("numeroControl", a.getEstudiante().getNumeroControlRfc());
            respuesta.put("evento", a.getEvento().getTitulo());
            respuesta.put("color", a.getEvento().getCategoria().getColorIdentificador());
            respuesta.put("hora", HORA.format(a.getFechaHoraEntrada()));
            return ResponseEntity.ok(respuesta);
        } catch (NumberFormatException e) {
            respuesta.put("ok", false);
            respuesta.put("mensaje", "El evento indicado no es válido");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(respuesta);
        } catch (ReglaNegocioException e) {
            respuesta.put("ok", false);
            respuesta.put("mensaje", e.getMessage());
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(respuesta);
        }
    }

    @ExceptionHandler(ReglaNegocioException.class)
    public ResponseEntity<Map<String, Object>> reglaNegocio(ReglaNegocioException e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", false);
        m.put("mensaje", e.getMessage());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(m);
    }
}
