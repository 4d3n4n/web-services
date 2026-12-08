package fr.ynov.catalogue.dto;

import fr.ynov.catalogue.model.StatutProduit;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record ProduitRequete(
        @NotBlank @Size(max = 255) String nom,
        @NotBlank @Size(max = 255) String reference,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal prixUnitaire,
        @NotNull @Min(0) Integer stock,
        @NotBlank @Size(max = 255) String categorie,
        @NotNull StatutProduit statut) {}
