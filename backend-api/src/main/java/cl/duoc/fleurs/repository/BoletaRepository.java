package cl.duoc.fleurs.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import cl.duoc.fleurs.entity.Boleta;

@Repository
public interface BoletaRepository extends JpaRepository<Boleta, Long> {

    @EntityGraph(attributePaths = {"usuario", "detalles", "detalles.producto"})
    List<Boleta> findAllByOrderByFechaEmisionDesc();

    @EntityGraph(attributePaths = {"usuario", "detalles", "detalles.producto"})
    List<Boleta> findByUsuarioIdOrderByFechaEmisionDesc(Long usuarioId);

    @EntityGraph(attributePaths = {"usuario", "detalles", "detalles.producto"})
    Optional<Boleta> findWithDetallesById(Long id);

    @EntityGraph(attributePaths = {"usuario", "detalles", "detalles.producto"})
    Optional<Boleta> findByNumeroBoleta(String numeroBoleta);

    boolean existsByNumeroBoleta(String numeroBoleta);
}
