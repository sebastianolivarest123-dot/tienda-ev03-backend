package cl.duoc.fleurs;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import cl.duoc.fleurs.config.DataSeeder;
import cl.duoc.fleurs.entity.Boleta;
import cl.duoc.fleurs.entity.Rol;
import cl.duoc.fleurs.entity.Usuario;
import cl.duoc.fleurs.repository.BoletaRepository;
import cl.duoc.fleurs.repository.CategoriaRepository;
import cl.duoc.fleurs.repository.DetalleBoletaRepository;
import cl.duoc.fleurs.repository.ProductoRepository;
import cl.duoc.fleurs.repository.UsuarioRepository;

@SpringBootTest
@ActiveProfiles("test")
class DataSeederIntegrationTest {

    @Autowired
    private DataSeeder dataSeeder;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private BoletaRepository boletaRepository;

    @Autowired
    private DetalleBoletaRepository detalleBoletaRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void seederLoadsInitialDataAndIsIdempotent() {
        assertThat(usuarioRepository.count()).isEqualTo(3);
        assertThat(categoriaRepository.count()).isEqualTo(3);
        assertThat(productoRepository.count()).isEqualTo(6);
        assertThat(boletaRepository.count()).isEqualTo(2);
        assertThat(detalleBoletaRepository.count()).isEqualTo(4);

        Usuario admin = usuarioRepository.findByEmail("admin@duocuc.cl").orElseThrow();
        assertThat(admin.getRol()).isEqualTo(Rol.ADMIN);
        assertThat(passwordEncoder.matches("Admin123!", admin.getPassword())).isTrue();

        Usuario vendedor = usuarioRepository.findByEmail("vendedor@duocuc.cl").orElseThrow();
        assertThat(vendedor.getRol()).isEqualTo(Rol.VENDEDOR);
        assertThat(passwordEncoder.matches("Vendedor123!", vendedor.getPassword())).isTrue();

        Usuario cliente = usuarioRepository.findByEmail("cliente@duocuc.cl").orElseThrow();
        assertThat(cliente.getRol()).isEqualTo(Rol.CLIENTE);
        assertThat(passwordEncoder.matches("Cliente123!", cliente.getPassword())).isTrue();

        Boleta bol1 = boletaRepository.findByNumeroBoleta("BOL-00001").orElseThrow();
        assertThat(bol1.getTotal()).isEqualTo(128000);
        assertThat(bol1.getDetalles()).hasSize(2);

        Boleta bol2 = boletaRepository.findByNumeroBoleta("BOL-00002").orElseThrow();
        assertThat(bol2.getTotal()).isEqualTo(97000);
        assertThat(bol2.getDetalles()).hasSize(2);

        // Segunda ejecución para validar idempotencia
        dataSeeder.run();
        assertThat(usuarioRepository.count()).isEqualTo(3);
        assertThat(categoriaRepository.count()).isEqualTo(3);
        assertThat(productoRepository.count()).isEqualTo(6);
        assertThat(boletaRepository.count()).isEqualTo(2);
        assertThat(detalleBoletaRepository.count()).isEqualTo(4);
    }
}
