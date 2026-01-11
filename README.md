# Hotel Management System

Backend assignment for hotel management that ingests hotel-related events, maintains correct availability state, and derives deterministic, explainable insights from historical data.

This project simulates a production-grade logic pipeline with correctness, explainability, and concurrency safety in mind.

## Tech Stack

* **Java**: 17

* **Spring Boot**: 3.2.1

* **Maven**: Build & Dependency Management

* **H2 Database**: In-memory persistence

* **Spring Data JPA**: Data access layer

* **Lombok**: Reduce boilerplate code

* **Spring Web**: REST API

## Architecture

This project follows **Clean Architecture** principles.

### High-Level Design

```
┌─────────────────────────────────────────────────────────────┐
│                    API Layer (Controller)                   │
│                  REST Endpoints + DTOs                      │
└─────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────┐
│              Business Logic Layer (Service)                 │
│         Transaction Management + Business Rules             │
└─────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────┐
│            Data Access Layer (Repository)                   │
│                   Spring Data JPA                           │
└─────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────┐
│                 Domain Model (Entities)                     │
│              JPA Entities + Relationships                   │
└─────────────────────────────────────────────────────────────┘

                    Cross-Cutting Concern:
┌─────────────────────────────────────────────────────────────┐
│              Insights Engine (Strategy Pattern)             │
│         Pluggable Strategies for Business Analytics         │
└─────────────────────────────────────────────────────────────┘

```

### Package Structure

```
com.personetics.hotel
├── controller/     # API layer (REST endpoints)
├── service/        # Business logic & Orchestration
├── repository/     # Data access layer (JPA)
├── model/          # Domain entities (State)
└── insights/       # Strategy Pattern implementation for logic-heavy insights

```
```
├── .gitignore
├── README.md
├── pom.xml
└── src
    ├── main
    └── test
```

## Key Features & Design Decisions

### 1. Concurrency & Safety (Optimistic Locking)

To ensure data integrity and prevent **Overbooking** (Negative Availability) in high-concurrency scenarios, the system implements an **Optimistic Locking** strategy using `@Version`.

* **Decision:** Chosen over Pessimistic Locking or Queues.

* **Trade-off:**

  * *Pros:* Better performance for standard hotel traffic (low contention). Avoids database deadlocks.

  * *Cons:* Under extreme concurrency (e.g., "Flash Sale"), requests might fail with `OptimisticLockingFailureException`.

  * *Mitigation:* In a real high-scale scenario, I would implement a retry mechanism or transition to a Redis-based queue.

### 2. Extensibility (Strategy Pattern)

The Insight Generation engine is built using the **Strategy Pattern** to adhere to the Open/Closed Principle.

* **Interface:** `InsightStrategy` defines the contract.

* **Concrete Strategies:**

  * `LowAvailabilityStrategy`: Detects specific room types falling below 20% inventory.

  * `SoldOutStrategy`: Identifies completely booked dates (Severity: HIGH).

  * `SalesSpikeStrategy`: Detects high booking volumes in short timeframes.

* **Benefit:** New business rules can be added simply by creating a new class implementing the interface, without touching the core service logic.

### 3. Reliability (Idempotency)

Event ingestion (`POST /events`) is idempotent. The system tracks processed `eventId`s to prevent duplicate bookings or calculations, which is critical for distributed systems and retry mechanisms.

## API Reference

### Hotels

* `POST /hotels` - Create/update hotel (Returns 201 Created)

* `GET /hotels` - Get all hotels

* `GET /hotels/{id}` - Get specific hotel

### Events

* `POST /events` - Process hotel event (Returns 202 Accepted)

  * Supported Types: `BOOKING_CREATED`, `BOOKING_CANCELLED`, `ROOM_BLOCKED`, `PRICE_CHANGED`

### Availability

* `GET /hotels/{id}/availability?date=YYYY-MM-DD&roomType=TYPE` - Query real-time availability.

### Insights

* `GET /hotels/{id}/insights` - Trigger the Strategy Engine to generate actionable insights based on current state.

## Assumptions

* **Booking Duration:** The provided event schema did not include a duration or end-date. I assumed that each `BOOKING_CREATED` event affects availability for the **single date** specified in the timestamp.

* **Inventory:** Inventory limits are defined per hotel creation and are hard constraints.

## Testing Strategy

The project includes both Unit and Integration tests to ensure correctness:

1. **Unit Tests:** Located in `SoldOutStrategyTest.java`. Verifies the insight logic in isolation using Mockito.

2. **Integration Tests:** Located in `HotelApplicationTests.java`. Covers the **full end-to-end flow**:

   * **Incremental Booking:** Verifies state accumulation by processing a loop of multiple booking events.

   * **Idempotency:** Explicitly tests that duplicate events are ignored and do not corrupt the inventory state.

   * **Insights:** Verifies that the correct strategy triggers (e.g., SoldOut) based on the final state.

## AI Usage Notes

**Cursor (Hobby Version)** was used throughout the development of this assignment.

### 1. Usage

* **Boilerplate Generation:** Used to quickly scaffold the Spring Boot Controller and Repository layers.

* **Test Writing:** Assisted in generating the `MockMvc` integration test structure.

* **Refactoring:** Used to extract the Insight logic into a clean Strategy Pattern.

### 2. Review & Modification

I reviewed all AI-generated code. Specifically, I rejected the initial "Spaghetti code" suggestion for the `InsightService` where all logic was in one giant `if-else` block, and instead directed Cursor to refactor it into separate Strategy classes (`LowAvailability`, `SoldOut`, `SalesSpike`) for better maintainability.

### 3. Correction Example (AI Error & Refinement)

* **Logic Correction:** When generating the `LowAvailabilityStrategy`, Cursor suggested logic that only checked a 7-day forecast. However, my test data simulated bookings for dates 20 days ahead. I manually adjusted the logic to cover a wider date range.

* **Test Expectations:** Initially, the AI-generated test expected standard `200 OK` responses for all endpoints. I corrected the test logic to align with REST best practices: expecting `201 Created` for resources and `202 Accepted` for asynchronous events. I also refined the test loop to ensure unique Event IDs were generated, preventing the Idempotency mechanism from falsely filtering out valid bookings.

### 4. Validation

Correctness was validated by:

* Running the automated `HotelApplicationTests` (Green build).

* Manual verification using `curl` commands/`test-data.http` to simulate edge cases (0 availability).

* Verifying that `SoldOutStrategy` returns `Severity.HIGH` as expected.

## Getting Started

### Prerequisites

* Java 17+

* Maven 3.6+

### Running the Application

```
mvn clean install
mvn spring-boot:run

```

The app will start on `http://localhost:8080`.

### Database Console

* **URL:** `http://localhost:8080/h2-console`

* **JDBC URL:** `jdbc:h2:mem:hoteldb`

* **User:** `sa`

* **Password:** (empty)

### Running Tests

To run the automated test suite (Unit + Integration):

```
mvn test