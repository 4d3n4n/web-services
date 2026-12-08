# TP — Microservices gRPC avec Spring Boot

Ce projet réalise le TP dans [l'énoncé](TP-gRPC-Spring-enonce-v1.1.md). Il utilise Spring Boot 4.2, Java 21 et quatre projets Maven :

```text
shop-proto/         contrats Protobuf et classes Java générées
catalog-service/    produits et prix             :9091
inventory-service/  stock et réservations        :9092
order-service/      commandes                    :9093
```

Les données sont en mémoire : elles sont réinitialisées au redémarrage du service concerné. Les services communiquent ici en clair sur la machine locale, pour le TP.

## Construire et lancer

Prérequis : JDK 21 ou plus, Maven 3.9 ou plus et, pour les exemples ci-dessous, `grpcurl`. Vérifier que `java -version` **et** `mvn -version` affichent un JDK compatible.

Sur cette machine, la commande `java` peut pointer vers Java 17 alors que Maven utilise Java 26. Pour aligner les deux dans le terminal, si nécessaire :

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
java -version
```

Depuis ce dossier :

```bash
mvn clean install
```

La commande compile les contrats et les trois applications, lance les tests et installe `shop-proto` dans le dépôt Maven local. Il est ensuite possible d'exécuter `mvn verify` séparément dans chacun des services. Pour travailler sur les quatre projets simultanément, importer ce dossier dans VS Code comme projet Maven multi-module.

Dans trois terminaux distincts :

```bash
java -jar catalog-service/target/catalog-service-1.0.0.jar
```

```bash
java -jar inventory-service/target/inventory-service-1.0.0.jar
```

```bash
java -jar order-service/target/order-service-1.0.0.jar
```

Les adresses des dépendances et la limite de temps sont dans `order-service/src/main/resources/application.properties`. Elles peuvent être remplacées par exemple avec `--shop.catalog-address=localhost:9091 --shop.inventory-address=localhost:9092 --shop.timeout-ms=1000`. Le délai doit être compris entre 1 et 2 000 ms **par appel**.

## Comprendre l'architecture

Un fichier `.proto` décrit des messages et les méthodes d'un service. Maven compile les fichiers de `shop-proto` en classes Java et en *stubs* gRPC. Le serveur hérite de la classe générée ; un client utilise un stub pour appeler ses méthodes. Les packages sont versionnés `shop.v1`.

Les prix sont des entiers en centimes : `3290` signifie 32,90 €. Cela évite les erreurs d'arrondi des nombres flottants. Un montant comporte aussi la devise, ici `EUR`.

| Type | Méthode | Échange |
| --- | --- | --- |
| Unary | `CatalogService/GetProduct` | une requête, une réponse |
| Server streaming | `CatalogService/ListProducts` | une requête, plusieurs produits |
| Client streaming | `InventoryService/Replenish` | plusieurs lignes, un bilan à la fin |
| Bidirectional streaming | `OrderService/CreateOrders` | plusieurs commandes et une réponse immédiate pour chacune |

### Exemple : une commande

1. `order-service` vérifie le client et chaque ligne, puis demande les produits à `catalog-service` avec un délai maximal.
2. Il calcule les montants en centimes et appelle `InventoryService/ReserveBatch` **une seule fois** avec toutes les lignes.
3. Le service de stock regroupe les quantités par SKU. Sous un même verrou, il vérifie l'ensemble du stock et ne le modifie que si tout est disponible. Cela couvre aussi le cas où une référence apparaît plusieurs fois.
4. Le service construit la commande avec son total, les identifiants de réservation et la date UTC. Si une dépendance répond par une erreur gRPC, le client reçoit le même code et le nom du service concerné.

`ReserveBatch` est une méthode supplémentaire du contrat d'inventaire : elle permet d'éviter une réservation partielle même lorsque deux commandes arrivent simultanément. `Reserve` reste disponible pour réserver une seule ligne.

Le verrou garantit l'atomicité dans **une instance** du stock en mémoire. Un délai dépassé après l'envoi d'une réservation ne prouve pas qu'elle n'a pas été exécutée : un système réel aurait besoin d'identifiants d'idempotence, d'un stockage durable et d'une stratégie de reprise. Les commandes et stocks de ce TP disparaissent au redémarrage.

### Les erreurs et les logs

- `INVALID_ARGUMENT` : demande invalide, par exemple une quantité négative ou une commande vide.
- `NOT_FOUND` : produit ou commande inconnu.
- `FAILED_PRECONDITION` : stock insuffisant.
- `UNAVAILABLE` : service appelé indisponible.
- `DEADLINE_EXCEEDED` : service appelé trop lent.

Dans le flux de commandes, une erreur métier devient un `OrderResult.error` : elle ne ferme pas le flux et les commandes suivantes continuent. L'intercepteur du catalogue journalise la méthode, le statut et la durée sans modifier les méthodes métier.

## Essayer avec grpcurl

La réflexion gRPC est activée : il n'est pas nécessaire de fournir les fichiers `.proto` à grpcurl.

```bash
grpcurl -plaintext localhost:9091 list
grpcurl -plaintext localhost:9092 list
grpcurl -plaintext localhost:9093 list

grpcurl -plaintext -d '{"category":"livre"}' localhost:9091 shop.v1.CatalogService/ListProducts

grpcurl -plaintext -d '{"sku":"BOOK-001"}' localhost:9092 shop.v1.InventoryService/GetStock
```

Pour le client streaming, plusieurs objets JSON sont envoyés successivement :

```bash
printf '%s\n' '{"sku":"ELEC-002","quantity":5}' '{"sku":"ELEC-002","quantity":3}' '{"sku":"NEW-001","quantity":7}' | \
  grpcurl -plaintext -d @ localhost:9092 shop.v1.InventoryService/Replenish
```

Créer une commande puis copier l'identifiant reçu :

```bash
grpcurl -plaintext -d '{"customer":"Alice","lines":[{"sku":"BOOK-001","quantity":2},{"sku":"ELEC-001","quantity":1}]}' \
  localhost:9093 shop.v1.OrderService/CreateOrder

grpcurl -plaintext -d '{"orderId":"IDENTIFIANT_RECU"}' localhost:9093 shop.v1.OrderService/GetOrder
```

La commande coûte 15 570 centimes, soit 155,70 €. Pour un lot avec succès, erreur, succès :

```bash
printf '%s\n' \
  '{"customer":"Alice","lines":[{"sku":"BOOK-001","quantity":1}]}' \
  '{"customer":"Alice","lines":[]}' \
  '{"customer":"Alice","lines":[{"sku":"ELEC-001","quantity":1}]}' | \
  grpcurl -plaintext -d @ localhost:9093 shop.v1.OrderService/CreateOrders
```

## Tests

`mvn verify` à la racine du TP exécute les tests d'intégration dans le processus, sans port réseau. Les tests de commandes utilisent des serveurs catalogue et stock simulés. Ils vérifient les flux, les montants, les erreurs, les délais, l'isolation d'un échec et les réservations concurrentes ; Un scénario de bout en bout a également été vérifié avec les trois vrais services : découverte, liste des livres, réapprovisionnement, création et relecture d’une commande et refus sans réservation partielle.
