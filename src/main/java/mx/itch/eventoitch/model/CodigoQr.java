package mx.itch.eventoitch.model;

import jakarta.persistence.*;
import java.time.*;
import java.util.*;

/**
 * Módulo 9.
 */
@Entity
@Table(name = "codigo_qr")
public class CodigoQr extends EntidadBase {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inscripcion_id", nullable = false, unique = true)
    private Inscripcion inscripcion;

    @Column(nullable = false, unique = true, length = 255)
    private String codigoHash;

    @Column(columnDefinition = "LONGTEXT")
    private String qrImagenBase64;

    private LocalDateTime fechaGeneracion;

    private LocalDateTime fechaExpiracion;

    private boolean fueUsado;

    public Inscripcion getInscripcion() { return inscripcion; }
    public void setInscripcion(Inscripcion inscripcion) { this.inscripcion = inscripcion; }

    public String getCodigoHash() { return codigoHash; }
    public void setCodigoHash(String codigoHash) { this.codigoHash = codigoHash; }

    public String getQrImagenBase64() { return qrImagenBase64; }
    public void setQrImagenBase64(String qrImagenBase64) { this.qrImagenBase64 = qrImagenBase64; }

    public LocalDateTime getFechaGeneracion() { return fechaGeneracion; }
    public void setFechaGeneracion(LocalDateTime fechaGeneracion) { this.fechaGeneracion = fechaGeneracion; }

    public LocalDateTime getFechaExpiracion() { return fechaExpiracion; }
    public void setFechaExpiracion(LocalDateTime fechaExpiracion) { this.fechaExpiracion = fechaExpiracion; }

    public boolean isFueUsado() { return fueUsado; }
    public void setFueUsado(boolean fueUsado) { this.fueUsado = fueUsado; }

}
