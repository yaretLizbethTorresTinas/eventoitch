package mx.itch.eventoitch.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mx.itch.eventoitch.model.EstadoInscripcion;
import mx.itch.eventoitch.model.Inscripcion;

public interface InscripcionRepository extends JpaRepository<Inscripcion, Long> {

    Optional<Inscripcion> findByEventoIdAndEstudianteId(Long eventoId, Long estudianteId);

    long countByEventoIdAndEstadoAndEstatus(Long eventoId, EstadoInscripcion estado, Integer estatus);

    long countByEstadoAndEstatus(EstadoInscripcion estado, Integer estatus);

    List<Inscripcion> findByEstatusOrderByFechaInscripcionDesc(Integer estatus);

    List<Inscripcion> findByEventoIdAndEstatusOrderByFechaInscripcionAsc(Long eventoId, Integer estatus);

    List<Inscripcion> findByEventoIdAndEstadoAndEstatusOrderByFechaInscripcionAsc(Long eventoId,
            EstadoInscripcion estado, Integer estatus);

    List<Inscripcion> findByEventoIdAndEstatusAndEstadoIn(Long eventoId, Integer estatus,
            Collection<EstadoInscripcion> estados);

    /**
     * Archiva (estatus 0) las inscripciones de una edición anterior cuando un evento se reabre con
     * nuevas fechas. Si el estudiante vuelve a inscribirse, el registro se reactiva.
     */
    List<Inscripcion> findByEventoIdAndEstatus(Long eventoId, Integer estatus);

    List<Inscripcion> findByEstudianteIdAndEstatusOrderByFechaInscripcionDesc(Long estudianteId, Integer estatus);

    List<Inscripcion> findByEventoIdAndEstudianteIdAndEstatusOrderByFechaInscripcionAsc(Long eventoId,
            Long estudianteId, Integer estatus);

    default int archivarPorEvento(Long eventoId) {
        List<Inscripcion> activas = findByEventoIdAndEstatus(eventoId, 1);
        activas.forEach(i -> i.setEstatus(0));
        saveAll(activas);
        return activas.size();
    }
}
