package mx.itch.eventoitch.service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mx.itch.eventoitch.dto.UsuarioForm;
import mx.itch.eventoitch.exception.RecursoNoEncontradoException;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Evento;
import mx.itch.eventoitch.model.TipoUsuario;
import mx.itch.eventoitch.model.Usuario;
import mx.itch.eventoitch.repository.EventoRepository;
import mx.itch.eventoitch.repository.Filtros;
import mx.itch.eventoitch.repository.UsuarioRepository;
import mx.itch.eventoitch.security.SesionActual;
import mx.itch.eventoitch.security.UsuarioActual;

/**
 * Módulo 1: usuarios. El administrador gestiona todos los tipos; el organizador solo registra
 * y edita invitados (personas de otros planteles que entran con su RFC).
 */
@Service
public class UsuarioService {

    /** RFC de persona física (13) o moral (12). */
    private static final Pattern RFC = Pattern.compile("^[A-ZÑ&]{3,4}\\d{6}[A-Z0-9]{3}$");

    private final UsuarioRepository repo;
    private final EventoRepository eventoRepo;
    private final PasswordEncoder encoder;
    private final SesionActual sesion;

    public UsuarioService(UsuarioRepository repo, EventoRepository eventoRepo, PasswordEncoder encoder,
            SesionActual sesion) {
        this.repo = repo;
        this.eventoRepo = eventoRepo;
        this.encoder = encoder;
        this.sesion = sesion;
    }

    /** Tipos que la persona con sesión puede registrar. */
    public List<TipoUsuario> tiposPermitidos() {
        return sesion.esAdmin() ? List.of(TipoUsuario.values()) : List.of(TipoUsuario.INVITADO);
    }

    /** Administrador: todos los usuarios activos. Organizador: solo invitados. Filtra por texto y tipo con JPA. */
    public List<Usuario> listar(String q, TipoUsuario tipo) {
        TipoUsuario tipoFiltro = sesion.esAdmin() ? tipo : TipoUsuario.INVITADO;
        String patron = Filtros.contiene(q);
        Specification<Usuario> spec = (u, query, cb) -> cb.equal(u.get("estatus"), 1);
        if (tipoFiltro != null) {
            spec = spec.and((u, query, cb) -> cb.equal(u.get("tipoUsuario"), tipoFiltro));
        }
        if (patron != null) {
            spec = spec.and((u, query, cb) -> cb.or(
                    cb.like(cb.lower(u.<String>get("nombre")), patron, Filtros.ESCAPE),
                    cb.like(cb.lower(u.<String>get("apellidos")), patron, Filtros.ESCAPE),
                    cb.like(cb.lower(u.<String>get("numeroControlRfc")), patron, Filtros.ESCAPE)));
        }
        return repo.findAll(spec, Sort.by("nombre", "apellidos"));
    }

    public Usuario obtener(Long id) {
        Usuario u = repo.findById(id).filter(Usuario::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        validarAlcance(u);
        return u;
    }

    public UsuarioForm aFormulario(Long id) {
        Usuario u = obtener(id);
        UsuarioForm f = new UsuarioForm();
        f.setId(u.getId());
        f.setNombre(u.getNombre());
        f.setApellidos(u.getApellidos());
        f.setNumeroControlRfc(u.getNumeroControlRfc());
        f.setEmail(u.getEmail());
        f.setTelefono(u.getTelefono());
        f.setTipoUsuario(u.getTipoUsuario());
        return f;
    }

    @Transactional
    public Usuario guardar(UsuarioForm f) {
        boolean admin = sesion.esAdmin();
        TipoUsuario tipo = f.getTipoUsuario();
        if (!admin && tipo != TipoUsuario.INVITADO) {
            throw new ReglaNegocioException("tipoUsuario",
                    "El organizador solo registra invitados; los demás tipos los registra el administrador");
        }
        String clave = f.getNumeroControlRfc().trim().toUpperCase(Locale.ROOT);
        if (tipo == TipoUsuario.INVITADO && !RFC.matcher(clave).matches()) {
            throw new ReglaNegocioException("numeroControlRfc",
                    "Escribe un RFC válido de 12 o 13 caracteres (ejemplo: XAXX010101000)");
        }

        Optional<Usuario> conClave = repo.findByNumeroControlRfcIgnoreCase(clave);
        Usuario u;
        if (f.getId() == null) {
            if (conClave.isPresent()) {
                if (conClave.get().isActivo()) {
                    throw new ReglaNegocioException("numeroControlRfc", "Ya existe un usuario con ese número de control o RFC");
                }
                u = conClave.get(); // reactivación de un usuario eliminado
                validarAlcance(u);
                u.setEstatus(1);
            } else {
                u = new Usuario();
            }
        } else {
            u = obtener(f.getId());
            if (conClave.isPresent() && !conClave.get().getId().equals(u.getId())) {
                throw new ReglaNegocioException("numeroControlRfc", "Ya existe un usuario con ese número de control o RFC");
            }
            boolean soyYo = sesion.actual().map(UsuarioActual::getId).filter(id -> id.equals(u.getId())).isPresent();
            if (soyYo && u.getTipoUsuario() != tipo) {
                throw new ReglaNegocioException("tipoUsuario", "No puedes cambiar tu propio tipo de usuario");
            }
        }

        u.setNombre(f.getNombre().trim());
        u.setApellidos(f.getApellidos().trim());
        u.setNumeroControlRfc(clave);
        u.setEmail(f.getEmail() == null || f.getEmail().isBlank() ? null : f.getEmail().trim());
        u.setTelefono(f.getTelefono() == null || f.getTelefono().isBlank() ? null : f.getTelefono().trim());
        u.setTipoUsuario(tipo);
        asignarContrasena(u, tipo, f.getPassword());
        return repo.save(u);
    }

    /** Registro público: crea (siempre) un usuario de tipo INVITADO identificado por su RFC. */
    @Transactional
    public Usuario registrarInvitado(mx.itch.eventoitch.dto.RegistroForm f) {
        String clave = f.getRfc().trim().toUpperCase(Locale.ROOT);
        if (!RFC.matcher(clave).matches()) {
            throw new ReglaNegocioException("rfc", "Escribe un RFC válido de 12 o 13 caracteres (ejemplo: XAXX010101000)");
        }
        if (repo.findByNumeroControlRfcIgnoreCase(clave).isPresent()) {
            throw new ReglaNegocioException("rfc",
                    "Ese RFC ya está registrado. Inicia sesión con tu RFC; si no puedes entrar, avisa al organizador");
        }
        Usuario u = new Usuario();
        u.setNombre(f.getNombre().trim());
        u.setApellidos(f.getApellidos().trim());
        u.setNumeroControlRfc(clave);
        u.setEmail(f.getEmail() == null || f.getEmail().isBlank() ? null : f.getEmail().trim());
        u.setTelefono(f.getTelefono() == null || f.getTelefono().isBlank() ? null : f.getTelefono().trim());
        u.setTipoUsuario(TipoUsuario.INVITADO);
        u.setPassword(null);
        return repo.save(u);
    }

    @Transactional
    public void eliminar(Long id) {
        Usuario u = obtener(id);
        if (sesion.actual().map(UsuarioActual::getId).filter(x -> x.equals(id)).isPresent()) {
            throw new ReglaNegocioException("No puedes eliminar tu propio usuario");
        }
        for (Evento e : eventoRepo.findByEstatusOrderByTituloAsc(1)) {
            if (e.isAbierto() && e.getOrganizador().getId().equals(id)) {
                throw new ReglaNegocioException("No se puede eliminar: es organizador del evento «" + e.getTitulo()
                        + "». Cambia el organizador del evento primero");
            }
        }
        u.setEstatus(0);
        repo.save(u);
    }

    private void asignarContrasena(Usuario u, TipoUsuario tipo, String contrasena) {
        if (tipo == TipoUsuario.INVITADO) {
            u.setPassword(null); // los invitados entran solo con su RFC
            return;
        }
        boolean vacia = contrasena == null || contrasena.isBlank();
        if (vacia) {
            if (u.getPassword() == null) {
                throw new ReglaNegocioException("password", "La contraseña es obligatoria para este tipo de usuario");
            }
            return; // se conserva la actual
        }
        if (contrasena.length() < 8) {
            throw new ReglaNegocioException("password", "La contraseña debe tener al menos 8 caracteres");
        }
        u.setPassword(encoder.encode(contrasena));
    }

    /** El organizador solo puede ver y modificar invitados. */
    private void validarAlcance(Usuario u) {
        if (!sesion.esAdmin() && u.getTipoUsuario() != TipoUsuario.INVITADO) {
            throw new AccessDeniedException("No cuentas con los permisos necesarios");
        }
    }
}
