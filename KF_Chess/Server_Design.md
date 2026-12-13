# Server Design - KF Chess (Distributed Architecture)

## 1. High-Level Architecture Overview


The architecture follows a **Distributed Game Services** model that fully separates network connection handling (stateless edge services) from running the game logic (stateful game engine shards) and from high-volume internal messaging.

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                                CLIENT APPLICATIONS                              │
└──────────────────────┬──────────────────────────────────┬───────────────────────┘
                       │ REST / HTTP                      │ WebSocket
                       ▼                                  ▼
             ┌──────────────────┐               ┌──────────────────┐
             │   API Gateway    │               │   WS Gateways    │
             │  (Auth, Rooms)   │               │   (Async I/O)    │
             └─────────┬────────┘               └─────────┬────────┘
                       │                                  │
───────────────────────┼──────────────────────────────────┼────────────────────────
                       │   NATS EVENT BUS (Internal Bus)  │
                       ▼                                  ▼
            ┌─────────────────────┐            ┌────────────────────┐
            │ Matchmaker Service  │───────────►│   Game Allocator   │
            └─────────────────────┘            └──────────┬─────────┘
                                                          │
                                                          ▼
                                              ┌──────────────────────┐
                                              │ Game Server Shards   │
                                              │(Authoritative Engine)│
                                              └──────────┬───────────┘
                                                         │
               ┌─────────────────────────────────────────┼─────────────────────────────────────────┐
               ▼                                         ▼                                         ▼
     ┌───────────────────┐                     ┌───────────────────┐                     ┌───────────────────┐
     │   PostgreSQL DB   │                     │    Redis Cache    │                     │   Observability   │
     │ (Users, ELO, Logs)│                     │(Sessions, Queues) │                     │ (Metrics, Traces) │
     └───────────────────┘                     └───────────────────┘                     └───────────────────┘
```

---

---

## 2. Infrastructure & Container Orchestration (Docker, Kubernetes, K3s)

* **Docker:** an isolated package for each microservice.
* **Kubernetes (K8s) vs K3s:**
  * **K3s:** used **only for local development and testing**, as an extended Docker Compose. It does not fit production at the scale of 10 million concurrent users because of control-plane limits.
  * **K8s (full cluster):** used in production. It provides full HA for etcd, an advanced CNI (eBPF/Cilium) for heavy network traffic, and the Horizontal Pod Autoscaler (HPA).
* **Agones integration (optional):** dedicated management and scaling of game server shards on top of Kubernetes.

---

## 3. Core Component Responsibilities

1. **API Gateway (HTTP/REST):**
   * Handles operations that are not real-time: `Login`, `Register`, `Fetch Profile`, `Game History`.
   * Forwards authentication requests to the `Auth Service` and PostgreSQL.

2. **WebSocket (WS) Gateways:**
   * Manage only the live WebSocket connections with clients (async, non-blocking I/O).
   * **No thread per client.**
   * Never run chess logic. Their only job is translating between the client protocol and the NATS event bus.

3. **Matchmaker & Game Allocator:**
   * **Matchmaker:** manages the player queue in Redis (a ZSET ordered by ELO) and pairs players.
   * **Game Allocator:** receives the pairing, finds a free game server shard, and assigns the `roomId` to that server.

4. **Game Server Shards (the core):**
   * Hold the **main `GameEngine` (single source of truth)**. Clients and gateways never decide game rules.
   * Run tens of thousands of rooms in Java memory in parallel.
   * **Critical fix to `GameLoopRunner`:** no automatic broadcast every 30 ms. State updates are sent **only when the board changes (event-driven / delta updates)** to avoid flooding the network.

5. **NATS Event Bus:**
   * The fastest internal channel between the WS gateways and the game server shards.
   * Enables full decoupling: if a game server crashes, the user's WebSocket connection to the gateway stays alive.

---

## 4. Data Layer Architecture (PostgreSQL & Redis)

* **SQLite limitation:** not suitable for a distributed, multi-server system because of its single-writer lock and local-file storage.
* **PostgreSQL (sharded / cluster):**
  * Stores persistent data: users (`Users`), passwords, ELO ratings and game history.
  * **Code changes:** `DatabaseManager` becomes **fully asynchronous (non-blocking I/O)**. Calls such as `updateUserRating` in `GameRoom.endGame()` run in the background without blocking the game server.
* **Redis Cluster:**
  * **Sessions & active rooms:** maps each user to their WS server, and each `roomId` to its game shard.
  * **Matchmaking queue:** Redis sorted sets (ZSET) for a distributed queue.
  * **Reconnect buffer:** temporary state so players can reconnect.

---

## 5. Game Duration (30–90s) & Graceful Shutdown

* **No pod per game:** games turn over quickly (30–90 seconds), so **no new Docker container or pod is created per game**. The overhead of starting a pod (2–10 seconds) would overwhelm the Kubernetes control plane.
* **Warm pool architecture:** a shard runs as a long-lived process that creates and clears thousands of rooms in RAM in parallel.
* **Graceful shutdown process:**
  1. When scaling in, the Game Allocator marks the shard as `DRAINING` (it accepts no new games).
  2. The server waits at most 90 seconds for all active games to finish.
  3. The pod shuts down cleanly without cutting games off in the middle.

---

## 6. Implementation Strategy & Next Steps

1. **Docker Compose (small working version):**
   * A `docker-compose.yml` that starts the `API Gateway`, `WS Gateway`, `Game Server`, `Redis`, `PostgreSQL` and `NATS`.
2. **Adapting the existing Java code:**
   * Make `DatabaseManager` asynchronous.
   * Replace the local maps in `RoomRegistry` with a Redis client and NATS events.
