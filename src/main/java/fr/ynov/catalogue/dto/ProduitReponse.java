package fr.ynov.catalogue.dto;

import fr.ynov.catalogue.model.Produit;
import fr.ynov.catalogue.model.StatutProduit;
import java.math.BigDecimal;
import java.time.Instant;

public record ProduitReponse(Long id, String nom, String reference, BigDecimal prixUnitaire,
                             int stock, String categorie, Instant dateCreation, StatutProduit statut) {
    public static ProduitReponse de(Produit p) {
        return new ProduitReponse(p.getId(), p.getNom(), p.getReference(), p.getPrixUnitaire(),
                p.getStock(), p.getCategorie(), p.getDateCreation(), p.getStatut());
    }
}
