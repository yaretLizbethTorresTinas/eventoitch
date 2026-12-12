package mx.itch.eventoitch.model;

import jakarta.persistence.*;
import java.time.*;
import java.util.*;

/**
 * Módulo 10.
 */
@Entity
public class Constancia extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "estudiante_id", nullable = false)
    private Usuario estudiante;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evento_id", nullable = false)
    private Evento evento;

    @Column(nullable = false, unique = true, length = 40)
    private String folioUnico;

    @Column(nullable = false)
    private LocalDateTime fechaEmision;

    @Column(length = 255)
    private String urlDocumentoPdf;

    @Column(length = 60)
    private String plantillaUsada;

    public Usuario getEstudiante() { return estudiante; }
    public void setEstudiante(Usuario estudiante) { this.estudiante = estudiante; }

    public Evento getEvento() { return evento; }
    public void setEvento(Evento evento) { this.evento = evento; }

    public String getFolioUnico() { return folioUnico; }
    public void setFolioUnico(String folioUnico) { this.folioUnico = folioUnico; }

    public LocalDateTime getFechaEmision() { return fechaEmision; }
    public void setFechaEmision(LocalDateTime fechaEmision) { this.fechaEmision = fechaEmision; }

    public String getUrlDocumentoPdf() { return urlDocumentoPdf; }
    public void setUrlDocumentoPdf(String urlDocumentoPdf) { this.urlDocumentoPdf = urlDocumentoPdf; }

    public String getPlantillaUsada() { return plantillaUsada; }
    public void setPlantillaUsada(String plantillaUsada) { this.plantillaUsada = plantillaUsada; }

}
