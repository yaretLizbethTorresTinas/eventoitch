package mx.itch.eventoitch.controller;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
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
import mx.itch.eventoitch.dto.InscripcionForm;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Agenda;
import mx.itch.eventoitch.model.CodigoQr;
import mx.itch.eventoitch.model.EstadoDisponibilidad;
import mx.itch.eventoitch.model.EstadoInscripcion;
import mx.itch.eventoitch.model.Evento;
import mx.itch.eventoitch.model.Inscripcion;
import mx.itch.eventoitch.repository.AgendaRepository;
import mx.itch.eventoitch.repository.AsistenciaRepository;
import mx.itch.eventoitch.security.SesionActual;
import mx.itch.eventoitch.service.EventoService;
import mx.itch.eventoitch.service.InscripcionService;
import mx.itch.eventoitch.service.QrService;

/** Módulos 7 y 9: inscripciones y código QR de acceso (escenario 2). */
@Controller
@RequestMapping("/inscripciones")
public class InscripcionController {

    private final InscripcionService service;
    private final EventoService eventoService;
    private final QrService qrService;
    private final AsistenciaRepository asistenciaRepo;
    private final AgendaRepository agendaRepo;
    private final Clock clock;
    private final SesionActual sesion;

    public InscripcionController(InscripcionService service, EventoService eventoService, QrService qrService,
            AsistenciaRepository asistenciaRepo, AgendaRepository agendaRepo, Clock clock, SesionActual sesion) {
        this.service = service;
        this.eventoService = eventoService;
        this.qrService = qrService;
        this.asistenciaRepo = asistenciaRepo;
        this.agendaRepo = agendaRepo;
        this.clock = clock;
        this.sesion = sesion;
    }

    @GetMapping
    public String listar(@RequestParam(required = false) Long eventoId, Model model) {
        model.addAttribute("inscripciones", service.listar(eventoId));
        model.addAttribute("eventos", eventoService.listar());
        model.addAttribute("eventoId", eventoId);
        return "inscripciones/lista";
    }

    /** Auto-inscripción (solo estudiantes). */
    @PostMapping("/inscribirme/{eventoId}")
    public String inscribirme(@PathVariable Long eventoId, RedirectAttributes ra) {
        Inscripcion i = service.inscribirme(eventoId);
        if (i.getEstado() == EstadoInscripcion.INSCRITO) {
            ra.addFlashAttribute("ok", "Quedaste inscrito. Tu código QR estará disponible "
                    + qrService.getToleranciaMinutos() + " minutos antes del evento");
        } else {
            ra.addFlashAttribute("aviso", "El evento no tiene lugares disponibles: quedaste en lista de espera");
        }
        return "redirect:/inscripciones";
    }

    /** El invitado solicita su inscripción (el organizador la autoriza). */
    @PostMapping("/solicitar/{eventoId}")
    public String solicitar(@PathVariable Long eventoId, RedirectAttributes ra) {
        service.solicitar(eventoId);
        ra.addFlashAttribute("ok", "Solicitud enviada. El organizador la revisará y recibirás una notificación");
        return "redirect:/inscripciones";
    }

    @PostMapping("/{id}/autorizar")
    public String autorizar(@PathVariable Long id, RedirectAttributes ra) {
        try {
            Inscripcion i = service.autorizar(id);
            if (i.getEstado() == EstadoInscripcion.INSCRITO) {
                ra.addFlashAttribute("ok", "Solicitud autorizada: la persona quedó inscrita y ya tiene su QR");
            } else {
                ra.addFlashAttribute("aviso", "Autorizada, pero el evento no tiene lugares: quedó en lista de espera");
            }
        } catch (ReglaNegocioException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/inscripciones";
    }

    @PostMapping("/{id}/rechazar")
    public String rechazar(@PathVariable Long id, RedirectAttributes ra) {
        try {
            service.rechazar(id);
            ra.addFlashAttribute("ok", "Solicitud rechazada");
        } catch (ReglaNegocioException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/inscripciones";
    }

    @GetMapping("/nueva")
    public String nueva(@RequestParam(required = false) Long eventoId, Model model) {
        InscripcionForm form = new InscripcionForm();
        form.setEventoId(eventoId);
        model.addAttribute("form", form);
        cargarCatalogos(model);
        return "inscripciones/form";
    }

    @PostMapping("/guardar")
    public String guardar(@Valid @ModelAttribute("form") InscripcionForm form, BindingResult br, Model model,
            RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                Inscripcion i = service.inscribir(form);
                if (i.getEstado() == EstadoInscripcion.INSCRITO) {
                    ra.addFlashAttribute("ok", "Inscripción confirmada. Ya puedes consultar el código QR de acceso");
                } else {
                    ra.addFlashAttribute("aviso", "El evento no tiene lugares disponibles: quedó en lista de espera");
                }
                return "redirect:/inscripciones?eventoId=" + i.getEvento().getId();
            } catch (ReglaNegocioException e) {
                e.aplicarA(br);
            }
        }
        cargarCatalogos(model);
        return "inscripciones/form";
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, RedirectAttributes ra) {
        service.cancelar(id);
        ra.addFlashAttribute("ok", "Inscripción cancelada");
        return "redirect:/inscripciones";
    }

    // ------------------------------------------------------------------ código QR

    @GetMapping("/{id}/qr")
    public String verQr(@PathVariable Long id, Model model) {
        Inscripcion inscripcion = service.obtenerConAcceso(id);
        if (inscripcion.getEstado() != EstadoInscripcion.INSCRITO) {
            throw new ReglaNegocioException("Solo las inscripciones confirmadas tienen código QR");
        }
        CodigoQr qr = qrService.obtenerPorInscripcion(id);
        Evento evento = inscripcion.getEvento();
        boolean organizador = sesion.esOrganizador();
        // el dueño solo ve y descarga su QR desde 30 min antes de la sesión hasta que termina
        boolean disponible = organizador || qrService.sesionDisponible(evento).isPresent();
        model.addAttribute("puedeVerQr", disponible);
        model.addAttribute("disponibleDesde", qrService.disponibleDesde(evento));
        model.addAttribute("minutosAntes", qrService.getToleranciaMinutos());
        LocalDate hoy = LocalDate.now(clock);
        List<Agenda> sesionesHoy = agendaRepo.findByEventoIdAndFechaAndEstatusAndEstadoDisponibilidad(
                evento.getId(), hoy, 1, EstadoDisponibilidad.RESERVADO);
        boolean usadoHoy = asistenciaRepo.existsByInscripcionIdAndEstatusAndFechaHoraEntradaBetween(id, 1,
                hoy.atStartOfDay(), hoy.plusDays(1).atStartOfDay());
        model.addAttribute("inscripcion", inscripcion);
        model.addAttribute("qr", qr);
        model.addAttribute("sesiones", evento.getAgendasVigentes());
        model.addAttribute("sesionesHoy", sesionesHoy);
        model.addAttribute("usadoHoy", usadoHoy);
        return "qr/ver";
    }

    @GetMapping("/{id}/qr/descargar")
    public ResponseEntity<byte[]> descargarQr(@PathVariable Long id) {
        Inscripcion inscripcion = service.obtenerConAcceso(id);
        if (inscripcion.getEstado() != EstadoInscripcion.INSCRITO) {
            throw new ReglaNegocioException("Solo las inscripciones confirmadas tienen código QR");
        }
        if (!sesion.esOrganizador() && qrService.sesionDisponible(inscripcion.getEvento()).isEmpty()) {
            throw new AccessDeniedException("QR no disponible fuera del horario del evento");
        }
        byte[] png = qrService.imagenPng(qrService.obtenerPorInscripcion(id));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("qr-inscripcion-" + id + ".png").build().toString())
                .contentType(MediaType.IMAGE_PNG).body(png);
    }

    @PostMapping("/{id}/qr/regenerar")
    public String regenerarQr(@PathVariable Long id, RedirectAttributes ra) {
        Inscripcion inscripcion = service.obtener(id); // la ruta exige ser organizador
        if (inscripcion.getEstado() != EstadoInscripcion.INSCRITO) {
            throw new ReglaNegocioException("Solo las inscripciones confirmadas tienen código QR");
        }
        qrService.generar(inscripcion);
        ra.addFlashAttribute("ok", "Se generó un nuevo código QR. El anterior ya no es válido");
        return "redirect:/inscripciones/" + id + "/qr";
    }

    private void cargarCatalogos(Model model) {
        List<Evento> eventos = eventoService.inscribibles();
        model.addAttribute("eventos", eventos);
        model.addAttribute("estudiantes", service.personas());
        model.addAttribute("ocupados", service.ocupados(eventos));
    }
}
