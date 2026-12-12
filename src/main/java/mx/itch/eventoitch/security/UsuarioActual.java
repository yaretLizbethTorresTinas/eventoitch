package mx.itch.eventoitch.security;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import mx.itch.eventoitch.model.TipoUsuario;
import mx.itch.eventoitch.model.Usuario;

/**
 * Persona autenticada. Los permisos salen del tipo de usuario:
 * <ul>
 * <li>ADMINISTRADOR: ROLE_ADMIN + ROLE_ORGANIZADOR (puede todo lo del organizador y agendar fines de semana)</li>
 * <li>ORGANIZADOR: ROLE_ORGANIZADOR</li>
 * <li>ESTUDIANTE: ROLE_ESTUDIANTE</li>
 * <li>DOCENTE: ROLE_DOCENTE + ROLE_ESTUDIANTE (no es un rol nuevo: recibe los permisos del estudiante)</li>
 * <li>INVITADO: ROLE_INVITADO</li>
 * </ul>
 */
public class UsuarioActual implements UserDetails, Serializable {

    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String clave;
    private final String nombreCompleto;
    private final TipoUsuario tipo;
    private final List<String> roles = new ArrayList<>();

    public UsuarioActual(Usuario u) {
        this.id = u.getId();
        this.clave = u.getNumeroControlRfc();
        this.nombreCompleto = u.getNombreCompleto();
        this.tipo = u.getTipoUsuario();
        switch (tipo) {
            case ADMINISTRADOR -> { roles.add("ROLE_ADMIN"); roles.add("ROLE_ORGANIZADOR"); }
            case ORGANIZADOR -> roles.add("ROLE_ORGANIZADOR");
            case ESTUDIANTE -> roles.add("ROLE_ESTUDIANTE");
            case DOCENTE -> { roles.add("ROLE_DOCENTE"); roles.add("ROLE_ESTUDIANTE"); }
            case INVITADO -> roles.add("ROLE_INVITADO");
        }
    }

    public Long getId() { return id; }
    public String getClave() { return clave; }
    public String getNombreCompleto() { return nombreCompleto; }
    public TipoUsuario getTipo() { return tipo; }
    public String getInicial() { return nombreCompleto.isEmpty() ? "?" : nombreCompleto.substring(0, 1).toUpperCase(); }

    public boolean isAdmin() { return roles.contains("ROLE_ADMIN"); }
    public boolean isOrganizador() { return roles.contains("ROLE_ORGANIZADOR"); }
    public boolean isDocente() { return tipo == TipoUsuario.DOCENTE; }
    public boolean isInvitado() { return tipo == TipoUsuario.INVITADO; }
    /** Estudiantes y docentes: consultan eventos, constancias, asistencias y notificaciones propias. */
    public boolean isConPermisosDeEstudiante() { return roles.contains("ROLE_ESTUDIANTE"); }
    /** Solo los estudiantes se inscriben solos; a docentes e invitados los inscribe el organizador. */
    public boolean isPuedeAutoinscribirse() { return tipo == TipoUsuario.ESTUDIANTE; }

    /** Los invitados no se inscriben: solicitan la inscripción y el organizador la autoriza. */
    public boolean isPuedeSolicitar() { return tipo == TipoUsuario.INVITADO; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roles.stream().map(SimpleGrantedAuthority::new).toList();
    }

    @Override public String getPassword() { return null; }
    @Override public String getUsername() { return clave; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return true; }
}
