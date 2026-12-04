package cl.duoc.fleurs;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import cl.duoc.fleurs.dto.LoginRequest;
import cl.duoc.fleurs.dto.RefreshTokenRequest;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void loginFlowRefreshAndMeProtectionWorkProperly() throws Exception {
        // 1. /me sin token debe devolver 401 JSON
        mockMvc.perform(get("/api/v1/auth/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));

        // 2. Login con contraseña incorrecta debe devolver 401 JSON
        String badLoginJson = objectMapper.writeValueAsString(
            new LoginRequest("admin@duocuc.cl", "ClaveIncorrecta999")
        );
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(badLoginJson))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));

        // 3. Login exitoso para ADMIN, VENDEDOR y CLIENTE
        JsonNode adminAuth = performLogin("admin@duocuc.cl", "Admin123!", "ADMIN");
        performLogin("vendedor@duocuc.cl", "Vendedor123!", "VENDEDOR");
        performLogin("cliente@duocuc.cl", "Cliente123!", "CLIENTE");

        String accessToken = adminAuth.get("accessToken").asText();
        String refreshToken = adminAuth.get("refreshToken").asText();

        // 4. /me con Bearer accessToken devuelve 200 y el perfil
        mockMvc.perform(get("/api/v1/auth/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("admin@duocuc.cl"))
            .andExpect(jsonPath("$.rol").value("ADMIN"));

        // 5. No se puede usar un refreshToken como Bearer accessToken en /me (401)
        mockMvc.perform(get("/api/v1/auth/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshToken))
            .andExpect(status().isUnauthorized());

        // 6. No se puede usar un accessToken en /refresh (401)
        String invalidRefreshBody = objectMapper.writeValueAsString(new RefreshTokenRequest(accessToken));
        mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidRefreshBody))
            .andExpect(status().isUnauthorized());

        // 7. /refresh con refreshToken válido devuelve 200 y nuevos tokens funcionales
        String validRefreshBody = objectMapper.writeValueAsString(new RefreshTokenRequest(refreshToken));
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validRefreshBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.usuario.rol").value("ADMIN"))
            .andReturn();

        String newAccessToken = objectMapper.readTree(refreshResult.getResponse().getContentAsString())
            .get("accessToken").asText();

        mockMvc.perform(get("/api/v1/auth/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + newAccessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("admin@duocuc.cl"));
    }

    private JsonNode performLogin(String email, String password, String expectedRol) throws Exception {
        String body = objectMapper.writeValueAsString(new LoginRequest(email, password));
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andExpect(jsonPath("$.usuario.email").value(email))
            .andExpect(jsonPath("$.usuario.rol").value(expectedRol))
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
