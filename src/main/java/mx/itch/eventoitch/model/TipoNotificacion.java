package mx.itch.eventoitch.model;

public enum TipoNotificacion {

    EMAIL("Correo electrónico"),
    SISTEMA("Sistema");

    private final String etiqueta;

    TipoNotificacion(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }
}
