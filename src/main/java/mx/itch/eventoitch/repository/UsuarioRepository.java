package mx.itch.eventoitch.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import mx.itch.eventoitch.model.TipoUsuario;
import mx.itch.eventoitch.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long>, JpaSpecificationExecutor<Usuario> {

    List<Usuario> findByEstatusOrderByNombreAsc(Integer estatus);

    Optional<Usuario> findByNumeroControlRfcIgnoreCase(String numeroControlRfc);

    List<Usuario> findByTipoUsuarioInAndEstatusOrderByNombreAsc(Collection<TipoUsuario> tipos, Integer estatus);
}
