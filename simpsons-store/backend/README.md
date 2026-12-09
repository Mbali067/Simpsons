# Simpsons Store: backend

Spring Boot 3 + Kotlin + SQL Server. One API serves two apps:

| App | Prefix | Who |
|---|---|---|
| Customer (Android) | `/api/store/**`, `/api/auth/**` | `CUSTOMER` (browsing the catalogue needs no login) |
| Staff (desktop) | `/api/admin/**` | `ADMIN`, `EMPLOYEE` |

## Run it

1. Install JDK 21, Docker, IntelliJ IDEA.
2. `cp .env.example .env` and fill in `DB_PASSWORD`, `JWT_SECRET` (`openssl rand -base64 48`), `ADMIN_EMAIL`, `ADMIN_PASSWORD` (12+ chars).
3. `docker compose up -d`. Starts SQL Server and creates the `SimpsonsStore` database.
4. Open `backend/` in IntelliJ and run `SimpsonsStoreApplication` (or run `./gradlew bootRun`). Flyway creates the tables and sample data on first start.
5. Swagger UI (dev profile only): http://localhost:8080/swagger-ui.html
6. Remove `ADMIN_PASSWORD` from `.env` after the first run.

## Roles

| | Customer | Employee | Admin |
|---|---|---|---|
| Browse catalogue, design, order | yes | | |
| View products (incl. inactive, stock), upload images | | yes | yes |
| Adjust stock | | yes | yes |
| View orders, change order status | | yes | yes |
| Edit categories / products / variants / print areas / design assets | | | yes |
| Create staff, change roles, disable accounts | | | yes |

## Customer API

```
POST /api/auth/register              POST /api/auth/login
GET  /api/store/categories           GET  /api/store/products?categoryId=&q=&page=&size=
GET  /api/store/products/{id}        GET  /api/store/design-assets?type=GRAPHIC|FONT
GET  /api/store/me

# Visual designer (needs token)
POST   /api/store/uploads/images     multipart "file": PNG/JPEG/WebP, max 5 MB -> { url }
POST   /api/store/designs/quote      live price, saves nothing
GET/POST /api/store/designs          GET/PUT/DELETE /api/store/designs/{id}

# Orders (needs token)
POST /api/store/orders   GET /api/store/orders   GET /api/store/orders/{id}   POST /api/store/orders/{id}/cancel
```

### How the designer works
A **design** = a product + variant + a list of **layers**. Each layer sits on one of the product's **print areas**
(FRONT, BACK, LEFT_CHEST, ...) and is one of `TEXT` (font + colour), `GRAPHIC` (from the graphics library) or
`IMAGE` (the customer's own upload). Positions and sizes (`x, y, width, height`) are fractions `0..1` of the print
area, so the same design renders correctly on any screen size. Price = variant price + print-area surcharges +
graphics + a flat fee per uploaded image; the server always recomputes it.

When an order is placed, every design is copied into a frozen **snapshot**, so later edits don't change what gets printed.

## Staff API

```
POST /api/admin/auth/login           GET /api/admin/me
GET/POST/PUT/DELETE /api/admin/categories
GET/POST/PUT        /api/admin/products            GET /api/admin/products/{id}
POST/PUT            /api/admin/products/{id}/variants[/{variantId}]
PATCH               /api/admin/products/{id}/variants/{variantId}/stock      (employees too)
POST/PUT/DELETE     /api/admin/products/{id}/print-areas[/{areaId}]
GET/POST/PUT        /api/admin/design-assets       POST /api/admin/uploads/images
GET /api/admin/orders?status=&page=&size=          GET /api/admin/orders/{id}
PATCH /api/admin/orders/{id}/status                {"status":"PAID"}
GET/POST/PATCH /api/admin/users                    (admin only)
```

Order status flow: `PENDING -> PAID -> IN_PRODUCTION -> SHIPPED -> DELIVERED`; cancelling is allowed until it ships and puts stock back.

## Security notes
- Stateless JWT (HS256), 60 min. The user is re-checked in the database on every request, so disabling an account or changing a role takes effect immediately.
- BCrypt (cost 12); login lockout after 5 failures; same error for every login failure.
- Customers and staff log in through separate endpoints, and each token only works on its own app's API.
- Anything not explicitly listed in `SecurityConfig` is denied.
- Uploads: file type from content (not name), random file names, customers can only use their own uploads in designs.
- Prices, stock and ownership are all checked on the server; stock uses row locks so the last item can't be sold twice.

## Not done yet
- **Payments**: orders are created as `PENDING`, and staff mark them `PAID` by hand. A payment gateway is a later step.
- The sample product/graphic image paths (`/assets/...`) are placeholders; upload real images via the admin upload endpoint.
- Real Simpsons characters/logos need a licence. The seeded graphics are generic placeholders.
- Tests: unit tests for pricing, order transitions, JWT and upload checks. Integration tests against SQL Server (Testcontainers) are the next addition.
