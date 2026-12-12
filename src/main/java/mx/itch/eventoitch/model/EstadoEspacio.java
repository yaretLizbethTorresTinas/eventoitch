package mx.itch.eventoitch.model;

public enum EstadoEspacio {

    DISPONIBLE("Disponible"),
    MANTENIMIENTO("En mantenimiento");

    private final String etiqueta;

    EstadoEspacio(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }
}
