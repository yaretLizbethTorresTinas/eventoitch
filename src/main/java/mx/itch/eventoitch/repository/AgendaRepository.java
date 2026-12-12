package mx.itch.eventoitch.repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import mx.itch.eventoitch.model.Agenda;
import mx.itch.eventoitch.model.EstadoDisponibilidad;

public interface AgendaRepository extends JpaRepository<Agenda, Long> {

    List<Agenda> findByEstatusOrderByFechaAscHoraInicioAsc(Integer estatus);

    List<Agenda> findByEstatusAndFechaGreaterThanEqualOrderByFechaAscHoraInicioAsc(Integer estatus, LocalDate fecha);

    List<Agenda> findByEventoIdAndEstatusOrderByFechaAscHoraInicioAsc(Long eventoId, Integer estatus);

    List<Agenda> findByFechaAndEstatusAndEstadoDisponibilidad(LocalDate fecha, Integer estatus,
            EstadoDisponibilidad estado);

    List<Agenda> findByEventoIdAndFechaAndEstatusAndEstadoDisponibilidad(Long eventoId, LocalDate fecha,
            Integer estatus, EstadoDisponibilidad estado);

    Optional<Agenda> findFirstByEventoIdAndEspacioIdAndFechaAndHoraInicioAndHoraFin(Long eventoId, Long espacioId,
            LocalDate fecha, LocalTime horaInicio, LocalTime horaFin);

    Optional<Agenda> findFirstByEventoIdAndEstatusAndEstadoDisponibilidadOrderByFechaDescHoraFinDesc(Long eventoId,
            Integer estatus, EstadoDisponibilidad estado);

    long countByEspacioIdAndEstatusAndFechaGreaterThanEqual(Long espacioId, Integer estatus, LocalDate fecha);

    List<Agenda> findByEstatusAndFechaBetween(Integer estatus, LocalDate desde, LocalDate hasta);

    /** Reservas activas que se traslapan con el horario dado (mismo espacio y fecha), excluyendo un id. */
    long countByEstatusAndEstadoDisponibilidadAndEspacioIdAndFechaAndHoraInicioLessThanAndHoraFinGreaterThanAndIdNot(
            Integer estatus, EstadoDisponibilidad estado, Long espacioId, LocalDate fecha, LocalTime horaFinNueva,
            LocalTime horaInicioNueva, Long excluirId);

    default long contarTraslapes(Long espacioId, LocalDate fecha, LocalTime inicio, LocalTime fin, Long excluirId,
            EstadoDisponibilidad estado) {
        return countByEstatusAndEstadoDisponibilidadAndEspacioIdAndFechaAndHoraInicioLessThanAndHoraFinGreaterThanAndIdNot(
                1, estado, espacioId, fecha, fin, inicio, excluirId);
    }

    /** Próximas sesiones (para el panel principal); el grafo carga evento, categoría y espacio de una vez. */
    @EntityGraph(attributePaths = { "evento", "evento.categoria", "espacio" })
    List<Agenda> findByEstatusAndEstadoDisponibilidadAndFechaGreaterThanEqualAndEventoEstatusOrderByFechaAscHoraInicioAsc(
            Integer estatus, EstadoDisponibilidad estado, LocalDate hoy, Integer estatusEvento, Pageable pageable);

    default List<Agenda> findProximas(LocalDate hoy, EstadoDisponibilidad estado, Pageable pageable) {
        return findByEstatusAndEstadoDisponibilidadAndFechaGreaterThanEqualAndEventoEstatusOrderByFechaAscHoraInicioAsc(
                1, estado, hoy, 1, pageable);
    }
}
