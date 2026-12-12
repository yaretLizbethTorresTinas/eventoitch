package mx.itch.eventoitch.model;

public enum EstadoInscripcion {

    SOLICITADA("Solicitud pendiente"),
    RECHAZADA("Solicitud rechazada"),
    INSCRITO("Inscrito"),
    CANCELADO("Cancelado"),
    EN_LISTA_ESPERA("En lista de espera");

    private final String etiqueta;

    EstadoInscripcion(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }
}
