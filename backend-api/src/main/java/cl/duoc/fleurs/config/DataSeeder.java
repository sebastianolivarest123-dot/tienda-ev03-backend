package cl.duoc.fleurs.config;

import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import cl.duoc.fleurs.entity.Boleta;
import cl.duoc.fleurs.entity.Categoria;
import cl.duoc.fleurs.entity.DetalleBoleta;
import cl.duoc.fleurs.entity.EstadoBoleta;
import cl.duoc.fleurs.entity.Producto;
import cl.duoc.fleurs.entity.Rol;
import cl.duoc.fleurs.entity.Usuario;
import cl.duoc.fleurs.repository.BoletaRepository;
import cl.duoc.fleurs.repository.CategoriaRepository;
import cl.duoc.fleurs.repository.ProductoRepository;
import cl.duoc.fleurs.repository.UsuarioRepository;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UsuarioRepository usuarioRepository;
    private final CategoriaRepository categoriaRepository;
    private final ProductoRepository productoRepository;
    private final BoletaRepository boletaRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(
            UsuarioRepository usuarioRepository,
            CategoriaRepository categoriaRepository,
            ProductoRepository productoRepository,
            BoletaRepository boletaRepository,
            PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.categoriaRepository = categoriaRepository;
        this.productoRepository = productoRepository;
        this.boletaRepository = boletaRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        seedUsuarios();
        seedCategoriasYProductos();
        seedBoletasIniciales();
    }

    private void seedUsuarios() {
        crearUsuarioSiNoExiste(
            "Nicole",
            "Leon",
            "Admin",
            "admin@duocuc.cl",
            "Admin123!",
            Rol.ADMIN
        );
        crearUsuarioSiNoExiste(
            "Sebastián",
            "Olivares",
            "Ventas",
            "vendedor@duocuc.cl",
            "Vendedor123!",
            Rol.VENDEDOR
        );
        crearUsuarioSiNoExiste(
            "Camila",
            "Rojas",
            "Duoc",
            "cliente@duocuc.cl",
            "Cliente123!",
            Rol.CLIENTE
        );
    }

    private void crearUsuarioSiNoExiste(
            String nombre,
            String apellidoPaterno,
            String apellidoMaterno,
            String email,
            String rawPassword,
            Rol rol) {
        if (!usuarioRepository.existsByEmail(email)) {
            Usuario usuario = new Usuario(
                nombre,
                apellidoPaterno,
                apellidoMaterno,
                email,
                passwordEncoder.encode(rawPassword),
                rol,
                true
            );
            usuarioRepository.save(usuario);
            log.info("Usuario inicial creado: {} ({})", email, rol);
        }
    }

    private void seedCategoriasYProductos() {
        Categoria catRomanticos = obtenerOCrearCategoria(
            "Románticos y Aniversario",
            "Arreglos apasionados y delicados ideales para celebrar el amor y momentos inolvidables."
        );
        Categoria catClasicos = obtenerOCrearCategoria(
            "Clásicos y Ceremonia",
            "Composiciones elegantes en tonos puros pensadas para bodas, ceremonias y ocasiones solemnes."
        );
        Categoria catTemporada = obtenerOCrearCategoria(
            "Temporada y Autor",
            "Creaciones florales contemporáneas inspiradas en estaciones del año y diseño de autor."
        );

        if (productoRepository.count() == 0) {
            List<Producto> productos = List.of(
                new Producto(
                    "L'Étreinte Douce",
                    "Peonías rosadas, ranúnculos, astilbe y follaje de eucalipto cenizo.",
                    45000,
                    20,
                    "/imagenes/Arreglos/arreglo_cat_1.jpg",
                    true,
                    catRomanticos
                ),
                new Producto(
                    "Nuit à Paris",
                    "Rosas rojas de tallo largo, anémonas oscuras, toques de ilusión y laurel.",
                    52000,
                    15,
                    "/imagenes/Arreglos/arreglo_cat_2.jpg",
                    true,
                    catRomanticos
                ),
                new Producto(
                    "Jardin Secret",
                    "Hortensias blancas, lisianthus, delicadas rosas de té y hiedra fina.",
                    38000,
                    25,
                    "/imagenes/Arreglos/arreglo_cat_3.jpg",
                    true,
                    catClasicos
                ),
                new Producto(
                    "Amour Éternel",
                    "Lirios blancos, orquídeas phalaenopsis, rosas crema y ramas de ruscus.",
                    65000,
                    15,
                    "/imagenes/Arreglos/arreglo_cat_4.jpg",
                    true,
                    catClasicos
                ),
                new Producto(
                    "Brise Printanière",
                    "Tulipanes franceses, fresias amarillas, margaritas y follaje silvestre.",
                    32000,
                    22,
                    "/imagenes/Arreglos/arreglo_cat_5.jpg",
                    true,
                    catTemporada
                ),
                new Producto(
                    "Rêve de Minuit",
                    "Claveles burdeos, dalias majestuosas, rosas lavanda y eucalipto parvifolia.",
                    48000,
                    18,
                    "/imagenes/Arreglos/arreglo_cat_6.jpg",
                    true,
                    catTemporada
                )
            );
            productoRepository.saveAll(productos);
            log.info("Catálogo inicial cargado con {} productos.", productos.size());
        }
    }

    private Categoria obtenerOCrearCategoria(String nombre, String descripcion) {
        return categoriaRepository.findByNombre(nombre)
            .orElseGet(() -> {
                Categoria nueva = new Categoria(nombre, descripcion, true);
                Categoria guardada = categoriaRepository.save(nueva);
                log.info("Categoría inicial creada: {}", nombre);
                return guardada;
            });
    }

    private void seedBoletasIniciales() {
        if (boletaRepository.count() > 0) {
            return;
        }

        Usuario cliente = usuarioRepository.findByEmail("cliente@duocuc.cl").orElse(null);
        List<Producto> productos = productoRepository.findAll();
        if (cliente == null || productos.size() < 5) {
            return;
        }

        Producto prod1 = productos.get(0); // L'Étreinte Douce (45000)
        Producto prod3 = productos.get(2); // Jardin Secret (38000)
        Producto prod4 = productos.get(3); // Amour Éternel (65000)
        Producto prod5 = productos.get(4); // Brise Printanière (32000)

        // Boleta 1: 2 x 45.000 + 1 x 38.000 = 128.000 CLP
        DetalleBoleta det1A = new DetalleBoleta(prod1, 2, prod1.getPrecio(), prod1.getPrecio() * 2);
        DetalleBoleta det1B = new DetalleBoleta(prod3, 1, prod3.getPrecio(), prod3.getPrecio());
        int totalBoleta1 = det1A.getSubtotal() + det1B.getSubtotal();

        Boleta boleta1 = new Boleta(
            "BOL-00001",
            LocalDateTime.now().minusDays(3),
            totalBoleta1,
            EstadoBoleta.PAGADA,
            cliente
        );
        boleta1.addDetalle(det1A);
        boleta1.addDetalle(det1B);

        // Boleta 2: 1 x 65.000 + 1 x 32.000 = 97.000 CLP
        DetalleBoleta det2A = new DetalleBoleta(prod4, 1, prod4.getPrecio(), prod4.getPrecio());
        DetalleBoleta det2B = new DetalleBoleta(prod5, 1, prod5.getPrecio(), prod5.getPrecio());
        int totalBoleta2 = det2A.getSubtotal() + det2B.getSubtotal();

        Boleta boleta2 = new Boleta(
            "BOL-00002",
            LocalDateTime.now().minusDays(1),
            totalBoleta2,
            EstadoBoleta.PAGADA,
            cliente
        );
        boleta2.addDetalle(det2A);
        boleta2.addDetalle(det2B);

        boletaRepository.saveAll(List.of(boleta1, boleta2));
        log.info("Carga inicial de 2 boletas de ejemplo completada.");
    }
}
