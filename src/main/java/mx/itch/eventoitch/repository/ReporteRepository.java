package mx.itch.eventoitch.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import mx.itch.eventoitch.model.Reporte;

public interface ReporteRepository extends JpaRepository<Reporte, Long> {

    List<Reporte> findByEstatusOrderByFechaGeneracionDesc(Integer estatus);
}
