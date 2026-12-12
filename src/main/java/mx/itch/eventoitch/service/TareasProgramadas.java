package mx.itch.eventoitch.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import mx.itch.eventoitch.model.Evento;

/** Tareas automáticas: revisión del clima y cierre de eventos terminados. */
@Component
public class TareasProgramadas {

    private static final Logger log = LoggerFactory.getLogger(TareasProgramadas.class);

    private final ClimaService climaService;
    private final EventoService eventoService;

    public TareasProgramadas(ClimaService climaService, EventoService eventoService) {
        this.climaService = climaService;
        this.eventoService = eventoService;
    }

    /** Consulta el pronóstico de los eventos al aire libre que tienen sesiones en los próximos 16 días. */
    @Scheduled(cron = "${eventoitch.clima.cron:0 0 */6 * * *}")
    public void revisarClima() {
        for (Evento e : climaService.eventosAlAireLibre()) {
            try {
                climaService.consultar(e.getId(), null);
            } catch (Exception ex) {
                // fuera del rango del pronóstico, sin sesiones próximas o API caída: se reintenta en el siguiente ciclo
                log.debug("Clima omitido para '{}': {}", e.getTitulo(), ex.getMessage());
            }
        }
    }

    /** Marca como FINALIZADO los eventos cuya última sesión ya terminó. */
    @Scheduled(cron = "0 */15 * * * *")
    public void finalizarEventos() {
        int total = eventoService.finalizarVencidos();
        if (total > 0) {
            log.info("{} evento(s) marcados como finalizados", total);
        }
    }
}
