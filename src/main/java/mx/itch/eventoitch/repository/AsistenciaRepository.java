package mx.itch.eventoitch.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import mx.itch.eventoitch.model.Asistencia;

public interface AsistenciaRepository extends JpaRepository<Asistencia, Long>, JpaSpecificationExecutor<Asistencia> {

    boolean existsByInscripcionIdAndEstatusAndFechaHoraEntradaBetween(Long inscripcionId, Integer estatus,
            LocalDateTime desde, LocalDateTime hasta);

    List<Asistencia> findByEstatusOrderByFechaHoraEntradaDesc(Integer estatus);

    List<Asistencia> findTop10ByEstatusOrderByFechaHoraEntradaDesc(Integer estatus);

    List<Asistencia> findByEventoIdAndEstatusOrderByFechaHoraEntradaDesc(Long eventoId, Integer estatus);

    List<Asistencia> findByEventoIdAndEstudianteIdAndEstatusAndAsistio(Long eventoId, Long estudianteId,
            Integer estatus, boolean asistio);

    List<Asistencia> findByEstatusAndFechaHoraEntradaBetweenOrderByFechaHoraEntradaDesc(Integer estatus,
            LocalDateTime desde, LocalDateTime hasta);

    long countByEstatusAndFechaHoraEntradaBetween(Integer estatus, LocalDateTime desde, LocalDateTime hasta);
}
