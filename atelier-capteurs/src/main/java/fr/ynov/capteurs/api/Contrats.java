package fr.ynov.capteurs.api;

import fr.ynov.capteurs.model.Capteur;
import fr.ynov.capteurs.model.Site;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class Contrats {
    private Contrats() {}
    public record SiteRequete(@NotBlank @Size(max = 200) String nom, @NotBlank @Size(max = 200) String ville) {}
    public record SiteReponse(Long id, String nom, String ville) {
        public static SiteReponse de(Site s) { return new SiteReponse(s.getId(), s.getNom(), s.getVille()); }
    }
    public record CapteurRequete(@NotBlank @Size(max = 200) String nom, @NotBlank @Size(max = 100) String type, @NotNull Boolean actif) {}
    public record CapteurReponse(Long id, Long siteId, String nom, String type, boolean actif) {
        public static CapteurReponse de(Capteur c) { return new CapteurReponse(c.getId(), c.getSite().getId(), c.getNom(), c.getType(), c.isActif()); }
    }
    public record PageCapteurs(List<CapteurReponse> capteurs, Long prochainCurseur) {}
}
