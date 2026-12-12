package mx.itch.eventoitch.controller;

import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.repository.NotificacionRepository;
import mx.itch.eventoitch.security.SesionActual;
import mx.itch.eventoitch.security.UsuarioActual;

/**
 * Datos comunes para todas las vistas (fecha de hoy, notificaciones pendientes) y manejo de errores de negocio.
 * Solo aplica a los controladores de vistas; la API JSON (paquete api) maneja sus propios errores.
 */
@ControllerAdvice(basePackages = { "mx.itch.eventoitch.controller", "org.springframework.boot.autoconfigure.web.servlet.error" })
public class GlobalAdvice {

    private final Clock clock;
    private final NotificacionRepository notificacionRepo;
    private final SesionActual sesion;

    public GlobalAdvice(Clock clock, NotificacionRepository notificacionRepo, SesionActual sesion) {
        this.clock = clock;
        this.notificacionRepo = notificacionRepo;
        this.sesion = sesion;
    }

    /** Persona con sesión abierta (null si es visitante). */
    @ModelAttribute("yo")
    public UsuarioActual yo() {
        return sesion.actual().orElse(null);
    }

    @ModelAttribute("autenticado")
    public boolean autenticado() {
        return sesion.actual().isPresent();
    }

    @ModelAttribute("esOrganizador")
    public boolean esOrganizador() {
        return sesion.esOrganizador();
    }

    @ModelAttribute("esAdmin")
    public boolean esAdmin() {
        return sesion.esAdmin();
    }

    /** Hoy (hora de México): se usa como atributo min de los campos de fecha. */
    @ModelAttribute("hoy")
    public LocalDate hoy() {
        return LocalDate.now(clock);
    }

    @ModelAttribute("ahora")
    public LocalDateTime ahora() {
        return LocalDateTime.now(clock);
    }

    @ModelAttribute("notificacionesPendientes")
    public long notificacionesPendientes() {
        // cada persona ve el número de sus propias notificaciones sin leer
        return sesion.actual().map(u -> notificacionRepo.countByUsuarioIdAndLeidoFalseAndEstatus(u.getId(), 1)).orElse(0L);
    }

    /** Un error de regla de negocio en una acción (botón) regresa a la página anterior con el mensaje. */
    @ExceptionHandler(ReglaNegocioException.class)
    public String reglaNegocio(ReglaNegocioException ex, HttpServletRequest request, RedirectAttributes ra) {
        ra.addFlashAttribute("error", ex.getMessage());
        return volver(request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String archivoGrande(HttpServletRequest request, RedirectAttributes ra) {
        ra.addFlashAttribute("error", "La imagen supera el tamaño máximo permitido (2 MB)");
        return volver(request);
    }

    /** Redirige a la ruta (sin host) de la página de origen para evitar redirecciones abiertas. */
    private String volver(HttpServletRequest request) {
        String referer = request.getHeader("Referer");
        if (referer != null) {
            try {
                URI uri = URI.create(referer);
                String path = uri.getRawPath();
                if (path != null && path.startsWith("/") && !path.startsWith("//")) {
                    return "redirect:" + path + (uri.getRawQuery() != null ? "?" + uri.getRawQuery() : "");
                }
            } catch (IllegalArgumentException ignorada) {
                // referer mal formado: se usa la página de inicio
            }
        }
        return "redirect:/";
    }
}
