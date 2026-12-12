package mx.itch.eventoitch.dto;

import jakarta.validation.constraints.*;
import java.time.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

public class InscripcionForm {

    @NotNull(message = "Selecciona un evento")
    private Long eventoId;

    @NotNull(message = "Selecciona un estudiante")
    private Long estudianteId;

    public Long getEventoId() { return eventoId; }
    public void setEventoId(Long eventoId) { this.eventoId = eventoId; }

    public Long getEstudianteId() { return estudianteId; }
    public void setEstudianteId(Long estudianteId) { this.estudianteId = estudianteId; }

}
