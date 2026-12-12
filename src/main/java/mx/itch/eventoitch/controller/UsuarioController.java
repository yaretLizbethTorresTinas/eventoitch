package mx.itch.eventoitch.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.validation.Valid;
import mx.itch.eventoitch.dto.UsuarioForm;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.TipoUsuario;
import mx.itch.eventoitch.service.UsuarioService;

/** Módulo 1: usuarios. Administrador: todos. Organizador: solo invitados. */
@Controller
@RequestMapping("/usuarios")
public class UsuarioController {

    private final UsuarioService service;

    public UsuarioController(UsuarioService service) {
        this.service = service;
    }

    @ModelAttribute("tipos")
    public List<TipoUsuario> tipos() {
        return service.tiposPermitidos();
    }

    @GetMapping
    public String listar(@RequestParam(required = false) String q, @RequestParam(required = false) TipoUsuario tipo,
            Model model) {
        model.addAttribute("usuarios", service.listar(q, tipo));
        model.addAttribute("q", q);
        model.addAttribute("tipo", tipo);
        return "usuarios/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        UsuarioForm form = new UsuarioForm();
        // si solo puede registrar un tipo (organizador → invitado) ya queda seleccionado
        if (service.tiposPermitidos().size() == 1) {
            form.setTipoUsuario(service.tiposPermitidos().get(0));
        }
        model.addAttribute("form", form);
        return "usuarios/form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("form", service.aFormulario(id));
        return "usuarios/form";
    }

    @PostMapping("/guardar")
    public String guardar(@Valid @ModelAttribute("form") UsuarioForm form, BindingResult br, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                boolean nuevo = form.getId() == null;
                service.guardar(form);
                ra.addFlashAttribute("ok", nuevo ? "Usuario registrado" : "Usuario actualizado");
                return "redirect:/usuarios";
            } catch (ReglaNegocioException e) {
                e.aplicarA(br);
            }
        }
        form.setPassword(null);
        return "usuarios/form";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, RedirectAttributes ra) {
        service.eliminar(id);
        ra.addFlashAttribute("ok", "Usuario eliminado");
        return "redirect:/usuarios";
    }
}
