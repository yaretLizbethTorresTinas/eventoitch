package mx.itch.eventoitch.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import mx.itch.eventoitch.model.EstadoEvento;
import mx.itch.eventoitch.model.Evento;

public interface EventoRepository extends JpaRepository<Evento, Long>, JpaSpecificationExecutor<Evento> {

    List<Evento> findByEstatusOrderByTituloAsc(Integer estatus);

    Optional<Evento> findByTituloIgnoreCase(String titulo);

    long countByEstatus(Integer estatus);

    long countByCategoriaIdAndEstatus(Long categoriaId, Integer estatus);

    long countByEspacioIdAndEstatus(Long espacioId, Integer estatus);

    List<Evento> findByEstadoAndEstatus(EstadoEvento estado, Integer estatus);

    List<Evento> findByEstatusAndEstadoIn(Integer estatus, Collection<EstadoEvento> estados);

    List<Evento> findByEstatusAndEsAlAireLibre(Integer estatus, boolean esAlAireLibre);
}
