# Atelier 1 — API REST de gestion des capteurs

Application Spring Boot avec ressources sites et capteurs, PostgreSQL, authentification JWT Keycloak et isolation des données par utilisateur.

## Prérequis et démarrage

Java **21 ou supérieur**, Maven 3.9 et Docker avec Compose. Depuis ce dossier :

```bash
docker compose up -d
mvn test
mvn spring-boot:run
```

L'API est sur `http://localhost:8089`, Swagger UI sur `http://localhost:8089/swagger-ui.html` et Keycloak sur `http://localhost:8080`. PostgreSQL écoute sur le port 5432. Les données PostgreSQL persistent dans le volume Docker `donnees-postgres`.

Le realm de démonstration est importé à la création de Keycloak. Il contient trois comptes **locaux de démonstration uniquement** : `alice` / `alice`, `bob` / `bob`, et `admin-api` / `admin-api` (rôle `ADMIN`). L'interface d'administration de Keycloak utilise `admin` / `admin`. Ces identifiants, le flux de mot de passe, le mode `start-dev` et HTTP sont réservés au TP local.

Obtenir un jeton :

```bash
curl -s -X POST http://localhost:8080/realms/capteurs/protocol/openid-connect/token \
  -d 'client_id=capteurs-api' -d 'grant_type=password' \
  -d 'username=alice' -d 'password=alice'
```

Copier `access_token` et l'envoyer dans l'en-tête `Authorization: Bearer <jeton>`, ou utiliser le bouton **Authorize** de Swagger UI. Les jetons expirent : en demander un nouveau si nécessaire. Pour les suppressions, utiliser le jeton du compte `admin-api` et créer la ressource avec ce même compte.

## API

| Méthode | Route | Description |
| --- | --- | --- |
| GET / POST | `/api/sites` | Lister ses sites / créer un site |
| GET / PUT / DELETE | `/api/sites/{id}` | Lire / modifier / supprimer son site |
| GET / POST | `/api/sites/{siteId}/sensors` | Lister / créer les capteurs d'un site |
| GET / PUT / DELETE | `/api/sites/{siteId}/sensors/{id}` | Lire / remplacer / supprimer un capteur |
| GET | `/api/sensors?after=0&limit=20&type=temperature&actif=true` | Chercher ses capteurs par curseur ; filtres facultatifs |

Exemple de création d'un site, avec un jeton valide :

```bash
curl -i http://localhost:8089/api/sites -X POST \
  -H 'Authorization: Bearer <jeton>' -H 'Content-Type: application/json' \
  -d '{"nom":"Campus Paris","ville":"Paris"}'
```

Le corps d'un capteur est par exemple `{"nom":"Salle 1","type":"temperature","actif":true}`. Les créations répondent `201` avec un en-tête `Location`. Lire un capteur pour récupérer son `ETag`, puis envoyer exactement cette valeur dans `If-Match` pour le modifier : en-tête manquant → `428`, version dépassée → `412`. Le verrouillage optimiste empêche également deux modifications simultanées d'écraser silencieusement les données.

Le curseur `after` est le dernier identifiant reçu ; la réponse indique `prochainCurseur` lorsqu'une page suivante existe. La limite est de 20 par défaut et de 100 au maximum. Les réponses d'erreur sont au format Problem Details. Les DTO interdisent notamment de choisir un propriétaire depuis le corps de la requête.

Chaque site appartient au sujet (`sub`) du jeton ayant créé le site. Tous les accès aux sites et capteurs sont limités à ce sujet ; les autres ressources renvoient `404`. La suppression nécessite **à la fois** le rôle `ADMIN` et la propriété de la ressource. L'application vérifie la signature, l'émetteur, l'expiration, le sujet et l'audience `capteurs-api` du JWT.

## Livrables et tests

- `openapi.json` : contrat exporté depuis `/v3/api-docs`. Swagger UI permet aussi de l'explorer à l'exécution.
- `bruno/` : collection de requêtes à importer dans Bruno. Renseigner le jeton et les identifiants créés dans les variables de collection ; copier l'ETag reçu pour modifier un capteur.
- `RAPPORT-AUDIT.md` : auto-revue et points à vérifier par un autre binôme.
- `mvn test` : tests d'intégration avec H2 et des identités JWT simulées, notamment sur l'isolation des objets, la validation, la pagination et les ETag. Ils ne remplacent pas un test de bout en bout avec Keycloak et PostgreSQL.

Pour arrêter les services sans supprimer les données : `docker compose stop`. Ne pas utiliser cette configuration de démonstration en production.
