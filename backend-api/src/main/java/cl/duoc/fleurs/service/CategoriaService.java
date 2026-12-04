package cl.duoc.fleurs.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.duoc.fleurs.dto.CategoriaRequest;
import cl.duoc.fleurs.dto.CategoriaResponse;
import cl.duoc.fleurs.entity.Categoria;
import cl.duoc.fleurs.exception.ConflictException;
import cl.duoc.fleurs.exception.ResourceNotFoundException;
import cl.duoc.fleurs.repository.CategoriaRepository;
import cl.duoc.fleurs.repository.ProductoRepository;

@Service
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;
    private final ProductoRepository productoRepository;

    public CategoriaService(
            CategoriaRepository categoriaRepository,
            ProductoRepository productoRepository) {
        this.categoriaRepository = categoriaRepository;
        this.productoRepository = productoRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listarTodas() {
        return categoriaRepository.findAll().stream()
            .map(CategoriaResponse::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listarActivas() {
        return categoriaRepository.findByActivoTrue().stream()
            .map(CategoriaResponse::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public CategoriaResponse obtenerPorId(Long id) {
        Categoria categoria = buscarEntidadPorId(id);
        return CategoriaResponse.fromEntity(categoria);
    }

    @Transactional
    public CategoriaResponse crear(CategoriaRequest request) {
        String nombre = request.nombre().trim();
        if (categoriaRepository.existsByNombre(nombre)) {
            throw new ConflictException("Ya existe una categoría con el nombre: " + nombre);
        }

        boolean activo = request.activo() == null || request.activo();
        Categoria categoria = new Categoria(
            nombre,
            request.descripcion() != null ? request.descripcion().trim() : null,
            activo
        );
        return CategoriaResponse.fromEntity(categoriaRepository.save(categoria));
    }

    @Transactional
    public CategoriaResponse actualizar(Long id, CategoriaRequest request) {
        Categoria categoria = buscarEntidadPorId(id);
        String nuevoNombre = request.nombre().trim();

        categoriaRepository.findByNombre(nuevoNombre).ifPresent(existente -> {
            if (!existente.getId().equals(id)) {
                throw new ConflictException("Ya existe otra categoría con el nombre: " + nuevoNombre);
            }
        });

        categoria.setNombre(nuevoNombre);
        categoria.setDescripcion(request.descripcion() != null ? request.descripcion().trim() : null);
        if (request.activo() != null) {
            categoria.setActivo(request.activo());
        }

        return CategoriaResponse.fromEntity(categoriaRepository.save(categoria));
    }

    @Transactional
    public void eliminar(Long id) {
        Categoria categoria = buscarEntidadPorId(id);
        if (!productoRepository.findByCategoriaId(id).isEmpty()) {
            throw new ConflictException(
                "No se puede eliminar la categoría '" + categoria.getNombre() + "' porque tiene productos asociados."
            );
        }
        categoriaRepository.delete(categoria);
    }

    private Categoria buscarEntidadPorId(Long id) {
        return categoriaRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada con id: " + id));
    }
}
