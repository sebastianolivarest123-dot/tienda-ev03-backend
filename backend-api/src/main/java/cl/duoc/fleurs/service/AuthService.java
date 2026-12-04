package cl.duoc.fleurs.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.duoc.fleurs.dto.AuthResponse;
import cl.duoc.fleurs.dto.LoginRequest;
import cl.duoc.fleurs.dto.RefreshTokenRequest;
import cl.duoc.fleurs.dto.RegisterRequest;
import cl.duoc.fleurs.dto.UserProfileResponse;
import cl.duoc.fleurs.entity.Rol;
import cl.duoc.fleurs.entity.Usuario;
import cl.duoc.fleurs.exception.ConflictException;
import cl.duoc.fleurs.exception.ResourceNotFoundException;
import cl.duoc.fleurs.exception.UnauthorizedException;
import cl.duoc.fleurs.repository.UsuarioRepository;
import cl.duoc.fleurs.security.JwtService;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            AuthenticationManager authenticationManager,
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(email, request.password())
        );

        Usuario usuario = usuarioRepository.findByEmail(email)
            .orElseThrow(() -> new UnauthorizedException("Credenciales inválidas."));

        return buildAuthResponse(usuario);
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (usuarioRepository.existsByEmail(email)) {
            throw new ConflictException("Ya existe una cuenta registrada con el correo: " + email);
        }

        Usuario nuevo = new Usuario(
            request.nombre().trim(),
            request.apellidoPaterno().trim(),
            request.apellidoMaterno() != null ? request.apellidoMaterno().trim() : null,
            email,
            passwordEncoder.encode(request.password()),
            Rol.CLIENTE,
            true
        );

        Usuario guardado = usuarioRepository.save(nuevo);
        return buildAuthResponse(guardado);
    }

    @Transactional(readOnly = true)
    public AuthResponse refresh(RefreshTokenRequest request) {
        String email = jwtService.validateAndExtractEmailFromRefreshToken(request.refreshToken());
        Usuario usuario = usuarioRepository.findByEmail(normalizeEmail(email))
            .orElseThrow(() -> new UnauthorizedException("El usuario asociado al token no existe."));

        if (!usuario.isActivo()) {
            throw new UnauthorizedException("La cuenta de usuario se encuentra deshabilitada.");
        }

        return buildAuthResponse(usuario);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUser(String email) {
        Usuario usuario = usuarioRepository.findByEmail(normalizeEmail(email))
            .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + email));
        return UserProfileResponse.fromEntity(usuario);
    }

    private AuthResponse buildAuthResponse(Usuario usuario) {
        String accessToken = jwtService.generateAccessToken(usuario);
        String refreshToken = jwtService.generateRefreshToken(usuario);
        return AuthResponse.of(
            accessToken,
            refreshToken,
            jwtService.getAccessExpirationSeconds(),
            UserProfileResponse.fromEntity(usuario)
        );
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}
