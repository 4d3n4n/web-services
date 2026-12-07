package fr.ynov.capteurs.repository;

import fr.ynov.capteurs.model.Site;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SiteRepository extends JpaRepository<Site, Long> {
    Optional<Site> findByIdAndProprietaire(Long id, String proprietaire);
    List<Site> findByProprietaireOrderByIdAsc(String proprietaire);
}
