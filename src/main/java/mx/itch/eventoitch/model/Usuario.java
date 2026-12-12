package mx.itch.eventoitch.model;

import jakarta.persistence.*;
import java.time.*;
import java.util.*;

/**
 * Módulo 1 (Usuarios). Por ahora solo la entidad: el CRUD se desarrollará cuando se indique.
 */
@Entity
public class Usuario extends EntidadBase {

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(nullable = false, length = 120)
    private String apellidos;

    @Column(nullable = false, unique = true, length = 20)
    private String numeroControlRfc;

    @Column(length = 120)
    private String email;

    @Column(length = 20)
    private String telefono;

    @Column(length = 255)
    private String fotografia;

    /** Hash BCrypt. Los invitados no tienen contraseña (entran solo con su RFC). */
    @Column(length = 100)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoUsuario tipoUsuario;

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getApellidos() { return apellidos; }
    public void setApellidos(String apellidos) { this.apellidos = apellidos; }

    public String getNumeroControlRfc() { return numeroControlRfc; }
    public void setNumeroControlRfc(String numeroControlRfc) { this.numeroControlRfc = numeroControlRfc; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }

    public String getFotografia() { return fotografia; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public void setFotografia(String fotografia) { this.fotografia = fotografia; }

    public TipoUsuario getTipoUsuario() { return tipoUsuario; }
    public void setTipoUsuario(TipoUsuario tipoUsuario) { this.tipoUsuario = tipoUsuario; }

    public String getNombreCompleto() { return nombre + " " + apellidos; }

}
