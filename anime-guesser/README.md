# Anime Guesser

Anime Guesser is a multiplayer anime-opening quiz. A host creates a lobby with a selection of anime, other players join with a four-digit code, and players earn points by identifying the anime during timed rounds. The backend is a Java 25 and Spring Boot REST API. It uses Spring Data JDBC, PostgreSQL, Flyway migrations, JWT authentication, and OpenAPI/Swagger UI.

## Requirements

- Java 25 (or a compatible JDK)
- Docker with Docker Compose, for the default PostgreSQL database

## Run locally

From this directory, start PostgreSQL:

```bash
docker compose up -d db
```

Then start the API:

```bash
./gradlew bootRun
```

On Windows PowerShell, use `.\gradlew.bat bootRun` instead. The API listens on `http://localhost:8080`. Flyway applies the database migrations on startup. The local database defaults are in `src/main/resources/application.properties` and `docker-compose.yml`.

Stop the database container with `docker compose down`; add `-v` only if you also want to remove its persisted database volume.

## API documentation

- Swagger UI: [http://localhost:8080/swagger-ui](http://localhost:8080/swagger-ui)
- OpenAPI JSON: [http://localhost:8080/api-docs](http://localhost:8080/api-docs)

Register via `POST /api/register`, then log in using `POST /api/login`. Copy the returned JWT into Swagger UI's **Authorize** dialog; protected endpoints require it as a Bearer token. The anime list and game endpoints require authentication. Registration and login are public.

## Main API routes

| Method | Route | Purpose |
| --- | --- | --- |
| `POST` | `/api/register` | Register a player |
| `POST` | `/api/login` | Get a JWT token |
| `GET` | `/api/v1/anime` | List available anime |
| `POST` | `/api/v1/game/create` | Create a game lobby |
| `POST` | `/api/v1/game/join` | Join a lobby by code |
| `POST` | `/api/v1/game/{id}/start` | Start a game (host) |
| `POST` | `/api/v1/game/{id}/answer` | Submit an answer |
| `POST` | `/api/v1/game/{id}/round/close` | Close an eligible round |
| `GET` | `/api/v1/game/{id}` | Get game state |
| `GET` | `/api/v1/game/{id}/round/current` | Get active round details |
| `GET` | `/api/v1/game/{id}/leaderboard` | Get player scores |
| `POST` | `/api/v1/game/{id}/round/next` | Advance or finish a game (host) |

All game API requests use JSON. Authenticated requests send `Authorization: Bearer <token>`. Request validation errors return HTTP 400; authentication failures return 401 and forbidden access returns 403. Game state conflicts and missing resources are documented on their respective Swagger operations.

## Configuration

Application settings can be overridden with Spring Boot environment variables or command-line properties. Key settings include:

- `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`
- `JWT_SECRET` (use a private secret of at least 32 bytes outside local development)
- `GAME_ROUND_DURATION_SEC` (default: 30 seconds)
- `GAME_ROUND_AUTO_CLOSE_INTERVAL_MS` (default: 1000 ms)

## Tests

Run the backend test suite with:

```bash
./gradlew test
```

Some integration tests use Testcontainers and therefore need Docker available.
