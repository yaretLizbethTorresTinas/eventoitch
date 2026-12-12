package mx.itch.eventoitch.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Set;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mx.itch.eventoitch.dto.AgendaForm;
import mx.itch.eventoitch.exception.RecursoNoEncontradoException;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Agenda;
import mx.itch.eventoitch.model.EstadoDisponibilidad;
import mx.itch.eventoitch.model.EstadoEspacio;
import mx.itch.eventoitch.model.EstadoEvento;
import mx.itch.eventoitch.model.Espacio;
import mx.itch.eventoitch.model.Evento;
import mx.itch.eventoitch.repository.AgendaRepository;
import mx.itch.eventoitch.repository.EspacioRepository;
import mx.itch.eventoitch.repository.EventoRepository;
import mx.itch.eventoitch.repository.InscripcionRepository;
import mx.itch.eventoitch.security.SesionActual;

/**
 * Agenda de los eventos: cada evento puede tener varias fechas.
 * Controla que las fechas sean actuales o posteriores y evita el traslape de espacios.
 */
@Service
public class AgendaService {

    private final AgendaRepository repo;
    private final EventoRepository eventoRepo;
    private final EspacioRepository espacioRepo;
    private final InscripcionRepository inscripcionRepo;
    private final QrService qrService;
    private final Clock clock;
    private final SesionActual sesion;

    public AgendaService(AgendaRepository repo, EventoRepository eventoRepo, EspacioRepository espacioRepo,
            InscripcionRepository inscripcionRepo, QrService qrService, Clock clock, SesionActual sesion) {
        this.repo = repo;
        this.eventoRepo = eventoRepo;
        this.espacioRepo = espacioRepo;
        this.inscripcionRepo = inscripcionRepo;
        this.qrService = qrService;
        this.clock = clock;
        this.sesion = sesion;
    }

    /**
     * Los eventos se agendan de lunes a viernes. Un sábado o domingo solo lo puede agendar el administrador.
     * Se valida al agregar una fecha o al moverla (no al cambiar solo el espacio de una sesión ya agendada).
     */
    public void validarDiaHabil(LocalDate fecha) {
        DayOfWeek dia = fecha.getDayOfWeek();
        if ((dia == DayOfWeek.SATURDAY || dia == DayOfWeek.SUNDAY) && !sesion.esAdmin()) {
            throw new ReglaNegocioException("fecha",
                    "Los eventos se agendan de lunes a viernes. Un sábado o domingo solo lo puede agendar el administrador");
        }
    }

    /** @param historial false = solo sesiones de hoy en adelante; true = todas. */
    public List<Agenda> listar(boolean historial) {
        return historial ? repo.findByEstatusOrderByFechaAscHoraInicioAsc(1)
                : repo.findByEstatusAndFechaGreaterThanEqualOrderByFechaAscHoraInicioAsc(1, LocalDate.now(clock));
    }

    public Agenda obtener(Long id) {
        return repo.findById(id).filter(Agenda::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sesión de agenda no encontrada"));
    }

    public AgendaForm aFormulario(Long id) {
        Agenda a = obtener(id);
        AgendaForm f = new AgendaForm();
        f.setId(a.getId());
        f.setEventoId(a.getEvento().getId());
        f.setEspacioId(a.getEspacio().getId());
        f.setFecha(a.getFecha());
        f.setHoraInicio(a.getHoraInicio());
        f.setHoraFin(a.getHoraFin());
        return f;
    }

    /**
     * Valida fecha, horario, disponibilidad del espacio y traslapes.
     *
     * @param excluirId sesión que se está editando (para no compararla contra sí misma) o null
     */
    /** Hora de fin opcional: si no se captura, dura 2 horas (máximo hasta las 23:59). */
    public static LocalTime finPorDefecto(LocalTime inicio, LocalTime fin) {
        if (fin != null) {
            return fin;
        }
        LocalTime candidato = inicio.plusHours(2);
        return candidato.isAfter(inicio) ? candidato : LocalTime.of(23, 59);
    }

    public void validarHorario(Espacio espacio, LocalDate fecha, LocalTime inicio, LocalTime fin, Long excluirId) {
        LocalDateTime ahora = LocalDateTime.now(clock);
        if (fecha.isBefore(ahora.toLocalDate())) {
            throw new ReglaNegocioException("fecha", "La fecha debe ser hoy o posterior");
        }
        if (!fin.isAfter(inicio)) {
            throw new ReglaNegocioException("horaFin", "La hora de fin debe ser posterior a la hora de inicio");
        }
        if (!LocalDateTime.of(fecha, fin).isAfter(ahora)) {
            throw new ReglaNegocioException("horaFin", "Ese horario ya terminó el día de hoy");
        }
        if (!espacio.isActivo() || espacio.getEstado() != EstadoEspacio.DISPONIBLE) {
            throw new ReglaNegocioException("espacioId", "El espacio no está disponible (en mantenimiento o inactivo)");
        }
        long traslapes = repo.contarTraslapes(espacio.getId(), fecha, inicio, fin,
                excluirId == null ? -1L : excluirId, EstadoDisponibilidad.RESERVADO);
        if (traslapes > 0) {
            throw new ReglaNegocioException("espacioId",
                    "El espacio ya está reservado en ese horario. Elige otro horario u otro espacio");
        }
    }

    @Transactional
    public Agenda guardar(AgendaForm f) {
        Evento evento = eventoRepo.findById(f.getEventoId()).filter(Evento::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("eventoId", "El evento seleccionado no existe"));
        Espacio espacio = espacioRepo.findById(f.getEspacioId()).filter(Espacio::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("espacioId", "El espacio seleccionado no existe"));
        if (f.getId() == null) {
            return crear(evento, espacio, f.getFecha(), f.getHoraInicio(), finPorDefecto(f.getHoraInicio(), f.getHoraFin()));
        }
        return actualizar(f.getId(), espacio, f.getFecha(), f.getHoraInicio(), finPorDefecto(f.getHoraInicio(), f.getHoraFin()));
    }

    /**
     * Evento de varios días (por ejemplo lunes, martes y miércoles): crea una sesión por cada día del rango
     * [fecha, fechaFin] que coincida con los días de la semana elegidos (vacío = lunes a viernes).
     * Todo o nada: si una fecha no se puede agendar, no se crea ninguna.
     */
    @Transactional
    public List<Agenda> guardarVarias(AgendaForm f) {
        Evento evento = eventoRepo.findById(f.getEventoId()).filter(Evento::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("eventoId", "El evento seleccionado no existe"));
        Espacio espacio = espacioRepo.findById(f.getEspacioId()).filter(Espacio::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("espacioId", "El espacio seleccionado no existe"));
        if (f.getFechaFin().isBefore(f.getFecha())) {
            throw new ReglaNegocioException("fechaFin", "La fecha final debe ser igual o posterior a la inicial");
        }
        if (f.getFecha().plusDays(366).isBefore(f.getFechaFin())) {
            throw new ReglaNegocioException("fechaFin", "El rango no puede ser mayor a un año");
        }
        Set<DayOfWeek> permitidos = f.getDias().isEmpty()
                ? EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
                        DayOfWeek.FRIDAY)
                : EnumSet.copyOf(f.getDias());
        List<Agenda> creadas = new ArrayList<>();
        for (LocalDate d = f.getFecha(); !d.isAfter(f.getFechaFin()); d = d.plusDays(1)) {
            if (permitidos.contains(d.getDayOfWeek())) {
                creadas.add(crearConAviso(evento, espacio, d, f.getHoraInicio(), finPorDefecto(f.getHoraInicio(), f.getHoraFin()), "fecha"));
            }
        }
        if (creadas.isEmpty()) {
            throw new ReglaNegocioException("fechaFin", "El rango no incluye ninguno de los días de la semana elegidos");
        }
        return creadas;
    }

    /**
     * Repite la última edición del evento en otro año: copia sus sesiones (espacio y horario) conservando la
     * distancia entre días, a partir de la nueva fecha de inicio (que debe caer en el mismo día de la semana
     * que el primer día de la edición anterior, para que sigan siendo, por ejemplo, lunes, martes y miércoles).
     */
    @Transactional
    public List<Agenda> repetirEdicion(Long eventoId, LocalDate nuevoInicio) {
        Evento evento = eventoRepo.findById(eventoId).filter(Evento::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("El evento no existe"));
        if (nuevoInicio == null) {
            throw new ReglaNegocioException("Indica la fecha en que inicia la nueva edición");
        }
        List<Agenda> vigentes = evento.getAgendasVigentes();
        if (vigentes.isEmpty()) {
            throw new ReglaNegocioException("El evento no tiene sesiones que repetir. Agrega primero sus fechas");
        }
        int anio = vigentes.get(vigentes.size() - 1).getFecha().getYear();
        List<Agenda> edicion = vigentes.stream().filter(a -> a.getFecha().getYear() == anio).toList();
        LocalDate primero = edicion.get(0).getFecha();
        LocalDate ultimo = vigentes.get(vigentes.size() - 1).getFecha();
        if (!nuevoInicio.isAfter(ultimo)) {
            throw new ReglaNegocioException("La nueva edición debe iniciar después de la última fecha actual ("
                    + ultimo + ")");
        }
        if (nuevoInicio.getDayOfWeek() != primero.getDayOfWeek()) {
            throw new ReglaNegocioException("Para conservar los mismos días de la semana, elige una fecha que caiga "
                    + "en el mismo día que el primer día de la edición anterior (" + nombreDia(primero.getDayOfWeek())
                    + ")");
        }
        long desfase = java.time.temporal.ChronoUnit.DAYS.between(primero, nuevoInicio);
        List<Agenda> nuevas = new ArrayList<>();
        for (Agenda a : edicion) {
            nuevas.add(crearConAviso(evento, a.getEspacio(), a.getFecha().plusDays(desfase), a.getHoraInicio(),
                    a.getHoraFin(), null));
        }
        return nuevas;
    }

    private static String nombreDia(DayOfWeek d) {
        return d.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.forLanguageTag("es-MX"));
    }

    /** Crea una sesión y, si falla, indica de qué fecha se trata. */
    private Agenda crearConAviso(Evento evento, Espacio espacio, LocalDate fecha, LocalTime inicio, LocalTime fin,
            String campo) {
        try {
            return crear(evento, espacio, fecha, inicio, fin);
        } catch (ReglaNegocioException e) {
            String mensaje = "No se pudo agendar el " + fecha + ": " + e.getMessage();
            throw new ReglaNegocioException(campo, mensaje);
        }
    }

    /**
     * Agrega una fecha al evento. Si el evento ya había finalizado o se había cancelado (por ejemplo, un
     * evento que se repite cada año) se reabre como PROGRAMADO y se archivan las inscripciones anteriores.
     */
    @Transactional
    public Agenda crear(Evento evento, Espacio espacio, LocalDate fecha, LocalTime inicio, LocalTime fin) {
        validarCapacidad(evento, espacio);
        Optional<Agenda> duplicada = repo.findFirstByEventoIdAndEspacioIdAndFechaAndHoraInicioAndHoraFin(
                evento.getId(), espacio.getId(), fecha, inicio, fin);
        if (duplicada.isPresent() && duplicada.get().isActivo()
                && duplicada.get().getEstadoDisponibilidad() == EstadoDisponibilidad.RESERVADO) {
            throw new ReglaNegocioException("fecha", "Esa sesión ya está registrada en la agenda del evento");
        }
        validarDiaHabil(fecha);
        validarHorario(espacio, fecha, inicio, fin, duplicada.map(Agenda::getId).orElse(null));

        if (evento.getEstado() == EstadoEvento.FINALIZADO || evento.getEstado() == EstadoEvento.CANCELADO) {
            inscripcionRepo.archivarPorEvento(evento.getId());
            evento.setEstado(EstadoEvento.PROGRAMADO);
            eventoRepo.save(evento);
        }
        Agenda a = duplicada.orElseGet(Agenda::new); // si existía eliminada (estatus 0), se reactiva
        a.setEvento(evento);
        a.setEspacio(espacio);
        a.setFecha(fecha);
        a.setHoraInicio(inicio);
        a.setHoraFin(fin);
        a.setEstadoDisponibilidad(EstadoDisponibilidad.RESERVADO);
        a.setEstatus(1);
        repo.save(a);
        qrService.recalcularExpiracion(evento);
        return a;
    }

    private Agenda actualizar(Long id, Espacio espacio, LocalDate fecha, LocalTime inicio, LocalTime fin) {
        Agenda a = obtener(id);
        if (a.getFecha().isBefore(LocalDate.now(clock))) {
            throw new ReglaNegocioException("No se puede modificar una sesión que ya pasó");
        }
        if (!a.getEvento().isAbierto()) {
            throw new ReglaNegocioException("No se puede modificar la agenda de un evento cancelado o finalizado");
        }
        validarCapacidad(a.getEvento(), espacio);
        if (!fecha.equals(a.getFecha())) {
            validarDiaHabil(fecha);
        }
        validarHorario(espacio, fecha, inicio, fin, a.getId());
        a.setEspacio(espacio);
        a.setFecha(fecha);
        a.setHoraInicio(inicio);
        a.setHoraFin(fin);
        a.setEstadoDisponibilidad(EstadoDisponibilidad.RESERVADO);
        repo.save(a);
        qrService.recalcularExpiracion(a.getEvento());
        return a;
    }

    /** Eliminación lógica de una sesión futura. */
    @Transactional
    public void eliminar(Long id) {
        Agenda a = obtener(id);
        if (a.getFecha().isBefore(LocalDate.now(clock))) {
            throw new ReglaNegocioException("No se puede eliminar una sesión que ya pasó (queda como historial)");
        }
        a.setEstatus(0);
        repo.save(a);
        qrService.recalcularExpiracion(a.getEvento());
    }

    private void validarCapacidad(Evento evento, Espacio espacio) {
        if (evento.getCupoMaximo() != null && espacio.getCapacidad() != null
                && evento.getCupoMaximo() > espacio.getCapacidad()) {
            throw new ReglaNegocioException("espacioId", "El espacio tiene capacidad para " + espacio.getCapacidad()
                    + " personas y el cupo del evento es de " + evento.getCupoMaximo());
        }
    }
}
