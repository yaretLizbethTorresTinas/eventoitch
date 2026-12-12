package mx.itch.eventoitch.model;

public enum TipoReporte {

    EVENTOS_POR_CATEGORIA("Eventos por categoría"),
    ASISTENCIA_POR_EVENTO("Asistencia por evento"),
    OCUPACION_ESPACIOS("Ocupación de espacios"),
    PARTICIPACION_ESTUDIANTES("Participación de estudiantes");

    private final String etiqueta;

    TipoReporte(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }
}
