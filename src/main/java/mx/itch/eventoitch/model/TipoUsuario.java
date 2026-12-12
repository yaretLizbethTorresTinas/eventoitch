package mx.itch.eventoitch.model;

public enum TipoUsuario {

    ESTUDIANTE("Estudiante"),
    DOCENTE("Docente"),
    ADMINISTRADOR("Administrador"),
    ORGANIZADOR("Organizador"),
    INVITADO("Invitado");

    private final String etiqueta;

    TipoUsuario(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }
}
