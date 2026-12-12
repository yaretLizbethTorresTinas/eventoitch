package mx.itch.eventoitch.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mx.itch.eventoitch.model.CodigoQr;

public interface CodigoQrRepository extends JpaRepository<CodigoQr, Long> {

    Optional<CodigoQr> findByInscripcionId(Long inscripcionId);

    Optional<CodigoQr> findByCodigoHash(String codigoHash);

    List<CodigoQr> findByEstatusOrderByFechaGeneracionDesc(Integer estatus);

    List<CodigoQr> findByInscripcionEventoIdAndInscripcionEstatus(Long eventoId, Integer estatusInscripcion);

    List<CodigoQr> findByInscripcionEstudianteIdAndEstatusOrderByFechaGeneracionDesc(Long estudianteId,
            Integer estatus);

    /** Extiende o reduce la vigencia de los QR de un evento cuando cambia su agenda. */
    default int actualizarExpiracionPorEvento(Long eventoId, LocalDateTime expiracion) {
        List<CodigoQr> codigos = findByInscripcionEventoIdAndInscripcionEstatus(eventoId, 1);
        codigos.forEach(q -> q.setFechaExpiracion(expiracion));
        saveAll(codigos);
        return codigos.size();
    }
}
