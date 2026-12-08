package fr.ynov.capteurs;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import java.util.Map;
import java.util.List;
import java.time.Instant;
import static org.mockito.Mockito.when;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:test;DB_CLOSE_DELAY=-1", "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=", "spring.jpa.hibernate.ddl-auto=create-drop"})
@AutoConfigureMockMvc
@Transactional
class CapteursApiTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockitoBean JwtDecoder decoder;
    private static final String SITE = "{\"nom\":\"Campus\",\"ville\":\"Paris\"}";
    private static final String CAPTEUR = "{\"nom\":\"Salle 1\",\"type\":\"temperature\",\"actif\":true}";
    private JwtRequestPostProcessor user(String sub) { return jwt().jwt(j -> j.subject(sub)); }
    private JwtRequestPostProcessor admin(String sub) { return jwt().jwt(j -> j.subject(sub)).authorities(new SimpleGrantedAuthority("ROLE_ADMIN")); }
    private long id(MvcResult r) throws Exception { return json.readTree(r.getResponse().getContentAsString()).get("id").asLong(); }
    private long creerSite(String owner) throws Exception {
        return id(mvc.perform(post("/api/sites").with(user(owner)).contentType(MediaType.APPLICATION_JSON).content(SITE)).andExpect(status().isCreated()).andExpect(header().exists("Location")).andReturn());
    }
    private MvcResult creerCapteur(String owner, long site) throws Exception {
        return mvc.perform(post("/api/sites/{site}/sensors", site).with(user(owner)).contentType(MediaType.APPLICATION_JSON).content(CAPTEUR))
                .andExpect(status().isCreated()).andExpect(header().exists("Location")).andExpect(header().exists("ETag")).andReturn();
    }
    @Test void authentificationEtValidation() throws Exception {
        mvc.perform(get("/api/sites")).andExpect(status().isUnauthorized()).andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mvc.perform(post("/api/sites").with(user("alice")).contentType(MediaType.APPLICATION_JSON).content("{\"nom\":\"\",\"ville\":\"Paris\"}"))
                .andExpect(status().isBadRequest()).andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mvc.perform(post("/api/sites").with(user("alice")).contentType(MediaType.APPLICATION_JSON).content("{\"nom\":\"X\",\"ville\":\"Paris\",\"proprietaire\":\"bob\"}"))
                .andExpect(status().isBadRequest());
    }
    @Test void isolationDesSitesEtCapteurs() throws Exception {
        long site = creerSite("alice"); long sensor = id(creerCapteur("alice", site));
        mvc.perform(get("/api/sites").with(user("bob"))).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/api/sites/{id}", site).with(user("bob"))).andExpect(status().isNotFound());
        mvc.perform(put("/api/sites/{id}", site).with(user("bob")).contentType(MediaType.APPLICATION_JSON).content(SITE)).andExpect(status().isNotFound());
        mvc.perform(get("/api/sites/{site}/sensors", site).with(user("bob"))).andExpect(status().isNotFound());
        mvc.perform(post("/api/sites/{site}/sensors", site).with(user("bob")).contentType(MediaType.APPLICATION_JSON).content(CAPTEUR)).andExpect(status().isNotFound());
        mvc.perform(get("/api/sites/{site}/sensors/{id}", site, sensor).with(user("bob"))).andExpect(status().isNotFound());
        mvc.perform(put("/api/sites/{site}/sensors/{id}", site, sensor).with(user("bob")).header("If-Match", "\"0\"").contentType(MediaType.APPLICATION_JSON).content(CAPTEUR)).andExpect(status().isNotFound());
        mvc.perform(get("/api/sensors").with(user("bob"))).andExpect(jsonPath("$.capteurs", empty()));
        mvc.perform(delete("/api/sites/{id}", site).with(admin("bob"))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/sites/{site}/sensors/{id}", site, sensor).with(admin("bob"))).andExpect(status().isNotFound());
    }
    @Test void modificationsConditionnellesEtSuppressionAdmin() throws Exception {
        long site = creerSite("alice"); MvcResult created = creerCapteur("alice", site); long sensor = id(created);
        String etag = created.getResponse().getHeader("ETag");
        mvc.perform(put("/api/sites/{site}/sensors/{id}", site, sensor).with(user("alice")).contentType(MediaType.APPLICATION_JSON).content(CAPTEUR)).andExpect(status().isPreconditionRequired());
        MvcResult response = mvc.perform(put("/api/sites/{site}/sensors/{id}", site, sensor).with(user("alice")).header("If-Match", etag).contentType(MediaType.APPLICATION_JSON).content(CAPTEUR.replace("Salle 1", "Salle 2")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nom").value("Salle 2")).andReturn();
        org.junit.jupiter.api.Assertions.assertNotEquals(etag, response.getResponse().getHeader("ETag"));
        mvc.perform(put("/api/sites/{site}/sensors/{id}", site, sensor).with(user("alice")).header("If-Match", etag).contentType(MediaType.APPLICATION_JSON).content(CAPTEUR)).andExpect(status().isPreconditionFailed());
        mvc.perform(delete("/api/sites/{id}", site).with(user("alice"))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/sites/{site}/sensors/{id}", site, sensor).with(user("alice"))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/sites/{site}/sensors/{id}", site, sensor).with(admin("alice"))).andExpect(status().isNoContent());
        mvc.perform(delete("/api/sites/{id}", site).with(admin("alice"))).andExpect(status().isNoContent());
    }
    @Test void paginationEtFiltres() throws Exception {
        long site = creerSite("alice"); creerCapteur("alice", site); creerCapteur("alice", site); creerCapteur("alice", site);
        MvcResult first = mvc.perform(get("/api/sensors").with(user("alice")).param("limit", "2").param("type", "temperature").param("actif", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.capteurs", hasSize(2))).andExpect(jsonPath("$.prochainCurseur").isNumber()).andReturn();
        String cursor = json.readTree(first.getResponse().getContentAsString()).get("prochainCurseur").asText();
        mvc.perform(get("/api/sensors").with(user("alice")).param("limit", "2").param("after", cursor).param("type", "temperature"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.capteurs", hasSize(1))).andExpect(jsonPath("$.prochainCurseur").isEmpty());
        mvc.perform(get("/api/sensors").with(user("alice")).param("limit", "101")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/sensors").with(user("alice")).param("actif", "false")).andExpect(jsonPath("$.capteurs", empty()));
    }
    @Test void bearerEtRolesKeycloak() throws Exception {
        Jwt jeton = Jwt.withTokenValue("jeton-admin").header("alg", "RS256").subject("alice")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300))
                .claim("realm_access", Map.of("roles", List.of("ADMIN"))).build();
        when(decoder.decode("jeton-admin")).thenReturn(jeton);
        long site = creerSite("alice");
        mvc.perform(delete("/api/sites/{id}", site).header("Authorization", "Bearer jeton-admin"))
                .andExpect(status().isNoContent());
    }
    @Test void contratOpenApiAccessible() throws Exception {
        MvcResult result = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(jsonPath("$.paths['/api/sites']").exists()).andReturn();
        String export = System.getProperty("export.openapi");
        if (export != null) Files.writeString(Path.of(export), result.getResponse().getContentAsString());
    }
}
