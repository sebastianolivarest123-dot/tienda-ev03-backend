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
import org.springframework.security.crypto.password.PasswordEncoder;

import cl.duoc.fleurs.dto.UsuarioRequest;
import cl.duoc.fleurs.dto.UsuarioResponse;
import cl.duoc.fleurs.dto.UsuarioUpdateRequest;
import cl.duoc.fleurs.entity.Boleta;
import cl.duoc.fleurs.entity.EstadoBoleta;
import cl.duoc.fleurs.entity.Rol;
import cl.duoc.fleurs.entity.Usuario;
import cl.duoc.fleurs.exception.BusinessException;
import cl.duoc.fleurs.exception.ConflictException;
import cl.duoc.fleurs.repository.BoletaRepository;
import cl.duoc.fleurs.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private BoletaRepository boletaRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UsuarioService usuarioService;

    @Test
    void crearUsuarioExitosoYRechazoPorEmailDuplicado() {
        UsuarioRequest request = new UsuarioRequest(
            "  Valentina ",
            " Morales ",
            " Soto ",
            "  VALENTINA@DUOCUC.CL ",
            "ClaveSegura123",
            Rol.VENDEDOR,
            null
        );

        when(usuarioRepository.existsByEmail("valentina@duocuc.cl")).thenReturn(false);
        when(passwordEncoder.encode("ClaveSegura123")).thenReturn("HASH_BCRYPT");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(15L);
            return u;
        });

        UsuarioResponse creado = usuarioService.crear(request);
        assertThat(creado.id()).isEqualTo(15L);
        assertThat(creado.email()).isEqualTo("valentina@duocuc.cl");
        assertThat(creado.rol()).isEqualTo(Rol.VENDEDOR);
        assertThat(creado.activo()).isTrue();

        when(usuarioRepository.existsByEmail("valentina@duocuc.cl")).thenReturn(true);
        assertThatThrownBy(() -> usuarioService.crear(request))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Ya existe un usuario");
    }

    @Test
    void actualizarUsuarioValidaEmailDuplicadoDeOtroUsuarioYPermiteCambiarRol() {
        Usuario actual = new Usuario("Juan", "Pérez", null, "juan@duocuc.cl", "HASH1", Rol.CLIENTE, true);
        actual.setId(4L);

        Usuario otro = new Usuario("Ana", "Gómez", null, "ana@duocuc.cl", "HASH2", Rol.CLIENTE, true);
        otro.setId(5L);

        when(usuarioRepository.findById(4L)).thenReturn(Optional.of(actual));
        when(usuarioRepository.findByEmail("ana@duocuc.cl")).thenReturn(Optional.of(otro));

        UsuarioUpdateRequest conflictoReq = new UsuarioUpdateRequest(
            "Juan", "Pérez", null, "ana@duocuc.cl", null, Rol.CLIENTE, true
        );
        assertThatThrownBy(() -> usuarioService.actualizar(4L, conflictoReq))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Ya existe otro usuario");

        when(usuarioRepository.findByEmail("juan.nuevo@duocuc.cl")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("NuevaClave123")).thenReturn("HASH_NUEVO");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        UsuarioUpdateRequest okReq = new UsuarioUpdateRequest(
            "Juan Pablo", "Pérez", "Lagos", "juan.nuevo@duocuc.cl", "NuevaClave123", Rol.VENDEDOR, true
        );
        UsuarioResponse actualizado = usuarioService.actualizar(4L, okReq);
        assertThat(actualizado.email()).isEqualTo("juan.nuevo@duocuc.cl");
        assertThat(actualizado.rol()).isEqualTo(Rol.VENDEDOR);
        assertThat(actual.getPassword()).isEqualTo("HASH_NUEVO");
    }

    @Test
    void eliminarUsuarioBloqueaAutoEliminacionDeAdminYUsuariosConBoletas() {
        Usuario admin = new Usuario("Nicole", "Leon", "Admin", "admin@duocuc.cl", "HASH", Rol.ADMIN, true);
        admin.setId(1L);

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(admin));

        // 1. Bloqueo de auto-eliminación del administrador autenticado
        assertThatThrownBy(() -> usuarioService.eliminar(1L, "ADMIN@duocuc.cl"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("no puede eliminar su propia cuenta");
        verify(usuarioRepository, never()).delete(any(Usuario.class));

        // 2. Bloqueo de eliminación si registra boletas
        Usuario clienteConCompras = new Usuario("Camila", "Rojas", null, "cliente@duocuc.cl", "HASH", Rol.CLIENTE, true);
        clienteConCompras.setId(3L);
        Boleta boleta = new Boleta("BOL-00001", LocalDateTime.now(), 45000, EstadoBoleta.PAGADA, clienteConCompras);

        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(clienteConCompras));
        when(boletaRepository.findByUsuarioIdOrderByFechaEmisionDesc(3L)).thenReturn(List.of(boleta));

        assertThatThrownBy(() -> usuarioService.eliminar(3L, "admin@duocuc.cl"))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("registra boletas emitidas");
        verify(usuarioRepository, never()).delete(any(Usuario.class));

        // 3. Eliminación exitosa de cuenta sin boletas y distinta al admin actual
        when(boletaRepository.findByUsuarioIdOrderByFechaEmisionDesc(3L)).thenReturn(List.of());
        usuarioService.eliminar(3L, "admin@duocuc.cl");
        verify(usuarioRepository).delete(clienteConCompras);
    }
}
