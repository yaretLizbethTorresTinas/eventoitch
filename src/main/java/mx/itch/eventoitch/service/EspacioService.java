package mx.itch.eventoitch.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mx.itch.eventoitch.dto.EspacioForm;
import mx.itch.eventoitch.exception.RecursoNoEncontradoException;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Espacio;
import mx.itch.eventoitch.repository.AgendaRepository;
import mx.itch.eventoitch.repository.EspacioRepository;
import mx.itch.eventoitch.repository.EventoRepository;

@Service
public class EspacioService {

    private final EspacioRepository repo;
    private final EventoRepository eventoRepo;
    private final AgendaRepository agendaRepo;
    private final AlmacenamientoService almacenamiento;
    private final Clock clock;

    public EspacioService(EspacioRepository repo, EventoRepository eventoRepo, AgendaRepository agendaRepo,
            AlmacenamientoService almacenamiento, Clock clock) {
        this.repo = repo;
        this.eventoRepo = eventoRepo;
        this.agendaRepo = agendaRepo;
        this.almacenamiento = almacenamiento;
        this.clock = clock;
    }

    public List<Espacio> listar() {
        return repo.findByEstatusOrderByNombreAsc(1);
    }

    public Espacio obtener(Long id) {
        return repo.findById(id).filter(Espacio::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Espacio no encontrado"));
    }

    public EspacioForm aFormulario(Long id) {
        Espacio e = obtener(id);
        EspacioForm f = new EspacioForm();
        f.setId(e.getId());
        f.setNombre(e.getNombre());
        f.setTipo(e.getTipo());
        f.setCapacidad(e.getCapacidad());
        f.setEsAlAireLibre(e.isEsAlAireLibre());
        f.setUbicacionFisica(e.getUbicacionFisica());
        f.setEstado(e.getEstado());
        f.setFotoActual(e.getFotoLugar());
        return f;
    }

    /** Crea o actualiza. Si el nombre pertenece a un espacio eliminado (estatus 0), lo reactiva. */
    @Transactional
    public Espacio guardar(EspacioForm f) {
        String nombre = f.getNombre().trim();
        Optional<Espacio> existente = repo.findByNombreIgnoreCase(nombre);
        Espacio e;
        if (f.getId() == null) {
            if (existente.isPresent()) {
                e = existente.get();
                if (e.isActivo()) {
                    throw new ReglaNegocioException("nombre", "Ya existe un espacio con ese nombre");
                }
                e.setEstatus(1); // reactivación
            } else {
                e = new Espacio();
            }
        } else {
            e = obtener(f.getId());
            if (existente.isPresent() && !existente.get().getId().equals(e.getId())) {
                throw new ReglaNegocioException("nombre", existente.get().isActivo()
                        ? "Ya existe un espacio con ese nombre"
                        : "Existe un espacio eliminado con ese nombre. Regístralo de nuevo para reactivarlo");
            }
        }
        String foto = almacenamiento.guardarImagen(f.getFoto(), "espacios");
        if (foto != null) {
            e.setFotoLugar(foto);
        }
        e.setNombre(nombre);
        e.setTipo(f.getTipo());
        e.setCapacidad(f.getCapacidad());
        e.setEsAlAireLibre(f.isEsAlAireLibre());
        e.setUbicacionFisica(f.getUbicacionFisica().trim());
        e.setEstado(f.getEstado());
        return repo.save(e);
    }

    @Transactional
    public void eliminar(Long id) {
        Espacio e = obtener(id);
        LocalDate hoy = LocalDate.now(clock);
        if (agendaRepo.countByEspacioIdAndEstatusAndFechaGreaterThanEqual(id, 1, hoy) > 0
                || eventoRepo.countByEspacioIdAndEstatus(id, 1) > 0) {
            throw new ReglaNegocioException("No se puede eliminar: el espacio tiene eventos o reservas activas");
        }
        e.setEstatus(0);
        repo.save(e);
    }
}
