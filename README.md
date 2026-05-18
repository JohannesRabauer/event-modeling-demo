# event-modeling-demo

[![Live Coding Session Thumbnail](https://img.youtube.com/vi/9Tt33UZYA6M/maxresdefault.jpg)](https://youtube.com/live/9Tt33UZYA6M)

This repository now contains the initial implementation of the **food-delivery** demo application in package `dev.rabauer.fooddelivery`.

## About

This repository is the base for the live-coding session **"Event Modeling and Event Sourcing with AI - Building a Java App Live"**.

In this session, Johannes Rabauer builds a real Java application together with [Adam Dymitruk (@adymitruk)](https://github.com/adymitruk), the creator of Event Modeling. The goal is to show how **Event Modeling**, **Event Sourcing**, and **AI-assisted development** work together in a practical backend application.

📺 **Watch the live session:** [https://youtube.com/live/9Tt33UZYA6M](https://youtube.com/live/9Tt33UZYA6M)

## What is Event Modeling?

Event Modeling is a technique for designing software systems by mapping out all the events that occur within a system over time. It provides a visual blueprint that shows:

- **Commands** - actions that trigger state changes
- **Events** - facts that have happened (immutable records)
- **Views/Read Models** - projections of state used by the UI or other systems

This approach makes it easy for developers, domain experts, and stakeholders to collaborate and understand how a system behaves end-to-end.

## Live Coding Session

In the live session, this repository is used to build a **food delivery application** inspired by systems like Uber Eats and DoorDash. Orders move through the system as immutable business events such as `OrderPlaced`, `PreparationStarted`, `CourierAssigned`, and `OrderDelivered`.

Instead of updating rows to keep only the latest state, the application rebuilds state from event streams. The session walks through modeling the domain, implementing command handling, replaying events, and creating read models from projections.

The coding session also touches on **Domain-Driven Design (DDD)**, **CQRS**, and the tradeoffs involved in event-driven systems.

## Tech Stack

The live-coded application uses:

- **Java**
- **Spring Boot**
- **Vaadin**
- **PostgreSQL**
- **Maven**

## Running the application

Start PostgreSQL:

```bash
docker compose up -d postgres
```

Run the application:

```bash
./mvnw spring-boot:run
```

Open:

- UI: [http://localhost:8080](http://localhost:8080)
- REST API: [http://localhost:8080/api/orders](http://localhost:8080/api/orders)

## Build and test

Run the full test suite:

```bash
./mvnw test
```

Run a single test class:

```bash
./mvnw -Dtest=OrderApplicationServiceTest test
```

Package the application:

```bash
./mvnw package
```

## Current implementation

The initial implementation follows the documented event-sourced architecture:

- `Order` is the main aggregate
- domain changes are written to `event_store`
- UI and API reads come from projection tables
- the main workflow covers placement, preparation, courier assignment, pickup, and delivery

Flyway creates the event store and projection tables automatically at startup.

Feel free to clone this repository and follow along!
