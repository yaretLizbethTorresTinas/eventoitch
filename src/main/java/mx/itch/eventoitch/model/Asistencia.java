package mx.itch.eventoitch.model;

import jakarta.persistence.*;
import java.time.*;
import java.util.*;

/**
 * Módulo 8. Una asistencia por inscripción y por día.
 */
@Entity
public class Asistencia extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inscripcion_id", nullable = false)
    private Inscripcion inscripcion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evento_id", nullable = false)
    private Evento evento;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "estudiante_id", nullable = false)
    private Usuario estudiante;

    @Column(nullable = false)
    private LocalDateTime fechaHoraEntrada;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MetodoValidacion metodoValidacion;

    private boolean asistio;

    public Inscripcion getInscripcion() { return inscripcion; }
    public void setInscripcion(Inscripcion inscripcion) { this.inscripcion = inscripcion; }

    public Evento getEvento() { return evento; }
    public void setEvento(Evento evento) { this.evento = evento; }

    public Usuario getEstudiante() { return estudiante; }
    public void setEstudiante(Usuario estudiante) { this.estudiante = estudiante; }

    public LocalDateTime getFechaHoraEntrada() { return fechaHoraEntrada; }
    public void setFechaHoraEntrada(LocalDateTime fechaHoraEntrada) { this.fechaHoraEntrada = fechaHoraEntrada; }

    public MetodoValidacion getMetodoValidacion() { return metodoValidacion; }
    public void setMetodoValidacion(MetodoValidacion metodoValidacion) { this.metodoValidacion = metodoValidacion; }

    public boolean isAsistio() { return asistio; }
    public void setAsistio(boolean asistio) { this.asistio = asistio; }

}
