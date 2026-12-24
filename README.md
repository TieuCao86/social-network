# ConnectHub

https://github.com/TieuCao86/social-network

A full-stack social network: posts, reactions, comments, friends, real-time notifications. One Spring Boot backend serves both a React web app and an Expo (React Native) mobile app.

**Live demo:** https://social-network-umber-three.vercel.app
**Android APK:** _link to the latest EAS build_
**Demo account:** `demo` / `<demo password>`

> The backend runs on a free tier. The first request after a quiet period can take up to a minute while the server wakes up.

![Home feed](docs/screenshots/home.png)

## Features

- **Accounts:** register, log in, refresh-token rotation, log out of all devices, password reset by OTP
- **Profiles:** avatar and cover upload with cropping, bio, friends section with filters
- **Posts:** text, images and video, visibility levels (public / friends / only me), edit and delete
- **Feed:** cursor-paginated posts from friends and followed people, then "Suggested for you" (popular public posts) when the feed runs out
- **Reactions and comments:** six reaction types and threaded comments, with optimistic UI updates
- **Social graph:** friend requests, follow, block, people you may know, mutual friends
- **Real-time:** notifications over WebSocket (STOMP), Expo push notifications on mobile
- **Safety:** report posts or profiles, rate limiting on auth endpoints, per-account login lockout, input validation
- **Mobile:** pull to refresh, offline banner, automatic refetch when the connection returns

| Profile – friends | Post and comments | Mobile |
|---|---|---|
| ![Profile](docs/screenshots/profile-friends.png) | ![Post](docs/screenshots/post-detail.png) | ![Mobile](docs/screenshots/mobile-feed.png) |

## Architecture

```mermaid
flowchart LR
    subgraph Clients
        W["React web<br/>(Vercel)"]
        M["Expo mobile<br/>(Android APK)"]
    end

    W -- "/api/* via rewrite<br/>(same-origin cookie)" --> B
    W -- "WebSocket STOMP (wss)" --> B
    M -- "REST + WebSocket<br/>(Bearer JWT)" --> B

    B["Spring Boot 3<br/>modular monolith<br/>(Docker on Render)"]
    B --> DB[("PostgreSQL<br/>(Neon)")]
    B --> S3[("Object storage<br/>(Supabase, S3 API)")]
    B --> SE["Sentry"]
    B --> EX["Expo Push"]
```

The backend is a **modular monolith** built with Spring Modulith. Each module owns its tables and talks to other modules only through a public `api` package or through domain events. `ModularityTest` fails the build if a module reaches into another module's internals or if a dependency cycle appears.

| Module | Responsibility |
|---|---|
| `auth` | Login, JWT + refresh tokens, password reset, login lockout |
| `user` | Accounts, settings |
| `profile` | Profile page, avatar and cover |
| `post` | Posts, reactions, feed and suggestions |
| `comment` | Threaded comments |
| `relationship` | Friends, follows, blocks, suggestions |
| `notification` | In-app and push notifications, WebSocket delivery |
| `file` | Uploads (local disk or S3), presigned download links |
| `moderation` | Reports and admin review |

Counters (comment count, reaction count) and notifications are updated by `@ApplicationModuleListener` handlers after the original transaction commits. Events are stored in the `event_publication` table, so a failed handler can be retried instead of being lost.

The web and mobile apps share one TypeScript package (`frontend/packages/shared`) for API calls, React Query hooks, types and validation schemas.

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3, Spring Modulith, Spring Security, JPA/Hibernate, Flyway, MapStruct |
| Database | PostgreSQL (H2 for tests) |
| Web | React, TypeScript, Vite, React Router, TanStack Query, Tailwind CSS |
| Mobile | Expo, React Native, Expo Router |
| Infrastructure | Docker, Render, Vercel, Neon, Supabase Storage, Sentry, GitHub Actions, EAS Build |

## Run locally

Requirements: Docker Desktop, Java 21, Node 22, pnpm.

```bash
# 1. Database (Postgres + Redis for local development)
docker compose -f docker-compose.dev.yml up -d

# 2. Backend → http://localhost:8080 (Swagger UI: /swagger-ui.html)
cd services/backend
./mvnw spring-boot:run

# 3. Web → http://localhost:5173
cd frontend
pnpm install
pnpm --filter web dev

# 4. Mobile (Expo Go)
cd frontend/apps/mobile
npx expo start
```

Copy `.env.example` to `.env` and fill in the values before starting the backend.

To run the whole stack in containers (backend + web behind nginx): `docker compose --env-file .env.prod up -d --build`, then open http://localhost.

## Tests

```bash
cd services/backend && ./mvnw test
```

350+ unit and integration tests cover services, controllers, security rules, module boundaries and event handling. GitHub Actions runs them on every push, together with TypeScript checks and a production build of the web app.

## Deployment

| Part | Service | Notes |
|---|---|---|
| Web | Vercel | Rewrites `/api/*` to the backend so the auth cookie stays same-origin |
| Backend | Render (Docker) | `SPRING_PROFILES_ACTIVE=prod`, configured with environment variables |
| Database | Neon | Flyway runs migrations on startup |
| Files | Supabase Storage | S3-compatible API; the backend redirects downloads to short-lived presigned URLs |
| Mobile | EAS Build | `eas build -p android --profile preview` produces an installable APK |