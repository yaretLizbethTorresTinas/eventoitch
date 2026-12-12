package mx.itch.eventoitch.repository;

import java.util.Locale;

/** Utilidades para las búsquedas de texto hechas con JPA (Specifications). */
public final class Filtros {

    /** Carácter de escape para LIKE. */
    public static final char ESCAPE = '\\';

    private Filtros() {
    }

    /** Patrón "contiene" en minúsculas, escapando % y _ que escriba la persona. Null si no hay texto. */
    public static String contiene(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpio = texto.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + limpio + "%";
    }
}
