package cl.duoc.fleurs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import cl.duoc.fleurs.dto.BoletaCreateRequest;
import cl.duoc.fleurs.dto.BoletaUpdateRequest;
import cl.duoc.fleurs.dto.CategoriaRequest;
import cl.duoc.fleurs.dto.DetalleBoletaItemRequest;
import cl.duoc.fleurs.dto.LoginRequest;
import cl.duoc.fleurs.dto.ProductoRequest;
import cl.duoc.fleurs.dto.RegisterRequest;
import cl.duoc.fleurs.dto.UsuarioRequest;
import cl.duoc.fleurs.dto.UsuarioUpdateRequest;
import cl.duoc.fleurs.entity.Boleta;
import cl.duoc.fleurs.entity.Categoria;
import cl.duoc.fleurs.entity.EstadoBoleta;
import cl.duoc.fleurs.entity.Producto;
import cl.duoc.fleurs.entity.Rol;
import cl.duoc.fleurs.entity.Usuario;
import cl.duoc.fleurs.repository.BoletaRepository;
import cl.duoc.fleurs.repository.CategoriaRepository;
import cl.duoc.fleurs.repository.ProductoRepository;
import cl.duoc.fleurs.repository.UsuarioRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RoleAccessAndCrudIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private BoletaRepository boletaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Test
    void endpointsPublicosYSwaggerAccesiblesSinTokenYRutasProtegidasRetornan401() throws Exception {
        Categoria primeraCat = categoriaRepository.findAll().get(0);
        Producto primerProd = productoRepository.findAll().get(0);

        // Swagger UI y OpenAPI JSON sin token -> 200 OK
        mockMvc.perform(get("/swagger-ui/index.html"))
            .andExpect(status().isOk());

        MvcResult openApiResult = mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.info.title").value("API Tienda Online - Les fleurs de Nicole"))
            .andExpect(jsonPath("$.info.version").value("1.0.0"))
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
            .andReturn();

        JsonNode paths = objectMapper.readTree(openApiResult.getResponse().getContentAsString()).get("paths");
        assertThat(paths.has("/api/v1/auth/login")).isTrue();
        assertThat(paths.has("/api/v1/categorias")).isTrue();
        assertThat(paths.has("/api/v1/productos")).isTrue();
        assertThat(paths.has("/api/v1/usuarios")).isTrue();
        assertThat(paths.has("/api/v1/boletas")).isTrue();

        // Catálogo público sin token -> 200 OK
        mockMvc.perform(get("/api/v1/categorias"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3));

        mockMvc.perform(get("/api/v1/categorias/" + primeraCat.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nombre").value(primeraCat.getNombre()));

        mockMvc.perform(get("/api/v1/productos"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(6));

        mockMvc.perform(get("/api/v1/productos").param("categoriaId", primeraCat.getId().toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/v1/productos/" + primerProd.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nombre").value(primerProd.getNombre()));

        // Rutas protegidas sin token -> 401 Unauthorized
        mockMvc.perform(get("/api/v1/usuarios")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/boletas")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/boletas/mis-boletas")).andExpect(status().isUnauthorized());

        String catJson = objectMapper.writeValueAsString(new CategoriaRequest("Nueva", "Desc", true));
        mockMvc.perform(post("/api/v1/categorias")
                .contentType(MediaType.APPLICATION_JSON)
                .content(catJson))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void rolVendedorSoloPuedeVerProductosYBoletasYRecibe403EnElResto() throws Exception {
        String vendedorToken = obtenerAccessToken("vendedor@duocuc.cl", "Vendedor123!");
        Categoria cat = categoriaRepository.findAll().get(0);
        Producto prod = productoRepository.findAll().get(0);
        Boleta boleta = boletaRepository.findAll().get(0);
        Usuario admin = usuarioRepository.findByEmail("admin@duocuc.cl").orElseThrow();

        // VENDEDOR puede leer productos y boletas (lista y detalle) -> 200 OK
        mockMvc.perform(get("/api/v1/productos")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/productos/" + prod.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/boletas")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/v1/boletas/" + boleta.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.numeroBoleta").value(boleta.getNumeroBoleta()));

        // VENDEDOR bloqueado en /api/v1/usuarios -> 403 Forbidden
        mockMvc.perform(get("/api/v1/usuarios")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/usuarios/" + admin.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken))
            .andExpect(status().isForbidden());

        String nuevoUsuarioJson = objectMapper.writeValueAsString(
            new UsuarioRequest("Test", "User", null, "test.vend@duocuc.cl", "Clave123!", Rol.CLIENTE, true)
        );
        mockMvc.perform(post("/api/v1/usuarios")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(nuevoUsuarioJson))
            .andExpect(status().isForbidden());

        // VENDEDOR bloqueado en escritura de productos -> 403 Forbidden
        String prodJson = objectMapper.writeValueAsString(
            new ProductoRequest("Ramo Test", "Descripción", 30000, 10, "/img.jpg", true, cat.getId())
        );
        mockMvc.perform(post("/api/v1/productos")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(prodJson))
            .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/productos/" + prod.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(prodJson))
            .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/productos/" + prod.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken))
            .andExpect(status().isForbidden());

        // VENDEDOR bloqueado en escritura de categorías -> 403 Forbidden
        String catJson = objectMapper.writeValueAsString(new CategoriaRequest("Cat Prohibida", "Desc", true));
        mockMvc.perform(post("/api/v1/categorias")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(catJson))
            .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/categorias/" + cat.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(catJson))
            .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/categorias/" + cat.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken))
            .andExpect(status().isForbidden());

        // VENDEDOR bloqueado en POST/PUT/DELETE de boletas y en /mis-boletas -> 403 Forbidden
        String compraJson = objectMapper.writeValueAsString(
            new BoletaCreateRequest(List.of(new DetalleBoletaItemRequest(prod.getId(), 1)))
        );
        mockMvc.perform(post("/api/v1/boletas")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(compraJson))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/boletas/mis-boletas")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken))
            .andExpect(status().isForbidden());

        String estadoJson = objectMapper.writeValueAsString(new BoletaUpdateRequest(EstadoBoleta.ANULADA));
        mockMvc.perform(put("/api/v1/boletas/" + boleta.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(estadoJson))
            .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/boletas/" + boleta.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + vendedorToken))
            .andExpect(status().isForbidden());
    }

    @Test
    void rolClientePuedeComprarYVerSusBoletasPeroRecibe403EnBoletasAjenasYAdministracion() throws Exception {
        String cliente1Token = obtenerAccessToken("cliente@duocuc.cl", "Cliente123!");
        Producto prod = productoRepository.findAll().get(0);
        int stockInicial = prod.getStock();

        // CLIENTE crea una compra -> 201 Created y descuenta stock
        String compraJson = objectMapper.writeValueAsString(
            new BoletaCreateRequest(List.of(new DetalleBoletaItemRequest(prod.getId(), 2)))
        );
        MvcResult creadaRes = mockMvc.perform(post("/api/v1/boletas")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + cliente1Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(compraJson))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.total").value(prod.getPrecio() * 2))
            .andExpect(jsonPath("$.clienteEmail").value("cliente@duocuc.cl"))
            .andReturn();

        Long boletaCliente1Id = objectMapper.readTree(creadaRes.getResponse().getContentAsString()).get("id").asLong();
        assertThat(productoRepository.findById(prod.getId()).orElseThrow().getStock()).isEqualTo(stockInicial - 2);

        // CLIENTE consulta sus propias boletas y el detalle de su boleta -> 200 OK
        mockMvc.perform(get("/api/v1/boletas/mis-boletas")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + cliente1Token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3));

        mockMvc.perform(get("/api/v1/boletas/" + boletaCliente1Id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + cliente1Token))
            .andExpect(status().isOk());

        // CLIENTE NO puede listar todas las boletas del sistema ni acceder a usuarios -> 403
        mockMvc.perform(get("/api/v1/boletas")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + cliente1Token))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/usuarios")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + cliente1Token))
            .andExpect(status().isForbidden());

        // Registrar un segundo CLIENTE y comprobar que recibe 403 al consultar boleta de cliente@duocuc.cl
        String regJson = objectMapper.writeValueAsString(
            new RegisterRequest("Pedro", "Soto", "Luna", "pedro.cliente@duocuc.cl", "Pedro123!")
        );
        MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(regJson))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.usuario.rol").value("CLIENTE"))
            .andReturn();

        String cliente2Token = objectMapper.readTree(regRes.getResponse().getContentAsString())
            .get("accessToken").asText();

        mockMvc.perform(get("/api/v1/boletas/" + boletaCliente1Id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + cliente2Token))
            .andExpect(status().isForbidden());
    }

    @Test
    void rolAdminTieneAccesoCrudCompletoEnCategoriasProductosUsuariosYBoletas() throws Exception {
        String adminToken = obtenerAccessToken("admin@duocuc.cl", "Admin123!");

        // 1. CRUD Categorías
        String crearCatJson = objectMapper.writeValueAsString(
            new CategoriaRequest("Orquídeas de Colección", "Selección exótica", true)
        );
        MvcResult catRes = mockMvc.perform(post("/api/v1/categorias")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(crearCatJson))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.nombre").value("Orquídeas de Colección"))
            .andReturn();
        Long nuevaCatId = objectMapper.readTree(catRes.getResponse().getContentAsString()).get("id").asLong();

        String updateCatJson = objectMapper.writeValueAsString(
            new CategoriaRequest("Orquídeas Imperiales", "Actualizada", true)
        );
        mockMvc.perform(put("/api/v1/categorias/" + nuevaCatId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateCatJson))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nombre").value("Orquídeas Imperiales"));

        // Intentar borrar una categoría existente con productos devuelve 409 Conflict
        Categoria catConProductos = categoriaRepository.findByNombre("Románticos y Aniversario").orElseThrow();
        mockMvc.perform(delete("/api/v1/categorias/" + catConProductos.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
            .andExpect(status().isConflict());

        // 2. CRUD Productos sobre la nueva categoría
        String crearProdJson = objectMapper.writeValueAsString(
            new ProductoRequest("Phalaenopsis Royale", "Orquídea doble vara", 58000, 12, "/img/orq.jpg", true, nuevaCatId)
        );
        MvcResult prodRes = mockMvc.perform(post("/api/v1/productos")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(crearProdJson))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.precio").value(58000))
            .andReturn();
        Long nuevoProdId = objectMapper.readTree(prodRes.getResponse().getContentAsString()).get("id").asLong();

        String updateProdJson = objectMapper.writeValueAsString(
            new ProductoRequest("Phalaenopsis Royale Gold", "Orquídea triple vara", 64000, 9, "/img/orq2.jpg", true, nuevaCatId)
        );
        mockMvc.perform(put("/api/v1/productos/" + nuevoProdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateProdJson))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.precio").value(64000));

        // Eliminar producto y luego la categoría libre -> 204 No Content
        mockMvc.perform(delete("/api/v1/productos/" + nuevoProdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
            .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/v1/categorias/" + nuevaCatId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
            .andExpect(status().isNoContent());

        // 3. CRUD Usuarios y protección contra auto-eliminación
        mockMvc.perform(get("/api/v1/usuarios")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3));

        String crearUserJson = objectMapper.writeValueAsString(
            new UsuarioRequest("Lucía", "Vega", "Mora", "lucia.vendedor@duocuc.cl", "Lucia123!", Rol.VENDEDOR, true)
        );
        MvcResult userRes = mockMvc.perform(post("/api/v1/usuarios")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(crearUserJson))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.rol").value("VENDEDOR"))
            .andReturn();
        Long nuevoUserId = objectMapper.readTree(userRes.getResponse().getContentAsString()).get("id").asLong();

        String updateUserJson = objectMapper.writeValueAsString(
            new UsuarioUpdateRequest("Lucía Fernanda", "Vega", "Mora", "lucia.vendedor@duocuc.cl", null, Rol.ADMIN, true)
        );
        mockMvc.perform(put("/api/v1/usuarios/" + nuevoUserId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateUserJson))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.rol").value("ADMIN"));

        Usuario adminActual = usuarioRepository.findByEmail("admin@duocuc.cl").orElseThrow();
        mockMvc.perform(delete("/api/v1/usuarios/" + adminActual.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
            .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/api/v1/usuarios/" + nuevoUserId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
            .andExpect(status().isNoContent());

        // 4. Anulación y eliminación de boleta por ADMIN
        Boleta boleta = boletaRepository.findByNumeroBoleta("BOL-00001").orElseThrow();
        String anularJson = objectMapper.writeValueAsString(new BoletaUpdateRequest(EstadoBoleta.ANULADA));
        mockMvc.perform(put("/api/v1/boletas/" + boleta.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(anularJson))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.estado").value("ANULADA"));

        mockMvc.perform(delete("/api/v1/boletas/" + boleta.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
            .andExpect(status().isNoContent());
    }

    private String obtenerAccessToken(String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(new LoginRequest(email, password));
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("accessToken").asText();
    }
}
