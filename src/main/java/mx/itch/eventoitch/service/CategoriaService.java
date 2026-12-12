package mx.itch.eventoitch.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mx.itch.eventoitch.dto.CategoriaForm;
import mx.itch.eventoitch.exception.RecursoNoEncontradoException;
import mx.itch.eventoitch.exception.ReglaNegocioException;
import mx.itch.eventoitch.model.Categoria;
import mx.itch.eventoitch.repository.CategoriaRepository;
import mx.itch.eventoitch.repository.EventoRepository;

@Service
public class CategoriaService {

    private final CategoriaRepository repo;
    private final EventoRepository eventoRepo;

    public CategoriaService(CategoriaRepository repo, EventoRepository eventoRepo) {
        this.repo = repo;
        this.eventoRepo = eventoRepo;
    }

    public List<Categoria> listar() {
        return repo.findByEstatusOrderByNombreAsc(1);
    }

    public Categoria obtener(Long id) {
        return repo.findById(id).filter(Categoria::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Categoría no encontrada"));
    }

    public CategoriaForm aFormulario(Long id) {
        Categoria c = obtener(id);
        CategoriaForm f = new CategoriaForm();
        f.setId(c.getId());
        f.setNombre(c.getNombre());
        f.setDescripcion(c.getDescripcion());
        f.setColorIdentificador(c.getColorIdentificador());
        return f;
    }

    /** Crea o actualiza. Si el nombre pertenece a una categoría eliminada (estatus 0), la reactiva. */
    @Transactional
    public Categoria guardar(CategoriaForm f) {
        String nombre = f.getNombre().trim();
        Optional<Categoria> existente = repo.findByNombreIgnoreCase(nombre);
        Categoria c;
        if (f.getId() == null) {
            if (existente.isPresent()) {
                c = existente.get();
                if (c.isActivo()) {
                    throw new ReglaNegocioException("nombre", "Ya existe una categoría con ese nombre");
                }
                c.setEstatus(1); // reactivación
            } else {
                c = new Categoria();
            }
        } else {
            c = obtener(f.getId());
            if (existente.isPresent() && !existente.get().getId().equals(c.getId())) {
                throw new ReglaNegocioException("nombre", existente.get().isActivo()
                        ? "Ya existe una categoría con ese nombre"
                        : "Existe una categoría eliminada con ese nombre. Regístrala de nuevo para reactivarla");
            }
        }
        c.setNombre(nombre);
        c.setDescripcion(f.getDescripcion() == null ? null : f.getDescripcion().trim());
        c.setColorIdentificador(f.getColorIdentificador().toUpperCase());
        return repo.save(c);
    }

    @Transactional
    public void eliminar(Long id) {
        Categoria c = obtener(id);
        if (eventoRepo.countByCategoriaIdAndEstatus(id, 1) > 0) {
            throw new ReglaNegocioException("No se puede eliminar: hay eventos activos en esta categoría");
        }
        c.setEstatus(0);
        repo.save(c);
    }
}
