package cl.duoc.fleurs.dto;

import cl.duoc.fleurs.entity.EstadoBoleta;
import jakarta.validation.constraints.NotNull;

public record BoletaUpdateRequest(
        @NotNull(message = "El estado de la boleta es obligatorio.")
        EstadoBoleta estado
) {
}
