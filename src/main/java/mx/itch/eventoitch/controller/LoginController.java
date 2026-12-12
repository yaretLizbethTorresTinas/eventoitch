package mx.itch.eventoitch.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import mx.itch.eventoitch.security.SesionActual;

/** Módulo 2: pantalla de inicio de sesión (la autenticación la procesa Spring Security). */
@Controller
public class LoginController {

    private final SesionActual sesion;

    public LoginController(SesionActual sesion) {
        this.sesion = sesion;
    }

    @GetMapping("/login")
    public String login() {
        return sesion.actual().isPresent() ? "redirect:/" : "login";
    }
}
