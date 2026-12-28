# WhenWeGo Backend

REST API and WebSocket backend for the WhenWeGo event coordination platform. The system helps groups create events, invite members, collect availability, vote on dates, and coordinate activities in real time.

## Repositories

| Component | Repository |
| --- | --- |
| Backend API | [whenwego](https://github.com/ngochidung2111/whenwego) |
| Frontend web app | [whenwego_FE](https://github.com/ngochidung2111/whenwego_FE) |

## Technology Stack

| Category | Technology |
| --- | --- |
| Language | Java 25 |
| Framework | Spring Boot 4.1.3 |
| Security | Spring Security, JWT, BCrypt |
| Data | Spring Data JPA, Hibernate, MySQL |
| Real-time communication | Spring WebSocket |
| API documentation | SpringDoc OpenAPI / Swagger |
| Build tool | Maven / Maven Wrapper |

## Core Features

### Identity and Account Management
- Register, sign in, refresh access tokens, and sign out.
- Recover and reset passwords with token-based flows.
- Manage profile information and change passwords securely.
- Protect endpoints with stateless JWT authentication.

### Event Collaboration
- Create, update, retrieve, list, and delete events.
- Update event status and manage event members.
- Remove the current participant or other event members through role-controlled operations.

### Activity Planning
- Add activities to an event.
- List, inspect, update, and remove individual activities.
- Associate activities with event dates and event-day information.

### Availability Collection
- Submit availability for a selected event.
- Support date, time slot, status, and optional notes.
- Retrieve the user's own availability and the complete event availability view.
- Calculate availability summaries for group coordination.
- Synchronize availability changes through a WebSocket endpoint.

### Date Finding and Decision Making
- Run date-finder calculations over a configured date range.
- Rank candidate date windows based on the selected duration and ranking mode.
- Create, edit, open, and close polls.
- Vote for one poll option per participant.
- Display vote totals and quorum status.
- Confirm an event date and reopen voting when plans change.

### Invitations and Guest Access
- Create invitations for events using secure invitation tokens.
- Retrieve event information by token and accept invitations.
- Create temporary guest access for events.
- Authenticate guests, claim guest accounts, and revoke guest tokens.

### Notifications and Audit Operations
- Retrieve notifications and unread notification counts.
- Mark individual notifications or all notifications as read.
- Record event operations and expose audit-related information.

## Future Roadmap

The following features are planned for future releases and may evolve as the product requirements are refined.

### Short-term Enhancements
- Email delivery for invitations, password recovery, and event notifications.
- Rich notification preferences for individual users.
- Improved event search and filtering.
- Pagination and sorting for events, notifications, invitations, and activities.
- Event and participant exports, including CSV and PDF formats.

### Collaboration and Scheduling
- Group calendar integration for external calendar providers.
- Time-zone-aware availability and date-finder calculations.
- Recurring events and reusable event templates.
- Drag-and-drop activity scheduling and conflict detection.
- Comments and file attachments for events and activities.

### Real-time and Communication
- Real-time notifications outside the availability WebSocket flow.
- Typing indicators and in-event chat.
- Presence indicators showing active event participants.
- Push notifications for mobile and desktop clients.
- End-to-end notification and WebSocket delivery auditing.

### Security and Operations
- OAuth2/OIDC social login and single sign-on support.
- Multi-factor authentication and account recovery improvements.
- Role-based access control with fine-grained event permissions.
- Refresh-token rotation, device management, and suspicious-login detection.
- Rate limiting, brute-force protection, and request abuse monitoring.
- Centralized logging, metrics, tracing, and application dashboards.

### Data and Deployment
- Docker and Docker Compose support for local and staging environments.
- CI/CD pipelines for automated build, test, security scan, and deployment.
- Cloud deployment with managed database and secret storage.
- Redis caching for high-volume reads and distributed session/notification state.
- Read replicas and horizontal scaling for WebSocket and API workloads.

## System Architecture

The backend follows a modular, layered architecture organized by business capability:

```mermaid
flowchart LR
    FE[Next.js Frontend] -->|REST /api/v1| API[Spring Boot Controllers]
    FE -->|WebSocket /ws/availability| WS[Availability WebSocket Handler]
    API --> SEC[JWT Security Filter]
    SEC --> SVC[Application Services]
    WS --> SVC
    SVC --> REP[Spring Data Repositories]
    REP --> DB[(MySQL)]
    API --> DOC[Swagger / OpenAPI]
```

### Request Flow

```mermaid
sequenceDiagram
    participant Client
    participant Security as JWT Filter
    participant Controller
    participant Service
    participant Repository
    participant Database

    Client->>Security: HTTP/WebSocket request
    Security->>Security: Validate token and user
    Security->>Controller: Authenticated request
    Controller->>Service: Invoke use case
    Service->>Repository: Read or persist domain data
    Repository->>Database: JPA / Hibernate operation
    Database-->>Repository: Result
    Repository-->>Service: Entity or collection
    Service-->>Controller: DTO or domain result
    Controller-->>Client: HTTP JSON response
```

### Project Structure

```text
src/main/java/com/whenwego/wwg/
├── config/                 # Security and WebSocket configuration
├── feature/
│   ├── identity/           # Accounts, authentication, users, and profiles
│   ├── event/              # Event lifecycle and event members
│   ├── planning/           # Event activities
│   ├── availability/       # Availability and real-time synchronization
│   ├── decision/           # Date finder, polls, votes, and date confirmation
│   ├── participation/      # Invitations and guest access
│   └── operations/         # Notifications and audit logs
└── shared/                 # Cross-cutting entities and web components
```

Each feature generally separates HTTP/WebSocket concerns, business logic, and persistence:

```text
controller -> service -> repository -> database
```

## Prerequisites

- Java 25
- Maven (or use the included Maven Wrapper)
- A MySQL database

## Configuration

Create a `.env` file in the `wwg` directory. Copy the example file and add the database connection values:

```properties
DATABASE_URL=jdbc:mysql://localhost:3306/whenwego
DATABASE_USERNAME=your_database_username
DATABASE_PASSWORD=your_database_password
JWT_SECRET=replace-with-a-long-random-secret
JWT_EXPIRATION=86400000
```

The application also imports `.env` automatically through `spring.config.import=optional:file:.env[.properties]`.
Environment variables in the shell take precedence over values from `.env`.

## Run the Backend

From the `wwg` directory:

```powershell
.\mvnw.cmd spring-boot:run
```

The API runs at `http://localhost:8080` by default.

## API Overview

| Resource | Primary endpoints |
| --- | --- |
| Authentication | `/api/v1/auth/register`, `/login`, `/refresh`, `/logout` |
| User profile | `/api/v1/users/me` |
| Events | `/api/v1/events` |
| Activities | `/api/v1/events/{eventId}/activities` |
| Availability | `/api/v1/events/{eventId}/availability` |
| Date finder | `/api/v1/events/{eventId}/date-finder/runs` |
| Polls | `/api/v1/events/{eventId}/polls`, `/api/v1/polls/{pollId}` |
| Invitations | `/api/v1/events/{eventId}/invitations` |
| Guest access | `/api/v1/events/{eventId}/guests` |
| Notifications | `/api/v1/notifications` |

Most endpoints require a JWT bearer token. Authentication and guest endpoints are public by design.

## Documentation and Health

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs
- REST API base path: http://localhost:8080/api/v1
- Availability WebSocket: ws://localhost:8080/ws/availability
- Health check: http://localhost:8080/actuator/health

## Tests

Run all tests with:

```powershell
.\mvnw.cmd test
```
