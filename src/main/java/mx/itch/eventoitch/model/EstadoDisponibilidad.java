package mx.itch.eventoitch.model;

public enum EstadoDisponibilidad {

    RESERVADO("Reservado"),
    LIBERADO("Liberado");

    private final String etiqueta;

    EstadoDisponibilidad(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }
}
