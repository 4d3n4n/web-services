package fr.ynov.capteurs.service;

import fr.ynov.capteurs.api.Contrats.*;
import fr.ynov.capteurs.model.*;
import fr.ynov.capteurs.repository.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Service
public class CatalogueService {
    private final SiteRepository sites;
    private final CapteurRepository capteurs;
    public CatalogueService(SiteRepository sites, CapteurRepository capteurs) { this.sites = sites; this.capteurs = capteurs; }
    private static ResponseStatusException introuvable() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "Ressource introuvable"); }
    private Site site(long id, String owner) { return sites.findByIdAndProprietaire(id, owner).orElseThrow(CatalogueService::introuvable); }
    private Capteur capteur(long siteId, long id, String owner) { return capteurs.findByIdAndSiteIdAndSiteProprietaire(id, siteId, owner).orElseThrow(CatalogueService::introuvable); }

    @Transactional(readOnly = true)
    public List<SiteReponse> sites(String owner) { return sites.findByProprietaireOrderByIdAsc(owner).stream().map(SiteReponse::de).toList(); }
    @Transactional(readOnly = true)
    public SiteReponse trouverSite(long id, String owner) { return SiteReponse.de(site(id, owner)); }
    @Transactional
    public SiteReponse creerSite(SiteRequete r, String owner) { return SiteReponse.de(sites.save(new Site(r.nom(), r.ville(), owner))); }
    @Transactional
    public SiteReponse modifierSite(long id, SiteRequete r, String owner) {
        Site s = site(id, owner); s.modifier(r.nom(), r.ville()); return SiteReponse.de(s);
    }
    @Transactional
    public void supprimerSite(long id, String owner) {
        Site s = site(id, owner); capteurs.supprimerPourSite(id); sites.delete(s);
    }
    @Transactional(readOnly = true)
    public List<CapteurReponse> capteurs(long siteId, String owner) {
        site(siteId, owner);
        return capteurs.findBySiteIdAndSiteProprietaireOrderByIdAsc(siteId, owner).stream().map(CapteurReponse::de).toList();
    }
    public record CapteurVersionne(CapteurReponse capteur, long version) {}
    @Transactional(readOnly = true)
    public CapteurVersionne trouverCapteur(long siteId, long id, String owner) {
        Capteur c = capteur(siteId, id, owner); return new CapteurVersionne(CapteurReponse.de(c), c.getVersion());
    }
    @Transactional
    public CapteurVersionne creerCapteur(long siteId, CapteurRequete r, String owner) {
        Capteur c = capteurs.saveAndFlush(new Capteur(site(siteId, owner), r.nom(), r.type(), r.actif()));
        return new CapteurVersionne(CapteurReponse.de(c), c.getVersion());
    }
    @Transactional
    public CapteurVersionne modifierCapteur(long siteId, long id, CapteurRequete r, String ifMatch, String owner) {
        Capteur c = capteur(siteId, id, owner);
        if (ifMatch == null) throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED, "En-tête If-Match requis");
        if (!ifMatch.equals("\"" + c.getVersion() + "\"")) throw new ResponseStatusException(HttpStatus.PRECONDITION_FAILED, "La version du capteur a changé");
        c.modifier(r.nom(), r.type(), r.actif());
        capteurs.saveAndFlush(c);
        return new CapteurVersionne(CapteurReponse.de(c), c.getVersion());
    }
    @Transactional
    public void supprimerCapteur(long siteId, long id, String owner) { capteurs.delete(capteur(siteId, id, owner)); }
    @Transactional(readOnly = true)
    public PageCapteurs rechercher(String owner, long after, int limit, String type, Boolean actif) {
        if (after < 0 || limit < 1 || limit > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Curseur ou limite invalide");
        List<Capteur> resultats = capteurs.chercher(owner, after, type, actif, PageRequest.of(0, limit + 1));
        boolean suite = resultats.size() > limit;
        List<Capteur> page = resultats.subList(0, Math.min(limit, resultats.size()));
        Long suivant = suite ? page.get(page.size() - 1).getId() : null;
        return new PageCapteurs(page.stream().map(CapteurReponse::de).toList(), suivant);
    }
}
