package cl.duoc.fleurs.service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.duoc.fleurs.dto.BoletaCreateRequest;
import cl.duoc.fleurs.dto.BoletaResponse;
import cl.duoc.fleurs.dto.DetalleBoletaItemRequest;
import cl.duoc.fleurs.entity.Boleta;
import cl.duoc.fleurs.entity.DetalleBoleta;
import cl.duoc.fleurs.entity.EstadoBoleta;
import cl.duoc.fleurs.entity.Producto;
import cl.duoc.fleurs.entity.Rol;
import cl.duoc.fleurs.entity.Usuario;
import cl.duoc.fleurs.exception.BusinessException;
import cl.duoc.fleurs.exception.ForbiddenOperationException;
import cl.duoc.fleurs.exception.ResourceNotFoundException;
import cl.duoc.fleurs.repository.BoletaRepository;
import cl.duoc.fleurs.repository.ProductoRepository;
import cl.duoc.fleurs.repository.UsuarioRepository;

@Service
public class BoletaService {

    private final BoletaRepository boletaRepository;
    private final ProductoRepository productoRepository;
    private final UsuarioRepository usuarioRepository;

    public BoletaService(
            BoletaRepository boletaRepository,
            ProductoRepository productoRepository,
            UsuarioRepository usuarioRepository) {
        this.boletaRepository = boletaRepository;
        this.productoRepository = productoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional
    public BoletaResponse crearBoleta(String emailUsuario, BoletaCreateRequest request) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            throw new BusinessException("La boleta debe contener al menos un producto.");
        }

        Usuario comprador = usuarioRepository.findByEmail(normalizeEmail(emailUsuario))
            .orElseThrow(() -> new ResourceNotFoundException("Usuario comprador no encontrado: " + emailUsuario));

        if (!comprador.isActivo()) {
            throw new BusinessException("La cuenta del usuario no se encuentra activa para realizar compras.");
        }

        // Consolidar cantidades por productoId para evitar eludir validación de stock con líneas repetidas
        Map<Long, Integer> cantidadesPorProducto = new LinkedHashMap<>();
        for (DetalleBoletaItemRequest item : request.items()) {
            if (item.productoId() == null || item.cantidad() == null || item.cantidad() < 1) {
                throw new BusinessException("Cada línea de boleta requiere productoId válido y cantidad >= 1.");
            }
            cantidadesPorProducto.merge(item.productoId(), item.cantidad(), Integer::sum);
        }

        Boleta boleta = new Boleta();
        boleta.setNumeroBoleta(generarNumeroBoletaCorrelativo());
        boleta.setFechaEmision(LocalDateTime.now());
        boleta.setEstado(EstadoBoleta.PAGADA);
        boleta.setUsuario(comprador);

        int totalCalculado = 0;

        for (Map.Entry<Long, Integer> entry : cantidadesPorProducto.entrySet()) {
            Long productoId = entry.getKey();
            Integer cantidad = entry.getValue();

            Producto producto = productoRepository.findById(productoId)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con id: " + productoId));

            if (!producto.isActivo()) {
                throw new BusinessException(
                    "El producto '" + producto.getNombre() + "' no se encuentra disponible para la venta."
                );
            }
            if (producto.getStock() < cantidad) {
                throw new BusinessException(
                    "Stock insuficiente para '" + producto.getNombre()
                        + "'. Solicitado: " + cantidad + ", disponible: " + producto.getStock() + "."
                );
            }

            // Descuento real de inventario
            producto.setStock(producto.getStock() - cantidad);
            productoRepository.save(producto);

            // Precio siempre obtenido desde la base de datos
            int precioUnitario = producto.getPrecio();
            int subtotal = precioUnitario * cantidad;
            totalCalculado += subtotal;

            DetalleBoleta detalle = new DetalleBoleta(producto, cantidad, precioUnitario, subtotal);
            boleta.addDetalle(detalle);
        }

        boleta.setTotal(totalCalculado);
        Boleta guardada = boletaRepository.save(boleta);
        return BoletaResponse.fromEntity(guardada);
    }

    @Transactional(readOnly = true)
    public List<BoletaResponse> listarTodas() {
        return boletaRepository.findAllByOrderByFechaEmisionDesc().stream()
            .map(BoletaResponse::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<BoletaResponse> listarPorUsuario(String emailUsuario) {
        Usuario usuario = usuarioRepository.findByEmail(normalizeEmail(emailUsuario))
            .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + emailUsuario));

        return boletaRepository.findByUsuarioIdOrderByFechaEmisionDesc(usuario.getId()).stream()
            .map(BoletaResponse::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public BoletaResponse obtenerPorId(Long id, String emailUsuario, Rol rol) {
        Boleta boleta = boletaRepository.findWithDetallesById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Boleta no encontrada con id: " + id));

        if (rol == Rol.CLIENTE) {
            String ownerEmail = boleta.getUsuario() != null ? boleta.getUsuario().getEmail() : "";
            if (!ownerEmail.equalsIgnoreCase(normalizeEmail(emailUsuario))) {
                throw new ForbiddenOperationException(
                    "No tienes permisos para consultar una boleta que pertenece a otro cliente."
                );
            }
        }

        return BoletaResponse.fromEntity(boleta);
    }

    @Transactional
    public BoletaResponse actualizarEstado(Long id, EstadoBoleta nuevoEstado) {
        if (nuevoEstado == null) {
            throw new BusinessException("Debe especificar un estado válido para la boleta.");
        }

        Boleta boleta = boletaRepository.findWithDetallesById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Boleta no encontrada con id: " + id));

        EstadoBoleta estadoAnterior = boleta.getEstado();
        if (estadoAnterior == EstadoBoleta.ANULADA && nuevoEstado != EstadoBoleta.ANULADA) {
            throw new BusinessException("No se puede cambiar el estado de una boleta que ya fue ANULADA.");
        }

        if (estadoAnterior != EstadoBoleta.ANULADA && nuevoEstado == EstadoBoleta.ANULADA) {
            restaurarStockDetalles(boleta);
        }

        boleta.setEstado(nuevoEstado);
        return BoletaResponse.fromEntity(boletaRepository.save(boleta));
    }

    @Transactional
    public void eliminarBoleta(Long id) {
        Boleta boleta = boletaRepository.findWithDetallesById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Boleta no encontrada con id: " + id));

        if (boleta.getEstado() != EstadoBoleta.ANULADA) {
            restaurarStockDetalles(boleta);
        }

        boletaRepository.delete(boleta);
    }

    private void restaurarStockDetalles(Boleta boleta) {
        for (DetalleBoleta detalle : boleta.getDetalles()) {
            Producto producto = detalle.getProducto();
            if (producto != null) {
                producto.setStock(producto.getStock() + detalle.getCantidad());
                productoRepository.save(producto);
            }
        }
    }

    private String generarNumeroBoletaCorrelativo() {
        long secuencia = boletaRepository.count() + 1;
        String candidato = String.format("BOL-%05d", secuencia);
        while (boletaRepository.existsByNumeroBoleta(candidato)) {
            secuencia++;
            candidato = String.format("BOL-%05d", secuencia);
        }
        return candidato;
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}
