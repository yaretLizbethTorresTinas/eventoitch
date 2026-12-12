package mx.itch.eventoitch.model;

import jakarta.persistence.*;
import java.time.*;
import java.util.*;

/**
 * Módulo 5.
 */
@Entity
public class Espacio extends EntidadBase {

    @Column(nullable = false, unique = true, length = 100)
    private String nombre;

    @Column(length = 255)
    private String fotoLugar;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoEspacio tipo;

    @Column(nullable = false)
    private Integer capacidad;

    private boolean esAlAireLibre;

    @Column(length = 200)
    private String ubicacionFisica;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoEspacio estado = EstadoEspacio.DISPONIBLE;

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getFotoLugar() { return fotoLugar; }
    public void setFotoLugar(String fotoLugar) { this.fotoLugar = fotoLugar; }

    public TipoEspacio getTipo() { return tipo; }
    public void setTipo(TipoEspacio tipo) { this.tipo = tipo; }

    public Integer getCapacidad() { return capacidad; }
    public void setCapacidad(Integer capacidad) { this.capacidad = capacidad; }

    public boolean isEsAlAireLibre() { return esAlAireLibre; }
    public void setEsAlAireLibre(boolean esAlAireLibre) { this.esAlAireLibre = esAlAireLibre; }

    public String getUbicacionFisica() { return ubicacionFisica; }
    public void setUbicacionFisica(String ubicacionFisica) { this.ubicacionFisica = ubicacionFisica; }

    public EstadoEspacio getEstado() { return estado; }
    public void setEstado(EstadoEspacio estado) { this.estado = estado; }

}
