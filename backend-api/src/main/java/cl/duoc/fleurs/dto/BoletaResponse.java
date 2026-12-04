package cl.duoc.fleurs.dto;

import java.time.LocalDateTime;
import java.util.List;

import cl.duoc.fleurs.entity.Boleta;
import cl.duoc.fleurs.entity.EstadoBoleta;
import cl.duoc.fleurs.entity.Usuario;

public record BoletaResponse(
        Long id,
        String numeroBoleta,
        LocalDateTime fechaEmision,
        Integer total,
        EstadoBoleta estado,
        Long usuarioId,
        String clienteNombreCompleto,
        String clienteEmail,
        List<DetalleBoletaResponse> detalles
) {
    public static BoletaResponse fromEntity(Boleta boleta) {
        Usuario u = boleta.getUsuario();
        String nombreCompleto = null;
        if (u != null) {
            StringBuilder sb = new StringBuilder();
            if (u.getNombre() != null) sb.append(u.getNombre());
            if (u.getApellidoPaterno() != null && !u.getApellidoPaterno().isBlank()) {
                sb.append(" ").append(u.getApellidoPaterno());
            }
            if (u.getApellidoMaterno() != null && !u.getApellidoMaterno().isBlank()) {
                sb.append(" ").append(u.getApellidoMaterno());
            }
            nombreCompleto = sb.toString().trim();
        }

        List<DetalleBoletaResponse> items = boleta.getDetalles() == null
            ? List.of()
            : boleta.getDetalles().stream().map(DetalleBoletaResponse::fromEntity).toList();

        return new BoletaResponse(
            boleta.getId(),
            boleta.getNumeroBoleta(),
            boleta.getFechaEmision(),
            boleta.getTotal(),
            boleta.getEstado(),
            u != null ? u.getId() : null,
            nombreCompleto,
            u != null ? u.getEmail() : null,
            items
        );
    }
}
