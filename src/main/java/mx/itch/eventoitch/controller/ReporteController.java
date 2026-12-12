package mx.itch.eventoitch.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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
import mx.itch.eventoitch.dto.ReporteForm;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Reporte;
import mx.itch.eventoitch.model.TipoReporte;
import mx.itch.eventoitch.service.CategoriaService;
import mx.itch.eventoitch.service.ReportePdfService;
import mx.itch.eventoitch.service.ReporteService;

/** Módulo 13: reportes y estadísticas. */
@Controller
@RequestMapping("/reportes")
public class ReporteController {

    private final ReporteService service;
    private final CategoriaService categoriaService;
    private final ReportePdfService pdfService;

    public ReporteController(ReporteService service, CategoriaService categoriaService, ReportePdfService pdfService) {
        this.service = service;
        this.pdfService = pdfService;
        this.categoriaService = categoriaService;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("reportes", service.listar());
        return "reportes/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("form", new ReporteForm());
        cargarCatalogos(model);
        return "reportes/form";
    }

    @PostMapping("/generar")
    public String generar(@Valid @ModelAttribute("form") ReporteForm form, BindingResult br, Model model) {
        if (!br.hasErrors()) {
            try {
                Reporte r = service.generar(form);
                return "redirect:/reportes/" + r.getId();
            } catch (ReglaNegocioException e) {
                e.aplicarA(br);
            }
        }
        cargarCatalogos(model);
        return "reportes/form";
    }

    @GetMapping("/{id}")
    public String ver(@PathVariable Long id, Model model) {
        Reporte reporte = service.obtener(id);
        Map<String, Object> resumen = service.resumen(reporte);
        // Porcentaje de la barra de cada fila (respecto al valor máximo de la columna destacada)
        int columnaBarra = ((Number) resumen.get("columnaBarra")).intValue();
        double maximo = ((Number) resumen.get("maximo")).doubleValue();
        List<Integer> porcentajes = new ArrayList<>();
        Object filas = resumen.get("filas");
        if (filas instanceof List<?> lista) {
            for (Object fila : lista) {
                Object valores = ((Map<?, ?>) fila).get("valores");
                double valor = ((Number) ((List<?>) valores).get(columnaBarra)).doubleValue();
                porcentajes.add((int) Math.round(maximo <= 0 ? 0 : valor * 100.0 / maximo));
            }
        }
        model.addAttribute("reporte", reporte);
        model.addAttribute("resumen", resumen);
        model.addAttribute("porcentajes", porcentajes);
        return "reportes/detalle";
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id, @RequestParam(defaultValue = "true") boolean descargar) {
        Reporte reporte = service.obtener(id);
        byte[] datos = pdfService.generar(reporte);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.builder(descargar ? "attachment" : "inline")
                        .filename("reporte-" + id + ".pdf").build().toString())
                .contentType(MediaType.APPLICATION_PDF).body(datos);
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, RedirectAttributes ra) {
        service.eliminar(id);
        ra.addFlashAttribute("ok", "Reporte eliminado");
        return "redirect:/reportes";
    }

    private void cargarCatalogos(Model model) {
        model.addAttribute("tipos", List.of(TipoReporte.values()));
        model.addAttribute("categorias", categoriaService.listar());
    }
}
