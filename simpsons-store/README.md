# Springfield Threads: Simpsons-themed clothing store

A mobile-friendly e-commerce app where customers browse clothes and **design their own** (text, graphics, their own photos, placed on the garment), plus a desktop app for staff.

```
simpsons-store/
├── backend/   Spring Boot 3 (Kotlin) + SQL Server + Spring Security (JWT). One API for both apps.
└── clients/   Kotlin Multiplatform (Gradle build)
    ├── shared/        API client, models, theme, garment/design canvas  (Android + Desktop)
    ├── customerApp/   Android app for customers   (Compose)
    └── adminApp/      Desktop app for admins and employees   (Compose Desktop)
```

## What you need
- **JDK 17 or 21**, **IntelliJ IDEA** (backend) and **Android Studio** or IntelliJ with the Android plugin (Android app; installs the Android SDK, API 34)
- **Docker** (runs SQL Server for you)
- **VS Code** is handy for the SQL, config and Markdown files

## Run it (in this order)

### 1. Backend
```
cd backend
cp .env.example .env        # fill in DB_PASSWORD, JWT_SECRET (openssl rand -base64 48), ADMIN_EMAIL, ADMIN_PASSWORD (12+ chars)
docker compose up -d        # SQL Server + the SimpsonsStore database
./gradlew bootRun           # or run SimpsonsStoreApplication from IntelliJ
```
Flyway creates the tables and some sample products on first start. API docs: http://localhost:8080/swagger-ui.html. Remove `ADMIN_PASSWORD` from `.env` after the first run. More detail in `backend/README.md`.

### 2. Staff desktop app
```
cd clients
./gradlew :adminApp:run
```
Sign in with `ADMIN_EMAIL` / `ADMIN_PASSWORD`. Talks to `http://localhost:8080` (override with the `SIMPSONS_API` environment variable). Build an installer with `./gradlew :adminApp:packageDistributionForCurrentOS`.

### 3. Customer Android app
Open the `clients` folder in Android Studio and run **customerApp** on an emulator (it reaches your PC at `10.0.2.2:8080`).
On a real phone: set `API_BASE_URL` in `clients/customerApp/build.gradle.kts` to your PC's LAN address (e.g. `http://192.168.1.20:8080`) and add that address to `customerApp/src/main/res/xml/network_security_config.xml`. Production must use `https`.

## Try the whole flow
1. Staff app → **Products & stock**: check the sample tee, hoodie and cap; **Graphics & fonts**: switch things on/off or upload graphics.
2. Android app → **Create account** → open a tee → **Design your own** → add text / a graphic / a photo, drag it into place, watch the price update → **Add to cart** → **Checkout**.
3. Staff app → **Orders**: the order appears with each print area drawn on the garment and the exact layer details for printing. Move it through Paid → In production → Shipped → Delivered (cancelling returns the stock).

## Roles
| | Customer | Employee | Admin |
|---|:-:|:-:|:-:|
| Shop, design, order | ✔ | | |
| View products and orders, adjust stock, move orders along | | ✔ | ✔ |
| Edit products, categories, print areas, graphics, fonts | | | ✔ |
| Create staff accounts, change roles, disable accounts | | | ✔ |

## Honest status
- **Not yet compiled or run end to end.** The code was written and reviewed without access to the Gradle/Maven download servers, so the first build on your machine may surface a few small compile errors. Send me the first error list and I'll fix them. Unit tests (pricing, order rules, JWT, uploads, API models) exist but have not been executed.
- **No online payments yet.** Orders are created as *Pending*; staff mark them *Paid* by hand.
- **Fonts and graphics are placeholders.** The designer previews the cartoon fonts with built-in lookalikes, and the sample graphics show as emoji until real image files are uploaded.
- **Licensing.** The Simpsons characters and logos are copyrighted. The sample data uses generic, Simpsons-*inspired* colours and graphics; use real characters only with a licence.
- **Android release build** still needs an https `API_BASE_URL`, an app icon and signing config.
