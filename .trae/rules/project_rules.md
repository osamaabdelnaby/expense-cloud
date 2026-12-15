# expense-cloud — Project Rules

Corporate Expense Reimbursement & Budget Control System
Distributed microservices architecture built on Spring Cloud Alibaba.

---

## 1. System Architecture

Multi-module Maven parent project + decoupled Vue 3 front-end. Services are split into a
shared library, domain providers, a business orchestrator, and an API gateway.

```
expense-cloud/
├── pom.xml                  # Parent POM — Spring Boot 3.0.2 / Cloud 2022.0.0 / SCA 2022.0.0.0 BOMs
├── expense-common/          # Shared library: Result<T>, BizException, GlobalExceptionHandler, JwtUtil, DTOs/VOs
├── service-employee/        # [Provider]   Employee profiles, roles, single-claim limits, JWT login
├── service-budget/          # [Provider]   Department quarterly budgets, atomic deduct/refund
├── service-claim/           # [Consumer]   Claim orchestration, Sentinel, Nacos Config hot refresh
├── api-gateway/             # [Gateway]    Unified entry point, lb:// routing, CORS, global JWT auth
└── front-end/               # [Client]     Vue 3 + Vite + Element Plus SPA
```

| Module | Role | Package base | Responsibility |
| --- | --- | --- | --- |
| expense-common | Shared library | `com.expense.common` | Result<T>, BizException, GlobalExceptionHandler, JwtUtil, EmployeeDTO, BudgetDTO, ClaimVO |
| service-employee | Service provider | `com.expense.employee` | Owns `t_employee`; authenticates credentials, issues JWT, exposes profile + single-claim limit |
| service-budget | Service provider | `com.expense.budget` | Owns `t_department_budget`; atomic budget deduct / refund |
| service-claim | Consumer / orchestrator | `com.expense.claim` | Owns `t_expense_claim`; OpenFeign orchestration, Sentinel rules, builds ClaimVO |
| api-gateway | API gateway | `com.expense.gateway` | Single HTTP entry, routes `/service-**` via `lb://`, CORS preflight, JWT validation |

### Ports

| Component | Port |
| --- | --- |
| api-gateway | **7000** |
| service-employee (instance A) | **8071** |
| service-employee (instance B) | **8072** |
| service-budget | **8081** |
| service-claim | **8091** |
| front-end (Vite dev server) | **5173** |
| Nacos (external, not a module) | 8848 |

All external client traffic enters through the gateway at `http://localhost:7000`.

---

## 2. Technology Baseline

| Layer | Technology | Version |
| --- | --- | --- |
| Build | JDK / Maven | Java 17 / Maven 3.9+ |
| Core | Spring Boot | 3.0.2 |
| Core | Spring Cloud | 2022.0.0 |
| Governance | Spring Cloud Alibaba | 2022.0.0.0 |
| Persistence | MyBatis-Plus | mybatis-plus-boot-starter 3.5.3.1 |
| Database | H2 (in-memory, `MODE=MySQL`) | managed by Spring Boot BOM |
| JWT | JJWT | 0.11.5 (`jjwt-api` / `jjwt-impl` / `jjwt-jackson`) |
| Cache | Spring Cache + Redis | `spring-boot-starter-cache` + `spring-boot-starter-data-redis` |
| Fault tolerance | Sentinel | `spring-cloud-starter-alibaba-sentinel` |
| Boilerplate | Lombok | 1.18.24 |

---

## 3. Database Schema (H2, `MODE=MySQL`)

Each service owns its own logical schema, initialized on startup via `schema.sql` / `data.sql`.
Base package for any shared type is `com.expense`.

### t_employee (service-employee)

| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| id | BIGINT | PK, auto-increment | Employee id |
| emp_code | VARCHAR(32) | NOT NULL, UNIQUE | Login id (`EMP001` staff / `MGR001` manager) |
| password | VARCHAR(64) | NOT NULL | Login password |
| emp_name | VARCHAR(64) | NOT NULL | Display name |
| department_id | BIGINT | NOT NULL | FK to department (1 = R&D Center, 2 = Enterprise Sales) |
| department_name | VARCHAR(64) | NOT NULL | Department label |
| role | VARCHAR(20) | NOT NULL | `STAFF` or `MANAGER` |
| single_limit | DECIMAL(10,2) | NOT NULL | Max amount per single claim (2000.00 / 10000.00) |
| status | INT | DEFAULT 1 | 1 = active, 0 = suspended |

### t_department_budget (service-budget)

| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| id | BIGINT | PK, auto-increment | Budget record id |
| department_id | BIGINT | NOT NULL, UNIQUE | Matches `t_employee.department_id` |
| department_name | VARCHAR(64) | NOT NULL | Department label |
| fiscal_quarter | VARCHAR(16) | NOT NULL | e.g. `2026-Q4` |
| total_budget | DECIMAL(12,2) | NOT NULL | Total allocated (e.g. 50000.00) |
| used_budget | DECIMAL(12,2) | NOT NULL DEFAULT 0 | Cumulative deducted amount |
| remaining_budget | DECIMAL(12,2) | NOT NULL | `total_budget - used_budget` |
| status | INT | DEFAULT 1 | 1 = open, 0 = frozen |

### t_expense_claim (service-claim)

| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| id | BIGINT | PK, auto-increment | Claim id |
| claim_no | VARCHAR(32) | NOT NULL, UNIQUE | Business number (`CLM202611240001`) |
| employee_id | BIGINT | NOT NULL | Submitting employee |
| department_id | BIGINT | NOT NULL | Charged department |
| category | VARCHAR(32) | NOT NULL | `TRAVEL`, `HOTEL`, `CLIENT_MEAL`, `EQUIPMENT` |
| amount | DECIMAL(10,2) | NOT NULL | Requested amount (CNY) |
| description | VARCHAR(255) | NOT NULL | Justification |
| status | VARCHAR(20) | NOT NULL | `APPROVED`, `PENDING_REVIEW`, `REJECTED`, `CANCELLED` |
| reject_reason | VARCHAR(255) | NULL | Audit note on reject/cancel |
| created_at | TIMESTAMP | DEFAULT CURRENT_TIMESTAMP | Submission time |

---

## 4. API Contract (unified via gateway :7000)

| Service | Method & path | Auth | Description |
| --- | --- | --- | --- |
| service-employee | `POST /service-employee/auth/login` | Public | Validate `empCode`+`password`, return JWT + profile |
| service-employee | `GET /service-employee/employee/{id}` | JWT | Profile + single-claim limit (cached) |
| service-employee | `GET /service-employee/employee/port` | JWT | Active port (8071/8072) — load-balancer proof |
| service-budget | `GET /service-budget/budget/dept/{deptId}` | JWT | Quarterly budget summary (cached) |
| service-budget | `POST /service-budget/budget/deduct/{deptId}` | JWT | Validate balance and deduct; evict cache |
| service-budget | `POST /service-budget/budget/refund/{deptId}` | JWT | Restore funds; evict cache |
| service-claim | `POST /service-claim/claim/submit` | JWT | Core orchestration; returns ClaimVO |
| service-claim | `GET /service-claim/claim/list/{empId}` | JWT | Claim history enriched with employee/budget |
| service-claim | `POST /service-claim/claim/cancel/{claimId}` | JWT | Cancel claim + cross-service refund |
| service-claim | `GET /service-claim/claim/degrade/{fail}` | JWT | Fault injection for Sentinel fallback |

### Conventions

- All responses are wrapped in `com.expense.common.result.Result<T>` (`{ code, msg, data }`).
- Business rule violations throw `com.expense.common.exception.BizException`; the shared
  `GlobalExceptionHandler` (`@RestControllerAdvice`) converts it to a `Result` with the
  exception code. Services must component-scan `com.expense` so the advice is registered.
- DTOs/VOs live only in `expense-common`; never expose JPA/MyBatis entities across services.
- `EmployeeDTO` never carries `password`.
- JWT is signed HS256 via `com.expense.common.util.JwtUtil`; the shared secret must be ≥ 32 bytes.
- Credentials use the standard header `Authorization: Bearer <token>` (never query params).

---

## 5. Governance Rules (all six required)

### Rule 1 — Service Registration & Discovery (Nacos)

- Every service depends on `spring-cloud-starter-alibaba-nacos-discovery` and registers to
  Nacos at `127.0.0.1:8848` (`spring.cloud.nacos.discovery.server-addr`).
- Discovery is enabled by default and can be toggled with `${NACOS_ENABLED:true}` so the system
  still boots locally without Nacos.
- Each service sets a unique `spring.application.name` (`service-employee`, `service-budget`,
  `service-claim`, `api-gateway`).
- Verification: Nacos console (`localhost:8848/nacos`) lists all services with healthy UP instances.

### Rule 2 — API Gateway + JWT Auth + CORS

- `api-gateway` (port 7000) is the single entry point. It routes `/service-**` paths with
  `lb://<service-name>` URIs (e.g. `lb://service-employee`).
- A global `GlobalFilter` validates the `Authorization: Bearer <token>` header via `JwtUtil`
  for every protected route and returns `401` when the token is missing/invalid.
- Public routes (e.g. `/service-employee/auth/login`) are whitelisted.
- Global CORS is configured with `allowedOrigins("*")`,
  `allowedMethods(GET, POST, PUT, DELETE, OPTIONS)`, `allowedHeaders("*")`.
- Both the gateway filter and any service interceptor must skip `OPTIONS` preflight requests
  to prevent 401/403 on CORS preflight.
- Verification: unauthenticated business request → 401; login via UI → JWT → protected route OK.

### Rule 3 — Client-Side Load Balancing (Spring Cloud LoadBalancer + OpenFeign)

- `service-claim` calls `service-employee` and `service-budget` through OpenFeign clients.
- OpenFeign must use Spring Cloud LoadBalancer (exclude Netflix Ribbon; add
  `spring-cloud-starter-loadbalancer`).
- `service-employee` runs as two instances (8071/8072) to demonstrate round-robin balancing.
- Verification: hit `/service-employee/employee/port` repeatedly and observe alternating ports.

### Rule 4 — Rate Limiting & Circuit Breaking (Sentinel)

- Every business entry point in `service-claim` (and throttled provider endpoints) is annotated
  with `@SentinelResource` providing both `blockHandler` (flow-limit) and `fallback` (fault).
- Sentinel dashboard integration exposes real-time QPS and allows online rule editing.
- A dedicated `/service-claim/claim/degrade/{fail}` endpoint injects failures to demonstrate fallback.
- Verification: set QPS=1 → rapid submissions degrade gracefully; call `/claim/degrade/true` → fallback.

### Rule 5 — Distributed Caching (Spring Cache + Redis)

- Query methods use `@Cacheable` (employee profile, department budget); mutation methods
  (`deduct`, `refund`, employee update) use `@CacheEvict` to keep cache consistent.
- Backed by Redis (`spring-boot-starter-data-redis`) with Spring Cache abstraction
  (`spring-boot-starter-cache`, `@EnableCaching`).
- TTL / key prefix configured per service; cache keys are namespaced by domain.
- Verification: query a budget twice → SQL logged once, second call served from cache; submit a
  claim → cache eviction reflects the new balance.

### Rule 6 — Dynamic Config Hot Refresh (Nacos Config)

- `service-claim` activates profile `config` (`--spring.profiles.active=config`) and imports
  `optional:nacos:service-claim-config.yaml`.
- Dynamic thresholds (e.g. `expense.auto-approve-threshold`) are read from config and bound to
  beans annotated with `@RefreshScope`, so Nacos changes take effect without restart.
- Verification: change `expense.auto-approve-threshold` from 1000 to 300 in Nacos → submit a
  500 CNY claim → status becomes `PENDING_REVIEW` live.

---

## 6. Constraints

- Work only inside `expense-cloud/`. Never modify anything under `../courseware-refs/`
  (read-only reference material).
- Do not commit `target/`, IDE files, or the local `front-end/node_modules`.
- Keep the parent POM as the single source of dependency versions; child modules must not pin
  versions already managed by the parent/BOMs.
