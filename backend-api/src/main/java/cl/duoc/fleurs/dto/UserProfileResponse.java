package cl.duoc.fleurs.dto;

import cl.duoc.fleurs.entity.Rol;
import cl.duoc.fleurs.entity.Usuario;

public record UserProfileResponse(
        Long id,
        String nombre,
        String apellidoPaterno,
        String apellidoMaterno,
        String email,
        Rol rol
) {
    public static UserProfileResponse fromEntity(Usuario usuario) {
        return new UserProfileResponse(
            usuario.getId(),
            usuario.getNombre(),
            usuario.getApellidoPaterno(),
            usuario.getApellidoMaterno(),
            usuario.getEmail(),
            usuario.getRol()
        );
    }
}
