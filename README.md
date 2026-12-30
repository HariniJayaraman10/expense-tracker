# Expense Approval Platform

A cloud-native microservices application for submitting, deduplicating, and approving expenses—built with **Java 17**, **Spring Boot**, **Spring Cloud Gateway**, **Neon Cloud PostgreSQL**, and **Upstash Redis**.

---

## Live Demo & Deployment

* **Live Application:** [Expense Approval Platform](https://onrender.com) *(replace with your exact Render app URL)*
* **Architecture:** Microservices deployed on [Render](https://render.com "Render") (`api-gateway` + `expense-service`) backed by [Neon](https://neon.tech "Neon") Cloud PostgreSQL and [Upstash](https://upstash.com "Upstash") Redis (TLS).
* **Key Features Tested Live:**
    * Sub-millisecond duplicate request prevention via `Idempotency-Key` headers and Redis `SETNX` locks.
    * Transactional persistence in Neon PostgreSQL with Flyway schema migrations.
    * End-to-end expense submission and approval workflow through Spring Cloud Gateway.

---

## End-to-End Request & Cloud Architecture

```text
====================================================================================================
                                  1. CLIENT LAYER (User's Browser)
====================================================================================================
  [ User fills form in index.html & clicks "Submit Expense" ]
         │
         ├──► Browser executes: crypto.randomUUID()  ──► e.g., "a81bc81b-dead-4e5d-abff-90865d1e13b1"
         │
         ▼
  HTTP POST /api/v1/expenses
  Headers:
    • Content-Type: application/json
    • Idempotency-Key: a81bc81b-dead-4e5d-abff-90865d1e13b1
  Body:
    • {"title":"Flight to Toronto","amount":320.00,"currency":"CAD","category":"TRAVEL",...}

====================================================================================================
                     2. EDGE / API GATEWAY LAYER (Render Cloud Web Service #1)
====================================================================================================
         │  (HTTPS TLS over Internet -> Render Edge)
         ▼
  ┌──────────────────────────────────────────────────────────────────────────────────────────────┐
  │  api-gateway (Spring Cloud Gateway - Port 8080)                                              │
  │   • GET  /                   ──► StaticIndexConfig.java serves index.html                    │
  │   • POST /api/v1/expenses/** ──► Routes request + preserves "Idempotency-Key" header         │
  └──────────────────────────────────────────────────────────────────────────────────────────────┘
         │  (Internal HTTPS / Private Network)
         ▼
====================================================================================================
                 3. MICROSERVICE & IDEMPOTENCY LAYER (Render Cloud Web Service #2)
====================================================================================================
  ┌──────────────────────────────────────────────────────────────────────────────────────────────┐
  │  expense-service (Spring Boot - Port 8081)                                                   │
  │                                                                                              │
  │  STEP A: IdempotencyFilter.java (OncePerRequestFilter — runs BEFORE Controller)              │
  │   │                                                                                          │
  │   ├──► Connects to Upstash Cloud Redis (TLS / Port 6379)                                     │
  │   │     1. GET "idempotency:<key>"                                                           │
  │   │        ├── [Cache HIT: Saved JSON exists] ──► Return 201 JSON (<1 ms, skips DB!)         │
  │   │        └── [Cache MISS] ──► SETNX "idempotency:<key>" = "IN_PROGRESS" (TTL: 30s)         │
  │   │              ├── [Lock Failed: Double-click] ──► Return 409 Conflict immediately         │
  │   │              └── [Lock Acquired] ──► Pass request down to Controller                     │
  │   │                                                                                          │
  │  STEP B: ExpenseController.java (@PostMapping("/api/v1/expenses"))                           │
  │   │   • Validates @RequestBody DTO (@Valid)                                                  │
  │   │   • Calls expenseService.createExpense(request)                                          │
  │   │                                                                                          │
  │  STEP C: ExpenseService.java (@Transactional)                                                │
  │   │   • Builds Expense entity (status = PENDING, generates UUID id)                          │
  │   │   • Calls expenseRepository.save(expense)                                                │
  │   │                                                                                          │
  │  STEP D: IdempotencyFilter.java (Post-Controller Response Capture)                           │
  │       • Captures HTTP 201 JSON response via ContentCachingResponseWrapper                    │
  │       • Saves in Upstash Redis: SETEX "idempotency:<key>" <24h TTL> <201 JSON>               │
  └──────────────────────────────────────────────────────────────────────────────────────────────┘
         │
         ▼
====================================================================================================
                                      4. CLOUD DATA LAYER
====================================================================================================
  ┌──────────────────────────────────────────────────────────────────────────────────────────────┐
  │  Neon Cloud PostgreSQL 16 (SSL)                                                              │
  │   • Table: expenses (managed via Flyway migrations)                                          │
  │   • Persists durable expense rows and approval status updates (PENDING / APPROVED / REJECTED)│
  │   • Queried by GET /api/v1/expenses                                                          │
  └──────────────────────────────────────────────────────────────────────────────────────────────┘
         │
         ▼
====================================================================================================
                              5. RESPONSE BACK TO USER'S BROWSER
====================================================================================================
  [ HTTP 201 Created + JSON ] ──► Browser displays green confirmation banner
                              ──► Browser calls GET /api/v1/expenses & updates Approval Queue table

Once a request clears IdempotencyFilter, it flows sequentially through ExpenseController → ExpenseService 
→ Neon Cloud PostgreSQL, and on the return trip IdempotencyFilter
 intercepts the 201 Created JSON response and caches it in Upstash Redis RAM for 24 hours.  