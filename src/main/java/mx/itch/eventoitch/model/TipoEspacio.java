package mx.itch.eventoitch.model;

public enum TipoEspacio {

    AULA("Aula"),
    AUDITORIO("Auditorio"),
    CANCHA("Cancha"),
    LABORATORIO("Laboratorio");

    private final String etiqueta;

    TipoEspacio(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }
}
