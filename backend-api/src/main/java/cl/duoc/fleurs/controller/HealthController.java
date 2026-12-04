package cl.duoc.fleurs.controller;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Salud del Servicio", description = "Verificación rápida de disponibilidad del microservicio backend-api.")
public class HealthController {

    private final String serviceName;

    public HealthController(@Value("${spring.application.name:backend-api}") String serviceName) {
        this.serviceName = serviceName;
    }

    @GetMapping("/health")
    @Operation(
        summary = "Consultar estado del servicio",
        description = "Endpoint público que confirma que el servicio REST se encuentra operativo."
    )
    @ApiResponse(responseCode = "200", description = "Servicio operativo")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "OK");
        body.put("service", serviceName);
        body.put("timestamp", Instant.now().toString());
        return ResponseEntity.ok(body);
    }
}
