package fr.ynov.capteurs.api;

import fr.ynov.capteurs.api.Contrats.*;
import fr.ynov.capteurs.service.CatalogueService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/sites")
public class SiteController {
    private final CatalogueService service;
    public SiteController(CatalogueService service) { this.service = service; }
    private static String owner(JwtAuthenticationToken jwt) { return jwt.getToken().getSubject(); }
    @GetMapping public List<SiteReponse> tous(JwtAuthenticationToken jwt) { return service.sites(owner(jwt)); }
    @GetMapping("/{id}") public SiteReponse trouver(@PathVariable long id, JwtAuthenticationToken jwt) { return service.trouverSite(id, owner(jwt)); }
    @ApiResponses({@ApiResponse(responseCode = "201", description = "Site créé ; URI dans Location"), @ApiResponse(responseCode = "400", description = "Requête invalide")})
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping public ResponseEntity<SiteReponse> creer(@Valid @RequestBody SiteRequete r, JwtAuthenticationToken jwt) {
        SiteReponse cree = service.creerSite(r, owner(jwt));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(cree.id()).toUri();
        return ResponseEntity.created(location).body(cree);
    }
    @PutMapping("/{id}") public SiteReponse modifier(@PathVariable long id, @Valid @RequestBody SiteRequete r, JwtAuthenticationToken jwt) {
        return service.modifierSite(id, r, owner(jwt));
    }
    @ApiResponses({@ApiResponse(responseCode = "204", description = "Site supprimé"), @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis"), @ApiResponse(responseCode = "404", description = "Site introuvable")})
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable long id, JwtAuthenticationToken jwt) { service.supprimerSite(id, owner(jwt)); }
}
