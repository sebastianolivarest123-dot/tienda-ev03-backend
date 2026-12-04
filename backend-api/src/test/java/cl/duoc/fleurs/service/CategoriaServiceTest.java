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

import cl.duoc.fleurs.dto.CategoriaRequest;
import cl.duoc.fleurs.dto.CategoriaResponse;
import cl.duoc.fleurs.entity.Categoria;
import cl.duoc.fleurs.entity.Producto;
import cl.duoc.fleurs.exception.ConflictException;
import cl.duoc.fleurs.exception.ResourceNotFoundException;
import cl.duoc.fleurs.repository.CategoriaRepository;
import cl.duoc.fleurs.repository.ProductoRepository;

@ExtendWith(MockitoExtension.class)
class CategoriaServiceTest {

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @InjectMocks
    private CategoriaService categoriaService;

    @Test
    void listarTodasYActivasYObtenerPorIdFuncionanCorrectamente() {
        Categoria cat1 = crearCategoria(1L, "Románticos", "Descripción 1", true);
        Categoria cat2 = crearCategoria(2L, "Temporada", "Descripción 2", false);

        when(categoriaRepository.findAll()).thenReturn(List.of(cat1, cat2));
        when(categoriaRepository.findByActivoTrue()).thenReturn(List.of(cat1));
        when(categoriaRepository.findById(1L)).thenReturn(Optional.of(cat1));
        when(categoriaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(categoriaService.listarTodas()).hasSize(2);
        assertThat(categoriaService.listarActivas()).hasSize(1);

        CategoriaResponse encontrada = categoriaService.obtenerPorId(1L);
        assertThat(encontrada.nombre()).isEqualTo("Románticos");

        assertThatThrownBy(() -> categoriaService.obtenerPorId(99L))
            .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void crearCategoriaExitosaYRechazoPorNombreDuplicado() {
        CategoriaRequest request = new CategoriaRequest("  Bodas Boutique  ", " Arreglos nupciales ", null);
        when(categoriaRepository.existsByNombre("Bodas Boutique")).thenReturn(false);
        when(categoriaRepository.save(any(Categoria.class))).thenAnswer(inv -> {
            Categoria guardada = inv.getArgument(0);
            guardada.setId(10L);
            return guardada;
        });

        CategoriaResponse creada = categoriaService.crear(request);
        assertThat(creada.id()).isEqualTo(10L);
        assertThat(creada.nombre()).isEqualTo("Bodas Boutique");
        assertThat(creada.descripcion()).isEqualTo("Arreglos nupciales");
        assertThat(creada.activo()).isTrue();

        when(categoriaRepository.existsByNombre("Bodas Boutique")).thenReturn(true);
        assertThatThrownBy(() -> categoriaService.crear(request))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Ya existe una categoría");
    }

    @Test
    void actualizarCategoriaExitosaYConflictoConOtraCategoria() {
        Categoria actual = crearCategoria(1L, "Clásicos", "Original", true);
        Categoria otra = crearCategoria(2L, "Temporada", "Otra", true);

        when(categoriaRepository.findById(1L)).thenReturn(Optional.of(actual));
        when(categoriaRepository.findByNombre("Temporada")).thenReturn(Optional.of(otra));

        CategoriaRequest conflictoReq = new CategoriaRequest("Temporada", "Desc", true);
        assertThatThrownBy(() -> categoriaService.actualizar(1L, conflictoReq))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Ya existe otra categoría");

        when(categoriaRepository.findByNombre("Clásicos Premium")).thenReturn(Optional.empty());
        when(categoriaRepository.save(any(Categoria.class))).thenAnswer(inv -> inv.getArgument(0));

        CategoriaRequest okReq = new CategoriaRequest("Clásicos Premium", "Renovada", false);
        CategoriaResponse actualizada = categoriaService.actualizar(1L, okReq);
        assertThat(actualizada.nombre()).isEqualTo("Clásicos Premium");
        assertThat(actualizada.activo()).isFalse();
    }

    @Test
    void eliminarCategoriaBloqueaCuandoTieneProductosAsociadosYPermiteCuandoEstaLibre() {
        Categoria cat = crearCategoria(5L, "Exclusivos", "Desc", true);
        Producto prodAsociado = new Producto("Ramo", "Rosas", 35000, 5, "/img.jpg", true, cat);

        when(categoriaRepository.findById(5L)).thenReturn(Optional.of(cat));
        when(productoRepository.findByCategoriaId(5L)).thenReturn(List.of(prodAsociado));

        assertThatThrownBy(() -> categoriaService.eliminar(5L))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("tiene productos asociados");
        verify(categoriaRepository, never()).delete(any(Categoria.class));

        when(productoRepository.findByCategoriaId(5L)).thenReturn(List.of());
        categoriaService.eliminar(5L);
        verify(categoriaRepository).delete(cat);
    }

    private Categoria crearCategoria(Long id, String nombre, String descripcion, boolean activo) {
        Categoria c = new Categoria(nombre, descripcion, activo);
        c.setId(id);
        return c;
    }
}
