# Implementation Plan: Data Layer & Macro-Gauges (Single Player MVP)

## Phase 1: Security & API Foundation [checkpoint: a9c635f]
- [x] Task: Implement Basic Authentication Middleware (Hono) 52947a0
    - [x] **Red**: Write a test verifying that unauthorized requests (without `X-COPS-Passkey`) are blocked.
    - [x] **Green**: Implement the Hono middleware to check against the `COPS_PASSKEY` environment variable.
    - [x] **Refactor**: Ensure the middleware is clean and reusable for all `/api/` routes.
- [x] Task: Project Structure & Hono Foundation 7119752
    - [x] **Red**: Write a test for a basic protected health check endpoint.
    - [x] **Green**: Implement the health check route.
- [x] Task: Conductor - User Manual Verification 'Security & API Foundation' (Protocol in workflow.md)

## Phase 2: D1 Database & CRUD Routes
- [x] Task: Define D1 Database Schema and Migrations 428650c
    - [x] Create migration for Recipes, Ingredients, and Inventory tables.
    - [x] **Red**: Write a test attempting to fetch data from these tables.
    - [x] **Green**: Apply migrations and confirm table existence.
- [~] Task: CRUD Routes - Ingredients
    - [ ] **Red**: Write tests for full CRUD operations on `/api/ingredients`.
    - [ ] **Green**: Implement Hono routes for Ingredients.
    - [ ] **Refactor**: Ensure >80% coverage and type safety.
- [ ] Task: CRUD Routes - Inventory
    - [ ] **Red**: Write tests for full CRUD operations on `/api/inventory`.
    - [ ] **Green**: Implement Hono routes for Inventory.
- [ ] Task: CRUD Routes - Recipes
    - [ ] **Red**: Write tests for full CRUD operations on `/api/recipes`.
    - [ ] **Green**: Implement Hono routes for Recipes, including macro percentage fields.
- [ ] Task: Conductor - User Manual Verification 'D1 Database & CRUD Routes' (Protocol in workflow.md)

## Phase 3: Macro-Gauges Svelte UI
- [ ] Task: Build Macro-Gauge Svelte Component
    - [ ] **Red**: Write a Vitest component test for rendering the horizontal stacked bar with specific percentages.
    - [ ] **Green**: Implement the Svelte component with the "Plate Method" distribution (50/25/25).
    - [ ] **Refactor**: Apply warm, culinary-focused styling and ensure mobile responsiveness.
- [ ] Task: Integrate Macro-Gauge into Recipe View (Mock Data)
    - [ ] **Red**: Write a test for a simple view displaying a recipe's macro gauge.
    - [ ] **Green**: Implement a basic UI page to visualize the component with mock recipe data.
- [ ] Task: Conductor - User Manual Verification 'Macro-Gauges Svelte UI' (Protocol in workflow.md)
