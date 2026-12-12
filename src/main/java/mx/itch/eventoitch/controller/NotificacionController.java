package mx.itch.eventoitch.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import mx.itch.eventoitch.service.NotificacionService;

/** Módulo 11: notificaciones del sistema. */
@Controller
@RequestMapping("/notificaciones")
public class NotificacionController {

    private final NotificacionService service;

    public NotificacionController(NotificacionService service) {
        this.service = service;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("notificaciones", service.listar());
        return "notificaciones/lista";
    }

    @PostMapping("/{id}/leer")
    public String leer(@PathVariable Long id) {
        service.marcarLeida(id);
        return "redirect:/notificaciones";
    }

    @PostMapping("/leer-todas")
    public String leerTodas(RedirectAttributes ra) {
        service.marcarTodasLeidas();
        ra.addFlashAttribute("ok", "Todas las notificaciones se marcaron como leídas");
        return "redirect:/notificaciones";
    }
}
