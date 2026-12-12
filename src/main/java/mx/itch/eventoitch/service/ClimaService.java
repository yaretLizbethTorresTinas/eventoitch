package mx.itch.eventoitch.service;

import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import com.fasterxml.jackson.databind.JsonNode;

import mx.itch.eventoitch.exception.RecursoNoEncontradoException;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Agenda;
import mx.itch.eventoitch.model.Clima;
import mx.itch.eventoitch.model.EstadoEvento;
import mx.itch.eventoitch.model.Evento;
import mx.itch.eventoitch.repository.ClimaRepository;
import mx.itch.eventoitch.repository.EventoRepository;

/**
 * Módulo de Clima (Escenario 3). Consume la API pública Open-Meteo (sin llave) para obtener el pronóstico
 * del día de una sesión de un evento al aire libre y determina si existe riesgo.
 *
 * El sistema NUNCA cancela solo: únicamente marca el evento como EN_RIESGO y avisa al organizador,
 * quien decide (mantener, cambiar ubicación, reprogramar o cancelar).
 */
@Service
public class ClimaService {

    private static final Logger log = LoggerFactory.getLogger(ClimaService.class);
    private static final Set<EstadoEvento> RIESGO_PERMITIDO = EnumSet.of(EstadoEvento.PROGRAMADO,
            EstadoEvento.REPROGRAMADO, EstadoEvento.CAMBIO_UBICACION);

    private final RestClient restClient;
    private final ClimaRepository repo;
    private final EventoRepository eventoRepo;
    private final NotificacionService notificacionService;
    private final Clock clock;

    @Value("${eventoitch.clima.url:https://api.open-meteo.com/v1/forecast}")
    private String url;
    @Value("${eventoitch.clima.ciudad:Chilpancingo}")
    private String ciudad;
    @Value("${eventoitch.clima.latitud:17.5506}")
    private double latitud;
    @Value("${eventoitch.clima.longitud:-99.5058}")
    private double longitud;
    @Value("${eventoitch.clima.umbral-lluvia:50}")
    private int umbralLluvia;
    @Value("${eventoitch.clima.umbral-viento:40}")
    private double umbralViento;
    @Value("${eventoitch.clima.umbral-temperatura:36}")
    private double umbralTemperatura;
    @Value("${eventoitch.zona-horaria:America/Mexico_City}")
    private String zona;

    public ClimaService(RestClient restClient, ClimaRepository repo, EventoRepository eventoRepo,
            NotificacionService notificacionService, Clock clock) {
        this.restClient = restClient;
        this.repo = repo;
        this.eventoRepo = eventoRepo;
        this.notificacionService = notificacionService;
        this.clock = clock;
    }

    public List<Clima> listar() {
        return repo.findTop50ByEstatusOrderByFechaConsultaDesc(1);
    }

    public List<Clima> ultimosDeEvento(Long eventoId) {
        return repo.findTop5ByEventoIdAndEstatusOrderByFechaConsultaDesc(eventoId, 1);
    }

    public List<Evento> eventosAlAireLibre() {
        return eventoRepo.findByEstatusAndEsAlAireLibre(1, true).stream().filter(Evento::isAbierto).toList();
    }

    public int getUmbralLluvia() { return umbralLluvia; }
    public double getUmbralViento() { return umbralViento; }
    public double getUmbralTemperatura() { return umbralTemperatura; }

    /**
     * Consulta el pronóstico para la fecha indicada (o la próxima sesión si es null) y guarda el resultado.
     */
    @Transactional
    public Clima consultar(Long eventoId, LocalDate fecha) {
        Evento evento = eventoRepo.findById(eventoId).filter(Evento::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Evento no encontrado"));
        if (!evento.isEsAlAireLibre()) {
            throw new ReglaNegocioException("Este evento no es al aire libre, no requiere consulta de clima");
        }
        if (!evento.isAbierto()) {
            throw new ReglaNegocioException("El evento ya está cancelado o finalizado");
        }
        LocalDateTime ahora = LocalDateTime.now(clock);
        LocalDate hoy = ahora.toLocalDate();
        LocalDate dia = fecha;
        if (dia == null) {
            Agenda proxima = evento.proximaSesion(ahora);
            if (proxima == null) {
                throw new ReglaNegocioException("El evento no tiene sesiones próximas");
            }
            dia = proxima.getFecha();
        }
        if (dia.isBefore(hoy)) {
            throw new ReglaNegocioException("La fecha ya pasó");
        }
        if (dia.isAfter(hoy.plusDays(15))) {
            throw new ReglaNegocioException("El pronóstico solo está disponible para los próximos 16 días. "
                    + "Vuelve a consultar más cerca de la fecha del evento");
        }

        JsonNode diario = pedirPronostico(dia);
        double temperatura = diario.path("temperature_2m_max").path(0).asDouble();
        int lluvia = diario.path("precipitation_probability_max").path(0).asInt(0);
        double viento = diario.path("wind_speed_10m_max").path(0).asDouble();
        int codigo = diario.path("weather_code").path(0).asInt(-1);

        Clima c = new Clima();
        c.setEvento(evento);
        c.setFechaEvento(dia);
        c.setCiudad(ciudad);
        c.setLatitud(latitud);
        c.setLongitud(longitud);
        c.setTemperatura(temperatura);
        c.setProbabilidadLluvia(lluvia);
        c.setCondicionClimatica(descripcion(codigo));
        c.setVelocidadViento(viento);
        c.setFechaConsulta(ahora);
        c.setAlertaRiesgo(lluvia >= umbralLluvia || viento >= umbralViento || temperatura >= umbralTemperatura
                || codigo >= 95);
        repo.save(c);
        actualizarEstado(evento, c);
        return c;
    }

    private JsonNode pedirPronostico(LocalDate dia) {
        URI uri = UriComponentsBuilder.fromUriString(url)
                .queryParam("latitude", latitud)
                .queryParam("longitude", longitud)
                .queryParam("daily", "weather_code,temperature_2m_max,precipitation_probability_max,wind_speed_10m_max")
                .queryParam("timezone", zona)
                .queryParam("start_date", dia.toString())
                .queryParam("end_date", dia.toString())
                .build().encode().toUri();
        try {
            JsonNode json = restClient.get().uri(uri).retrieve().body(JsonNode.class);
            JsonNode diario = json == null ? null : json.path("daily");
            if (diario == null || diario.path("time").isMissingNode() || diario.path("time").isEmpty()) {
                throw new ReglaNegocioException("La API del clima no devolvió datos para esa fecha");
            }
            return diario;
        } catch (RestClientException e) {
            log.warn("Error al consultar el clima: {}", e.getMessage());
            throw new ReglaNegocioException("No se pudo consultar el servicio meteorológico. Intenta más tarde");
        }
    }

    /** No cancela: solo marca EN_RIESGO y avisa al organizador. */
    private void actualizarEstado(Evento evento, Clima c) {
        if (c.isAlertaRiesgo()) {
            if (RIESGO_PERMITIDO.contains(evento.getEstado())) {
                evento.setEstado(EstadoEvento.EN_RIESGO);
                eventoRepo.save(evento);
                notificacionService.enviar(evento.getOrganizador(), "Evento en riesgo por condiciones meteorológicas",
                        "\"" + evento.getTitulo() + "\" (" + c.getFechaEvento() + "): " + c.getCondicionClimatica()
                                + ", lluvia " + c.getProbabilidadLluvia() + "%, viento "
                                + Math.round(c.getVelocidadViento()) + " km/h. Decide si mantener, cambiar la "
                                + "ubicación, reprogramar o cancelar.");
            }
        } else if (evento.getEstado() == EstadoEvento.EN_RIESGO) {
            evento.setEstado(EstadoEvento.PROGRAMADO);
            eventoRepo.save(evento);
        }
    }

    /** Códigos WMO de Open-Meteo traducidos al español. */
    private static String descripcion(int codigo) {
        if (codigo == 0) return "Despejado";
        if (codigo >= 1 && codigo <= 3) return "Parcialmente nublado";
        if (codigo == 45 || codigo == 48) return "Niebla";
        if (codigo >= 51 && codigo <= 57) return "Llovizna";
        if (codigo >= 61 && codigo <= 67) return "Lluvia";
        if (codigo >= 71 && codigo <= 77) return "Nieve";
        if (codigo >= 80 && codigo <= 82) return "Chubascos";
        if (codigo >= 95) return "Tormenta eléctrica";
        return "Variable";
    }
}
