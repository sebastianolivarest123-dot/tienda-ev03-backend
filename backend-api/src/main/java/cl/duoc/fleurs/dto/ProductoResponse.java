package cl.duoc.fleurs.dto;

import cl.duoc.fleurs.entity.Producto;

public record ProductoResponse(
        Long id,
        String nombre,
        String descripcion,
        Integer precio,
        Integer stock,
        String imagenUrl,
        boolean activo,
        Long categoriaId,
        String categoriaNombre
) {
    public static ProductoResponse fromEntity(Producto producto) {
        return new ProductoResponse(
            producto.getId(),
            producto.getNombre(),
            producto.getDescripcion(),
            producto.getPrecio(),
            producto.getStock(),
            producto.getImagenUrl(),
            producto.isActivo(),
            producto.getCategoria() != null ? producto.getCategoria().getId() : null,
            producto.getCategoria() != null ? producto.getCategoria().getNombre() : null
        );
    }
}
