# API catalogue — exercice Web Services

API REST Spring Boot / Java 17 avec une base H2 en mémoire. Les données sont réinitialisées à chaque démarrage ; cinq produits sont chargés pour l'exercice.

## Démarrer et tester

```bash
mvn test
mvn spring-boot:run
```

L'API écoute sur `http://localhost:8088`. Elle nécessite Java 17 ou supérieur et Maven.

## Points corrigés

- Les URI désignent des ressources et les méthodes HTTP expriment l'action : consultation en GET, création en POST, remplacement complet en PUT et suppression en DELETE. Les anciens endpoints RPC ne sont plus disponibles.
- Les réponses utilisent les codes HTTP adaptés : 201 avec `Location` pour une création, 204 pour une suppression, 400 pour une entrée invalide, 404 si le produit n'existe pas, 409 pour une référence déjà utilisée et 422 si le stock est insuffisant. Les erreurs utilisent le format Problem Details ; les traces et les informations de configuration ne sont plus exposées.
- L'API utilise des DTO pour n'accepter et ne renvoyer que les champs prévus ; le prix d'achat reste interne. Le prix d'achat des produits créés par l'API est inconnu, car cette API publique ne permet pas de le renseigner.
- Les noms et les statuts sont explicites, les dates sont en UTC au format ISO 8601 et les prix sont décimaux. Les champs sont validés, les champs inconnus refusés et la référence est unique.
- La liste est paginée (20 par défaut, 100 au maximum) et filtrable en base. Le décrément de stock utilise un verrou en base pour éviter les ventes simultanées au-delà du stock disponible.

## Routes

| Méthode | Route | Description |
| --- | --- | --- |
| GET | `/api/produits?page=0&size=20&categorie=ecrans&motCle=34` | Liste paginée, filtres facultatifs |
| GET | `/api/produits/{id}` | Lire un produit |
| POST | `/api/produits` | Créer un produit |
| PUT | `/api/produits/{id}` | Remplacer les champs publics d'un produit existant |
| DELETE | `/api/produits/{id}` | Supprimer un produit |
| POST | `/api/produits/{id}/decrements-stock` | Retirer une quantité du stock |

Exemple de création :

```bash
curl -i -X POST http://localhost:8088/api/produits \
  -H 'Content-Type: application/json' \
  -d '{"nom":"Webcam","reference":"CAM-01","prixUnitaire":39.90,"stock":5,"categorie":"peripheriques","statut":"EN_VENTE"}'
```

Les statuts acceptés sont `EN_VENTE`, `EPUISE` et `RETIRE`. Le statut est un champ explicite : un changement de stock ne le modifie pas automatiquement.

Exemple de décrément :

```bash
curl -i -X POST http://localhost:8088/api/produits/1/decrements-stock \
  -H 'Content-Type: application/json' -d '{"quantite":2}'
```

Cette application est un exercice local : elle ne met pas en place d'authentification ni d'autorisation. Ne pas l'exposer publiquement telle quelle.

## Atelier du cours : gestion des capteurs

L'atelier 1 demandé dans le support de cours se trouve dans le dossier [atelier-capteurs](../atelier-capteurs/README.md).
