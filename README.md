# MaCompta

Application de comptabilité en partie double : plan comptable, saisie d'écritures, balance générale.

| Couche      | Technologie                                                  |
|-------------|--------------------------------------------------------------|
| Frontend    | Vue 3, Vite, TypeScript, Vue Router, Tailwind CSS, grille Bootstrap et composants Bulma |
| Backend     | Spring Boot 4.2 (Java 25), Spring Data JPA, Flyway           |
| Base        | PostgreSQL 17 de Supabase (`supabase/postgres`) sous Docker Desktop |
| Architecture | Hexagonale (ports & adaptateurs), vérifiée par ArchUnit     |

## Démarrage rapide (tout dans Docker)

Prérequis : **Docker Desktop** démarré.

```bash
docker compose --profile app up -d --build
```

- Application : <http://localhost:8081>
- API : <http://localhost:8080/api/comptes>
- Base : `localhost:54322`, base `postgres`, utilisateur `postgres`, mot de passe `postgres`

Arrêter : `docker compose --profile app down`. Effacer aussi les données : `docker compose --profile app down -v`.

## Développement

Prérequis : Docker Desktop, **JDK 25**, Node.js 22.12+ (ou 20.19+).

```bash
# 1. La base Supabase seule
docker compose up -d db

# 2. Le backend (port 8080) - Flyway crée le schéma au démarrage
cd backend
./mvnw spring-boot:run          # Windows : mvnw.cmd spring-boot:run

# 3. Le frontend (port 5173) - /api est relayé vers le backend par Vite
cd frontend
npm install
npm run dev
```

Ouvrir <http://localhost:5173>. Si le profil `app` tourne déjà, l'arrêter d'abord
(`docker compose stop backend frontend`) pour libérer le port 8080.

Variables d'environnement du backend (valeurs par défaut pour le développement) :
`DB_URL` (`jdbc:postgresql://localhost:54322/postgres`), `DB_USER` (`postgres`),
`DB_PASSWORD` (`postgres`), `SERVER_PORT` (`8080`). Pour Docker Compose, copier
`.env.example` en `.env` pour changer mot de passe et ports.

## Tests

```bash
cd backend && ./mvnw verify     # 37 tests ; Docker Desktop requis (Testcontainers)
cd frontend && npm test         # Vitest
```

| Test backend | Ce qu'il vérifie |
|---|---|
| `domain/*Test` | Règles métier pures : numéro de compte PCG, partie double, montants |
| `application/*ServiceTest` | Cas d'usage avec des adaptateurs **en mémoire** : ni Spring, ni base |
| `ArchitectureHexagonaleTest` | Le sens des dépendances (ArchUnit) |
| `ApiWebTest` | Adaptateur REST seul : codes HTTP, erreurs RFC 7807 |
| `PersistenceAdaptersTest` | Adaptateurs JPA contre un vrai PostgreSQL (Testcontainers) |
| `ParcoursComptableTest` | Bout en bout : HTTP → cas d'usage → PostgreSQL |

## Architecture hexagonale

Les dépendances pointent toujours vers le centre :
`infrastructure → application → domaine`. Le domaine et l'application sont du Java pur
(aucune annotation Spring ou JPA), ce que `ArchitectureHexagonaleTest` fait respecter.

```
backend/src/main/java/com/macompta/
├── domain/                     Cœur métier, Java pur
│   ├── model/                  Compte, NumeroCompte, Ecriture, LigneEcriture, Journal, Balance
│   └── exception/              Erreurs métier (écriture déséquilibrée, compte inconnu...)
├── application/
│   ├── port/in/                Ports entrants = cas d'usage (OuvrirCompte, SaisirEcriture...)
│   ├── port/out/               Ports sortants = besoins du métier (CompteRepository...)
│   └── service/                Implémentation des cas d'usage
└── infrastructure/
    ├── adapter/in/web/         Adaptateur entrant : contrôleurs REST, DTO, erreurs HTTP
    ├── adapter/out/persistence/ Adaptateur sortant : entités et dépôts JPA, requête de balance
    └── config/                 Câblage : instancie les services avec les adaptateurs
```

Le frontend suit le même découpage :

```
frontend/src/
├── domain/          Types et règles pures (équilibre calculé en centimes), testés avec Vitest
├── application/     Port ComptabiliteApi : ce dont l'UI a besoin
├── infrastructure/  Adaptateur HttpComptabiliteApi (fetch vers /api)
├── ui/              Vues Vue, routeur ; reçoivent le port par injection
└── main.ts          Racine de composition : branche l'adaptateur HTTP sur le port
```

Pour remplacer une technologie (autre base, API GraphQL, CLI...), on écrit un nouvel
adaptateur : le domaine et les cas d'usage ne changent pas.

## API REST

| Méthode | Chemin | Description | Erreurs |
|---|---|---|---|
| `GET`  | `/api/comptes`   | Plan comptable trié par numéro | |
| `POST` | `/api/comptes`   | `{ "numero": "512", "libelle": "Banque" }` | 400, 409 numéro pris, 422 format invalide |
| `GET`  | `/api/ecritures` | Écritures, les plus récentes d'abord | |
| `POST` | `/api/ecritures` | `{ "date", "journal": "AC/VE/BQ/OD", "libelle", "lignes": [{ "compte", "debit" \| "credit" }] }` | 400, 422 déséquilibrée ou compte inconnu |
| `GET`  | `/api/balance`   | Totaux et solde par compte mouvementé | |
| `GET`  | `/actuator/health` | État de l'application | |

Les erreurs suivent la RFC 7807 (`application/problem+json`, champs `title` et `detail`,
plus `erreurs[]` par champ pour les 400).

## Supabase

Le conteneur `db` utilise l'image officielle `supabase/postgres` : le même PostgreSQL que la
plateforme Supabase, avec ses extensions et ses rôles (`anon`, `authenticated`,
`service_role`...). Le schéma appartient au backend et est versionné par Flyway
(`backend/src/main/resources/db/migration`).

Le **Row Level Security** est activé sur toutes les tables, sans policy : si l'API REST de
Supabase (PostgREST) est ajoutée plus tard, les tables restent fermées aux rôles `anon` et
`authenticated` tant qu'aucune policy n'est écrite. Le backend se connecte avec le rôle
`postgres`, propriétaire des tables, qui n'est pas soumis au RLS.

Pour la pile Supabase complète (Studio, Auth, Storage, API REST), voir la
[CLI Supabase](https://supabase.com/docs/guides/local-development) (`supabase start`) ou le
[docker compose officiel](https://supabase.com/docs/guides/self-hosting/docker).
