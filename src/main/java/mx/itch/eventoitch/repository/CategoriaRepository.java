package mx.itch.eventoitch.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mx.itch.eventoitch.model.Categoria;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    List<Categoria> findByEstatusOrderByNombreAsc(Integer estatus);

    Optional<Categoria> findByNombreIgnoreCase(String nombre);
}
