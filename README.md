# KF Chess – Distributed Real-Time Multiplayer Chess

A "Kung-Fu Chess" game: there are no turns, both players move at the same time, and every piece has its own cooldown. A client-server system with an authoritative server, a message bus between services, matchmaking by rating, and a desktop client.

## Highlights

- **Event-driven architecture**: stateless WebSocket gateways are decoupled from stateful, authoritative game shards through a **NATS** message bus with subject-based routing.
- **Real-time game engine**: an arbiter manages the state machine of every piece (move, jump, short and long rest), and the game loop ticks only when the board actually changes.
- **Matchmaking**: ELO-based matchmaking on **Redis** sorted sets; users and ratings are stored in **PostgreSQL**.
- **Fault tolerance**: automatic client reconnect with bounded retries, and a 20-second server-side grace period before a disconnected player loses.
- **Security**: registration and login with salted PBKDF2 (HMAC-SHA256) password hashing.
- **Desktop client**: a Java Swing client with a lobby, rooms, piece animations and sound. Player cards show captured pieces and a move list (`e2 → e4`), the window is resizable and renders sharply on high-DPI screens.
- **Downloadable app**: packaged with `jpackage` as a Windows zip with its own Java runtime, so players need nothing installed.
- **Testing**: 290 unit tests with JUnit 5 and Mockito; SOLID principles and design patterns (Observer, Strategy, Factory, Adapter).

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

KF_Chess/packaging/   script that builds the Windows client zip
```

## Playing

1. Download `KF_Chess-windows.zip` from the [latest release](https://github.com/gittyafe/KF_Chess/releases/latest).
2. Unzip it and run `KF_Chess.exe`. If Windows SmartScreen warns about an unknown app, choose **More info → Run anyway**.
3. Register, log in, and either join matchmaking or create a room and share its name.

The client connects to the public game server by default. To use another server, open **Advanced settings** on the login screen and enter its address (for example `localhost:8080`).

## Hosting the server

Requirements: Docker. For public access, an [ngrok](https://ngrok.com) account with a static domain and an authtoken saved by `ngrok config add-authtoken`.

```bash
cd KF_Chess
docker compose up -d --build
```

This starts PostgreSQL, Redis, NATS, the game server (`ws://localhost:8080/chess`) and an ngrok tunnel that makes it reachable from the internet. Set `NGROK_DOMAIN` in a `.env` file next to `docker-compose.yml` to use your own domain. The ngrok container reads the authtoken from `%LOCALAPPDATA%\ngrok\ngrok.yml` (Windows).

Stop everything with `docker compose down`.

## Development

```bash
cd KF_Chess
docker compose up -d postgres redis nats   # infrastructure only
mvn spring-boot:run -Dspring-boot.run.mainClass=org.example.network.server.connection.ServerApplication
mvn exec:java                 # run the desktop client from source
mvn test                      # run the tests
```

On Windows, `packaging/build-client.ps1` builds the downloadable client into `target/dist/KF_Chess-windows.zip`.

## Author

Gitty Notovich (Yafe) – [GitHub](https://github.com/gittyafe)
