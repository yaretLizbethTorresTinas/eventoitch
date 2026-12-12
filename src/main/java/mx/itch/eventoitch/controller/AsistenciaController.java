package mx.itch.eventoitch.controller;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import mx.itch.eventoitch.model.Asistencia;
import mx.itch.eventoitch.security.SesionActual;
import mx.itch.eventoitch.service.AsistenciaService;
import mx.itch.eventoitch.service.EventoService;

/**
 * Módulo 8: asistencia (escenario 5). El escaneo del QR se envía por JavaScript a POST /api/asistencias/qr;
 * el registro manual se hace desde esta misma pantalla.
 */
@Controller
@RequestMapping("/asistencias")
public class AsistenciaController {

    private final AsistenciaService service;
    private final EventoService eventoService;
    private final Clock clock;
    private final SesionActual sesion;

    public AsistenciaController(AsistenciaService service, EventoService eventoService, Clock clock,
            SesionActual sesion) {
        this.service = service;
        this.eventoService = eventoService;
        this.clock = clock;
        this.sesion = sesion;
    }

    /**
     * Sin filtros muestra las asistencias de hoy. Con todas=true muestra todo el historial.
     */
    @GetMapping
    public String index(@RequestParam(required = false) Long eventoId, @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(defaultValue = "false") boolean todas, Model model) {
        // el organizador abre en las asistencias de hoy; los demás ven su historial / el de los alumnos
        boolean historial = todas || !sesion.esOrganizador();
        LocalDate fechaFiltro = fecha;
        if (!historial && fecha == null && eventoId == null) {
            fechaFiltro = LocalDate.now(clock);
        }
        model.addAttribute("asistencias", service.listar(eventoId, fechaFiltro, q));
        model.addAttribute("q", q);
        model.addAttribute("eventos", eventoService.listar());
        model.addAttribute("eventoId", eventoId);
        model.addAttribute("fechaFiltro", fechaFiltro);
        model.addAttribute("todas", historial);
        return "asistencias/index";
    }

    @PostMapping("/manual")
    public String registrarManual(@RequestParam Long inscripcionId, RedirectAttributes ra) {
        Asistencia a = service.registrarManual(inscripcionId);
        ra.addFlashAttribute("ok", "Asistencia registrada: " + a.getEstudiante().getNombreCompleto());
        return "redirect:/asistencias";
    }

    @PostMapping("/{id}/anular")
    public String anular(@PathVariable Long id, RedirectAttributes ra) {
        service.anular(id);
        ra.addFlashAttribute("ok", "Asistencia eliminada");
        return "redirect:/asistencias";
    }
}
