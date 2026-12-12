package mx.itch.eventoitch.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Registro público de invitados (otros planteles) desde la pantalla de acceso. */
public class RegistroForm {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "Máximo 100 caracteres")
    private String nombre;

    @NotBlank(message = "Los apellidos son obligatorios")
    @Size(max = 120, message = "Máximo 120 caracteres")
    private String apellidos;

    @NotBlank(message = "El RFC es obligatorio")
    @Size(max = 20, message = "Máximo 20 caracteres")
    private String rfc;

    @Email(message = "Escribe un correo válido")
    @Size(max = 120, message = "Máximo 120 caracteres")
    private String email;

    @Size(max = 20, message = "Máximo 20 caracteres")
    private String telefono;

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getApellidos() { return apellidos; }
    public void setApellidos(String apellidos) { this.apellidos = apellidos; }
    public String getRfc() { return rfc; }
    public void setRfc(String rfc) { this.rfc = rfc; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
}
