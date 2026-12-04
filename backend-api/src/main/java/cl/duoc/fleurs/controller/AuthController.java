package cl.duoc.fleurs.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.duoc.fleurs.config.OpenApiConfig;
import cl.duoc.fleurs.dto.AuthResponse;
import cl.duoc.fleurs.dto.LoginRequest;
import cl.duoc.fleurs.dto.RefreshTokenRequest;
import cl.duoc.fleurs.dto.RegisterRequest;
import cl.duoc.fleurs.dto.UserProfileResponse;
import cl.duoc.fleurs.exception.ApiErrorResponse;
import cl.duoc.fleurs.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(
    name = "Autenticación",
    description = "Inicio de sesión, registro público de clientes, renovación de sesión con refresh token y perfil autenticado."
)
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(
        summary = "Iniciar sesión con credenciales",
        description = "Autentica al usuario por correo y contraseña, retornando un accessToken JWT, un refreshToken y el perfil del usuario."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Autenticación exitosa"),
        @ApiResponse(
            responseCode = "400",
            description = "Datos de entrada inválidos",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "401",
            description = "Credenciales inválidas o cuenta deshabilitada",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        )
    })
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/register")
    @Operation(
        summary = "Registrar una nueva cuenta de cliente",
        description = "Crea una cuenta activa con rol CLIENTE y emite inmediatamente los tokens JWT de sesión."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Cuenta de cliente creada exitosamente"),
        @ApiResponse(
            responseCode = "400",
            description = "Error de validación en los campos enviados",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "409",
            description = "Ya existe una cuenta registrada con el correo electrónico indicado",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        )
    })
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/refresh")
    @Operation(
        summary = "Renovar tokens usando un refresh token",
        description = "Valida un refresh token vigente y emite un nuevo par de accessToken y refreshToken."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Tokens renovados correctamente"),
        @ApiResponse(
            responseCode = "400",
            description = "Solicitud sin refresh token válido",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "401",
            description = "Refresh token inválido, expirado o cuenta inactiva",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        )
    })
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refresh(request));
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    @Operation(
        summary = "Obtener el perfil del usuario autenticado",
        description = "Retorna los datos y el rol actual del usuario identificado mediante el Bearer token JWT."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Perfil recuperado exitosamente"),
        @ApiResponse(
            responseCode = "401",
            description = "Token ausente, inválido o expirado",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "404",
            description = "Usuario asociado al token no encontrado",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        )
    })
    public ResponseEntity<UserProfileResponse> me(Authentication authentication) {
        return ResponseEntity.ok(authService.getCurrentUser(authentication.getName()));
    }
}
