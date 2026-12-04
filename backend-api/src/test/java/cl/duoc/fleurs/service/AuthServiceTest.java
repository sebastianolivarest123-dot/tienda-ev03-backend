package cl.duoc.fleurs.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import cl.duoc.fleurs.dto.AuthResponse;
import cl.duoc.fleurs.dto.LoginRequest;
import cl.duoc.fleurs.dto.RefreshTokenRequest;
import cl.duoc.fleurs.dto.RegisterRequest;
import cl.duoc.fleurs.entity.Rol;
import cl.duoc.fleurs.entity.Usuario;
import cl.duoc.fleurs.exception.ConflictException;
import cl.duoc.fleurs.exception.UnauthorizedException;
import cl.duoc.fleurs.repository.UsuarioRepository;
import cl.duoc.fleurs.security.JwtService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerSiempreCreaUsuarioComoClienteYRechazaEmailDuplicado() {
        RegisterRequest request = new RegisterRequest(
            "  Sofía ",
            " Castro ",
            " Díaz ",
            "  SOFIA@DUOCUC.CL ",
            "ClienteSegura123"
        );

        when(usuarioRepository.existsByEmail("sofia@duocuc.cl")).thenReturn(false);
        when(passwordEncoder.encode("ClienteSegura123")).thenReturn("HASH_SOFIA");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(25L);
            return u;
        });
        when(jwtService.generateAccessToken(any(Usuario.class))).thenReturn("access-jwt");
        when(jwtService.generateRefreshToken(any(Usuario.class))).thenReturn("refresh-jwt");
        when(jwtService.getAccessExpirationSeconds()).thenReturn(1800L);

        AuthResponse response = authService.register(request);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario guardado = captor.getValue();

        assertThat(guardado.getRol()).isEqualTo(Rol.CLIENTE);
        assertThat(guardado.isActivo()).isTrue();
        assertThat(guardado.getEmail()).isEqualTo("sofia@duocuc.cl");
        assertThat(response.usuario().rol()).isEqualTo(Rol.CLIENTE);
        assertThat(response.accessToken()).isEqualTo("access-jwt");
        assertThat(response.refreshToken()).isEqualTo("refresh-jwt");

        // Rechazo de correo duplicado
        when(usuarioRepository.existsByEmail("sofia@duocuc.cl")).thenReturn(true);
        assertThatThrownBy(() -> authService.register(request))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("Ya existe una cuenta registrada");
    }

    @Test
    void loginValidoRetornaTokensYLoginInvalidoLanzaExcepcionDeCredenciales() {
        Usuario admin = new Usuario("Nicole", "Leon", "Admin", "admin@duocuc.cl", "HASH", Rol.ADMIN, true);
        admin.setId(1L);

        when(usuarioRepository.findByEmail("admin@duocuc.cl")).thenReturn(Optional.of(admin));
        when(jwtService.generateAccessToken(admin)).thenReturn("admin-access");
        when(jwtService.generateRefreshToken(admin)).thenReturn("admin-refresh");
        when(jwtService.getAccessExpirationSeconds()).thenReturn(1800L);

        AuthResponse ok = authService.login(new LoginRequest("ADMIN@duocuc.cl", "Admin123!"));
        assertThat(ok.accessToken()).isEqualTo("admin-access");
        assertThat(ok.usuario().rol()).isEqualTo(Rol.ADMIN);

        // Login inválido
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
            .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("admin@duocuc.cl", "MalPassword")))
            .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void refreshTokenValidoRenuevaSesionYRefreshInvalidoOCuentaDeshabilitadaFalla() {
        Usuario cliente = new Usuario("Camila", "Rojas", "Duoc", "cliente@duocuc.cl", "HASH", Rol.CLIENTE, true);
        cliente.setId(3L);

        when(jwtService.validateAndExtractEmailFromRefreshToken("valid-refresh")).thenReturn("cliente@duocuc.cl");
        when(usuarioRepository.findByEmail("cliente@duocuc.cl")).thenReturn(Optional.of(cliente));
        when(jwtService.generateAccessToken(cliente)).thenReturn("new-access");
        when(jwtService.generateRefreshToken(cliente)).thenReturn("new-refresh");
        when(jwtService.getAccessExpirationSeconds()).thenReturn(1800L);

        AuthResponse renovado = authService.refresh(new RefreshTokenRequest("valid-refresh"));
        assertThat(renovado.accessToken()).isEqualTo("new-access");
        assertThat(renovado.refreshToken()).isEqualTo("new-refresh");

        // Cuenta deshabilitada
        cliente.setActivo(false);
        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest("valid-refresh")))
            .isInstanceOf(UnauthorizedException.class)
            .hasMessageContaining("deshabilitada");

        // Token inválido
        when(jwtService.validateAndExtractEmailFromRefreshToken("bad-token"))
            .thenThrow(new UnauthorizedException("Refresh token inválido o expirado."));
        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest("bad-token")))
            .isInstanceOf(UnauthorizedException.class);
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }
}
