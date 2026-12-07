package fr.ynov.catalogue.repository;

import fr.ynov.catalogue.model.Produit;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface ProduitRepository extends JpaRepository<Produit, Long> {
    @Query("SELECT p FROM Produit p WHERE (:categorie IS NULL OR LOWER(p.categorie) = LOWER(:categorie)) AND (:motCle IS NULL OR LOWER(p.nom) LIKE LOWER(CONCAT('%', :motCle, '%')))")
    Page<Produit> chercher(@Param("categorie") String categorie, @Param("motCle") String motCle, Pageable page);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Produit p WHERE p.id = :id")
    Optional<Produit> trouverPourModification(@Param("id") Long id);
}
