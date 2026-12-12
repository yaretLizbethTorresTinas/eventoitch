package mx.itch.eventoitch.model;

import jakarta.persistence.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Módulo 3. Un evento puede tener varias fechas (agenda), por ejemplo los eventos que se repiten cada año.
 */
@Entity
public class Evento extends EntidadBase {

    @Column(nullable = false, unique = true, length = 150)
    private String titulo;

    @Column(columnDefinition = "TEXT")
    private String descripcion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "espacio_id", nullable = false)
    private Espacio espacio;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organizador_id", nullable = false)
    private Usuario organizador;

    @Column(nullable = false)
    private Integer cupoMaximo;

    private boolean esAlAireLibre;

    /** Porcentaje de las fechas del evento al que hay que asistir para recibir constancia (lo fija el organizador). */
    @Column(columnDefinition = "int default 80")
    private Integer porcentajeAsistenciaMinima = 80;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoEvento estado = EstadoEvento.PROGRAMADO;

    @OneToMany(mappedBy = "evento")
    @OrderBy("fecha ASC, horaInicio ASC")
    private List<Agenda> agendas = new ArrayList<>();

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public Categoria getCategoria() { return categoria; }
    public void setCategoria(Categoria categoria) { this.categoria = categoria; }

    public Espacio getEspacio() { return espacio; }
    public void setEspacio(Espacio espacio) { this.espacio = espacio; }

    public Usuario getOrganizador() { return organizador; }
    public void setOrganizador(Usuario organizador) { this.organizador = organizador; }

    public Integer getCupoMaximo() { return cupoMaximo; }
    public void setCupoMaximo(Integer cupoMaximo) { this.cupoMaximo = cupoMaximo; }

    public Integer getPorcentajeAsistenciaMinima() { return porcentajeAsistenciaMinima == null ? 80 : porcentajeAsistenciaMinima; }
    public void setPorcentajeAsistenciaMinima(Integer porcentajeAsistenciaMinima) { this.porcentajeAsistenciaMinima = porcentajeAsistenciaMinima; }
    public boolean isEsAlAireLibre() { return esAlAireLibre; }
    public void setEsAlAireLibre(boolean esAlAireLibre) { this.esAlAireLibre = esAlAireLibre; }

    public EstadoEvento getEstado() { return estado; }
    public void setEstado(EstadoEvento estado) { this.estado = estado; }

    public List<Agenda> getAgendas() { return agendas; }
    public void setAgendas(List<Agenda> agendas) { this.agendas = agendas; }

    /** Sesiones activas (estatus 1) ordenadas por fecha y hora. */
    public List<Agenda> getAgendasActivas() {
        return agendas.stream().filter(Agenda::isActivo)
                .sorted(Comparator.comparing(Agenda::getFecha).thenComparing(Agenda::getHoraInicio))
                .collect(Collectors.toList());
    }

    /** Sesiones activas y reservadas (no liberadas por cancelación). */
    public List<Agenda> getAgendasVigentes() {
        return getAgendasActivas().stream()
                .filter(a -> a.getEstadoDisponibilidad() == EstadoDisponibilidad.RESERVADO)
                .collect(Collectors.toList());
    }

    public LocalDate getPrimeraFecha() {
        List<Agenda> v = getAgendasVigentes();
        return v.isEmpty() ? null : v.get(0).getFecha();
    }

    public LocalDate getUltimaFecha() {
        List<Agenda> v = getAgendasVigentes();
        return v.isEmpty() ? null : v.get(v.size() - 1).getFecha();
    }

    /** Primera sesión que todavía no termina (para mostrar "próxima fecha"). */
    public Agenda proximaSesion(LocalDateTime ahora) {
        return getAgendasVigentes().stream().filter(a -> a.getFin().isAfter(ahora)).findFirst().orElse(null);
    }

    /** true si el evento admite inscripciones (no cancelado ni finalizado). */
    public boolean isAbierto() {
        return isActivo() && estado != EstadoEvento.CANCELADO && estado != EstadoEvento.FINALIZADO;
    }

}
