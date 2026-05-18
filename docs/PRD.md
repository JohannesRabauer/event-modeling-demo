# PRD: Event-Sourced Food Delivery Demo App

## 1. Product Overview

The product is a food delivery demo application built to show how Event Modeling, Event Sourcing, DDD, and CQRS-style read models can be applied in a real Java application.

The app simulates a food delivery workflow similar to Uber Eats or DoorDash. Instead of storing only current state, it stores immutable business events and reconstructs state from them.

## 2. Problem Statement

Most CRUD-style backend systems only store the latest version of data. That makes it harder to understand how the system reached its current state, replay business history, or model complex workflows cleanly.

This app demonstrates a better fit for process-heavy domains by showing:

- how business workflows can be modeled as events
- how state can be rebuilt from event streams
- how projections support UI read models
- how Event Modeling maps directly into implementation

## 3. Goals

1. Demonstrate Event Modeling in a real app.
2. Show Event Sourcing with meaningful domain events.
3. Make event flow understandable for developers and architects.
4. Provide a simple but credible end-to-end delivery workflow.
5. Use a practical Java stack suitable for live coding and learning.

## 4. Target Audience

- Java developers
- Backend engineers
- Software architects
- People learning Event Modeling, Event Sourcing, DDD, or CQRS
- Developers exploring AI-assisted software design

## 5. Core User Journey

A user should be able to follow the lifecycle of a food order from creation to delivery:

1. Customer places an order.
2. Restaurant starts preparation.
3. Courier is assigned.
4. Order is picked up.
5. Order is delivered.

Each step should produce a business event and update relevant read models.

## 6. Functional Requirements

### Order Management

- Create a new food order.
- Capture basic order details.
- Assign a unique order ID.
- Persist `OrderPlaced` as the first event.

### Preparation Workflow

- Mark an order as being prepared.
- Persist `PreparationStarted`.
- Prevent invalid transitions.

### Courier Workflow

- Assign a courier to an order.
- Persist `CourierAssigned`.
- Show assigned courier in the read model.

### Pickup and Delivery

- Mark an order as picked up.
- Persist `OrderPickedUp`.
- Mark an order as delivered.
- Persist `OrderDelivered`.

### Event Store

- Store all domain changes as immutable events.
- Support replay of events to rebuild aggregate state.
- Preserve event ordering per aggregate.

### Read Models / Projections

- Provide a queryable current view of orders.
- Show order status, courier, and timestamps.
- Update projections based on emitted events.

### UI

- Display list of orders and their current status.
- Allow triggering supported commands in the workflow.
- Make event flow visible and easy to understand for a demo audience.

## 7. Non-Goals

This app is not intended to include:

- payments
- real-time delivery tracking
- authentication or authorization
- production-grade scalability
- multi-restaurant marketplace features
- route optimization
- customer notifications

## 8. Domain Events

Initial expected events:

- `OrderPlaced`
- `PreparationStarted`
- `CourierAssigned`
- `OrderPickedUp`
- `OrderDelivered`

Optional later events if needed:

- `OrderCancelled`
- `PreparationCompleted`
- `CourierUnassigned`

## 9. Commands

Initial expected commands:

- `PlaceOrder`
- `StartPreparation`
- `AssignCourier`
- `PickUpOrder`
- `DeliverOrder`

Each command should validate business rules and either produce events or fail clearly.

## 10. Business Rules

- An order must be placed before any later step can occur.
- Preparation cannot start twice.
- A courier cannot be assigned before the order exists.
- Pickup cannot happen before courier assignment.
- Delivery cannot happen before pickup.
- Completed or cancelled orders should reject further workflow commands.

## 11. Technical Scope

### Stack

- Java
- Spring Boot
- Vaadin
- PostgreSQL
- Maven

### Architecture Expectations

- Aggregate-based command handling
- Event store persistence
- Replay-based state reconstruction
- Projection and read model updates
- Clear separation between write-side behavior and read-side views

## 12. UX Principles

- Keep the UI simple and understandable.
- Prioritize visibility of workflow over visual polish.
- Make the current state and event history easy to inspect.
- Support live-demo clarity over feature completeness.

## 13. Success Criteria

The app is successful if it can:

1. Walk through the full order lifecycle end to end.
2. Persist business changes as events, not row updates.
3. Rebuild order state from stored events.
4. Show current order status through projections and read models.
5. Clearly demonstrate how Event Modeling maps to code.

## 14. Open Questions

- Should one order support multiple items initially, or just a simple payload?
- Should cancellation be part of MVP?
- Should event history be visible directly in the UI?
- Should projections be rebuilt automatically on startup for demo purposes?
