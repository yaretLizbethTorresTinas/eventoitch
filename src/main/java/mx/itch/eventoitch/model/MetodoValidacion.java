package mx.itch.eventoitch.model;

public enum MetodoValidacion {

    QR("Código QR"),
    MANUAL("Manual");

    private final String etiqueta;

    MetodoValidacion(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }
}
