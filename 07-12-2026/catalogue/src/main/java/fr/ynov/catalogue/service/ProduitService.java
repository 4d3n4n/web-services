package fr.ynov.catalogue.service;

import fr.ynov.catalogue.dto.*;
import fr.ynov.catalogue.model.Produit;
import fr.ynov.catalogue.repository.ProduitRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProduitService {
    private final ProduitRepository repo;
    public ProduitService(ProduitRepository repo) { this.repo = repo; }

    @Transactional(readOnly = true)
    public Page<ProduitReponse> tous(String categorie, String motCle, Pageable page) {
        return repo.chercher(categorie, motCle, page).map(ProduitReponse::de);
    }
    @Transactional(readOnly = true)
    public ProduitReponse trouver(Long id) { return ProduitReponse.de(produit(id)); }
    @Transactional
    public ProduitReponse creer(ProduitRequete r) {
        // Le prix d'achat est interne et n'est pas renseigné par l'API publique.
        Produit p = new Produit(r.nom(), r.reference(), r.prixUnitaire(), null,
                r.stock(), r.categorie(), r.statut());
        return ProduitReponse.de(enregistrer(p));
    }
    @Transactional
    public ProduitReponse modifier(Long id, ProduitRequete r) {
        Produit p = repo.trouverPourModification(id).orElseThrow(ProduitService::introuvable);
        p.modifier(r.nom(), r.reference(), r.prixUnitaire(), r.stock(), r.categorie(), r.statut());
        return ProduitReponse.de(enregistrer(p));
    }
    @Transactional
    public void supprimer(Long id) {
        Produit p = repo.trouverPourModification(id).orElseThrow(ProduitService::introuvable);
        repo.delete(p);
    }
    @Transactional
    public ProduitReponse decrementer(Long id, int quantite) {
        Produit p = repo.trouverPourModification(id).orElseThrow(ProduitService::introuvable);
        if (p.getStock() < quantite) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Stock insuffisant");
        p.decrementerStock(quantite);
        return ProduitReponse.de(p);
    }
    private Produit produit(Long id) { return repo.findById(id).orElseThrow(ProduitService::introuvable); }
    private static ResponseStatusException introuvable() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "Produit introuvable"); }
    private Produit enregistrer(Produit p) {
        try { return repo.saveAndFlush(p); }
        catch (DataIntegrityViolationException e) { throw new ResponseStatusException(HttpStatus.CONFLICT, "Référence déjà utilisée"); }
    }
}
