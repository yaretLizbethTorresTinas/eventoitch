package mx.itch.eventoitch.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import mx.itch.eventoitch.model.Notificacion;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {

    List<Notificacion> findByEstatusOrderByFechaEnvioDesc(Integer estatus);

    List<Notificacion> findByUsuarioIdAndEstatusOrderByFechaEnvioDesc(Long usuarioId, Integer estatus);

    long countByLeidoFalseAndEstatus(Integer estatus);

    long countByUsuarioIdAndLeidoFalseAndEstatus(Long usuarioId, Integer estatus);

    List<Notificacion> findByUsuarioIdAndLeidoFalseAndEstatus(Long usuarioId, Integer estatus);

    List<Notificacion> findByLeidoFalseAndEstatus(Integer estatus);

    default int marcarTodasLeidas() {
        List<Notificacion> pendientes = findByLeidoFalseAndEstatus(1);
        pendientes.forEach(n -> n.setLeido(true));
        saveAll(pendientes);
        return pendientes.size();
    }

    default int marcarLeidasDeUsuario(Long usuarioId) {
        List<Notificacion> pendientes = findByUsuarioIdAndLeidoFalseAndEstatus(usuarioId, 1);
        pendientes.forEach(n -> n.setLeido(true));
        saveAll(pendientes);
        return pendientes.size();
    }
}
