package mx.itch.eventoitch.controller;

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
import mx.itch.eventoitch.dto.CategoriaForm;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.service.CategoriaService;

/** Módulo 4: categorías (el color hexadecimal identifica a los eventos en toda la interfaz). */
@Controller
@RequestMapping("/categorias")
public class CategoriaController {

    private final CategoriaService service;

    public CategoriaController(CategoriaService service) {
        this.service = service;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("categorias", service.listar());
        return "categorias/lista";
    }

    @GetMapping("/nueva")
    public String nueva(Model model) {
        model.addAttribute("form", new CategoriaForm());
        return "categorias/form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("form", service.aFormulario(id));
        return "categorias/form";
    }

    @PostMapping("/guardar")
    public String guardar(@Valid @ModelAttribute("form") CategoriaForm form, BindingResult br,
            RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                boolean nueva = form.getId() == null;
                service.guardar(form);
                ra.addFlashAttribute("ok", nueva ? "Categoría registrada" : "Categoría actualizada");
                return "redirect:/categorias";
            } catch (ReglaNegocioException e) {
                e.aplicarA(br);
            }
        }
        return "categorias/form";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, RedirectAttributes ra) {
        service.eliminar(id);
        ra.addFlashAttribute("ok", "Categoría eliminada");
        return "redirect:/categorias";
    }
}
