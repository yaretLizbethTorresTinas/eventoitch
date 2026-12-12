package mx.itch.eventoitch.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import mx.itch.eventoitch.model.Clima;

public interface ClimaRepository extends JpaRepository<Clima, Long> {

    List<Clima> findTop50ByEstatusOrderByFechaConsultaDesc(Integer estatus);

    List<Clima> findTop5ByEventoIdAndEstatusOrderByFechaConsultaDesc(Long eventoId, Integer estatus);
}
