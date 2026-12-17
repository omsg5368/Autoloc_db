package fr.ece.autoloc;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void unauthenticatedRequestReturnsUnauthorizedAndSecurityHeaders() throws Exception {
        mockMvc.perform(get("/api/vehicules"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
    }

    @Test
    @WithMockUser(username = "agent", roles = "AGENT")
    void agentCanReadVehiculesButCannotCreate() throws Exception {
        mockMvc.perform(get("/api/vehicules"))
                .andExpect(status().isOk());

        String payload = """
                {
                  "immatriculation": "SEC-001-AA",
                  "marque": "Renault",
                  "modele": "Megane",
                  "categorie": "BERLINE",
                  "tarifJournalier": 55.00,
                  "statut": "DISPONIBLE"
                }
                """;

        mockMvc.perform(post("/api/vehicules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "manager", roles = "MANAGER")
    void managerCanCreateValidVehiculeAndRejectsInvalidPayload() throws Exception {
        String validPayload = """
                {
                  "immatriculation": "SEC-002-BB",
                  "marque": "Peugeot",
                  "modele": "308",
                  "categorie": "BERLINE",
                  "tarifJournalier": 60.00,
                  "statut": "DISPONIBLE"
                }
                """;

        mockMvc.perform(post("/api/vehicules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPayload))
                .andExpect(status().isCreated());

        String invalidPayload = """
                {
                  "immatriculation": "",
                  "marque": "Peugeot",
                  "modele": "308",
                  "categorie": "BERLINE",
                  "tarifJournalier": -5.00,
                  "statut": "DISPONIBLE"
                }
                """;

        mockMvc.perform(post("/api/vehicules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest());
    }

    @Test
    void passwordEncoderUsesBcrypt() {
        String raw = "S3cure!Sample#Pass";
        String encoded = passwordEncoder.encode(raw);
        assertThat(encoded).startsWith("$2");
        assertThat(passwordEncoder.matches(raw, encoded)).isTrue();
    }

    @Test
    void anonymousUserOnlyAccessesPublicAndMonitoringEndpoints() throws Exception {
        mockMvc.perform(get("/api/public/ping"))
                .andExpect(status().isOk())
                .andExpect(content().string("Public endpoint is reachable"));

        mockMvc.perform(get("/api/hello"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/admin/report"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "student", roles = "USER")
    void userRoleAccessesHelloButReceivesForbiddenOnAdminReport() throws Exception {
        mockMvc.perform(get("/api/public/ping"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/hello"))
                .andExpect(status().isOk())
                .andExpect(content().string("Hello, authenticated user"));

        mockMvc.perform(get("/api/admin/report"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminRoleAccessesAllDemoEndpoints() throws Exception {
        mockMvc.perform(get("/api/public/ping"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/hello"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/report"))
                .andExpect(status().isOk())
                .andExpect(content().string("Confidential admin report"));
    }
}
