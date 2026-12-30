# S2 — Option A : `StockMovement` + `Alert.recall` facultatif

Guide pas à pas : ce qu'il faut écrire et pourquoi (chaque membre doit pouvoir l'expliquer à la soutenance).

Écart total avec le diagramme de MOGUO :
- 1 multiplicité modifiée (`Recall — Alert`) ;
- 1 classe et 1 énumération ajoutées (`StockMovement`, `MovementType`) ;
- 2 associations obligatoires et 1 facultative.

---

## Étape 0 — Préparer la branche

1. Partir de la branche courante (`feature/db-config`) ou en créer une dédiée :
   `git checkout -b feature/stock-movement`
2. Vérifier que le projet compile avant de toucher à quoi que ce soit :
   `./mvnw -q -DskipTests compile`

---

## Étape 1 — Rendre l'alerte indépendante du rappel

**Pourquoi :** le diagramme impose `Recall 1 — * Alert`, donc une alerte de stock bas ou de péremption proche ne peut pas exister sans rappel. Le sujet exige pourtant ces alertes.

**Fichier :** `src/main/java/com/example/SolvanaPharma/alert/Alert.java`

Sur le champ `recall` (lignes 44-46 actuellement) :

| Avant | Après |
|---|---|
| `@ManyToOne(fetch = FetchType.LAZY, optional = false)` | `@ManyToOne(fetch = FetchType.LAZY)` |
| `@JoinColumn(name = "recall_id", nullable = false)` | `@JoinColumn(name = "recall_id")` |

Rien d'autre à changer : ni le getter, ni le setter, ni `Recall.addAlert()` / `removeAlert()`.

✅ **Contrôle :** `./mvnw -q -DskipTests compile` passe.

---

## Étape 2 — Créer l'énumération `MovementType`

**Fichier à créer :** `src/main/java/com/example/SolvanaPharma/stock/MovementType.java`

- Package : `com.example.SolvanaPharma.stock`
- `public enum MovementType` avec 3 valeurs, dans cet ordre : `IN`, `OUT`, `ADJUSTMENT`
- Même forme que `batch/BatchStatus.java`.

> Pas de `TRANSFER` : un transfert = un `OUT` sur la ligne de départ + un `IN` sur la ligne d'arrivée.

---

## Étape 3 — Créer l'entité `StockMovement`

**Fichier à créer :** `src/main/java/com/example/SolvanaPharma/stock/StockMovement.java`

Prendre `Stock.java` comme modèle de style (import `jakarta.persistence.*`, noms de colonnes en snake_case, commentaires d'association du type `// Stock 1 -- history -- * StockMovement`).

### 3.1 En-tête de classe

- `@Entity`
- `@Table(name = "stock_movement")`

### 3.2 Champs

| # | Champ Java | Type | Annotations |
|---|---|---|---|
| 1 | `idMovement` | `Integer` | `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)`, `@Column(name = "id_movement")` |
| 2 | `type` | `MovementType` | `@Enumerated(EnumType.STRING)`, `@Column(nullable = false, length = 20)` |
| 3 | `quantity` | `Integer` | `@Column(nullable = false)` — **signée** : `> 0` pour IN, `< 0` pour OUT, l'un ou l'autre pour ADJUSTMENT |
| 4 | `reason` | `String` | `@Column(length = 255)` |
| 5 | `date` | `LocalDateTime` | `@Column(nullable = false, updatable = false)` |
| 6 | `stock` | `Stock` | `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "id_stock", nullable = false)` |
| 7 | `performedBy` | `User` | `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "id_user", nullable = false)` |
| 8 | `shipment` | `Shipment` | `@ManyToOne(fetch = FetchType.LAZY)`, `@JoinColumn(name = "shipment_id")` — **facultatif** (« caused by ») |

Imports nécessaires : `com.example.SolvanaPharma.user.User`, `com.example.SolvanaPharma.shipment.Shipment`, `java.time.LocalDateTime`.

### 3.3 Constructeurs

1. Un constructeur **sans argument** `public` (ou `protected`) : obligatoire pour JPA.
2. Un constructeur **complet** : `(Stock stock, MovementType type, Integer quantity, String reason, User performedBy, Shipment shipment)`.
   - Optionnel : une seconde version sans `shipment` pour les mouvements manuels (UC03).

### 3.4 Date automatique

Une méthode `protected void onCreate()` annotée `@PrePersist` qui met `date = LocalDateTime.now()` **si `date` est null** (même principe que `User.onCreate()`).

### 3.5 Accesseurs — journal en ajout seul

- **Getters** pour les 8 champs.
- **Aucun setter.** Un mouvement ne se modifie jamais ; une erreur se corrige par un nouvel `ADJUSTMENT` inverse. C'est un choix à expliquer à la soutenance (immutabilité, intégrité de la traçabilité).

### 3.6 `toString()`

Comme les autres entités : `idMovement`, `type`, `quantity`, `reason`, `date`. **Ne pas** y mettre `stock`, `performedBy` ni `shipment` (associations LAZY → chargement ou exception hors transaction).

### 3.7 Ce qu'il ne faut PAS faire

- ❌ Ajouter une `List<StockMovement>` dans `Stock` : association unidirectionnelle voulue, l'historique viendra d'un repository.
- ❌ `cascade` sur les `@ManyToOne` : un mouvement ne crée ni ne supprime de stock, d'utilisateur ou d'expédition.

✅ **Contrôle :** `./mvnw -q -DskipTests compile` passe.

---

## Étape 4 — Base de données (à faire au S3)

Avec `spring.jpa.hibernate.ddl-auto=none`, Hibernate ne crée pas la table : il faudra l'ajouter dans `src/main/resources/db/init_solvanapharma.sql`.

⚠️ Le script ne contient aujourd'hui que 8 tables (`supplier`, `site`, `distribution_center`, `client`, `users`, `product`, `stock`, `batch`). La FK `shipment_id` exige que la table des expéditions existe d'abord. Ordre à respecter au S3 :

1. Ajouter les tables manquantes (`transport_modes`, `orders`, `shipments`, `recalls`, `alerts`, …).
2. Puis `stock_movement` avec :
   - `id_movement` identity PK ;
   - `type` VARCHAR(20) NOT NULL, `CHECK (type IN ('IN','OUT','ADJUSTMENT'))` ;
   - `quantity` INTEGER NOT NULL, `CHECK (quantity <> 0)` ;
   - `reason` VARCHAR(255) ;
   - `date` TIMESTAMP NOT NULL ;
   - `id_stock` FK → `stock` NOT NULL, `id_user` FK → `users` NOT NULL, `shipment_id` FK → `shipments` NULL ;
   - index sur `id_stock` et `shipment_id`.
3. Dans `alerts`, la colonne `recall_id` doit être **nullable**.
4. Ajouter `DROP TABLE IF EXISTS stock_movement CASCADE;` dans le bloc de nettoyage.
5. Recaler la séquence (`setval`) comme pour les autres tables.

---

## Étape 5 — Vérifier le mapping

1. Compilation : `./mvnw -q -DskipTests compile`.
2. Mapping contre une vraie base (une fois les tables créées au S3) : lancer l'application avec `spring.jpa.hibernate.ddl-auto=validate` sur une base PostgreSQL **locale ou jetable**, jamais sur la base Aiven partagée. Hibernate échoue au démarrage si une colonne, un type ou une FK ne correspond pas.
3. La CI (`.github/workflows/ci.yml`) relance `mvnw verify` à chaque push et PR.

---

## Étape 6 — Règles à coder plus tard dans les services (rappel, pas dans l'entité)

1. Toute modification de `Stock.quantity` crée un `StockMovement` dans **la même transaction**.
2. Invariant : `Σ quantity` des mouvements d'une ligne de stock = `Stock.quantity` → bon test unitaire.
3. `OUT` refusé si le lot est `EXPIRED`, `QUARANTINE` ou `RECALLED`, ou si le stock passerait sous 0.
4. `reason` obligatoire pour un `ADJUSTMENT`.
5. Livraison d'une expédition (UC07) → `IN` sur le site destinataire avec `shipment` renseigné.

---

## Étape 7 — Journal des modifications (Report.md, en anglais)

À coller dans la section *Design change log* :

> **Alert → Recall multiplicity changed from 1 to 0..1.** The ISM diagram (`Recall 1 — * Alert`) makes every alert depend on a recall, but the brief requires low-stock and near-expiry alerts that have nothing to do with a recall. The association is kept, only its lower bound changes.

> **Added `StockMovement` (+ `MovementType` enum).** The brief requires "stock visibility … with stock movements" and full batch traceability, but the ISM class diagram only stores the current quantity (`Stock.quantity`, `lastUpdate`). An append-only movement log linked to `Stock`, `User` and optionally `Shipment` records every IN/OUT/ADJUSTMENT, lets us rebuild any stock level and trace which sites received a batch even after it was consumed. No existing class or association was modified.

---

## Étape 8 — Commit

1. `git add src/main/java/com/example/SolvanaPharma/alert/Alert.java src/main/java/com/example/SolvanaPharma/stock/MovementType.java src/main/java/com/example/SolvanaPharma/stock/StockMovement.java`
2. `git commit -m "Add StockMovement and make Alert.recall optional"`
3. Pousser et ouvrir une PR relue par le binôme (plan d'équipe : chaque PR est relue).

---

## Checklist finale

- [ ] `Alert.recall` : `optional = false` et `nullable = false` retirés
- [ ] `MovementType` : `IN`, `OUT`, `ADJUSTMENT`
- [ ] `StockMovement` : 8 champs, `@Table(name = "stock_movement")`
- [ ] Constructeur vide + constructeur complet
- [ ] `@PrePersist` qui remplit `date`
- [ ] Getters seulement, aucun setter
- [ ] Pas de liste de mouvements dans `Stock`, pas de cascade
- [ ] `./mvnw compile` OK
- [ ] Entrées ajoutées au journal des modifications
- [ ] Table SQL notée pour le S3
