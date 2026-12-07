# Préparation de l'audit croisé

Cet examen est une **auto-revue** du code de l'atelier. Il ne constitue pas un audit croisé : l'énoncé demande à un autre binôme d'examiner l'API, et ses observations devront être ajoutées après cet échange.

| Risque examiné | Mesure observée | Vérification / limite |
| --- | --- | --- |
| Accès à l'objet d'un autre utilisateur (OWASP API1) | Requêtes de lecture et modification filtrées par `sub` du JWT ; ressource d'autrui masquée par 404 | Tests Alice/Bob sur les sites et les capteurs, y compris un administrateur tiers |
| Modification de champs sensibles (API3) | DTO de requête sans propriétaire, ID ni version ; champs inconnus refusés | Test d'injection du champ `proprietaire` |
| Droits par fonction (API5) | Suppression réservée au rôle `ADMIN`, en plus du contrôle de propriétaire | Tests 403 pour un propriétaire non administrateur |
| Consommation excessive (API4) | Liste globale des capteurs bornée à 100 éléments | Les listes des sites et des capteurs d'un site ne sont pas paginées ; ajouter une pagination avant un usage à grande échelle |
| Authentification (API2) | JWT signé, émetteur, dates, sujet et audience contrôlés | Les tests automatisés simulent les identités ; un test réel avec Keycloak reste à effectuer |
| Divulgation d'informations (API8) | Problem Details et traces désactivées dans les réponses | Vérifier aussi les journaux et la configuration en déploiement |
| Mises à jour concurrentes | ETag / If-Match et version JPA | Tests de version périmée ; tester aussi sous charge avec PostgreSQL |

À examiner par l'autre binôme : configuration Keycloak et HTTPS, robustesse des validations et des quotas, autorisation objet sur chaque route, concurrence réelle, et exactitude du contrat OpenAPI. Les comptes et mots de passe fournis sont uniquement des données de démonstration locales.
