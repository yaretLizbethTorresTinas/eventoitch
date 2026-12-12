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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.validation.Valid;
import mx.itch.eventoitch.dto.EspacioForm;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.EstadoEspacio;
import mx.itch.eventoitch.model.TipoEspacio;
import mx.itch.eventoitch.service.EspacioService;

/** Módulo 5: espacios del instituto. */
@Controller
@RequestMapping("/espacios")
public class EspacioController {

    private final EspacioService service;

    public EspacioController(EspacioService service) {
        this.service = service;
    }

    @ModelAttribute("tipos")
    public List<TipoEspacio> tipos() {
        return List.of(TipoEspacio.values());
    }

    @ModelAttribute("estados")
    public List<EstadoEspacio> estados() {
        return List.of(EstadoEspacio.values());
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("espacios", service.listar());
        return "espacios/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("form", new EspacioForm());
        return "espacios/form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("form", service.aFormulario(id));
        return "espacios/form";
    }

    @PostMapping("/guardar")
    public String guardar(@Valid @ModelAttribute("form") EspacioForm form, BindingResult br,
            RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                boolean nuevo = form.getId() == null;
                service.guardar(form);
                ra.addFlashAttribute("ok", nuevo ? "Espacio registrado" : "Espacio actualizado");
                return "redirect:/espacios";
            } catch (ReglaNegocioException e) {
                e.aplicarA(br);
            }
        }
        return "espacios/form";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, RedirectAttributes ra) {
        service.eliminar(id);
        ra.addFlashAttribute("ok", "Espacio eliminado");
        return "redirect:/espacios";
    }
}
