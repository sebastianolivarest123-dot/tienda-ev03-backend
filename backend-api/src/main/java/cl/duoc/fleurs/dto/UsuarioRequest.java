package cl.duoc.fleurs.dto;

import cl.duoc.fleurs.entity.Rol;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UsuarioRequest(
        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 100, message = "El nombre no puede superar los 100 caracteres.")
        String nombre,

        @NotBlank(message = "El apellido paterno es obligatorio.")
        @Size(max = 100, message = "El apellido paterno no puede superar los 100 caracteres.")
        String apellidoPaterno,

        @Size(max = 100, message = "El apellido materno no puede superar los 100 caracteres.")
        String apellidoMaterno,

        @NotBlank(message = "El correo electrónico es obligatorio.")
        @Email(message = "El formato del correo electrónico no es válido.")
        @Size(max = 150, message = "El correo electrónico no puede superar los 150 caracteres.")
        String email,

        @NotBlank(message = "La contraseña es obligatoria.")
        @Size(min = 6, max = 100, message = "La contraseña debe tener entre 6 y 100 caracteres.")
        String password,

        @NotNull(message = "El rol es obligatorio.")
        Rol rol,

        Boolean activo
) {
}
