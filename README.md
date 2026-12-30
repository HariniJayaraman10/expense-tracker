cat << 'EOF' >> README.md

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
         │  (HTTPS TLS over Internet -> https://onrender.com)
         ▼
  ┌──────────────────────────────────────────────────────────────────────────────────────────────┐
  │  api-gateway (Spring Cloud Gateway - Port 8080)                                              │
  │   • GET  /                   ──► StaticIndexConfig.java serves index.html                    │
  │   • POST /api/v1/expenses/** ──► Routes request + preserves "Idempotency-Key" header         │
  └──────────────────────────────────────────────────────────────────────────────────────────────┘
         │  (Internal HTTPS / Private Network -> https://onrender.com)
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
  │   │        ├── [Cache HIT: Saved JSON exists] ──► Return 201 JSON (<1 ms, skips DB/Kafka!)   │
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
  │   │   • Calls kafkaTemplate.send("expense-events", eventPayload)                             │
  │   │                                                                                          │
  │  STEP D: IdempotencyFilter.java (Post-Controller Response Capture)                           │
  │       • Captures HTTP 201 JSON response via ContentCachingResponseWrapper                    │
  │       • Saves in Upstash Redis: SETEX "idempotency:<key>" <24h TTL> <201 JSON>               │
  └──────────────────────────────────────────────────────────────────────────────────────────────┘
         │                                                      │
         ▼                                                      ▼
====================================================================================================
                           4. CLOUD DATA & EVENT STREAMING LAYER
====================================================================================================
  ┌────────────────────────────────────────────┐   ┌────────────────────────────────────────────┐
  │  Neon Cloud PostgreSQL 16 (SSL)            │   │  Upstash / Confluent Cloud Kafka (SASL_SSL)│
  │   • Table: expenses                        │   │   • Topic: expense-events                  │
  │   • Persists durable expense row           │   │   • Streams ExpenseCreated / Approved events │
  │   • Queried by GET /api/v1/expenses        │   │   • Ready for Audit / Email / Analytics    │
  └────────────────────────────────────────────┘   └────────────────────────────────────────────┘
         │
         ▼
====================================================================================================
                              5. RESPONSE BACK TO USER'S BROWSER
====================================================================================================
  [ HTTP 201 Created + JSON ] ──► Browser displays green confirmation banner
                              ──► Browser calls GET /api/v1/expenses & updates Approval Queue table


Once a request clears IdempotencyFilter, it flows sequentially through ExpenseController → ExpenseService 
→ PostgreSQL + Apache Kafka, and on the return trip IdempotencyFilter intercepts the 201 Created JSON 
response and caches it in Redis RAM for 24 hours.