package mx.itch.eventoitch.model;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

/**
 * Base de todas las entidades.
 * El atributo estatus maneja la eliminación lógica: 1 = activo, 0 = inactivo.
 * Un registro "eliminado" NO se borra de la base de datos; solo cambia a estatus 0.
 */
@MappedSuperclass
public abstract class EntidadBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Integer estatus = 1;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Integer getEstatus() { return estatus; }
    public void setEstatus(Integer estatus) { this.estatus = estatus; }

    public boolean isActivo() {
        return estatus != null && estatus == 1;
    }
}
