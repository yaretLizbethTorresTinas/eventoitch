package mx.itch.eventoitch.security;

import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Acceso a la persona que tiene la sesión abierta (para reglas de negocio que dependen del rol). */
@Component
public class SesionActual {

    public Optional<UsuarioActual> actual() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a != null && a.getPrincipal() instanceof UsuarioActual u) {
            return Optional.of(u);
        }
        return Optional.empty();
    }

    public boolean esAdmin() {
        return actual().map(UsuarioActual::isAdmin).orElse(false);
    }

    public boolean esOrganizador() {
        return actual().map(UsuarioActual::isOrganizador).orElse(false);
    }
}
