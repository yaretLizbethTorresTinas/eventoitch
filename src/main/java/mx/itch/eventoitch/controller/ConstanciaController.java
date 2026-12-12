package mx.itch.eventoitch.controller;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
import mx.itch.eventoitch.dto.ConstanciaForm;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Constancia;
import mx.itch.eventoitch.service.ConstanciaService;

/** Módulo 10: constancias en PDF para quienes cumplen con la asistencia mínima. */
@Controller
@RequestMapping("/constancias")
public class ConstanciaController {

    private final ConstanciaService service;

    public ConstanciaController(ConstanciaService service) {
        this.service = service;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("constancias", service.listar());
        model.addAttribute("eventos", service.eventosFinalizados());
        return "constancias/lista";
    }

    @GetMapping("/nueva")
    public String nueva(@RequestParam(required = false) Long eventoId, Model model) {
        ConstanciaForm form = new ConstanciaForm();
        form.setEventoId(eventoId);
        model.addAttribute("form", form);
        model.addAttribute("eventos", service.eventosFinalizados());
        return "constancias/form";
    }

    @PostMapping("/emitir")
    public String emitir(@Valid @ModelAttribute("form") ConstanciaForm form, BindingResult br, Model model,
            RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                Constancia c = service.emitir(form);
                ra.addFlashAttribute("ok", "Constancia emitida con folio " + c.getFolioUnico());
                return "redirect:/constancias";
            } catch (ReglaNegocioException e) {
                e.aplicarA(br);
            }
        }
        model.addAttribute("eventos", service.eventosFinalizados());
        return "constancias/form";
    }

    @PostMapping("/emitir-masiva")
    public String emitirMasiva(@RequestParam Long eventoId, RedirectAttributes ra) {
        int total = service.emitirMasiva(eventoId);
        ra.addFlashAttribute(total > 0 ? "ok" : "aviso", total > 0
                ? "Se emitieron " + total + " constancia(s)"
                : "Nadie cumple con la asistencia mínima o ya tenían constancia");
        return "redirect:/constancias";
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean descargar) {
        Constancia c = service.obtenerConAcceso(id);
        byte[] pdf = service.generarPdf(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        // inline: vista previa dentro de la página; attachment: descarga
        ContentDisposition.Builder disp = descargar ? ContentDisposition.attachment() : ContentDisposition.inline();
        headers.setContentDisposition(disp.filename(c.getFolioUnico() + ".pdf").build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, RedirectAttributes ra) {
        service.eliminar(id);
        ra.addFlashAttribute("ok", "Constancia eliminada");
        return "redirect:/constancias";
    }
}
