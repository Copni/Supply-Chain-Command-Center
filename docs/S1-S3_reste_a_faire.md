# Reste à faire jusqu'au S3 (inclus)

Suite de `S2_option_A_StockMovement.md`. Principe retenu : **rester au plus près du diagramme de MOGUO** ; les seuls écarts sont ceux qui sont indispensables pour couvrir le sujet, et chacun va dans le *design change log*.

Le DDL attendu par les entités actuelles a été généré par Hibernate (sans base) le 2026-12-09 ; les noms de tables et de colonnes de la partie S3 en sont tirés. Pour le régénérer après une modification d'entité, voir l'annexe A.

---

## Où on en est

| Tâche | État |
|---|---|
| S1 · Projet Spring Boot, dépôt | ✅ |
| S1 · CI (`.github/workflows/ci.yml`) | ✅ écrite, **pas commitée** |
| S1 · Couches controller / service / repository | ⏸ reportée (décision d'équipe) |
| S2 · Entités du diagramme de base | ✅ |
| S2 · Option A (`StockMovement`, `Alert.recall` 0..1) | ✅ codée, **pas commitée** |
| S2 · Écarts restants | ❌ voir partie 2 |
| S3 · Script d'initialisation | ⚠️ 8 tables sur 19, données à revoir — voir partie 3 |

---

## Partie 1 — S1 : finaliser

1. Commiter la CI et le wrapper exécutable :
   `git add .github/workflows/ci.yml mvnw`
   `git commit -m "Add GitHub Actions CI (build + tests on PostgreSQL)"`
2. Commiter l'option A :
   `git add src/main/java/com/example/SolvanaPharma/alert/Alert.java src/main/java/com/example/SolvanaPharma/stock/`
   `git commit -m "Add StockMovement and make Alert.recall optional"`
3. Pousser et vérifier que le workflow **CI** passe au vert dans l'onglet *Actions* de GitHub.

> La CI sera renforcée en fin de S3 (étape 3.9) pour charger le script et valider le mapping.

---

## Partie 2 — S2 : derniers écarts

### 2.1 Alerte « péremption proche » (obligatoire)

**Problème :** le sujet exige des alertes de stock bas **et** de lots proches de la péremption. `AlertType` = `STOCK, DELAY, TEMPERATURE, QUALITY, RECALL` : rien pour la péremption.

**À faire :** dans `alert/AlertType.java`, ajouter la valeur `EXPIRY` (garder `STOCK` pour le stock bas).

**Change log :**
> **Added `EXPIRY` to `AlertType`.** The brief requires near-expiry alerts; the ISM enumeration only had a generic `STOCK` type, kept for low-stock alerts.

### 2.2 Nom de colonne `cold_chainok` (conseillé)

**Problème :** la stratégie de nommage de Spring transforme `coldChainOK` (dans `Recommendation`) en colonne `cold_chainok`. Ça marche, mais c'est illisible dans le script et en soutenance.

**À faire :** sur le champ `coldChainOK` de `recommendation/Recommendation.java`, ajouter `@Column(name = "cold_chain_ok")`. Le nom Java ne change pas.

> Si vous ne le faites pas, la table `recommendations` du S3 doit utiliser `cold_chainok`.

### 2.3 Conventions d'usage à acter en équipe (pas de code)

Ces règles remplacent des classes que le diagramme n'a pas. Elles conditionnent le jeu de données du S3 et les futurs services : **à valider en équipe avant d'attaquer le S3**.

| # | Convention | Ce qu'elle permet |
|---|---|---|
| C1 | **Un lot par ligne de stock** : chaque `Stock` contient exactement un `Batch`. `Stock.quantity` = quantité de ce lot sur ce site. | Stock « par site et par lot » exigé par le sujet. |
| C2 | **Le lot est recopié sur chaque site qui le reçoit** : même `name` (numéro de lot), même `expiry_date`, même `id_product`, nouvelle ligne `batch` rattachée au `stock` du site. Une ligne de stock vide n'est jamais supprimée (quantité 0). | Traçabilité : les sites qui ont reçu le lot X = les `stock` dont le `batch.name` = X. |
| C3 | **Statut d'un lot = statut de toutes ses copies.** Quarantaine ou rappel d'un lot ⇒ toutes les lignes `batch` portant ce `name` changent de statut. `Recall.batch` pointe vers la copie du centre de distribution d'origine. | Rappel réseau sans classe supplémentaire. |
| C4 | **Région = pays** (`Site.country`). Le périmètre d'un Regional Planner = les sites du pays de son site de rattachement (`User → Site`). | Contrôle « site or region » du sujet sans classe `Region`. |
| C5 | **Problème qualité** = lot passé en `QUARANTINE` (C3) + `Alert` de type `QUALITY` + `AuditLog` de la décision. | « Handle a quality issue » sans classe `QualityIssue`. |
| C6 | **Origine d'une expédition** = le `StockMovement` de type `OUT` lié à cette expédition (`shipment_id`), sur une ligne de stock d'un centre de distribution. Livraison = `IN` sur le site destinataire avec le même `shipment_id`. | `Shipment` n'a pas de centre de départ dans le diagramme ; FEFO et traçabilité historique. |
| C7 | **Paramètres de la règle de transport** (coût au km, délai moyen) en **configuration** (`application.properties`), indexés par `TransportMode.id`. | Recommandation coût / délai / chaîne du froid sans modifier `TransportMode`. |
| C8 | **Rôle QUALITY** : réseau entier, `id_site` à NULL. **SUPPLIER** : `id_supplier` obligatoire. **PARTNER** : aucun rattachement (le diagramme ne prévoit pas de transporteur). | Invariants de rattachement des rôles. |

**Change log :** une entrée par convention (C1 à C8), même format que celles de l'option A.

### 2.4 Créer `Report.md`

Le sujet (§8.1) l'impose à la racine du projet. Pour l'instant, créer au moins la section **Design change log** avec :
- les 2 entrées de l'option A (texte dans `S2_option_A_StockMovement.md`, étape 7) ;
- l'entrée 2.1 ;
- les conventions C1 à C8.

### 2.5 Contrôle de fin de S2

- [ ] `AlertType.EXPIRY` ajouté
- [ ] `@Column(name = "cold_chain_ok")` ajouté (ou décision de garder `cold_chainok`)
- [ ] Conventions C1–C8 validées en équipe
- [ ] `Report.md` créé avec le change log
- [ ] `./mvnw -q -DskipTests compile` OK
- [ ] Régénérer le DDL attendu (annexe A) et le garder sous la main pour le S3
- [ ] Commit : `git commit -m "Align alert types and document design conventions"`

---

## Partie 3 — S3 : jeu de données et script d'initialisation (livrable 8.3)

Fichier : `src/main/resources/db/init_solvanapharma.sql` (actuellement **non suivi par git**).

### 3.1 Règles générales

- **Données 100 % fictives** (sujet §8.3) : noms, e-mails en `.test`, téléphones factices.
- **Jamais exécuter le script sur la base Aiven partagée sans accord de l'équipe** : il commence par `DROP TABLE … CASCADE`.
- **Dates relatives** pour tout ce qui dépend d'aujourd'hui (péremption proche, expéditions en cours, alertes récentes) : `CURRENT_DATE + 20`, `NOW() - INTERVAL '3 days'`… Sinon la démo de janvier n'aura plus de lot « proche de la péremption ».
- Ids explicites dans les `INSERT` (lisibilité des FK), puis `setval` en fin de script.

### 3.2 Schéma : tables à ajouter

Ordre de création (dépendances) et de suppression (inverse) :

```
supplier, site, distribution_center, client, users, product, stock, batch      (existantes)
transport_modes → orders → order_suppliers → order_stocks → shipments
→ recommendations → stock_movement → recalls → alerts → alert_recipients → audit_logs
```

Dans le bloc *Nettoyage*, ajouter les `DROP TABLE IF EXISTS … CASCADE` des 11 nouvelles tables **avant** les existantes.

Colonnes attendues par les entités (types PostgreSQL) :

| Table | Colonnes | Contraintes |
|---|---|---|
| `transport_modes` | `id` identity PK, `type` varchar(20), `cold_chain` boolean | `type IN ('ROAD','RAIL','AIR','SEA')` |
| `orders` | `id` identity PK, `number_order` varchar(20), `date` date, `type` varchar(20), `status` varchar(20) | `type IN ('PURCHASE','TRANSFER','RESTOCK')` ; `status IN ('CREATED','CONFIRMED','IN_PROGRESS','SHIPPED','DELIVERED','CANCELLED')` ; `number_order` UNIQUE conseillé |
| `order_suppliers` | `order_id` → `orders`, `supplier_id` → `supplier` | PK (`order_id`, `supplier_id`) |
| `order_stocks` | `order_id` → `orders`, `stock_id` → `stock` | PK (`order_id`, `stock_id`) |
| `shipments` | `id` identity PK, `number_ship` varchar(20), `date` date, `estimated_arrival` timestamp, `status` varchar(20), `cost` numeric(19,2), `order_id` NOT NULL → `orders`, `destination_site_id` NOT NULL → `site`, `transport_mode_id` NOT NULL → `transport_modes` | `status IN ('PLANNED','IN_TRANSIT','DELAYED','DELIVERED','CANCELLED')` ; `cost >= 0` |
| `recommendations` | `id` identity PK, `estimated_cost` numeric(19,2), `estimated_delay` integer, `cold_chain_ok` boolean (voir 2.2), `status` varchar(20), `shipment_id` NOT NULL → `shipments`, `suggested_transport_mode_id` NOT NULL → `transport_modes`, `reviewer_id` → `users` | `status IN ('PENDING','ACCEPTED','REJECTED','APPLIED')` |
| `stock_movement` | `id_movement` identity PK, `type` varchar(20) NOT NULL, `quantity` integer NOT NULL, `reason` varchar(255), `date` timestamp NOT NULL, `id_stock` NOT NULL → `stock`, `id_user` NOT NULL → `users`, `shipment_id` → `shipments` | `type IN ('IN','OUT','ADJUSTMENT')` ; `quantity <> 0` |
| `recalls` | `id` identity PK, `date` timestamp, `reason` varchar(500), `status` varchar(20), `batch_id` NOT NULL → `batch`, `triggered_by_id` NOT NULL → `users` | `status IN ('DRAFT','ACTIVE','COMPLETED','CANCELLED')` |
| `alerts` | `id` identity PK, `type` varchar(20), `date` timestamp, `message` varchar(500), `status` varchar(20), `recall_id` → `recalls` **NULL autorisé**, `stock_id` → `stock`, `shipment_id` → `shipments` | `type IN ('STOCK','EXPIRY','DELAY','TEMPERATURE','QUALITY','RECALL')` ; `status IN ('OPEN','ACKNOWLEDGED','RESOLVED','DISMISSED')` |
| `alert_recipients` | `alert_id` → `alerts`, `user_id` → `users` | PK (`alert_id`, `user_id`) |
| `audit_logs` | `id` identity PK, `date` timestamp, `action` varchar(40) NOT NULL, `details` varchar(500), `author_id` NOT NULL → `users`, `target_id` → `users` | — |

Index à créer : toutes les FK (`order_id`, `stock_id`, `shipment_id`, `id_stock`, `batch_id`, `recall_id`…) + `batch (name)` (recherche de traçabilité, C2).

Contraintes en plus sur les tables existantes :
- `stock` : `CHECK (quantity >= 0)` (déjà là).
- `batch` : rendre `expiry_date` **NOT NULL** (le FEFO en dépend).
- `users` : le CHECK `role` garde `QUALITY` (valeur de l'enum `Role`).

### 3.3 Données de référence : coller à l'échelle du sujet

Le sujet donne une échelle « illustrative (adjustable) » : **5 pays, 8 centres de distribution, 10 fournisseurs, 4 modes de transport**, environ 250 points de délivrance. Le script actuel a 20 centres (19 en France), 20 fournisseurs, 20 clients.

À cause de **C4 (région = pays)**, il faut des sites dans plusieurs pays, sinon tous les planners voient tout.

| Donnée | Cible conseillée |
|---|---|
| Pays | 5 : France, Germany, Spain, Italy, United States (la figure du sujet cite Lyon, Frankfurt, Memphis) |
| Centres de distribution | 8 répartis sur les 5 pays, au moins 1 avec `cold_storage = TRUE` par pays |
| Clients | 30 à 50 (pharmacies, hôpitaux, cliniques) répartis sur les 5 pays — inutile d'aller à 250 |
| Fournisseurs | 10 |
| Produits | garder les 20 (dont 6 sensibles à la température) |
| Modes de transport | 4 lignes : `ROAD` froid (camion frigorifique), `AIR` froid (fret aérien température contrôlée), `ROAD` non froid (camion standard), `ROAD` froid (coursier spécialisé). Le coût et le délai de chacun vont en configuration (C7). |

### 3.4 Utilisateurs et identifiants de test

1. Un mot de passe de test commun, par exemple `Solvana2026!`.
2. Générer **un** hash BCrypt de ce mot de passe et le mettre dans la colonne `password` de tous les comptes de test :
   - avec Apache : `htpasswd -bnBC 10 "" 'Solvana2026!' | tr -d ':\n'` ;
   - ou un générateur BCrypt en ligne (donnée fictive, sans risque).
   `BCryptPasswordEncoder` de Spring accepte les préfixes `$2a$`, `$2b$` et `$2y$`.
3. Au moins **un compte ACTIVE par rôle**, plus des cas limites : un compte `PENDING`, un compte `INACTIVE`.
4. Rattachements conformes à C4 et C8 :
   - `PHARMACIST` → un client ;
   - `REGIONAL_PLANNER` → un centre de distribution, **un planner par pays** ;
   - `QUALITY` et `ADMIN` → `id_site` NULL ;
   - `SUPPLIER` → `id_supplier` ;
   - `PARTNER` → rien.
5. Recopier la liste e-mail / rôle / mot de passe dans `Report.md` (sujet §8.1 f, *credentials*).

### 3.5 Stock et lots (C1, C2)

1. **Une ligne `stock` = un lot.** Le script actuel met les lots 1 et 2 dans le stock 1 : créer une seconde ligne de stock pour le lot 2.
2. `batch.id_product` = `stock.id_product` de la ligne qui le contient, toujours.
3. Produits sensibles à la température : leur stock en centre de distribution uniquement sur un site `cold_storage = TRUE`.
4. Prévoir des **scénarios** visibles en démo :

| Scénario | Données |
|---|---|
| Stock bas | 3 ou 4 lignes avec `quantity < threshold` |
| Péremption proche | 3 lots avec `expiry_date` = `CURRENT_DATE + 10..30` |
| Lot expiré | 1 lot `EXPIRED`, `expiry_date` passée |
| Quarantaine | 1 lot `QUARANTINE`, présent sur 2 sites (C2, C3) |
| Rappel | 1 lot `RECALLED`, présent sur **1 centre + 3 clients dans 2 pays** (cible de UC11) |
| FEFO | 1 produit avec 2 ou 3 lots de péremptions différentes dans le même centre |
| Ligne vide | 1 ligne de stock à 0 (lot entièrement consommé, gardé pour la traçabilité) |

### 3.6 Commandes, expéditions, recommandations

1. **Commandes** (~15) : tous les `status` représentés ; chacune liée à 1 ou 2 fournisseurs (`order_suppliers`) et aux lignes de stock **destinataires** qu'elle réapprovisionne (`order_stocks`).
2. **Expéditions** (~12) : une par commande non `CREATED` / `CANCELLED`. Répartition : `PLANNED`, `IN_TRANSIT`, au moins 1 `DELAYED`, plusieurs `DELIVERED`.
   - `destination_site_id` = site des lignes de `order_stocks` de la commande.
   - **Chaîne du froid :** si la commande touche un produit sensible, `transport_mode_id` doit être un mode `cold_chain = TRUE`.
   - `estimated_arrival` relative à `NOW()` pour les expéditions en cours.
3. **Recommandations** : au moins une par expédition ; `cold_chain_ok` cohérent avec le mode suggéré et les produits ; quelques `ACCEPTED`, une `REJECTED` avec `reviewer_id` = un planner.

### 3.7 Mouvements de stock (option A, C6)

L'invariant à respecter **pour chaque ligne de stock** :

```
SUM(stock_movement.quantity WHERE id_stock = X) = stock.quantity
```

1. Pour chaque ligne de stock : un `IN` initial (`reason = 'Initial stock'`) dont la quantité amène au niveau voulu, `id_user` = un admin.
2. Pour chaque expédition `DELIVERED` (et `IN_TRANSIT` pour la sortie) :
   - un `OUT` négatif sur la ligne du **centre de distribution d'origine**, `shipment_id` renseigné ;
   - (si `DELIVERED`) un `IN` positif sur la ligne du **site destinataire**, même `shipment_id`.
3. Quelques `OUT` de délivrance en pharmacie (`reason = 'Dispensed'`), `id_user` = le pharmacien du site.
4. 2 ou 3 `ADJUSTMENT` avec motif (« casse », « inventaire »).
5. Les quantités de `stock` sont **calculées** à partir des mouvements : écrire les mouvements d'abord, puis vérifier avec la requête du 3.10.

### 3.8 Rappels, alertes, audit

1. **Rappel** : 1 `ACTIVE` sur le lot `RECALLED` (C3 : `batch_id` = sa copie au centre d'origine), `triggered_by_id` = un compte `QUALITY` ; éventuellement 1 `DRAFT`.
2. **Alertes** :
   - `STOCK` sur chaque ligne sous le seuil (`stock_id`) ;
   - `EXPIRY` sur chaque lot proche de la péremption (`stock_id` de sa ligne) ;
   - `RECALL` liées au rappel (`recall_id`), une par site touché ;
   - `DELAY` sur l'expédition `DELAYED` (`shipment_id`) ;
   - `QUALITY` sur le lot en quarantaine ;
   - statuts variés (`OPEN`, `ACKNOWLEDGED`, `RESOLVED`).
3. **Destinataires** (`alert_recipients`) : les pharmaciens du site concerné, le planner du pays, les comptes `QUALITY` pour `RECALL` / `QUALITY`, un admin.
4. **Audit** : création de quelques comptes (`target_id`), déclenchement du rappel, mise en quarantaine, ajustements de stock.

### 3.9 Chargement et CI

1. **Méthode d'initialisation (livrable 8.3)** : `psql -h <hôte> -U <user> -d <base> -f src/main/resources/db/init_solvanapharma.sql`. La documenter dans le README (§8.1 g).
2. **Renforcer la CI** pour vérifier que script et entités restent alignés, dans `.github/workflows/ci.yml`, avant l'étape *Build et tests* :
   - une étape qui installe le client PostgreSQL (`sudo apt-get install -y postgresql-client`) et exécute le script sur le service `postgres` (`PGPASSWORD=ci psql -h localhost -U ci -d solvanapharma -v ON_ERROR_STOP=1 -f src/main/resources/db/init_solvanapharma.sql`) ;
   - la variable d'environnement `SPRING_JPA_HIBERNATE_DDL_AUTO: validate` sur l'étape de build.
   Résultat : le test `contextLoads` échoue si une table, une colonne ou un type ne correspond pas aux entités.

### 3.10 Requêtes de contrôle (à lancer après chaque modification du script)

Chacune doit renvoyer **0 ligne** :

```sql
-- C1 : un seul lot par ligne de stock
SELECT id_stock FROM batch GROUP BY id_stock HAVING COUNT(*) > 1;

-- Lot et stock sur le même produit
SELECT b.id_batch FROM batch b JOIN stock s ON s.id_stock = b.id_stock
WHERE b.id_product <> s.id_product;

-- C2 : copies d'un même lot cohérentes
SELECT name FROM batch GROUP BY name
HAVING COUNT(DISTINCT expiry_date) > 1 OR COUNT(DISTINCT id_product) > 1 OR COUNT(DISTINCT status) > 1;

-- Option A : somme des mouvements = quantité
SELECT s.id_stock FROM stock s LEFT JOIN stock_movement m ON m.id_stock = s.id_stock
GROUP BY s.id_stock, s.quantity HAVING COALESCE(SUM(m.quantity), 0) <> s.quantity;

-- Chaîne du froid : produit sensible expédié sans mode froid
SELECT DISTINCT sh.id FROM shipments sh
JOIN transport_modes t ON t.id = sh.transport_mode_id
JOIN order_stocks os ON os.order_id = sh.order_id
JOIN stock s ON s.id_stock = os.stock_id
JOIN product p ON p.id_product = s.id_product
WHERE p.temperature_sensitive AND NOT t.cold_chain;

-- Produit sensible stocké dans un centre sans froid
SELECT s.id_stock FROM stock s
JOIN distribution_center dc ON dc.id_site = s.id_site
JOIN product p ON p.id_product = s.id_product
WHERE p.temperature_sensitive AND NOT dc.cold_storage;

-- C8 : rattachements des rôles
SELECT id_user FROM users
WHERE (role = 'PHARMACIST' AND id_site IS NULL)
   OR (role = 'REGIONAL_PLANNER' AND id_site IS NULL)
   OR (role = 'SUPPLIER' AND id_supplier IS NULL)
   OR (role IN ('ADMIN', 'QUALITY') AND id_site IS NOT NULL);
```

### 3.11 Contrôle de fin de S3

- [ ] 19 tables créées, `DROP` dans l'ordre inverse
- [ ] Données à l'échelle du sujet (5 pays, 8 CD, 10 fournisseurs, 4 modes)
- [ ] Hash BCrypt réel, un compte actif par rôle, identifiants recopiés dans `Report.md`
- [ ] Tous les scénarios de 3.5 présents
- [ ] Mouvements cohérents (invariant de 3.7)
- [ ] Rappel, alertes de chaque type, destinataires, audit
- [ ] Dates relatives pour péremption et expéditions en cours
- [ ] `setval` pour les 14 tables à identité
- [ ] Les 7 requêtes de 3.10 renvoient 0 ligne
- [ ] Script exécuté sur une base **locale ou jetable** sans erreur (`-v ON_ERROR_STOP=1`)
- [ ] CI renforcée (3.9) et au vert
- [ ] README : section d'initialisation de la base
- [ ] Commit : `git add src/main/resources/db/init_solvanapharma.sql` puis `git commit -m "Add full database init script with fictional dataset"`

---

## Annexe A — Régénérer le DDL attendu par les entités

Sans base de données, depuis la racine du projet (Git Bash) :

```bash
DB_URL="jdbc:postgresql://localhost:1/none" DB_USERNAME=x DB_PASSWORD=x \
./mvnw -q spring-boot:run -Dspring-boot.run.arguments="\
--spring.main.web-application-type=none \
--spring.config.import= \
--spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
--spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect \
--spring.jpa.properties.jakarta.persistence.schema-generation.scripts.action=create \
--spring.jpa.properties.jakarta.persistence.schema-generation.scripts.create-target=expected_schema.sql \
--spring.jpa.properties.hibernate.format_sql=true"
```

Le fichier `expected_schema.sql` contient les `CREATE TABLE` exacts attendus par Hibernate. Ne pas le commiter : c'est une référence pour écrire le script, pas le script lui-même (il n'a ni données, ni `DROP`, ni noms de contraintes lisibles).
