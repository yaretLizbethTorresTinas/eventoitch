package mx.itch.eventoitch.model;

import jakarta.persistence.*;
import java.time.*;
import java.util.*;

/**
 * Módulo 12. Pronóstico obtenido de la API externa para una fecha del evento.
 */
@Entity
public class Clima extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evento_id", nullable = false)
    private Evento evento;

    private LocalDate fechaEvento;

    @Column(length = 80)
    private String ciudad;

    private Double latitud;

    private Double longitud;

    private Double temperatura;

    private Integer probabilidadLluvia;

    @Column(length = 80)
    private String condicionClimatica;

    private Double velocidadViento;

    private LocalDateTime fechaConsulta;

    private boolean alertaRiesgo;

    public Evento getEvento() { return evento; }
    public void setEvento(Evento evento) { this.evento = evento; }

    public LocalDate getFechaEvento() { return fechaEvento; }
    public void setFechaEvento(LocalDate fechaEvento) { this.fechaEvento = fechaEvento; }

    public String getCiudad() { return ciudad; }
    public void setCiudad(String ciudad) { this.ciudad = ciudad; }

    public Double getLatitud() { return latitud; }
    public void setLatitud(Double latitud) { this.latitud = latitud; }

    public Double getLongitud() { return longitud; }
    public void setLongitud(Double longitud) { this.longitud = longitud; }

    public Double getTemperatura() { return temperatura; }
    public void setTemperatura(Double temperatura) { this.temperatura = temperatura; }

    public Integer getProbabilidadLluvia() { return probabilidadLluvia; }
    public void setProbabilidadLluvia(Integer probabilidadLluvia) { this.probabilidadLluvia = probabilidadLluvia; }

    public String getCondicionClimatica() { return condicionClimatica; }
    public void setCondicionClimatica(String condicionClimatica) { this.condicionClimatica = condicionClimatica; }

    public Double getVelocidadViento() { return velocidadViento; }
    public void setVelocidadViento(Double velocidadViento) { this.velocidadViento = velocidadViento; }

    public LocalDateTime getFechaConsulta() { return fechaConsulta; }
    public void setFechaConsulta(LocalDateTime fechaConsulta) { this.fechaConsulta = fechaConsulta; }

    public boolean isAlertaRiesgo() { return alertaRiesgo; }
    public void setAlertaRiesgo(boolean alertaRiesgo) { this.alertaRiesgo = alertaRiesgo; }

}
