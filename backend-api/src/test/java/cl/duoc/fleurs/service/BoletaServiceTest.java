package cl.duoc.fleurs.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import cl.duoc.fleurs.dto.BoletaCreateRequest;
import cl.duoc.fleurs.dto.BoletaResponse;
import cl.duoc.fleurs.dto.DetalleBoletaItemRequest;
import cl.duoc.fleurs.entity.Boleta;
import cl.duoc.fleurs.entity.Categoria;
import cl.duoc.fleurs.entity.DetalleBoleta;
import cl.duoc.fleurs.entity.EstadoBoleta;
import cl.duoc.fleurs.entity.Producto;
import cl.duoc.fleurs.entity.Rol;
import cl.duoc.fleurs.entity.Usuario;
import cl.duoc.fleurs.exception.BusinessException;
import cl.duoc.fleurs.exception.ForbiddenOperationException;
import cl.duoc.fleurs.repository.BoletaRepository;
import cl.duoc.fleurs.repository.ProductoRepository;
import cl.duoc.fleurs.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class BoletaServiceTest {

    @Mock
    private BoletaRepository boletaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private BoletaService boletaService;

    @Test
    void crearBoletaExitosaDescuentaStockConsolidaItemsYCalculaTotalEnServidor() {
        Usuario comprador = crearUsuario(3L, "cliente@duocuc.cl", Rol.CLIENTE, true);
        Categoria cat = new Categoria("Románticos", "Desc", true);
        cat.setId(1L);

        Producto prod1 = new Producto("L'Étreinte Douce", "Peonías", 45000, 10, "/img1.jpg", true, cat);
        prod1.setId(1L);
        Producto prod2 = new Producto("Jardin Secret", "Hortensias", 38000, 5, "/img2.jpg", true, cat);
        prod2.setId(2L);

        when(usuarioRepository.findByEmail("cliente@duocuc.cl")).thenReturn(Optional.of(comprador));
        when(boletaRepository.count()).thenReturn(2L);
        when(boletaRepository.existsByNumeroBoleta("BOL-00003")).thenReturn(false);
        when(productoRepository.findById(1L)).thenReturn(Optional.of(prod1));
        when(productoRepository.findById(2L)).thenReturn(Optional.of(prod2));
        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(boletaRepository.save(any(Boleta.class))).thenAnswer(inv -> {
            Boleta b = inv.getArgument(0);
            b.setId(100L);
            return b;
        });

        // Dos líneas repetidas de prod1 (1 + 2 = 3 unidades) y 1 unidad de prod2
        BoletaCreateRequest request = new BoletaCreateRequest(List.of(
            new DetalleBoletaItemRequest(1L, 1),
            new DetalleBoletaItemRequest(1L, 2),
            new DetalleBoletaItemRequest(2L, 1)
        ));

        BoletaResponse response = boletaService.crearBoleta("cliente@duocuc.cl", request);

        // Total esperado en servidor: (3 * 45000) + (1 * 38000) = 135000 + 38000 = 173000
        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.numeroBoleta()).isEqualTo("BOL-00003");
        assertThat(response.estado()).isEqualTo(EstadoBoleta.PAGADA);
        assertThat(response.total()).isEqualTo(173000);
        assertThat(response.detalles()).hasSize(2);

        // Stock descontado correctamente
        assertThat(prod1.getStock()).isEqualTo(7);
        assertThat(prod2.getStock()).isEqualTo(4);
    }

    @Test
    void crearBoletaConStockInsuficienteLanzaBusinessExceptionYNoGuardaBoleta() {
        Usuario comprador = crearUsuario(3L, "cliente@duocuc.cl", Rol.CLIENTE, true);
        Categoria cat = new Categoria("Románticos", "Desc", true);
        Producto prod = new Producto("Nuit à Paris", "Rosas rojas", 52000, 2, "/img.jpg", true, cat);
        prod.setId(1L);

        when(usuarioRepository.findByEmail("cliente@duocuc.cl")).thenReturn(Optional.of(comprador));
        when(boletaRepository.count()).thenReturn(0L);
        when(boletaRepository.existsByNumeroBoleta("BOL-00001")).thenReturn(false);
        when(productoRepository.findById(1L)).thenReturn(Optional.of(prod));

        BoletaCreateRequest request = new BoletaCreateRequest(List.of(
            new DetalleBoletaItemRequest(1L, 5)
        ));

        assertThatThrownBy(() -> boletaService.crearBoleta("cliente@duocuc.cl", request))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Stock insuficiente");

        assertThat(prod.getStock()).isEqualTo(2);
        verify(boletaRepository, never()).save(any(Boleta.class));
    }

    @Test
    void obtenerPorIdValidaDuenoParaClienteYPermiteVendedorYAdmin() {
        Usuario dueno = crearUsuario(3L, "cliente@duocuc.cl", Rol.CLIENTE, true);
        Boleta boleta = new Boleta("BOL-00001", LocalDateTime.now(), 45000, EstadoBoleta.PAGADA, dueno);
        boleta.setId(10L);

        when(boletaRepository.findWithDetallesById(10L)).thenReturn(Optional.of(boleta));

        // 1. CLIENTE dueño puede ver su boleta
        BoletaResponse okCliente = boletaService.obtenerPorId(10L, "cliente@duocuc.cl", Rol.CLIENTE);
        assertThat(okCliente.numeroBoleta()).isEqualTo("BOL-00001");

        // 2. Otro CLIENTE NO puede ver boleta ajena -> ForbiddenOperationException (403)
        assertThatThrownBy(() -> boletaService.obtenerPorId(10L, "otro.cliente@duocuc.cl", Rol.CLIENTE))
            .isInstanceOf(ForbiddenOperationException.class)
            .hasMessageContaining("otro cliente");

        // 3. VENDEDOR y ADMIN sí pueden consultar cualquier boleta
        assertThat(boletaService.obtenerPorId(10L, "vendedor@duocuc.cl", Rol.VENDEDOR).id()).isEqualTo(10L);
        assertThat(boletaService.obtenerPorId(10L, "admin@duocuc.cl", Rol.ADMIN).id()).isEqualTo(10L);
    }

    @Test
    void actualizarEstadoAAnuladaRestauraStockDeProductosYBloqueaReapertura() {
        Usuario dueno = crearUsuario(3L, "cliente@duocuc.cl", Rol.CLIENTE, true);
        Categoria cat = new Categoria("Temporada", "Desc", true);
        Producto prod = new Producto("Brise Printanière", "Tulipanes", 32000, 10, "/img.jpg", true, cat);
        prod.setId(5L);

        Boleta boleta = new Boleta("BOL-00009", LocalDateTime.now(), 96000, EstadoBoleta.PAGADA, dueno);
        boleta.setId(9L);
        boleta.addDetalle(new DetalleBoleta(prod, 3, 32000, 96000));

        when(boletaRepository.findWithDetallesById(9L)).thenReturn(Optional.of(boleta));
        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(boletaRepository.save(any(Boleta.class))).thenAnswer(inv -> inv.getArgument(0));

        BoletaResponse anulada = boletaService.actualizarEstado(9L, EstadoBoleta.ANULADA);

        assertThat(anulada.estado()).isEqualTo(EstadoBoleta.ANULADA);
        assertThat(prod.getStock()).isEqualTo(13); // 10 + 3 devueltos

        // Una boleta ya ANULADA no puede volver a PAGADA
        assertThatThrownBy(() -> boletaService.actualizarEstado(9L, EstadoBoleta.PAGADA))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("ya fue ANULADA");
    }

    private Usuario crearUsuario(Long id, String email, Rol rol, boolean activo) {
        Usuario u = new Usuario("Nombre", "Apellido", "Materno", email, "hash", rol, activo);
        u.setId(id);
        return u;
    }
}
