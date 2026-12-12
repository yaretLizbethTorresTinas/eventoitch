package mx.itch.eventoitch.dto;

import jakarta.validation.constraints.*;
import java.time.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

public class CambioUbicacionForm {

    @NotNull(message = "Selecciona el nuevo espacio")
    private Long espacioId;

    @Size(max = 255, message = "Máximo 255 caracteres")
    private String motivo;

    public Long getEspacioId() { return espacioId; }
    public void setEspacioId(Long espacioId) { this.espacioId = espacioId; }

    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }

}
