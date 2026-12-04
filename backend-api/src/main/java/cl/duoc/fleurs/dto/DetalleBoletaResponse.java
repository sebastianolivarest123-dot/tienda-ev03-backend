package cl.duoc.fleurs.dto;

import cl.duoc.fleurs.entity.DetalleBoleta;

public record DetalleBoletaResponse(
        Long id,
        Long productoId,
        String productoNombre,
        String productoImagenUrl,
        Integer cantidad,
        Integer precioUnitario,
        Integer subtotal
) {
    public static DetalleBoletaResponse fromEntity(DetalleBoleta detalle) {
        return new DetalleBoletaResponse(
            detalle.getId(),
            detalle.getProducto() != null ? detalle.getProducto().getId() : null,
            detalle.getProducto() != null ? detalle.getProducto().getNombre() : null,
            detalle.getProducto() != null ? detalle.getProducto().getImagenUrl() : null,
            detalle.getCantidad(),
            detalle.getPrecioUnitario(),
            detalle.getSubtotal()
        );
    }
}
