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
import mx.itch.eventoitch.dto.AgendaForm;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Agenda;
import mx.itch.eventoitch.service.AgendaService;
import mx.itch.eventoitch.service.EspacioService;
import mx.itch.eventoitch.service.EventoService;

/**
 * Módulo 6: agenda. Un evento puede tener varias fechas (por ejemplo, los que se repiten cada año).
 * El formulario trae los datos del evento elegido (espacio, horario de su última sesión) desde /api/eventos/{id}.
 */
@Controller
@RequestMapping("/agenda")
public class AgendaController {

    private final AgendaService service;
    private final EventoService eventoService;
    private final EspacioService espacioService;
    private final mx.itch.eventoitch.security.SesionActual sesion;

    public AgendaController(AgendaService service, EventoService eventoService, EspacioService espacioService,
            mx.itch.eventoitch.security.SesionActual sesion) {
        this.sesion = sesion;
        this.service = service;
        this.eventoService = eventoService;
        this.espacioService = espacioService;
    }

    @GetMapping
    public String listar(@RequestParam(defaultValue = "false") boolean historial, Model model) {
        model.addAttribute("sesiones", service.listar(historial));
        model.addAttribute("historial", historial);
        return "agenda/lista";
    }

    @GetMapping("/nueva")
    public String nueva(@RequestParam(required = false) Long eventoId, Model model) {
        AgendaForm form = new AgendaForm();
        form.setEventoId(eventoId);
        model.addAttribute("form", form);
        cargarCatalogos(model);
        return "agenda/form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        Agenda a = service.obtener(id);
        model.addAttribute("form", service.aFormulario(id));
        model.addAttribute("sesion", a);
        cargarCatalogos(model);
        return "agenda/form";
    }

    @PostMapping("/guardar")
    public String guardar(@Valid @ModelAttribute("form") AgendaForm form, BindingResult br, Model model,
            RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                if (form.getId() == null && form.getFechaFin() != null) { // evento de varios días
                    List<Agenda> creadas = service.guardarVarias(form);
                    ra.addFlashAttribute("ok", "Se agregaron " + creadas.size() + " fechas a la agenda");
                    return "redirect:/eventos/" + form.getEventoId();
                }
                boolean nueva = form.getId() == null;
                Agenda a = service.guardar(form);
                ra.addFlashAttribute("ok", nueva ? "Fecha agregada a la agenda" : "Sesión actualizada");
                return "redirect:/eventos/" + a.getEvento().getId();
            } catch (ReglaNegocioException e) {
                e.aplicarA(br);
            }
        }
        cargarCatalogos(model);
        return "agenda/form";
    }

    /** Repite la última edición del evento en otro año (mismos días de la semana, espacio y horario). */
    @PostMapping("/repetir")
    public String repetir(@RequestParam Long eventoId,
            @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate nuevoInicio,
            RedirectAttributes ra) {
        List<Agenda> nuevas = service.repetirEdicion(eventoId, nuevoInicio);
        ra.addFlashAttribute("ok", "Nueva edición agendada: " + nuevas.size() + " fechas");
        return "redirect:/eventos/" + eventoId;
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, RedirectAttributes ra) {
        service.eliminar(id);
        ra.addFlashAttribute("ok", "Sesión eliminada de la agenda");
        return "redirect:/agenda";
    }

    private void cargarCatalogos(Model model) {
        model.addAttribute("eventos", eventoService.listar());
        model.addAttribute("espacios", espacioService.listar());
        // lunes a viernes; sábado y domingo solo los puede agendar el administrador
        java.util.List<java.time.DayOfWeek> dias = new java.util.ArrayList<>(java.util.List.of(
                java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.TUESDAY, java.time.DayOfWeek.WEDNESDAY,
                java.time.DayOfWeek.THURSDAY, java.time.DayOfWeek.FRIDAY));
        if (sesion.esAdmin()) {
            dias.add(java.time.DayOfWeek.SATURDAY);
            dias.add(java.time.DayOfWeek.SUNDAY);
        }
        model.addAttribute("diasSemana", dias);
        model.addAttribute("nombresDia", java.util.Map.of("MONDAY", "Lun", "TUESDAY", "Mar", "WEDNESDAY", "Mié",
                "THURSDAY", "Jue", "FRIDAY", "Vie", "SATURDAY", "Sáb", "SUNDAY", "Dom"));
    }
}
