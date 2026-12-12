package mx.itch.eventoitch.controller;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import mx.itch.eventoitch.model.EstadoDisponibilidad;
import mx.itch.eventoitch.model.EstadoEvento;
import mx.itch.eventoitch.model.EstadoInscripcion;
import mx.itch.eventoitch.repository.AgendaRepository;
import mx.itch.eventoitch.repository.AsistenciaRepository;
import mx.itch.eventoitch.repository.EventoRepository;
import mx.itch.eventoitch.repository.InscripcionRepository;
import mx.itch.eventoitch.security.SesionActual;

/** Panel principal. */
@Controller
public class HomeController {

    private final EventoRepository eventoRepo;
    private final InscripcionRepository inscripcionRepo;
    private final AsistenciaRepository asistenciaRepo;
    private final AgendaRepository agendaRepo;
    private final Clock clock;
    private final SesionActual sesion;

    public HomeController(EventoRepository eventoRepo, InscripcionRepository inscripcionRepo,
            AsistenciaRepository asistenciaRepo, AgendaRepository agendaRepo, Clock clock, SesionActual sesion) {
        this.eventoRepo = eventoRepo;
        this.inscripcionRepo = inscripcionRepo;
        this.asistenciaRepo = asistenciaRepo;
        this.agendaRepo = agendaRepo;
        this.clock = clock;
        this.sesion = sesion;
    }

    @GetMapping("/")
    public String inicio(Model model) {
        LocalDateTime ahora = LocalDateTime.now(clock);
        LocalDate hoy = ahora.toLocalDate();
        if (sesion.esOrganizador()) { // estadísticas y datos de personas: solo para organizadores
            model.addAttribute("totalEventos", eventoRepo.countByEstatus(1));
            model.addAttribute("inscritos", inscripcionRepo.countByEstadoAndEstatus(EstadoInscripcion.INSCRITO, 1));
            model.addAttribute("enEspera", inscripcionRepo.countByEstadoAndEstatus(EstadoInscripcion.EN_LISTA_ESPERA, 1));
            model.addAttribute("asistenciasHoy", asistenciaRepo.countByEstatusAndFechaHoraEntradaBetween(1,
                    hoy.atStartOfDay(), hoy.plusDays(1).atStartOfDay()));
            model.addAttribute("enRiesgo", eventoRepo.findByEstadoAndEstatus(EstadoEvento.EN_RIESGO, 1));
            model.addAttribute("recientes", asistenciaRepo.findTop10ByEstatusOrderByFechaHoraEntradaDesc(1));
        }
        model.addAttribute("proximas", agendaRepo
                .findProximas(hoy, EstadoDisponibilidad.RESERVADO, PageRequest.of(0, 8)).stream()
                .filter(a -> a.getFin().isAfter(ahora)).toList());
        return "index";
    }
}
