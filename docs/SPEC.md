# SPEC: Event-Sourced Food Delivery Demo App

## 1. Purpose

This document translates the PRD into a concrete technical specification for the first implementation of the demo app.

The system demonstrates:

- Event Modeling as the design method
- Event Sourcing as the persistence model
- DDD-style aggregates and commands
- CQRS-style projections for the UI

The scope is intentionally limited to a clear end-to-end food delivery workflow that is easy to explain in a live-coding session.

## 2. Scope

### In Scope

- Create an order
- Start preparation
- Assign a courier
- Pick up the order
- Deliver the order
- Persist all business changes as immutable events
- Rebuild aggregate state from stored events
- Maintain projections for current-state UI queries
- Present order lifecycle and event history in the UI

### Out of Scope

- Payments
- Authentication and authorization
- Notifications
- GPS tracking
- Multi-restaurant marketplace behavior
- Complex pricing logic
- Production-grade scaling concerns

## 3. System Overview

The application is a single Java application with:

- **Spring Boot** for application wiring and persistence
- **Vaadin** for the UI
- **PostgreSQL** for event storage and read models
- **Maven** for build and dependency management

The application uses one write model and one or more read models:

1. A command is triggered from the UI.
2. The application loads all events for the order aggregate.
3. The aggregate replays events to rebuild current state.
4. The aggregate validates the command.
5. The aggregate emits one new domain event.
6. The event is appended to the event store.
7. Projection handlers update read-model tables.
8. The UI reads from projections, not from the aggregate directly.

## 4. Domain Model

### Primary Aggregate

The primary aggregate is **Order**.

The `Order` aggregate is responsible for:

- enforcing workflow rules
- deciding whether a command is valid
- producing domain events
- rebuilding its state from historical events

### Aggregate Identity

- `orderId: UUID`

### Aggregate State

Minimum reconstructed state:

- `orderId`
- `customerName`
- `deliveryAddress`
- `items`
- `status`
- `courierId` or `courierName`
- `placedAt`
- `preparationStartedAt`
- `pickedUpAt`
- `deliveredAt`
- `version`

### Order Status Values

Initial statuses:

- `PLACED`
- `PREPARING`
- `COURIER_ASSIGNED`
- `PICKED_UP`
- `DELIVERED`

Optional future status:

- `CANCELLED`

## 5. Commands

Commands represent intent and are handled by the write side.

### 5.1 PlaceOrder

Creates a new order.

Fields:

- `orderId`
- `customerName`
- `deliveryAddress`
- `items`
- `placedAt`

Rules:

- `orderId` must not already exist
- at least one item must be present

Emits:

- `OrderPlaced`

### 5.2 StartPreparation

Marks an order as being prepared.

Fields:

- `orderId`
- `startedAt`

Rules:

- order must exist
- current status must be `PLACED`

Emits:

- `PreparationStarted`

### 5.3 AssignCourier

Assigns a courier to an order.

Fields:

- `orderId`
- `courierId`
- `courierName`
- `assignedAt`

Rules:

- order must exist
- order must not be delivered
- courier must not already be assigned

Recommended MVP rule:

- allow assignment when status is `PLACED` or `PREPARING`

Emits:

- `CourierAssigned`

### 5.4 PickUpOrder

Marks an order as picked up by the courier.

Fields:

- `orderId`
- `pickedUpAt`

Rules:

- order must exist
- courier must already be assigned
- order must not already be picked up
- order must not already be delivered

Recommended MVP rule:

- require status `COURIER_ASSIGNED`

Emits:

- `OrderPickedUp`

### 5.5 DeliverOrder

Marks an order as delivered.

Fields:

- `orderId`
- `deliveredAt`

Rules:

- order must exist
- order must already be picked up
- order must not already be delivered

Emits:

- `OrderDelivered`

## 6. Domain Events

Events are immutable facts that represent completed business decisions.

Each event must contain:

- `eventId`
- `aggregateId`
- `aggregateType`
- `eventType`
- `eventVersion`
- `sequenceNumber`
- `occurredAt`
- `payload`

### 6.1 OrderPlaced

Payload:

- `orderId`
- `customerName`
- `deliveryAddress`
- `items`
- `placedAt`

### 6.2 PreparationStarted

Payload:

- `orderId`
- `startedAt`

### 6.3 CourierAssigned

Payload:

- `orderId`
- `courierId`
- `courierName`
- `assignedAt`

### 6.4 OrderPickedUp

Payload:

- `orderId`
- `pickedUpAt`

### 6.5 OrderDelivered

Payload:

- `orderId`
- `deliveredAt`

## 7. State Transition Rules

The aggregate workflow is a constrained state machine.

| Current State | Command | Resulting Event | Next State |
| --- | --- | --- | --- |
| not created | `PlaceOrder` | `OrderPlaced` | `PLACED` |
| `PLACED` | `StartPreparation` | `PreparationStarted` | `PREPARING` |
| `PLACED` | `AssignCourier` | `CourierAssigned` | `COURIER_ASSIGNED` |
| `PREPARING` | `AssignCourier` | `CourierAssigned` | `COURIER_ASSIGNED` |
| `COURIER_ASSIGNED` | `PickUpOrder` | `OrderPickedUp` | `PICKED_UP` |
| `PICKED_UP` | `DeliverOrder` | `OrderDelivered` | `DELIVERED` |

Invalid transitions must fail explicitly with domain errors.

## 8. Event Store

### 8.1 Storage Model

The event store persists events in append-only form.

Recommended table: `event_store`

Columns:

- `id` UUID primary key
- `aggregate_type` varchar
- `aggregate_id` UUID
- `sequence_number` integer
- `event_type` varchar
- `event_version` integer
- `occurred_at` timestamp with time zone
- `payload` jsonb

Constraints:

- unique (`aggregate_id`, `sequence_number`)

Indexes:

- index on (`aggregate_id`, `sequence_number`)
- index on `event_type`
- index on `occurred_at`

### 8.2 Concurrency

Use optimistic concurrency on append.

Expected behavior:

- load current aggregate version from the highest sequence number
- append next event with `sequence_number = current + 1`
- reject concurrent conflicting writes via the unique constraint

For MVP, surfacing a clear concurrency failure is sufficient.

## 9. Aggregate Rehydration

To handle a command:

1. Load all events for the aggregate ordered by `sequence_number`
2. Instantiate an empty `Order` aggregate
3. Apply each event in order
4. Execute the command against reconstructed state
5. Collect emitted event(s)
6. Persist event(s)

Event application methods should be side-effect free and only mutate aggregate state.

## 10. Read Models and Projections

The UI must read from projections, not from aggregate replay.

### 10.1 Orders Projection

Recommended table: `orders_projection`

Columns:

- `order_id`
- `customer_name`
- `delivery_address`
- `status`
- `courier_id`
- `courier_name`
- `placed_at`
- `preparation_started_at`
- `picked_up_at`
- `delivered_at`
- `item_count`
- `last_event_type`
- `last_updated_at`

Behavior:

- `OrderPlaced` inserts the row
- later events update status and timestamps

### 10.2 Order History Projection

Recommended table: `order_event_history`

Columns:

- `event_id`
- `order_id`
- `sequence_number`
- `event_type`
- `occurred_at`
- `summary`
- `payload`

Behavior:

- one row per domain event
- used to show event history in the UI

### 10.3 Projection Handling

Projection handlers run after successful event persistence.

MVP assumption:

- projections may be updated synchronously in the same application flow

This keeps the demo simpler and easier to explain.

## 11. UI Specification

The UI is implemented with Vaadin and focuses on clarity rather than visual polish.

### 11.1 Main Views

#### Orders List View

Displays:

- all orders
- current status
- assigned courier
- key timestamps

Actions:

- create order
- open order details

#### Order Details View

Displays:

- order summary
- current status
- event history
- available next actions

Actions:

- start preparation
- assign courier
- pick up order
- deliver order

### 11.2 UI Behavior

- only valid actions should be prominently available
- invalid actions may be hidden or disabled
- command failures must be shown clearly
- event history should be readable in chronological order

### 11.3 Demo-Oriented UX

The UI should make these things obvious:

- current order state
- past events that led to this state
- next legal command in the workflow
- separation between write actions and read-model display

## 12. Validation and Error Handling

Domain validation errors must be explicit and deterministic.

Examples:

- `OrderAlreadyExists`
- `OrderNotFound`
- `PreparationAlreadyStarted`
- `CourierAlreadyAssigned`
- `CourierNotAssigned`
- `OrderNotPickedUp`
- `OrderAlreadyDelivered`
- `InvalidOrderStateTransition`

Requirements:

- no silent failures
- no generic success-shaped fallbacks
- UI must show user-readable error messages

## 13. Suggested Package Structure

Recommended package layout:

```text
com.example.fooddelivery
  app
  domain
    order
      Order.java
      OrderCommand.java
      OrderEvent.java
      OrderStatus.java
      OrderRepository.java
      OrderService.java
  infrastructure
    events
      EventStore.java
      JdbcEventStore.java
    projections
      OrderProjectionUpdater.java
  ui
    views
```

This structure may be adapted, but the separation of domain, infrastructure, and UI should remain clear.

## 14. Persistence and Serialization

### Event Payload Serialization

- store event payloads as `jsonb`
- serialize explicit event records or DTOs
- do not persist generic maps unless necessary for bootstrap speed

### Projection Persistence

- projections may use plain JPA or JDBC
- schema should remain simple and inspectable for demo purposes

## 15. Observability

The application should log:

- received commands
- emitted events
- projection updates
- command failures

Logs should help explain the flow during live coding without adding heavy observability infrastructure.

## 16. Testing Requirements

Minimum test coverage should focus on domain behavior.

### 16.1 Aggregate Tests

Test:

- valid commands emit the correct event
- invalid commands fail with the correct error
- replay reconstructs state correctly

### 16.2 Projection Tests

Test:

- each event updates the projection correctly
- event history projection stores the expected event sequence

### 16.3 Integration Tests

Test:

- event persistence works end to end
- read models reflect persisted events

## 17. MVP Delivery Criteria

The MVP is complete when:

1. An order can be created from the UI.
2. The order can move through preparation, courier assignment, pickup, and delivery.
3. Every state change is stored as an immutable event.
4. Aggregate state is rebuilt from event history.
5. The UI reads current state from projections.
6. Event history is visible for each order.
7. Invalid transitions are rejected clearly.

## 18. Future Extensions

Potential extensions after MVP:

- order cancellation
- preparation completed event
- multiple couriers or reassignment flow
- multiple restaurants
- richer item and pricing models
- asynchronous projection processing
- snapshotting for faster rehydration
