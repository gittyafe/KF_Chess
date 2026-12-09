# KF Chess – Distributed Real-Time Multiplayer Chess

A "Kung-Fu Chess" game: there are no turns, both players move at the same time, and every piece has its own cooldown. A client-server system with an authoritative server, a message bus between services, matchmaking by rating, and a desktop client.

## Highlights

- **Event-driven architecture**: stateless WebSocket gateways are decoupled from stateful, authoritative game shards through a **NATS** message bus with subject-based routing.
- **Real-time game engine**: an arbiter manages the state machine of every piece (move, jump, short and long rest), and the game loop ticks only when the board actually changes.
- **Matchmaking**: ELO-based matchmaking on **Redis** sorted sets; users and ratings are stored in **PostgreSQL**.
- **Fault tolerance**: automatic client reconnect with bounded retries, and a 20-second server-side grace period before a disconnected player loses.
- **Security**: registration and login with salted PBKDF2 (HMAC-SHA256) password hashing.
- **Desktop client**: a Java Swing client with a lobby, rooms, piece animations and sound.
- **Testing**: 200+ unit tests with JUnit 5 and Mockito; SOLID principles and design patterns (Observer, Strategy, Factory, Adapter).

## Tech stack

Java 22 · Spring Boot 3.3 (WebSocket) · NATS · Redis · PostgreSQL (HikariCP) · Docker Compose · Maven · JUnit 5 · Mockito · Java Swing

## Architecture

```
Client (Swing) ──WebSocket──▶ WS Gateway ──▶ NATS event bus ──▶ Matchmaker / Game shards
                                                               │
                                          PostgreSQL (users, ELO) · Redis (matchmaking queue)
```

The full design is in [Server_Design.md](KF_Chess/Server_Design.md).

## Project structure

```
KF_Chess/src/main/java/org/example/
├── app/        entry points (desktop client, game lifecycle)
├── models/     board, pieces, states, positions
├── engines/    game engine, move history, snapshots
├── realtime/   real-time arbiter and move validity
├── rules/      move geometry
├── controllers/ local and network controllers
├── network/    WebSocket server, rooms, matchmaking, NATS bridge, client
├── database/   PostgreSQL and Redis access, ELO and password hashing
└── view/       Swing UI: board rendering, animations, sound
```

## Running locally

Requirements: Java 22+, Maven, Docker.

```bash
cd KF_Chess
docker compose up -d          # PostgreSQL, Redis and NATS
mvn spring-boot:run -Dspring-boot.run.mainClass=org.example.network.server.connection.ServerApplication
mvn exec:java                 # in another terminal: the desktop client (connects to ws://localhost:8080/chess)
```

Run the tests with `mvn test`.

## Author

Gitty Notovich (Yafe) – [GitHub](https://github.com/gittyafe)
