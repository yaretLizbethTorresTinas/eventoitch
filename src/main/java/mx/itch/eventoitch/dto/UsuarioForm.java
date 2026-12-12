package mx.itch.eventoitch.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import mx.itch.eventoitch.model.TipoUsuario;

/** Formulario de usuarios (módulo 1). */
public class UsuarioForm {

    private Long id;

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "Máximo 100 caracteres")
    private String nombre;

    @NotBlank(message = "Los apellidos son obligatorios")
    @Size(max = 120, message = "Máximo 120 caracteres")
    private String apellidos;

    @NotBlank(message = "El número de control o RFC es obligatorio")
    @Size(max = 20, message = "Máximo 20 caracteres")
    private String numeroControlRfc;

    @Email(message = "Escribe un correo válido")
    @Size(max = 120, message = "Máximo 120 caracteres")
    private String email;

    @Size(max = 20, message = "Máximo 20 caracteres")
    private String telefono;

    @NotNull(message = "Selecciona el tipo de usuario")
    private TipoUsuario tipoUsuario;

    /** Solo se captura para usuarios que no son invitados. En edición, vacío = conservar la actual. */
    @Size(max = 72, message = "Máximo 72 caracteres")
    private String password;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public TipoUsuario getTipoUsuario() { return tipoUsuario; }
    public void setTipoUsuario(TipoUsuario tipoUsuario) { this.tipoUsuario = tipoUsuario; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
