# Customer Support Hub

Spring Boot application for customer support ticket management.

## Core Technologies

- **Spring Boot 3.x**
- **Spring Security** – OAuth2 Resource Server (JWT)
- **Spring Data JPA** (MySQL)
- **Spring Data MongoDB**
- **Spring Validation**

## Quick Start

```bash
# 1. Start infrastructure
docker-compose up -d

# 2. Run the app
./mvnw spring-boot:run

# 3. Get a token
curl -X POST http://localhost:8180/realms/support-hub/protocol/openid-connect/token \
  -d "grant_type=password&client_id=support-hub-client&username=customer@example.com&password=customer123"
```

## Security

### Authentication
- OAuth2 JWT-based authentication via Keycloak
- Stateless session management
- JWT `sub` claim maps to `customer.externalId`

### Roles

| Role | Permissions |
|------|-------------|
| **ADMIN** | Full access to all resources |
| **AGENT** | View and manage all customers and tickets |
| **CUSTOMER** | Access own profile and tickets only |

### IDOR Prevention
- CUSTOMER users can only access their own data
- Ownership validated at service layer before data access
- JWT subject compared against resource ownership

### Validation & Error Handling

All request DTOs are validated using Spring Validation annotations (`@NotBlank`, `@Email`, `@Size`, etc.).

| HTTP Status | Meaning | Example |
|-------------|---------|---------|
| `400` | Validation failed / Bad request | Missing required field |
| `401` | Authentication required | No/invalid JWT token |
| `403` | Access denied | CUSTOMER accessing other's data |
| `404` | Resource not found | Ticket/Customer doesn't exist |
| `409` | Conflict | Duplicate email |
| `500` | Internal server error | Unexpected exception |

**Structured Error Response:**
```json
{
  "timestamp": "2024-01-15T10:30:00",
  "status": 400,
  "error": "Validation Failed",
  "message": "Invalid request data",
  "path": "/api/tickets",
  "fieldErrors": [
    {
      "field": "subject",
      "message": "Subject is required",
      "rejectedValue": null
    }
  ]
}
```

## Test Users

| Email | Password | Role |
|-------|----------|------|
| admin@example.com | admin123 | ADMIN |
| agent@example.com | agent123 | AGENT |
| customer@example.com | customer123 | CUSTOMER |

## API Endpoints

### Customers (MySQL)

| Method | Path | Access | Description |
|--------|------|--------|-------------|
| GET | `/api/customers/me` | All authenticated | Get own profile |
| PUT | `/api/customers/me` | All authenticated | Update own profile |
| GET | `/api/customers` | AGENT, ADMIN | Search customers |
| GET | `/api/customers/{id}` | AGENT, ADMIN | Get customer by ID |
| POST | `/api/customers` | ADMIN | Create customer |
| PUT | `/api/customers/{id}` | ADMIN | Update customer |

### Tickets (MongoDB)

| Method | Path | Access | Description |
|--------|------|--------|-------------|
| POST | `/api/tickets` | All authenticated | Create ticket |
| GET | `/api/tickets` | All authenticated | List tickets (filtered by ownership for CUSTOMER) |
| GET | `/api/tickets/{id}` | Owner, AGENT, ADMIN | Get ticket |
| PUT | `/api/tickets/{id}/status` | Owner, AGENT, ADMIN | Update status |
| POST | `/api/tickets/{id}/comments` | Owner, AGENT, ADMIN | Add comment |

**Filters:** `?status=OPEN&priority=HIGH&customerId=...`

## Example Requests

```bash
TOKEN="your_jwt_token"

# Get profile
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/customers/me

# Create ticket
curl -X POST http://localhost:8080/api/tickets \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"subject":"Help needed","description":"Cannot login","priority":"HIGH"}'

# List tickets
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/tickets
```

## Architecture

```
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│   Keycloak  │────▶│  Spring Boot │────▶│    MySQL    │
│   (OAuth2)  │     │     API      │     │ (Customers) │
└─────────────┘     └──────┬──────┘     └─────────────┘
                           │
                           ▼
                    ┌─────────────┐
                    │   MongoDB   │
                    │  (Tickets)  │
                    └─────────────┘
```

- **MySQL**: Customers, Events (transactional)
- **MongoDB**: Tickets with event history and comments
- **Event Pattern**: Ensures consistency between databases

## Cross-Database Consistency

### Problem
When creating a ticket:
1. Validate customer exists (MySQL)
2. Increment `customer.openTicketCount` (MySQL)
3. Create ticket document (MongoDB)

**Constraint**: No distributed/XA transactions allowed.

### Solution: Event Pattern with Idempotency

```
┌─────────────────────────────────────────────────────────┐
│                    MySQL Transaction                     │
│  1. Validate customer exists                            │
│  2. Increment openTicketCount                           │
│  3. Insert Event (status=PENDING)                       │
└─────────────────────────────────────────────────────────┘
                          │
                          ▼ (async polling)
┌─────────────────────────────────────────────────────────┐
│                   EventProcessor                         │
│  1. Check idempotencyKey (skip if ticket exists)        │
│  2. Create ticket in MongoDB                            │
│  3. Mark event COMPLETED                                │
└─────────────────────────────────────────────────────────┘
```

### Key Techniques

| Technique | Implementation |
|-----------|----------------|
| **Idempotency** | Each ticket has unique `idempotencyKey`. Processor checks existence before creating. |
| **At-Least-Once Delivery** | Events retry until success or max retries (5). |
| **Compensation** | On permanent failure, decrement `openTicketCount` to restore consistency. |
| **Failure Recovery** | On restart, pending events are automatically picked up. |

### Trade-Offs

| Aspect | Trade-Off |
|--------|-----------|
| **Eventual Consistency** | Ticket appears in MongoDB after delay (~1s typical). Acceptable for this use case. |
| **Complexity** | Requires idempotency checks and retry logic. |
| **Monitoring** | Failed events need investigation. Events table provides audit trail. |

### Failure Scenarios

| Scenario | Behavior |
|----------|----------|
| **App crashes after MySQL commit, before MongoDB write** | On restart, event is re-processed. Idempotency prevents duplicates. |
| **MongoDB temporarily down** | Event retries up to 5 times. Eventually succeeds when MongoDB recovers. |
| **Permanent MongoDB failure** | Event marked FAILED. Compensation decrements `openTicketCount`. |
| **Duplicate API calls** | Each call generates unique idempotencyKey. No duplicate tickets. |

### Why Not Other Approaches?

| Approach | Reason Not Used |
|----------|-----------------|
| **Distributed Transactions (XA)** | Explicitly prohibited. Poor performance, complex recovery. |
| **Saga with Choreography** | Overkill for single cross-db operation. Event-based is simpler. |
| **Sync Write to Both DBs** | No atomicity guarantee. Partial failures leave inconsistent state. |

## Project Structure

```
src/main/java/com/example/supporthub/
├── customer/        # Customer management (MySQL)
├── ticket/          # Ticket management (MongoDB)
├── eventservice/    # Cross-database consistency
├── config/          # Security & configuration
└── common/          # Shared utilities
```

## Testing

### Run Tests
```bash
./mvnw test
```

### Test Coverage

| Test Class | Coverage |
|------------|----------|
| `EventProcessorTest` | Cross-database consistency, idempotency, retries, compensation |
| `TicketServiceTest` | Business logic, IDOR prevention, status transitions |
| `CustomerControllerSecurityTest` | Role-based access control, authentication |

### Unit Tests - Business Logic

**EventProcessorTest** (6 tests):
- Ticket creation in MongoDB
- Idempotency - skip duplicates
- Retry logic and max retries
- Compensation on permanent failure

**TicketServiceTest** (6 tests):
- Event creation for ticket
- Customer validation
- Owner access / IDOR prevention
- Open ticket count management

### Security-Aware Controller Tests

**CustomerControllerSecurityTest** (9 tests):
- 401 without authentication
- CUSTOMER can access `/me` only
- CUSTOMER cannot list all customers (403)
- AGENT/ADMIN can list customers
- IDOR prevention on `/customers/{id}`
- Role-based create/update restrictions
- Validation error responses

### Integration Tests (Optional)

Testcontainers dependencies included for MySQL and MongoDB integration tests:
```xml
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>mysql</artifactId>
</dependency>
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>mongodb</artifactId>
</dependency>
```

