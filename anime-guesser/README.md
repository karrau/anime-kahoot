# Anime Guesser

Anime Guesser is a browser-based multiplayer anime opening quiz. A host creates a lobby and chooses anime openings; players join with a game code, watch timed rounds, and score points by identifying the anime. The project has a Vue 3 and TypeScript frontend and a Java 25 / Spring Boot REST API backed by PostgreSQL.

## Requirements

- Java 25 JDK
- Node.js and npm
- Docker with Docker Compose (for the local PostgreSQL database)

## Run locally

Start the database from the backend directory:

```powershell
cd anime-guesser
docker compose up -d db
```

In a second terminal, start the backend from `anime-guesser`:

```powershell
.\gradlew.bat bootRun
```

The API listens on `http://localhost:8080`. Flyway runs database migrations at startup. The database connection and local development defaults are configured in `src/main/resources/application.properties`; PostgreSQL is defined in `docker-compose.yml`.

In a third terminal, start the frontend from the repository's `frontend` directory:

```powershell
cd frontend
npm install
npm run dev
```

Open the local URL printed by Vite (by default, `http://localhost:5173`). The Vite development server proxies `/api` requests to `http://localhost:8080`, so keep the backend running while using the frontend.

To stop PostgreSQL, run `docker compose down` from `anime-guesser`. Add `-v` only if you also want to delete its persisted database volume.

## API documentation

- Swagger UI: [http://localhost:8080/swagger-ui](http://localhost:8080/swagger-ui)
- OpenAPI JSON: [http://localhost:8080/api-docs](http://localhost:8080/api-docs)

Register through the frontend or with `POST /api/v1/register`, then log in with `POST /api/v1/login`. The API returns a JWT used for authenticated requests. Swagger UI has an **Authorize** dialog for trying protected endpoints.

## Main API routes

| Method | Route | Purpose |
| --- | --- | --- |
| `POST` | `/api/v1/register` | Register a player |
| `POST` | `/api/v1/login` | Log in and get a JWT |
| `GET` | `/api/v1/anime` | List available anime |
| `POST` | `/api/v1/game/create` | Create a game lobby |
| `POST` | `/api/v1/game/join` | Join a lobby by code |
| `POST` | `/api/v1/game/{id}/start` | Start a game (host) |
| `POST` | `/api/v1/game/{id}/answer` | Submit an answer |
| `POST` | `/api/v1/game/{id}/round/close` | Close the current round (host) |
| `GET` | `/api/v1/game/{id}` | Get game state |
| `GET` | `/api/v1/game/{id}/round/current` | Get active round details |
| `GET` | `/api/v1/game/{id}/leaderboard` | Get player scores |
| `POST` | `/api/v1/game/{id}/round/next` | Advance or finish a game (host) |

API requests use JSON. Authenticated requests send `Authorization: Bearer <token>`.

## Configuration

Spring Boot settings can be overridden with environment variables or command-line properties. Key settings include:

- `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`
- `JWT_SECRET` (use a private secret of at least 32 bytes outside local development)
- `GAME_ROUND_DURATION_SEC` (default: 30 seconds)
- `GAME_ROUND_AUTO_CLOSE_INTERVAL_MS` (default: 1000 ms)

## Build and tests

Build the frontend from `frontend`:

```powershell
npm run build
```

Run backend tests from `anime-guesser`:

```powershell
.\gradlew.bat test
```

Some backend integration tests use Testcontainers and need Docker available.
