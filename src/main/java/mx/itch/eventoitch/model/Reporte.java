package mx.itch.eventoitch.model;

import jakarta.persistence.*;
import java.time.*;
import java.util.*;

/**
 * Módulo 13. datosResumen guarda el resultado en formato JSON.
 */
@Entity
public class Reporte extends EntidadBase {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TipoReporte tipoReporte;

    @Column(length = 500)
    private String parametrosFiltro;

    @Column(nullable = false)
    private LocalDateTime fechaGeneracion;

    @Column(columnDefinition = "LONGTEXT")
    private String datosResumen;

    public TipoReporte getTipoReporte() { return tipoReporte; }
    public void setTipoReporte(TipoReporte tipoReporte) { this.tipoReporte = tipoReporte; }

    public String getParametrosFiltro() { return parametrosFiltro; }
    public void setParametrosFiltro(String parametrosFiltro) { this.parametrosFiltro = parametrosFiltro; }

    public LocalDateTime getFechaGeneracion() { return fechaGeneracion; }
    public void setFechaGeneracion(LocalDateTime fechaGeneracion) { this.fechaGeneracion = fechaGeneracion; }

    public String getDatosResumen() { return datosResumen; }
    public void setDatosResumen(String datosResumen) { this.datosResumen = datosResumen; }

}
