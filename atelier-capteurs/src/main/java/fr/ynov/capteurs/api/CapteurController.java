package fr.ynov.capteurs.api;

import fr.ynov.capteurs.api.Contrats.*;
import fr.ynov.capteurs.service.CatalogueService;
import fr.ynov.capteurs.service.CatalogueService.CapteurVersionne;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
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
@RequestMapping("/api")
public class CapteurController {
    private final CatalogueService service;
    public CapteurController(CatalogueService service) { this.service = service; }
    private static String owner(JwtAuthenticationToken jwt) { return jwt.getToken().getSubject(); }
    private static String etag(long version) { return "\"" + version + "\""; }
    @GetMapping("/sites/{siteId}/sensors") public List<CapteurReponse> duSite(@PathVariable long siteId, JwtAuthenticationToken jwt) {
        return service.capteurs(siteId, owner(jwt));
    }
    @ApiResponse(responseCode = "200", description = "Capteur et version", headers = @Header(name = "ETag", description = "Version à fournir dans If-Match"))
    @GetMapping("/sites/{siteId}/sensors/{id}") public ResponseEntity<CapteurReponse> trouver(@PathVariable long siteId, @PathVariable long id, JwtAuthenticationToken jwt) {
        CapteurVersionne c = service.trouverCapteur(siteId, id, owner(jwt));
        return ResponseEntity.ok().eTag(etag(c.version())).body(c.capteur());
    }
    @ApiResponses({@ApiResponse(responseCode = "201", description = "Capteur créé", headers = {@Header(name = "Location", description = "URI du capteur"), @Header(name = "ETag", description = "Version du capteur")}), @ApiResponse(responseCode = "400", description = "Requête invalide"), @ApiResponse(responseCode = "404", description = "Site introuvable")})
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/sites/{siteId}/sensors") public ResponseEntity<CapteurReponse> creer(@PathVariable long siteId, @Valid @RequestBody CapteurRequete r, JwtAuthenticationToken jwt) {
        CapteurVersionne c = service.creerCapteur(siteId, r, owner(jwt));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(c.capteur().id()).toUri();
        return ResponseEntity.created(location).eTag(etag(c.version())).body(c.capteur());
    }
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Capteur modifié", headers = @Header(name = "ETag", description = "Nouvelle version")), @ApiResponse(responseCode = "404", description = "Capteur introuvable"), @ApiResponse(responseCode = "412", description = "Version périmée"), @ApiResponse(responseCode = "428", description = "If-Match manquant")})
    @PutMapping("/sites/{siteId}/sensors/{id}") public ResponseEntity<CapteurReponse> modifier(@PathVariable long siteId, @PathVariable long id,
            @Parameter(description = "Valeur exacte de l’en-tête ETag", required = true) @RequestHeader(value = "If-Match", required = false) String ifMatch, @Valid @RequestBody CapteurRequete r, JwtAuthenticationToken jwt) {
        CapteurVersionne c = service.modifierCapteur(siteId, id, r, ifMatch, owner(jwt));
        return ResponseEntity.ok().eTag(etag(c.version())).body(c.capteur());
    }
    @ApiResponses({@ApiResponse(responseCode = "204", description = "Capteur supprimé"), @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis"), @ApiResponse(responseCode = "404", description = "Capteur introuvable")})
    @DeleteMapping("/sites/{siteId}/sensors/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable long siteId, @PathVariable long id, JwtAuthenticationToken jwt) { service.supprimerCapteur(siteId, id, owner(jwt)); }
    @GetMapping("/sensors") public PageCapteurs rechercher(@RequestParam(defaultValue = "0") long after,
            @RequestParam(defaultValue = "20") int limit, @RequestParam(required = false) String type,
            @RequestParam(required = false) Boolean actif, JwtAuthenticationToken jwt) {
        return service.rechercher(owner(jwt), after, limit, type, actif);
    }
}
