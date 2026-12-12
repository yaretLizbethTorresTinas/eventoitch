package mx.itch.eventoitch.dto;

import jakarta.validation.constraints.*;
import java.time.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

public class AgendaForm {

    private Long id;

    @NotNull(message = "Selecciona un evento")
    private Long eventoId;

    @NotNull(message = "Selecciona un espacio")
    private Long espacioId;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @NotNull(message = "La fecha es obligatoria")
    @FutureOrPresent(message = "La fecha debe ser hoy o posterior")
    private LocalDate fecha;

    @DateTimeFormat(pattern = "HH:mm")
    @NotNull(message = "La hora de inicio es obligatoria")
    private LocalTime horaInicio;

    @DateTimeFormat(pattern = "HH:mm")
    /** Opcional: si se omite, el sistema asigna 2 horas después del inicio. */
    private LocalTime horaFin;

    /** Último día de un evento de varios días (opcional). Solo al crear. */
    @FutureOrPresent(message = "La fecha debe ser hoy o posterior")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaFin;

    /** Días de la semana en que se repite dentro del rango (vacío = lunes a viernes). */
    private java.util.List<DayOfWeek> dias = new java.util.ArrayList<>();

    private Long copiarDeId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getEventoId() { return eventoId; }
    public void setEventoId(Long eventoId) { this.eventoId = eventoId; }

    public Long getEspacioId() { return espacioId; }
    public void setEspacioId(Long espacioId) { this.espacioId = espacioId; }

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }

    public LocalTime getHoraInicio() { return horaInicio; }
    public void setHoraInicio(LocalTime horaInicio) { this.horaInicio = horaInicio; }

    public LocalTime getHoraFin() { return horaFin; }
    public void setHoraFin(LocalTime horaFin) { this.horaFin = horaFin; }

    public Long getCopiarDeId() { return copiarDeId; }
    public void setCopiarDeId(Long copiarDeId) { this.copiarDeId = copiarDeId; }


    public LocalDate getFechaFin() { return fechaFin; }
    public void setFechaFin(LocalDate fechaFin) { this.fechaFin = fechaFin; }
    public java.util.List<DayOfWeek> getDias() { return dias; }
    public void setDias(java.util.List<DayOfWeek> dias) { this.dias = dias == null ? new java.util.ArrayList<>() : dias; }
}
