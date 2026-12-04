package cl.duoc.fleurs.dto;

import java.time.LocalDateTime;

import cl.duoc.fleurs.entity.Rol;
import cl.duoc.fleurs.entity.Usuario;

public record UsuarioResponse(
        Long id,
        String nombre,
        String apellidoPaterno,
        String apellidoMaterno,
        String email,
        Rol rol,
        boolean activo,
        LocalDateTime fechaCreacion
) {
    public static UsuarioResponse fromEntity(Usuario usuario) {
        return new UsuarioResponse(
            usuario.getId(),
            usuario.getNombre(),
            usuario.getApellidoPaterno(),
            usuario.getApellidoMaterno(),
            usuario.getEmail(),
            usuario.getRol(),
            usuario.isActivo(),
            usuario.getFechaCreacion()
        );
    }
}
