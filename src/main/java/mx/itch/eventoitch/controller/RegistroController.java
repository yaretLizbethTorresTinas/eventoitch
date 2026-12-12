package mx.itch.eventoitch.controller;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import mx.itch.eventoitch.dto.RegistroForm;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Usuario;
import mx.itch.eventoitch.security.SesionActual;
import mx.itch.eventoitch.security.UsuarioActual;
import mx.itch.eventoitch.service.UsuarioService;

/** Registro público: la persona queda dada de alta como INVITADO y con la sesión iniciada. */
@Controller
public class RegistroController {

    private final UsuarioService usuarios;
    private final SesionActual sesion;

    public RegistroController(UsuarioService usuarios, SesionActual sesion) {
        this.usuarios = usuarios;
        this.sesion = sesion;
    }

    @GetMapping("/registro")
    public String formulario(Model model) {
        if (sesion.actual().isPresent()) {
            return "redirect:/";
        }
        model.addAttribute("form", new RegistroForm());
        return "registro";
    }

    @PostMapping("/registro")
    public String registrar(@Valid @ModelAttribute("form") RegistroForm form, BindingResult br,
            HttpServletRequest request, HttpServletResponse response, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                Usuario u = usuarios.registrarInvitado(form);
                iniciarSesion(u, request, response);
                ra.addFlashAttribute("ok", "¡Bienvenido! Tu registro como invitado quedó listo y ya iniciaste sesión");
                return "redirect:/";
            } catch (ReglaNegocioException e) {
                e.aplicarA(br);
            }
        }
        return "registro";
    }

    /** Inicio de sesión automático después de registrarse (sin pasar por la pantalla de acceso). */
    private void iniciarSesion(Usuario u, HttpServletRequest request, HttpServletResponse response) {
        UsuarioActual principal = new UsuarioActual(u);
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null,
                principal.getAuthorities()));
        SecurityContextHolder.setContext(contexto);
        request.getSession(true);
        request.changeSessionId();
        new HttpSessionSecurityContextRepository().saveContext(contexto, request, response);
    }
}
