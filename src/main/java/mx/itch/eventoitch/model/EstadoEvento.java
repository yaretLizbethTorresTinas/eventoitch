package mx.itch.eventoitch.model;

public enum EstadoEvento {

    PROGRAMADO("Programado"),
    EN_RIESGO("En riesgo"),
    MANTENIDO("Mantenido"),
    REPROGRAMADO("Reprogramado"),
    CAMBIO_UBICACION("Cambio de ubicación"),
    CANCELADO("Cancelado"),
    FINALIZADO("Finalizado");

    private final String etiqueta;

    EstadoEvento(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }
}
