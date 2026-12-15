# Expense Cloud

**Corporate Expense Reimbursement & Budget Control System** — a distributed
microservices platform built on Spring Cloud Alibaba with a Vue 3 front-end.

---

## Architecture

Multi-module Maven parent project plus a decoupled Vue 3 SPA. Services are split into a
shared library, domain providers, a business orchestrator, and an API gateway.

```
expense-cloud/
├── pom.xml                  # Parent POM — Spring Boot 3.0.2 / Cloud 2022.0.0 / SCA 2022.0.0.0
├── expense-common/          # Shared library: Result<T>, BizException, JwtUtil, DTOs/VOs
├── service-employee/        # [Provider]   Employee profiles, roles, single-claim limits, JWT login
├── service-budget/          # [Provider]   Department quarterly budgets, atomic deduct/refund
├── service-claim/           # [Consumer]   Claim orchestration, Sentinel, Nacos Config hot refresh
├── api-gateway/             # [Gateway]    Unified entry point, lb:// routing, CORS, global JWT auth
└── front-end/               # [Client]     Vue 3 + Vite + Element Plus SPA
```

| Module | Role | Responsibility |
| --- | --- | --- |
| expense-common | Shared library | `Result<T>`, `BizException`, `GlobalExceptionHandler`, `JwtUtil`, DTOs/VOs |
| service-employee | Service provider | Owns `t_employee`; authenticates credentials, issues JWT, exposes profile + single-claim limit |
| service-budget | Service provider | Owns `t_department_budget`; atomic budget deduct / refund |
| service-claim | Consumer / orchestrator | Owns `t_expense_claim`; OpenFeign orchestration, Sentinel rules, builds `ClaimVO` |
| api-gateway | API gateway | Single HTTP entry, routes `/service-**` via `lb://`, CORS preflight, JWT validation |

## Ports

| Component | Port |
| --- | --- |
| api-gateway | 7000 |
| service-employee (instance A / B) | 8071 / 8072 |
| service-budget | 8081 |
| service-claim | 8091 |
| front-end (Vite dev server) | 5173 |
| Nacos (external) | 8848 |

All external client traffic enters through the gateway at `http://localhost:7000`.

## Technology Stack

| Layer | Technology | Version |
| --- | --- | --- |
| Build | JDK / Maven | Java 17 / Maven 3.9+ |
| Core | Spring Boot | 3.0.2 |
| Core | Spring Cloud | 2022.0.0 |
| Governance | Spring Cloud Alibaba | 2022.0.0.0 |
| Persistence | MyBatis-Plus | 3.5.3.1 |
| Database | H2 (in-memory, `MODE=MySQL`) | Spring Boot BOM |
| Auth | JJWT | 0.11.5 |
| Cache | Spring Cache + Redis | starter |
| Fault tolerance | Sentinel | starter |
| Boilerplate | Lombok | 1.18.24 |
| Front-end | Vue 3 + Vite + Element Plus | — |

## Governance

1. **Service registration & discovery** — Nacos (`127.0.0.1:8848`), toggled by `${NACOS_ENABLED:true}`.
2. **API gateway + JWT auth + CORS** — single entry point, global `Authorization: Bearer` filter, `OPTIONS` whitelist.
3. **Client-side load balancing** — OpenFeign + Spring Cloud LoadBalancer, two `service-employee` instances.
4. **Rate limiting & circuit breaking** — Sentinel `@SentinelResource` with `blockHandler` + `fallback`.
5. **Distributed caching** — Spring Cache backed by Redis, `@Cacheable` / `@CacheEvict`.
6. **Dynamic config hot refresh** — Nacos Config + `@RefreshScope` (`service-claim` profile `config`).

## Getting Started

### Back-end

```bash
# From the project root
mvn clean install -DskipTests

# Start Nacos at 127.0.0.1:8848, then run each service:
mvn -pl api-gateway     spring-boot:run
mvn -pl service-employee spring-boot:run   # instance A (8071) / B (8072)
mvn -pl service-budget  spring-boot:run
mvn -pl service-claim   spring-boot:run -Dspring-boot.run.profiles=config
```

### Front-end

```bash
cd front-end
npm install
npm run dev      # http://localhost:5173
```

## Demo Accounts

| Emp code | Password | Role |
| --- | --- | --- |
| `EMP001` | `123456` | STAFF (Alice Chen) |
| `EMP002` | `123456` | STAFF (David Liu) |
| `MGR001` | `123456` | MANAGER (Bob Wang) |
| `MGR002` | `123456` | MANAGER (Eva Zhang) |

## Presentation

The software-architecture presentation is included at the project root:
[`Expense_Cloud_Software_Architecture_Presentation_REVISED.pptx`](./Expense_Cloud_Software_Architecture_Presentation_REVISED.pptx).

---

© Expense Cloud — Software Architecture final project.
