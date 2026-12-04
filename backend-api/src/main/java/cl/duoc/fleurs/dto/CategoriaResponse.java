package cl.duoc.fleurs.dto;

import cl.duoc.fleurs.entity.Categoria;

public record CategoriaResponse(
        Long id,
        String nombre,
        String descripcion,
        boolean activo
) {
    public static CategoriaResponse fromEntity(Categoria categoria) {
        return new CategoriaResponse(
            categoria.getId(),
            categoria.getNombre(),
            categoria.getDescripcion(),
            categoria.isActivo()
        );
    }
}
