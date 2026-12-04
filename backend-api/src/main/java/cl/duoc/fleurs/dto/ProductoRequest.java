package cl.duoc.fleurs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record ProductoRequest(
        @NotBlank(message = "El nombre del producto es obligatorio.")
        @Size(max = 150, message = "El nombre no puede superar los 150 caracteres.")
        String nombre,

        @NotBlank(message = "La descripción floral es obligatoria.")
        @Size(max = 500, message = "La descripción no puede superar los 500 caracteres.")
        String descripcion,

        @NotNull(message = "El precio es obligatorio.")
        @Positive(message = "El precio debe ser mayor a 0.")
        Integer precio,

        @NotNull(message = "El stock es obligatorio.")
        @PositiveOrZero(message = "El stock no puede ser negativo.")
        Integer stock,

        @NotBlank(message = "La ruta o URL de imagen es obligatoria.")
        @Size(max = 255, message = "La URL de imagen no puede superar los 255 caracteres.")
        String imagenUrl,

        Boolean activo,

        @NotNull(message = "El identificador de categoría es obligatorio.")
        Long categoriaId
) {
}
