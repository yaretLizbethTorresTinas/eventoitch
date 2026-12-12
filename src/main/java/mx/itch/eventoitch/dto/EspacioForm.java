package mx.itch.eventoitch.dto;

import jakarta.validation.constraints.*;
import java.time.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;
import mx.itch.eventoitch.model.*;

public class EspacioForm {

    private Long id;

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "Máximo 100 caracteres")
    private String nombre;

    @NotNull(message = "Selecciona el tipo de espacio")
    private TipoEspacio tipo;

    @NotNull(message = "La capacidad es obligatoria")
    @Min(value = 1, message = "La capacidad debe ser mayor a 0")
    private Integer capacidad;

    private boolean esAlAireLibre;

    @NotBlank(message = "La ubicación física es obligatoria")
    @Size(max = 200, message = "Máximo 200 caracteres")
    private String ubicacionFisica;

    @NotNull(message = "Selecciona el estado")
    private EstadoEspacio estado = EstadoEspacio.DISPONIBLE;

    private MultipartFile foto;

    private String fotoActual;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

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

    public MultipartFile getFoto() { return foto; }
    public void setFoto(MultipartFile foto) { this.foto = foto; }

    public String getFotoActual() { return fotoActual; }
    public void setFotoActual(String fotoActual) { this.fotoActual = fotoActual; }

}
