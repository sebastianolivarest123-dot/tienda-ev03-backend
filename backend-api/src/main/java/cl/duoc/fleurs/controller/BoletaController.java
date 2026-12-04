package cl.duoc.fleurs.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.duoc.fleurs.config.OpenApiConfig;
import cl.duoc.fleurs.dto.BoletaCreateRequest;
import cl.duoc.fleurs.dto.BoletaResponse;
import cl.duoc.fleurs.dto.BoletaUpdateRequest;
import cl.duoc.fleurs.entity.Rol;
import cl.duoc.fleurs.exception.ApiErrorResponse;
import cl.duoc.fleurs.exception.ForbiddenOperationException;
import cl.duoc.fleurs.service.BoletaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/boletas")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(
    name = "Boletas",
    description = "Emisión de compras de clientes, consulta de órdenes para VENDEDOR/ADMIN y administración de estado para ADMIN."
)
public class BoletaController {

    private final BoletaService boletaService;

    public BoletaController(BoletaService boletaService) {
        this.boletaService = boletaService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('CLIENTE', 'ADMIN')")
    @Operation(
        summary = "Emitir una nueva boleta de compra (CLIENTE / ADMIN)",
        description = "Crea una boleta asociada al usuario autenticado en el token JWT, descontando stock y calculando el total en servidor."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Boleta emitida exitosamente"),
        @ApiResponse(
            responseCode = "400",
            description = "Stock insuficiente, producto inactivo o datos de compra inválidos",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "401",
            description = "No autenticado",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado: VENDEDOR no puede emitir compras",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "404",
            description = "Producto o usuario comprador no encontrado",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        )
    })
    public ResponseEntity<BoletaResponse> crearBoleta(
            @Valid @RequestBody BoletaCreateRequest request,
            Authentication authentication) {
        BoletaResponse creada = boletaService.crearBoleta(authentication.getName(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(creada);
    }

    @GetMapping("/mis-boletas")
    @PreAuthorize("hasAnyRole('CLIENTE', 'ADMIN')")
    @Operation(
        summary = "Listar las boletas del usuario autenticado (CLIENTE / ADMIN)",
        description = "Retorna el historial de compras perteneciente exclusivamente al usuario autenticado."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Historial de boletas recuperado exitosamente"),
        @ApiResponse(
            responseCode = "401",
            description = "No autenticado",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado para el rol actual",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        )
    })
    public ResponseEntity<List<BoletaResponse>> listarMisBoletas(Authentication authentication) {
        return ResponseEntity.ok(boletaService.listarPorUsuario(authentication.getName()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR')")
    @Operation(
        summary = "Listar todas las boletas del sistema (ADMIN / VENDEDOR)",
        description = "Permite a administradores y vendedores visualizar el listado completo de órdenes y boletas emitidas."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Listado global de boletas obtenido exitosamente"),
        @ApiResponse(
            responseCode = "401",
            description = "No autenticado",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado: CLIENTE no puede listar boletas globales",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        )
    })
    public ResponseEntity<List<BoletaResponse>> listarTodasLasBoletas() {
        return ResponseEntity.ok(boletaService.listarTodas());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VENDEDOR', 'CLIENTE')")
    @Operation(
        summary = "Obtener el detalle de una boleta por ID",
        description = "ADMIN y VENDEDOR pueden consultar cualquier boleta; CLIENTE solo puede consultar boletas propias (403 en caso contrario)."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Detalle de boleta obtenido exitosamente"),
        @ApiResponse(
            responseCode = "401",
            description = "No autenticado",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado: la boleta pertenece a otro cliente",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "404",
            description = "Boleta no encontrada",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        )
    })
    public ResponseEntity<BoletaResponse> obtenerBoletaPorId(
            @PathVariable Long id,
            Authentication authentication) {
        Rol rol = extraerRol(authentication);
        return ResponseEntity.ok(boletaService.obtenerPorId(id, authentication.getName(), rol));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Actualizar el estado de una boleta (Solo ADMIN)",
        description = "Permite cambiar el estado de la boleta (PAGADA, PENDIENTE, ANULADA). Si pasa a ANULADA, restaura el stock de los productos."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Estado de boleta actualizado exitosamente"),
        @ApiResponse(
            responseCode = "400",
            description = "Transición de estado inválida o datos mal formados",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "401",
            description = "No autenticado",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado: exclusivo para ADMIN",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "404",
            description = "Boleta no encontrada",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        )
    })
    public ResponseEntity<BoletaResponse> actualizarEstadoBoleta(
            @PathVariable Long id,
            @Valid @RequestBody BoletaUpdateRequest request) {
        return ResponseEntity.ok(boletaService.actualizarEstado(id, request.estado()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Eliminar una boleta (Solo ADMIN)",
        description = "Elimina una boleta del sistema restaurando previamente el stock si aún no estaba anulada."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Boleta eliminada exitosamente"),
        @ApiResponse(
            responseCode = "401",
            description = "No autenticado",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado: exclusivo para ADMIN",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        ),
        @ApiResponse(
            responseCode = "404",
            description = "Boleta no encontrada",
            content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
        )
    })
    public ResponseEntity<Void> eliminarBoleta(@PathVariable Long id) {
        boletaService.eliminarBoleta(id);
        return ResponseEntity.noContent().build();
    }

    private Rol extraerRol(Authentication authentication) {
        if (authentication == null || authentication.getAuthorities() == null) {
            throw new ForbiddenOperationException("No se pudo determinar el rol del usuario autenticado.");
        }
        return authentication.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .filter(auth -> auth != null && auth.startsWith("ROLE_"))
            .map(auth -> auth.substring("ROLE_".length()))
            .map(Rol::valueOf)
            .findFirst()
            .orElseThrow(() -> new ForbiddenOperationException("Rol de usuario no reconocido."));
    }
}
