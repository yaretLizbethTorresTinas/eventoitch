package mx.itch.eventoitch.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import mx.itch.eventoitch.model.Categoria;
import mx.itch.eventoitch.model.Espacio;
import mx.itch.eventoitch.model.EstadoEspacio;
import mx.itch.eventoitch.model.TipoEspacio;
import mx.itch.eventoitch.model.TipoUsuario;
import mx.itch.eventoitch.model.Usuario;
import org.springframework.security.crypto.password.PasswordEncoder;

import mx.itch.eventoitch.repository.CategoriaRepository;
import mx.itch.eventoitch.repository.EspacioRepository;
import mx.itch.eventoitch.repository.UsuarioRepository;

/**
 * Datos iniciales para poder probar el sistema mientras no existen los módulos 1 y 2 (Usuarios y Autenticación).
 * Solo inserta datos cuando las tablas están vacías. Se desactiva con eventoitch.seed=false.
 */
@Component
@ConditionalOnProperty(name = "eventoitch.seed", havingValue = "true")
public class DataLoader implements CommandLineRunner {

    private final UsuarioRepository usuarios;
    private final CategoriaRepository categorias;
    private final EspacioRepository espacios;
    private final PasswordEncoder encoder;

    /** Contraseña inicial SOLO para desarrollo; cámbiala desde Usuarios. */
    private static final String CLAVE_INICIAL = "Itch2026!";

    public DataLoader(UsuarioRepository usuarios, CategoriaRepository categorias, EspacioRepository espacios,
            PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.categorias = categorias;
        this.espacios = espacios;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        if (usuarios.count() == 0) {
            usuarios.save(usuario("Admin", "ITCH", "ADMI800101ABC", "admin@itchilpancingo.edu.mx", TipoUsuario.ADMINISTRADOR));
            usuarios.save(usuario("Laura", "Mendoza Ríos", "MERL850512XY1", "laura.mendoza@itchilpancingo.edu.mx", TipoUsuario.ORGANIZADOR));
            usuarios.save(usuario("Carlos", "Salgado Pineda", "SAPC790320QW2", "carlos.salgado@itchilpancingo.edu.mx", TipoUsuario.ORGANIZADOR));
            usuarios.save(usuario("Marta", "Ocampo Nava", "OANM880715RT3", "marta.ocampo@itchilpancingo.edu.mx", TipoUsuario.DOCENTE));
            usuarios.save(usuario("Ana", "Pérez Gómez", "21520001", "21520001@chilpancingo.tecnm.mx", TipoUsuario.ESTUDIANTE));
            usuarios.save(usuario("Luis", "Hernández Cruz", "21520002", "21520002@chilpancingo.tecnm.mx", TipoUsuario.ESTUDIANTE));
            usuarios.save(usuario("Sofía", "Ramírez Bello", "21520003", "21520003@chilpancingo.tecnm.mx", TipoUsuario.ESTUDIANTE));
            usuarios.save(usuario("Diego", "Martínez Rojas", "21520004", "21520004@chilpancingo.tecnm.mx", TipoUsuario.ESTUDIANTE));
            usuarios.save(usuario("Invitado", "Demostración", "XAXX010101000", null, TipoUsuario.INVITADO));
        }
        // bases creadas antes de existir el acceso: asigna contraseña inicial a quien no la tenga (los invitados no usan)
        for (Usuario u : usuarios.findAll()) {
            if (u.getTipoUsuario() != TipoUsuario.INVITADO && u.getPassword() == null) {
                u.setPassword(encoder.encode(CLAVE_INICIAL));
                usuarios.save(u);
            }
        }
        if (categorias.count() == 0) {
            categorias.save(categoria("Académico", "Conferencias, congresos y talleres académicos", "#2563EB"));
            categorias.save(categoria("Cultural", "Exposiciones, música, danza y teatro", "#9333EA"));
            categorias.save(categoria("Deportivo", "Torneos y actividades deportivas", "#16A34A"));
            categorias.save(categoria("Tecnológico", "Hackatones, ferias de ciencias y tecnología", "#F59E0B"));
        }
        if (espacios.count() == 0) {
            espacios.save(espacio("Auditorio Principal", TipoEspacio.AUDITORIO, 300, false, "Edificio A, planta baja"));
            espacios.save(espacio("Laboratorio de Cómputo 1", TipoEspacio.LABORATORIO, 35, false, "Edificio C, planta alta"));
            espacios.save(espacio("Aula Magna", TipoEspacio.AULA, 80, false, "Edificio B, planta baja"));
            espacios.save(espacio("Cancha de Usos Múltiples", TipoEspacio.CANCHA, 150, true, "Zona deportiva"));
            espacios.save(espacio("Explanada Cívica", TipoEspacio.CANCHA, 400, true, "Entrada principal"));
        }
    }

    private Usuario usuario(String nombre, String apellidos, String clave, String email, TipoUsuario tipo) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setApellidos(apellidos);
        u.setNumeroControlRfc(clave);
        u.setEmail(email);
        u.setTipoUsuario(tipo);
        return u;
    }

    private Categoria categoria(String nombre, String descripcion, String color) {
        Categoria c = new Categoria();
        c.setNombre(nombre);
        c.setDescripcion(descripcion);
        c.setColorIdentificador(color);
        return c;
    }

    private Espacio espacio(String nombre, TipoEspacio tipo, int capacidad, boolean aireLibre, String ubicacion) {
        Espacio e = new Espacio();
        e.setNombre(nombre);
        e.setTipo(tipo);
        e.setCapacidad(capacidad);
        e.setEsAlAireLibre(aireLibre);
        e.setUbicacionFisica(ubicacion);
        e.setEstado(EstadoEspacio.DISPONIBLE);
        return e;
    }
}
