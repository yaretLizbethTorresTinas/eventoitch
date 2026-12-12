package mx.itch.eventoitch.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mx.itch.eventoitch.model.Espacio;

public interface EspacioRepository extends JpaRepository<Espacio, Long> {

    List<Espacio> findByEstatusOrderByNombreAsc(Integer estatus);

    Optional<Espacio> findByNombreIgnoreCase(String nombre);
}
