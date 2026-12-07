package fr.ynov.catalogue.controller;

import fr.ynov.catalogue.dto.*;
import fr.ynov.catalogue.service.ProduitService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.net.URI;

@RestController
@RequestMapping("/api/produits")
public class ProduitController {
    private final ProduitService service;
    public ProduitController(ProduitService service) { this.service = service; }

    @GetMapping
    public PageProduits tous(@RequestParam(required = false) String categorie,
                                     @RequestParam(required = false) String motCle,
                                     @RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page ou taille invalide (taille maximale : 100)");
        return PageProduits.de(service.tous(categorie, motCle, PageRequest.of(page, size)));
    }
    @GetMapping("/{id}")
    public ProduitReponse trouver(@PathVariable Long id) { return service.trouver(id); }
    @PostMapping
    public ResponseEntity<ProduitReponse> creer(@Valid @RequestBody ProduitRequete requete) {
        ProduitReponse produit = service.creer(requete);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(produit.id()).toUri();
        return ResponseEntity.created(location).body(produit);
    }
    @PutMapping("/{id}")
    public ProduitReponse modifier(@PathVariable Long id, @Valid @RequestBody ProduitRequete requete) { return service.modifier(id, requete); }
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) { service.supprimer(id); }
    @PostMapping("/{id}/decrements-stock")
    public ProduitReponse decrementer(@PathVariable Long id, @Valid @RequestBody DecrementStockRequete requete) {
        return service.decrementer(id, requete.quantite());
    }
}
