package mx.itch.eventoitch.security;

import java.util.Locale;

import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import mx.itch.eventoitch.model.TipoUsuario;
import mx.itch.eventoitch.model.Usuario;
import mx.itch.eventoitch.repository.UsuarioRepository;

/**
 * Inicio de sesión con número de control o RFC.
 * Estudiantes, docentes, organizadores y administradores: clave + contraseña.
 * Invitados (de otros planteles): solo su RFC, sin contraseña.
 */
@Component
public class AutenticacionUsuario implements AuthenticationProvider {

    private final UsuarioRepository repo;
    private final PasswordEncoder encoder;

    public AutenticacionUsuario(UsuarioRepository repo, PasswordEncoder encoder) {
        this.repo = repo;
        this.encoder = encoder;
    }

    @Override
    public Authentication authenticate(Authentication auth) throws AuthenticationException {
        String clave = auth.getName() == null ? "" : auth.getName().trim().toUpperCase(Locale.ROOT);
        String contrasena = auth.getCredentials() == null ? "" : auth.getCredentials().toString();

        Usuario u = repo.findByNumeroControlRfcIgnoreCase(clave).filter(Usuario::isActivo)
                .orElseThrow(() -> new BadCredentialsException("Datos de acceso incorrectos"));

        if (u.getTipoUsuario() != TipoUsuario.INVITADO) {
            if (u.getPassword() == null || !encoder.matches(contrasena, u.getPassword())) {
                throw new BadCredentialsException("Datos de acceso incorrectos");
            }
        }
        UsuarioActual principal = new UsuarioActual(u);
        return UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
