package mx.itch.eventoitch.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Clima;
import mx.itch.eventoitch.service.ClimaService;

/** Módulo 12: consulta del pronóstico para eventos al aire libre (escenario 3). */
@Controller
@RequestMapping("/clima")
public class ClimaController {

    private final ClimaService service;

    public ClimaController(ClimaService service) {
        this.service = service;
    }

    @GetMapping
    public String index(Model model) {
        model.addAttribute("consultas", service.listar());
        model.addAttribute("eventos", service.eventosAlAireLibre());
        model.addAttribute("umbralLluvia", service.getUmbralLluvia());
        model.addAttribute("umbralViento", service.getUmbralViento());
        model.addAttribute("umbralTemperatura", service.getUmbralTemperatura());
        return "clima/index";
    }

    @PostMapping("/consultar")
    public String consultar(@RequestParam(required = false) Long eventoId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            RedirectAttributes ra) {
        if (eventoId == null) {
            throw new ReglaNegocioException("Selecciona un evento");
        }
        Clima c = service.consultar(eventoId, fecha);
        if (c.isAlertaRiesgo()) {
            ra.addFlashAttribute("aviso", "Evento en riesgo por condiciones meteorológicas. "
                    + "El organizador debe decidir si lo mantiene, cambia la ubicación, lo reprograma o lo cancela");
        } else {
            ra.addFlashAttribute("ok", "Sin riesgo meteorológico para esa fecha");
        }
        return "redirect:/clima";
    }
}
