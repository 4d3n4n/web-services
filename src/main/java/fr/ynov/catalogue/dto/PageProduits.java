package fr.ynov.catalogue.dto;

import org.springframework.data.domain.Page;
import java.util.List;

public record PageProduits(List<ProduitReponse> produits, int page, int taille,
                           long totalElements, int totalPages) {
    public static PageProduits de(Page<ProduitReponse> page) {
        return new PageProduits(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
