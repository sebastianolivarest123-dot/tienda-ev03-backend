package cl.duoc.fleurs.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import cl.duoc.fleurs.dto.ProductoRequest;
import cl.duoc.fleurs.dto.ProductoResponse;
import cl.duoc.fleurs.entity.Categoria;
import cl.duoc.fleurs.entity.DetalleBoleta;
import cl.duoc.fleurs.entity.Producto;
import cl.duoc.fleurs.exception.BusinessException;
import cl.duoc.fleurs.exception.ConflictException;
import cl.duoc.fleurs.exception.ResourceNotFoundException;
import cl.duoc.fleurs.repository.CategoriaRepository;
import cl.duoc.fleurs.repository.DetalleBoletaRepository;
import cl.duoc.fleurs.repository.ProductoRepository;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private DetalleBoletaRepository detalleBoletaRepository;

    @InjectMocks
    private ProductoService productoService;

    @Test
    void listarYFiltrarPorCategoriaValidaExistenciaDeCategoria() {
        Categoria cat = crearCategoria(1L, "Románticos");
        Producto prod = crearProducto(10L, "Bouquet Rose", 45000, 12, cat);

        when(productoRepository.findAll()).thenReturn(List.of(prod));
        when(productoRepository.findByActivoTrue()).thenReturn(List.of(prod));
        when(categoriaRepository.existsById(1L)).thenReturn(true);
        when(productoRepository.findByCategoriaId(1L)).thenReturn(List.of(prod));
        when(categoriaRepository.existsById(99L)).thenReturn(false);

        assertThat(productoService.listarTodos()).hasSize(1);
        assertThat(productoService.listarActivos()).hasSize(1);
        assertThat(productoService.listarPorCategoria(1L)).hasSize(1);

        assertThatThrownBy(() -> productoService.listarPorCategoria(99L))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("Categoría no encontrada");
    }

    @Test
    void crearYActualizarProductoExitosoYValidacionDeCategoriaInexistente() {
        Categoria cat = crearCategoria(1L, "Clásicos");
        ProductoRequest request = new ProductoRequest(
            "  Lirios Imperiales ",
            " Lirios blancos frescos ",
            42000,
            10,
            " /imagenes/Arreglos/arreglo_cat_3.jpg ",
            null,
            1L
        );

        when(categoriaRepository.findById(1L)).thenReturn(Optional.of(cat));
        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> {
            Producto p = inv.getArgument(0);
            if (p.getId() == null) {
                p.setId(20L);
            }
            return p;
        });

        ProductoResponse creado = productoService.crear(request);
        assertThat(creado.id()).isEqualTo(20L);
        assertThat(creado.nombre()).isEqualTo("Lirios Imperiales");
        assertThat(creado.precio()).isEqualTo(42000);
        assertThat(creado.activo()).isTrue();
        assertThat(creado.categoriaNombre()).isEqualTo("Clásicos");

        // Categoría inexistente al crear
        ProductoRequest catInexistenteReq = new ProductoRequest(
            "Ramo", "Desc", 25000, 5, "/img.jpg", true, 999L
        );
        when(categoriaRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> productoService.crear(catInexistenteReq))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("Categoría no encontrada");

        // Actualización exitosa
        Producto existente = crearProducto(20L, "Lirios Imperiales", 42000, 10, cat);
        when(productoRepository.findById(20L)).thenReturn(Optional.of(existente));

        ProductoRequest updateReq = new ProductoRequest(
            "Lirios Imperiales Deluxe", "Edición especial", 49000, 8, "/img2.jpg", false, 1L
        );
        ProductoResponse actualizado = productoService.actualizar(20L, updateReq);
        assertThat(actualizado.nombre()).isEqualTo("Lirios Imperiales Deluxe");
        assertThat(actualizado.precio()).isEqualTo(49000);
        assertThat(actualizado.stock()).isEqualTo(8);
        assertThat(actualizado.activo()).isFalse();
    }

    @Test
    void crearProductoConPrecioOStockInvalidoLanzaBusinessException() {
        ProductoRequest precioCero = new ProductoRequest("Ramo", "Desc", 0, 5, "/img.jpg", true, 1L);
        ProductoRequest stockNegativo = new ProductoRequest("Ramo", "Desc", 15000, -1, "/img.jpg", true, 1L);

        assertThatThrownBy(() -> productoService.crear(precioCero))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("precio");

        assertThatThrownBy(() -> productoService.crear(stockNegativo))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("stock");
    }

    @Test
    void eliminarProductoRechazaCuandoFiguraEnBoletasYPermiteCuandoNoTieneVentas() {
        Categoria cat = crearCategoria(1L, "Temporada");
        Producto prod = crearProducto(7L, "Tulipanes", 32000, 15, cat);
        DetalleBoleta detalle = new DetalleBoleta(prod, 1, 32000, 32000);

        when(productoRepository.findById(7L)).thenReturn(Optional.of(prod));
        when(detalleBoletaRepository.findByProductoId(7L)).thenReturn(List.of(detalle));

        assertThatThrownBy(() -> productoService.eliminar(7L))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("figura en boletas emitidas");
        verify(productoRepository, never()).delete(any(Producto.class));

        when(detalleBoletaRepository.findByProductoId(7L)).thenReturn(List.of());
        productoService.eliminar(7L);
        verify(productoRepository).delete(prod);
    }

    private Categoria crearCategoria(Long id, String nombre) {
        Categoria c = new Categoria(nombre, "Descripción", true);
        c.setId(id);
        return c;
    }

    private Producto crearProducto(Long id, String nombre, int precio, int stock, Categoria categoria) {
        Producto p = new Producto(nombre, "Descripción floral", precio, stock, "/img.jpg", true, categoria);
        p.setId(id);
        return p;
    }
}
