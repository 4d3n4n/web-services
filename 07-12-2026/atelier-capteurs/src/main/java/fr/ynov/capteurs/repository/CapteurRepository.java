package fr.ynov.capteurs.repository;

import fr.ynov.capteurs.model.Capteur;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface CapteurRepository extends JpaRepository<Capteur, Long> {
    Optional<Capteur> findByIdAndSiteIdAndSiteProprietaire(Long id, Long siteId, String proprietaire);
    List<Capteur> findBySiteIdAndSiteProprietaireOrderByIdAsc(Long siteId, String proprietaire);
    @Query("SELECT c FROM Capteur c WHERE c.site.proprietaire = :owner AND c.id > :after AND (:type IS NULL OR LOWER(c.type) = LOWER(:type)) AND (:actif IS NULL OR c.actif = :actif) ORDER BY c.id")
    List<Capteur> chercher(@Param("owner") String owner, @Param("after") long after, @Param("type") String type, @Param("actif") Boolean actif, Pageable pageable);
    @Modifying @Query("DELETE FROM Capteur c WHERE c.site.id = :siteId")
    void supprimerPourSite(@Param("siteId") Long siteId);
}
