package mx.itch.eventoitch.exception;

import org.springframework.validation.BindingResult;

/** Error de regla de negocio (se muestra al usuario, no es un fallo del sistema). */
public class ReglaNegocioException extends RuntimeException {

    private final String campo;

    public ReglaNegocioException(String mensaje) {
        this(null, mensaje);
    }

    public ReglaNegocioException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }

    /** Registra el error en el formulario: en el campo indicado o como error global. */
    public void aplicarA(BindingResult br) {
        if (campo != null) {
            br.rejectValue(campo, "negocio", getMessage());
        } else {
            br.reject("negocio", getMessage());
        }
    }
}
