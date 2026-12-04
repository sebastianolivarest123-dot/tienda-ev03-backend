package cl.duoc.fleurs.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.duoc.fleurs.dto.ProductoRequest;
import cl.duoc.fleurs.dto.ProductoResponse;
import cl.duoc.fleurs.entity.Categoria;
import cl.duoc.fleurs.entity.Producto;
import cl.duoc.fleurs.exception.BusinessException;
import cl.duoc.fleurs.exception.ConflictException;
import cl.duoc.fleurs.exception.ResourceNotFoundException;
import cl.duoc.fleurs.repository.CategoriaRepository;
import cl.duoc.fleurs.repository.DetalleBoletaRepository;
import cl.duoc.fleurs.repository.ProductoRepository;

@Service
public class ProductoService {

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final DetalleBoletaRepository detalleBoletaRepository;

    public ProductoService(
            ProductoRepository productoRepository,
            CategoriaRepository categoriaRepository,
            DetalleBoletaRepository detalleBoletaRepository) {
        this.productoRepository = productoRepository;
        this.categoriaRepository = categoriaRepository;
        this.detalleBoletaRepository = detalleBoletaRepository;
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarTodos() {
        return productoRepository.findAll().stream()
            .map(ProductoResponse::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarActivos() {
        return productoRepository.findByActivoTrue().stream()
            .map(ProductoResponse::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarPorCategoria(Long categoriaId) {
        if (!categoriaRepository.existsById(categoriaId)) {
            throw new ResourceNotFoundException("Categoría no encontrada con id: " + categoriaId);
        }
        return productoRepository.findByCategoriaId(categoriaId).stream()
            .map(ProductoResponse::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public ProductoResponse obtenerPorId(Long id) {
        Producto producto = buscarEntidadPorId(id);
        return ProductoResponse.fromEntity(producto);
    }

    @Transactional
    public ProductoResponse crear(ProductoRequest request) {
        validarPrecioYStock(request.precio(), request.stock());
        Categoria categoria = buscarCategoriaPorId(request.categoriaId());

        boolean activo = request.activo() == null || request.activo();
        Producto producto = new Producto(
            request.nombre().trim(),
            request.descripcion().trim(),
            request.precio(),
            request.stock(),
            request.imagenUrl().trim(),
            activo,
            categoria
        );

        return ProductoResponse.fromEntity(productoRepository.save(producto));
    }

    @Transactional
    public ProductoResponse actualizar(Long id, ProductoRequest request) {
        validarPrecioYStock(request.precio(), request.stock());
        Producto producto = buscarEntidadPorId(id);
        Categoria categoria = buscarCategoriaPorId(request.categoriaId());

        producto.setNombre(request.nombre().trim());
        producto.setDescripcion(request.descripcion().trim());
        producto.setPrecio(request.precio());
        producto.setStock(request.stock());
        producto.setImagenUrl(request.imagenUrl().trim());
        if (request.activo() != null) {
            producto.setActivo(request.activo());
        }
        producto.setCategoria(categoria);

        return ProductoResponse.fromEntity(productoRepository.save(producto));
    }

    @Transactional
    public void eliminar(Long id) {
        Producto producto = buscarEntidadPorId(id);
        if (!detalleBoletaRepository.findByProductoId(id).isEmpty()) {
            throw new ConflictException(
                "No se puede eliminar el producto '" + producto.getNombre()
                    + "' porque figura en boletas emitidas; desactívelo en su lugar."
            );
        }
        productoRepository.delete(producto);
    }

    private void validarPrecioYStock(Integer precio, Integer stock) {
        if (precio == null || precio <= 0) {
            throw new BusinessException("El precio del producto debe ser mayor a 0.");
        }
        if (stock == null || stock < 0) {
            throw new BusinessException("El stock del producto no puede ser negativo.");
        }
    }

    private Producto buscarEntidadPorId(Long id) {
        return productoRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con id: " + id));
    }

    private Categoria buscarCategoriaPorId(Long categoriaId) {
        return categoriaRepository.findById(categoriaId)
            .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada con id: " + categoriaId));
    }
}
