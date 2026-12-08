package fr.ynov.catalogue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProduitApiTest {
    @Autowired MockMvc mvc;
    private static final String PRODUIT = """
            {"nom":"Webcam","reference":"CAM-01","prixUnitaire":39.90,"stock":5,"categorie":"peripheriques","statut":"EN_VENTE"}
            """;

    @Test void listeFiltreePagineeEtSansDonneesInternes() throws Exception {
        mvc.perform(get("/api/produits").param("categorie", "ecrans").param("motCle", "34").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.produits[0].reference").value("ECRAN-04"))
                .andExpect(jsonPath("$.produits[0].prixAchat").doesNotExist());
        mvc.perform(get("/api/produits").param("size", "101")).andExpect(status().isBadRequest());
    }
    @Test void creationEtValidation() throws Exception {
        mvc.perform(post("/api/produits").contentType(MediaType.APPLICATION_JSON).content(PRODUIT))
                .andExpect(status().isCreated()).andExpect(header().string("Location", containsString("/api/produits/")))
                .andExpect(jsonPath("$.dateCreation").exists()).andExpect(jsonPath("$.prixAchat").doesNotExist());
        mvc.perform(post("/api/produits").contentType(MediaType.APPLICATION_JSON).content(PRODUIT))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/produits").contentType(MediaType.APPLICATION_JSON)
                        .content(PRODUIT.replace("\"stock\":5", "\"stock\":-1")))
                .andExpect(status().isBadRequest()).andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mvc.perform(post("/api/produits").contentType(MediaType.APPLICATION_JSON)
                        .content(PRODUIT.replace("\"stock\":5", "\"stock\":5,\"prixAchat\":0")))
                .andExpect(status().isBadRequest());
    }
    @Test void ressourcesInexistantesEtMethodesHttp() throws Exception {
        mvc.perform(get("/api/produits/99999")).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mvc.perform(put("/api/produits/99999").contentType(MediaType.APPLICATION_JSON).content(PRODUIT)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/produits/99999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/deleteProduit").param("id", "1")).andExpect(status().isNotFound());
    }
    @Test void decrementStockEtSuppression() throws Exception {
        mvc.perform(post("/api/produits/4/decrements-stock").contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":2}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(2));
        mvc.perform(post("/api/produits/4/decrements-stock").contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":3}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/api/produits/4/decrements-stock").contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":-1}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/produits/4")).andExpect(jsonPath("$.stock").value(2));
        mvc.perform(delete("/api/produits/4")).andExpect(status().isNoContent());
        mvc.perform(get("/api/produits/4")).andExpect(status().isNotFound());
    }
    @Test void remplacementConserveLaDateDeCreation() throws Exception {
        String avant = mvc.perform(get("/api/produits/1")).andReturn().getResponse().getContentAsString();
        String date = new com.fasterxml.jackson.databind.ObjectMapper().readTree(avant).get("dateCreation").asText();
        mvc.perform(put("/api/produits/1").contentType(MediaType.APPLICATION_JSON).content(PRODUIT))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nom").value("Webcam"))
                .andExpect(jsonPath("$.dateCreation").value(date));
    }
}
