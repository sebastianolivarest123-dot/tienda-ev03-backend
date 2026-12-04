package cl.duoc.fleurs.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

public record BoletaCreateRequest(
        @NotEmpty(message = "La boleta debe contener al menos un artículo.")
        @Valid
        List<DetalleBoletaItemRequest> items
) {
}
