package mx.itch.eventoitch.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import mx.itch.eventoitch.repository.CodigoQrRepository;
import mx.itch.eventoitch.security.SesionActual;
import mx.itch.eventoitch.security.UsuarioActual;

/** Módulo 9: consulta de los códigos QR emitidos. La imagen de cada uno se ve desde la inscripción. */
@Controller
@RequestMapping("/qr")
public class QrController {

    private final CodigoQrRepository repo;
    private final SesionActual sesion;

    public QrController(CodigoQrRepository repo, SesionActual sesion) {
        this.repo = repo;
        this.sesion = sesion;
    }

    @GetMapping
    public String listar(Model model) {
        // el organizador consulta todos los códigos; cada persona, solo los suyos
        Long yo = sesion.actual().map(UsuarioActual::getId).orElse(-1L);
        boolean organizador = sesion.esOrganizador();
        model.addAttribute("codigos", organizador ? repo.findByEstatusOrderByFechaGeneracionDesc(1)
                : repo.findByInscripcionEstudianteIdAndEstatusOrderByFechaGeneracionDesc(yo, 1));
        return "qr/lista";
    }
}
