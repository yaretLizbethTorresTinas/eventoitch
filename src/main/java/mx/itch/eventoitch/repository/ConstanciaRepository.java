package mx.itch.eventoitch.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import mx.itch.eventoitch.model.Constancia;

public interface ConstanciaRepository extends JpaRepository<Constancia, Long> {

    List<Constancia> findByEstatusOrderByFechaEmisionDesc(Integer estatus);

    List<Constancia> findByEventoIdAndEstudianteIdAndEstatus(Long eventoId, Long estudianteId, Integer estatus);

    List<Constancia> findByEstudianteIdAndEstatusOrderByFechaEmisionDesc(Long estudianteId, Integer estatus);

    boolean existsByFolioUnico(String folioUnico);
}
