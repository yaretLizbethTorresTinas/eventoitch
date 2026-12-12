package mx.itch.eventoitch.controller;

import java.time.Clock;
import java.time.LocalDateTime;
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
import mx.itch.eventoitch.dto.CambioUbicacionForm;
import mx.itch.eventoitch.dto.EventoForm;
import mx.itch.eventoitch.dto.ReprogramarForm;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Agenda;
import mx.itch.eventoitch.model.Espacio;
import mx.itch.eventoitch.model.EstadoEspacio;
import mx.itch.eventoitch.model.EstadoEvento;
import mx.itch.eventoitch.model.EstadoInscripcion;
import mx.itch.eventoitch.model.Evento;
import mx.itch.eventoitch.model.TipoUsuario;
import mx.itch.eventoitch.model.Usuario;
import mx.itch.eventoitch.repository.InscripcionRepository;
import mx.itch.eventoitch.repository.UsuarioRepository;
import mx.itch.eventoitch.security.SesionActual;
import mx.itch.eventoitch.service.CategoriaService;
import mx.itch.eventoitch.service.ClimaService;
import mx.itch.eventoitch.service.EspacioService;
import mx.itch.eventoitch.service.EventoService;
import mx.itch.eventoitch.service.InscripcionService;

/** Módulo 3: eventos, con las decisiones del organizador ante el riesgo climático (escenarios 1, 3 y 4). */
@Controller
@RequestMapping("/eventos")
public class EventoController {

    private final EventoService service;
    private final CategoriaService categoriaService;
    private final EspacioService espacioService;
    private final InscripcionService inscripcionService;
    private final InscripcionRepository inscripcionRepo;
    private final ClimaService climaService;
    private final UsuarioRepository usuarioRepo;
    private final Clock clock;
    private final SesionActual sesion;

    public EventoController(EventoService service, CategoriaService categoriaService,
            EspacioService espacioService, InscripcionService inscripcionService,
            InscripcionRepository inscripcionRepo, ClimaService climaService, UsuarioRepository usuarioRepo,
            Clock clock, SesionActual sesion) {
        this.service = service;
        this.categoriaService = categoriaService;
        this.espacioService = espacioService;
        this.inscripcionService = inscripcionService;
        this.inscripcionRepo = inscripcionRepo;
        this.climaService = climaService;
        this.usuarioRepo = usuarioRepo;
        this.clock = clock;
        this.sesion = sesion;
    }

    // ------------------------------------------------------------------ listado y detalle

    @GetMapping
    public String listar(@RequestParam(required = false) String q, @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) EstadoEvento estado, Model model) {
        LocalDateTime ahoraListado = LocalDateTime.now(clock);
        boolean organizador = sesion.esOrganizador();
        // la búsqueda (texto, categoría y estado) se hace con JPA en el servicio
        List<Evento> eventos = service.buscar(q, categoriaId, estado).stream()
                // visitantes, estudiantes, docentes e invitados: solo eventos presentes y futuros
                .filter(e -> organizador || e.proximaSesion(ahoraListado) != null)
                .toList();
        model.addAttribute("eventos", eventos);
        model.addAttribute("ocupados", inscripcionService.ocupados(eventos));
        model.addAttribute("categorias", categoriaService.listar());
        model.addAttribute("estados", List.of(EstadoEvento.values()));
        model.addAttribute("q", q);
        model.addAttribute("categoriaId", categoriaId);
        model.addAttribute("estado", estado);
        return "eventos/lista";
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        Evento evento = service.obtener(id);
        LocalDateTime ahora = LocalDateTime.now(clock);
        List<Agenda> sesionesFuturas = evento.getAgendasVigentes().stream()
                .filter(a -> a.getFin().isAfter(ahora)).toList();
        List<Espacio> alternativos = espacioService.listar().stream()
                .filter(e -> e.getEstado() == EstadoEspacio.DISPONIBLE
                        && !e.getId().equals(evento.getEspacio().getId())
                        && e.getCapacidad() >= evento.getCupoMaximo())
                .toList();
        model.addAttribute("evento", evento);
        model.addAttribute("sesiones", evento.getAgendasActivas());
        model.addAttribute("sesionesFuturas", sesionesFuturas);
        model.addAttribute("espaciosAlternativos", alternativos);
        model.addAttribute("inscritos", inscripcionRepo.countByEventoIdAndEstadoAndEstatus(id,
                EstadoInscripcion.INSCRITO, 1));
        model.addAttribute("enEspera", inscripcionRepo.countByEventoIdAndEstadoAndEstatus(id,
                EstadoInscripcion.EN_LISTA_ESPERA, 1));
        // inscripción de la persona con sesión (si la tiene) y si puede inscribirse sola (solo estudiantes)
        var yo = sesion.actual();
        model.addAttribute("miInscripcion", yo.flatMap(u -> inscripcionRepo.findByEventoIdAndEstudianteId(id, u.getId()))
                .filter(i -> i.isActivo() && i.getEstado() != EstadoInscripcion.CANCELADO
                        && i.getEstado() != EstadoInscripcion.RECHAZADA).orElse(null));
        model.addAttribute("puedeInscribirme", yo.isPresent() && yo.get().isPuedeAutoinscribirse()
                && evento.isAbierto() && evento.proximaSesion(LocalDateTime.now(clock)) != null);
        model.addAttribute("puedeSolicitar", yo.isPresent() && yo.get().isPuedeSolicitar()
                && evento.isAbierto() && evento.proximaSesion(LocalDateTime.now(clock)) != null);
        model.addAttribute("climas", climaService.ultimosDeEvento(id));
        model.addAttribute("puedeFinalizar", service.puedeFinalizar(evento));
        model.addAttribute("umbralLluvia", climaService.getUmbralLluvia());
        return "eventos/detalle";
    }

    // ------------------------------------------------------------------ alta y edición

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("form", new EventoForm());
        cargarCatalogos(model);
        return "eventos/form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("form", service.aFormulario(id));
        cargarCatalogos(model);
        return "eventos/form";
    }

    @PostMapping("/guardar")
    public String guardar(@Valid @ModelAttribute("form") EventoForm form, BindingResult br, Model model,
            RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                if (form.getId() == null) {
                    Evento e = service.crear(form);
                    ra.addFlashAttribute("ok", "Evento registrado con su primera fecha en la agenda");
                    return "redirect:/eventos/" + e.getId();
                }
                service.actualizar(form);
                ra.addFlashAttribute("ok", "Evento actualizado");
                return "redirect:/eventos/" + form.getId();
            } catch (ReglaNegocioException e) {
                e.aplicarA(br);
            }
        }
        cargarCatalogos(model);
        return "eventos/form";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, RedirectAttributes ra) {
        service.eliminar(id);
        ra.addFlashAttribute("ok", "Evento eliminado");
        return "redirect:/eventos";
    }

    // ------------------------------------------------------------------ decisiones del organizador

    @PostMapping("/{id}/mantener")
    public String mantener(@PathVariable Long id, RedirectAttributes ra) {
        service.mantener(id);
        ra.addFlashAttribute("ok", "Decisión registrada: el evento se mantiene");
        return "redirect:/eventos/" + id;
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, @RequestParam(required = false) String motivo,
            RedirectAttributes ra) {
        int avisados = service.cancelar(id, motivo);
        ra.addFlashAttribute("ok", "Evento cancelado. Se notificó a " + avisados + " persona(s) inscrita(s)");
        return "redirect:/eventos/" + id;
    }

    @PostMapping("/{id}/ubicacion")
    public String cambiarUbicacion(@PathVariable Long id, @Valid CambioUbicacionForm form, BindingResult br,
            RedirectAttributes ra) {
        if (br.hasErrors()) {
            return errorDeFormulario(id, br, ra);
        }
        int avisados = service.cambiarUbicacion(id, form);
        ra.addFlashAttribute("ok", "Ubicación actualizada. Se notificó a " + avisados + " persona(s)");
        return "redirect:/eventos/" + id;
    }

    @PostMapping("/{id}/reprogramar")
    public String reprogramar(@PathVariable Long id, @Valid ReprogramarForm form, BindingResult br,
            RedirectAttributes ra) {
        if (br.hasErrors()) {
            return errorDeFormulario(id, br, ra);
        }
        int avisados = service.reprogramar(id, form);
        ra.addFlashAttribute("ok", "Sesión reprogramada. Se notificó a " + avisados + " persona(s)");
        return "redirect:/eventos/" + id;
    }

    @PostMapping("/{id}/finalizar")
    public String finalizar(@PathVariable Long id, RedirectAttributes ra) {
        service.finalizar(id);
        ra.addFlashAttribute("ok", "Evento finalizado");
        return "redirect:/eventos/" + id;
    }

    // ------------------------------------------------------------------ utilidades

    private String errorDeFormulario(Long id, BindingResult br, RedirectAttributes ra) {
        ra.addFlashAttribute("error", br.getAllErrors().get(0).getDefaultMessage());
        return "redirect:/eventos/" + id;
    }

    private void cargarCatalogos(Model model) {
        List<Usuario> organizadores = usuarioRepo.findByTipoUsuarioInAndEstatusOrderByNombreAsc(
                List.of(TipoUsuario.ORGANIZADOR, TipoUsuario.ADMINISTRADOR), 1);
        model.addAttribute("categorias", categoriaService.listar());
        model.addAttribute("espacios", espacioService.listar());
        model.addAttribute("organizadores", organizadores);
        model.addAttribute("plantillas", service.listar());
    }
}
