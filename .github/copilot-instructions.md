# Copilot Instructions for `event-modeling-demo`

## Repository state and commands

This repository is a **Maven-based Spring Boot application** with a Vaadin UI, JDBC persistence, Flyway migrations, and PostgreSQL as the primary runtime database.

- **Build/package:** `./mvnw package`
- **Test:** `./mvnw test`
- **Run a single test class:** `./mvnw -Dtest=OrderApplicationServiceTest test`
- **Run the app:** `./mvnw spring-boot:run`

For local runtime dependencies, start PostgreSQL with:

```bash
docker compose up -d postgres
```

## High-level architecture

The intended system architecture is defined across the repository docs rather than in code:

- `README.md` describes the product context and the current developer commands.
- `docs/PRD.md` captures product scope, business goals, commands, events, business rules, and MVP boundaries.
- `docs/SPEC.md` is the most implementation-oriented source of truth. It defines the big picture: a single deployable Java application with a write side centered on one `Order` aggregate, an append-only event store, projection updaters, and UI reads from projections rather than aggregate replay.
- `docs/arc42.adoc` documents the same architecture in arc42 form.

When implementation work starts, keep the architectural flow consistent with the docs:

1. UI triggers a command.
2. The application loads the order's event stream.
3. The `Order` aggregate rehydrates by replaying events.
4. The aggregate validates the command and emits a new domain event.
5. The event is appended to the event store.
6. Projection handlers update read models.
7. The UI reads current state from projections.

The main workflow is the order lifecycle:

- `PlaceOrder` -> `OrderPlaced`
- `StartPreparation` -> `PreparationStarted`
- `AssignCourier` -> `CourierAssigned`
- `PickUpOrder` -> `OrderPickedUp`
- `DeliverOrder` -> `OrderDelivered`

## Repository-specific conventions

These conventions are defined in `AGENTS.md` and the existing docs and should be preserved in future sessions:

- Treat **specification work** as more than a short feature summary. In this repo, a spec means PRD-level scope plus structured use cases, acceptance criteria, validation rules, and supporting models where needed.
- Architecture documentation follows **arc42**.
- Use **PlantUML** for architecture diagrams. For C4 diagrams, use PlantUML's bundled `!include <C4/...>` form. Do not switch architecture docs to Mermaid or remote PlantUML includes.
- Chapter 8 in arc42 has required crosscutting concepts in this order: **Threat Model, Security, Test, Observability, Error Handling**.
- Keep layer boundaries explicit: expose DTOs/contracts across boundaries, do explicit mapping at seams, and keep dependency direction inward.
- The repository prefers **thin vertical slices** and a **walking skeleton** for implementation planning.
- If code is added, keep the ubiquitous language from the docs consistent in code and documentation: `Order`, commands, domain events, projections, aggregate, event store, read model.
- If architecture or behavior changes, update the corresponding docs (`README.md`, `docs/PRD.md`, `docs/SPEC.md`, `docs/arc42.adoc`) so they stay aligned.

## Relevant MCP servers

For future implementation work in this repository, the most relevant MCP servers are:

- **Playwright MCP** for browser-driven validation once the Vaadin UI exists
- **PostgreSQL MCP** for inspecting the event store and projection tables once the database schema exists

When those servers are available in the session, prefer them for UI verification and database inspection instead of ad-hoc shell commands.

## Existing documentation to treat as source material

- `README.md` for product framing and live-coding context
- `AGENTS.md` for specification, architecture, documentation, and workflow conventions
- `docs/PRD.md` for product requirements
- `docs/SPEC.md` for implementation direction
- `docs/arc42.adoc` for architecture structure and terminology
ding context
- `AGENTS.md` for specification, architecture, documentation, and workflow conventions
- `docs/PRD.md` for product requirements
- `docs/SPEC.md` for implementation direction
- `docs/arc42.adoc` for architecture structure and terminology
