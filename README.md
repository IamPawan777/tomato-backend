# Tomato: food delivery backend

Java 21, Spring Boot 4, MySQL 8, Redis. One deployable with layered modules.

## Live deployment

- API docs: https://tomato-backend-production-59219730.up.railway.app/docs
- Health: https://tomato-backend-production-59219730.up.railway.app/actuator/health

Hosted on Railway (app from the `Dockerfile`, plus MySQL and Redis). The test hooks are enabled there.

## Run

Everything in Docker (needs a `.env`, copy `.env.example` and fill it in):

```
docker compose --profile full up --build
```

Or for development (MySQL running locally with a `tomato` database, Redis from Docker):

```
docker compose up -d
./mvnw spring-boot:run
```

API docs (OpenAPI / Swagger UI): `http://localhost:8080/docs`. Health: `/actuator/health`.

## Settings (environment variables or `.env`)

| Variable | Meaning |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | MySQL |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` | Redis (password optional) |
| `JWT_SECRET` | at least 32 characters |
| `PAYMENT_WEBHOOK_SECRET` | HMAC secret of the payment provider |
| `EVAL_ENABLED` | `true` turns on `POST /api/eval/actors` (test hook) |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | admin account created at startup |
| `LLM_API_KEY`, `LLM_MODEL`, `LLM_BASE_URL` | AI support (default Groq). Without a key a template answers |
| `PORT` | HTTP port, default 8080 |

## Modules

`controller` -> `service` (interfaces) -> `service/impl` -> `repository`. Also `dispatch` (queue and
worker), `support` (AI, delay reasons), `security` (JWT, rate limit), `event`, `exception`.

## API

Send `Authorization: Bearer <token>`. Errors always look like `{"error":{"code","message","details"}}`.

| Endpoint | Who |
|---|---|
| `POST /api/auth/register`, `POST /api/auth/login` | public |
| `GET /api/auth/me` | any user |
| `POST /api/orders` (header `Idempotency-Key`) | customer |
| `GET /api/orders/{id}` | people on the order, admin |
| `POST /api/orders/{id}/status` | restaurant, rider, customer (cancel), admin |
| `GET /api/orders/{id}/track` (SSE) | people on the order, admin |
| `POST /api/riders/{id}/location`, `GET` | that rider (`GET` also admin) |
| `GET /api/riders/{id}/offers` | that rider |
| `POST /api/riders/{id}/offers/{offerId}/accept` | that rider |
| `POST /api/payments/webhook` | signed with `X-Signature` |
| `POST /api/support/ask` | customer, admin |
| `GET /api/support/delays` | admin (ops report of delay reasons) |
| `POST /api/eval/actors` | only when `EVAL_ENABLED=true` |

Create order body (`drop` is optional, default is the restaurant's location):

```json
{"restaurant_id": 3, "items": [{"name": "Dosa", "quantity": 2, "price": 90}], "drop": {"lat": 28.6, "lng": 77.2}}
```

### Live tracking (SSE)

Events `status` (on connect and on every change) and `location` (every 2 seconds). Data:

```json
{"order_id":1,"status":"PICKED_UP","rider_id":2,"rider_location":{"lat":28.6,"lng":77.2},"eta_seconds":390,"at":"..."}
```

The stream closes after `DELIVERED` or `CANCELLED`.

## Design

**States.** `PLACED -> ACCEPTED -> READY -> PICKED_UP -> DELIVERED`. A restaurant can accept only a
paid order. Cancel: customer while `PLACED`; restaurant before `READY`; admin before `PICKED_UP`.

**No duplicate orders.** Unique key on (customer, Idempotency-Key). Same key and body returns the
same order; same key with another body is a 409.

**Dispatch.** `READY` puts the order id on a Redis sorted set. A background worker offers it to the
nearest online rider within 5 km who has room. After 30 seconds without an answer the offer expires
and the next rider is asked. A sweeper re-queues waiting orders every 30 seconds.

**No double assignment.** Accept locks the order row, then takes the rider's slot with
`UPDATE riders SET active_orders = active_orders + 1 WHERE ... AND active_orders < capacity`.
A check constraint in the database backs this up.

**Late accept.** 409 `OFFER_EXPIRED`; the order stays with the dispatcher.

**Location writes.** A ping writes only to Redis (GEO set plus last-seen time), never MySQL. Only the
latest position is kept. Riders silent for 60 seconds are removed. To grow: split keys by city, then
Redis Cluster.

**Payments.** HMAC over the raw body, 5 minute timestamp window, constant time compare. Each event id
is stored, so a repeat returns `duplicate` and changes nothing.

**AI support.** The server picks the order with the normal access rules; the model sees it only
through one tool. The answer is checked against the real status, otherwise a template is sent. Delay
reasons come from fixed rules on time spent in each status.

**Rate limit.** 20 requests a minute on login and support.

## Tests

```
./mvnw test
```

Needs MySQL and Redis. Includes a race test: 30 accepts at once for 6 free slots.

Load simulator (needs `EVAL_ENABLED=true`): `java scripts/Simulator.java <url> <riders> <orders> <seconds>`

```
java scripts/Simulator.java http://localhost:8080 100 200 120
```

Result with 100 riders and 300 orders, both locally and on the live deployment: 300 delivered,
0 double assignments, 0 over capacity.

## Limitations

- SSE connections are held in memory: one app instance. More instances would need Redis pub/sub.
- ETA is straight line distance x 1.3 at 20 km/h, not real roads.
- No menu: item prices come from the request. A real system would price them on the server.
- A payment for a cancelled order is only logged; refunds are not implemented.
