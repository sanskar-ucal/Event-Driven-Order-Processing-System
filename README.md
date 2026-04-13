# Event-Driven Order Processing System

A microservices-based order processing system built with Java, Spring Boot, Apache Kafka, PostgreSQL, Redis, and Docker. The system processes orders through event-driven workflows spanning order creation, inventory reservation, and payment processing.

## Architecture

The system consists of three microservices communicating asynchronously via Apache Kafka:

| Service | Port | Description |
|---------|------|-------------|
| **Order Service** | 8081 | Manages order lifecycle and state transitions |
| **Payment Service** | 8082 | Processes payments for confirmed inventory reservations |
| **Inventory Service** | 8083 | Manages product inventory and reservations |

### Infrastructure

- **Apache Kafka** — Asynchronous event-driven communication between services
- **PostgreSQL** — Persistent storage with separate databases per service
- **Redis** — Caching layer for frequently accessed data (order lookups, inventory availability)
- **Docker Compose** — Container orchestration for all services and infrastructure

### Event Flow

```
1. Client creates an order via POST /api/orders
2. Order Service publishes OrderCreated event to 'order-events' topic
3. Inventory Service consumes event, reserves stock, publishes to 'inventory-events'
4. Order Service updates status to INVENTORY_RESERVED
5. Payment Service consumes event, processes payment, publishes to 'payment-events'
6. Order Service updates status to CONFIRMED
```

### Order States

```
CREATED → INVENTORY_RESERVED → PAYMENT_PROCESSING → CONFIRMED
    ↓                                    ↓
INVENTORY_FAILED                   PAYMENT_FAILED
    ↓                                    ↓
CANCELLED                           CANCELLED
```

## Reliability Features

- **Idempotent Consumers** — Duplicate event detection via `processed_events` table prevents double-processing
- **Retry Mechanisms** — Failed messages are retried 3 times with 1-second fixed backoff
- **Dead-Letter Queues** — Messages that exhaust retries are routed to `.DLT` topics for investigation

## Prerequisites

- Docker and Docker Compose
- Java 17+ (for local development)
- Maven 3.8+ (for local development)

## Quick Start

```bash
# Clone the repository
git clone https://github.com/sanskar-ucal/Event-Driven-Order-Processing-System.git
cd Event-Driven-Order-Processing-System

# Start all services
docker-compose up --build

# Wait for all services to be healthy, then test:

# Create an inventory item
curl -X POST http://localhost:8083/api/inventory \
  -H "Content-Type: application/json" \
  -d '{"productId": "PROD-001", "productName": "Laptop", "quantity": 100}'

# Place an order
curl -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST-001",
    "items": [
      {"productId": "PROD-001", "productName": "Laptop", "quantity": 2, "price": 999.99}
    ]
  }'

# Check order status
curl http://localhost:8081/api/orders
```

## API Endpoints

### Order Service (`:8081`)

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/orders` | Create a new order |
| GET | `/api/orders/{id}` | Get order by ID |
| GET | `/api/orders` | List all orders |

### Payment Service (`:8082`)

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/payments/{orderId}` | Get payment by order ID |
| GET | `/api/payments` | List all payments |

### Inventory Service (`:8083`)

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/inventory` | Add/update inventory item |
| GET | `/api/inventory/{productId}` | Get inventory by product ID |
| GET | `/api/inventory` | List all inventory items |

## Project Structure

```
├── common/                  # Shared DTOs, events, and enums
├── order-service/           # Order management microservice
├── payment-service/         # Payment processing microservice
├── inventory-service/       # Inventory management microservice
├── docker-compose.yml       # Container orchestration
└── init-db.sql             # PostgreSQL database initialization
```

## Tech Stack

- **Java 17** with **Spring Boot 3.2**
- **Apache Kafka** for event streaming
- **PostgreSQL 15** for persistence
- **Redis 7** for caching
- **Docker** and **Docker Compose** for containerization
