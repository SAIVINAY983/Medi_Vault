# MediVault – Household Medicine Expiry & Refill Tracker

> **"A smarter way to manage household medicine inventory, monitor expiry dates, and track medicine replenishment."**

![Java](https://img.shields.io/badge/Java-17%2B-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![HTTP Server](https://img.shields.io/badge/Backend-com.sun.net.httpserver.HttpServer-0F172A?style=flat-square)
![Frontend](https://img.shields.io/badge/Frontend-HTML5%20%7C%20CSS3%20%7C%20Vanilla%20JS-14B8A6?style=flat-square)
![Storage](https://img.shields.io/badge/Persistence-CSV%20Storage-38BDF8?style=flat-square)
![Docker](https://img.shields.io/badge/Container-Docker-2496ED?style=flat-square&logo=docker&logoColor=white)

**MediVault** is a full-stack Core Java web application designed to help households organize medicine records, prioritize upcoming expirations, monitor low-stock thresholds, track purchase and replenishment history, and generate printable or CSV-exported reports.

- **Status:** Feature-complete local build; **92 automated integration assertions passing** (`MediVaultTests`). Ready for GitHub, Render (Docker backend), and Vercel (static frontend) deployment.
- **Repository:** `https://github.com/SAIVINAY983/Medi_Vault.git`

> **Scope Notice:** MediVault is strictly a household inventory management system. It does not provide medical diagnoses, dosage recommendations, or medicine substitutions.

---

## Table of Contents
1. [Problem Statement](#problem-statement)
2. [Key Features](#key-features)
3. [Technology Stack](#technology-stack)
4. [Architecture](#architecture)
5. [Core Java Concepts](#core-java-concepts)
6. [Project Structure](#project-structure)
7. [Screenshots](#screenshots)
8. [Local Installation and Setup](#local-installation-and-setup)
9. [Environment Variables](#environment-variables)
10. [API Documentation](#api-documentation)
11. [Testing](#testing)
12. [Deployment Guide](#deployment-guide)
13. [Security](#security)
14. [Future Improvements](#future-improvements)
15. [Author & Project Information](#author--project-information)

---

## Problem Statement

Households frequently store medicines across multiple drawers, cabinets, and travel kits for different family members. Manual or mental tracking often leads to:
- **Forgotten expiry dates**, resulting in wasted or unsafe expired items.
- **Unexpected stockouts** of essential everyday medicines.
- **Duplicate purchases** because existing stock and batch numbers are not visible.
- **Scattered records** with no history of when items were bought, refilled, or assigned.

**MediVault** solves this by indexing household medicines in a structured Core Java backend, prioritizing expirations automatically with a `PriorityQueue`, tracking stock against user-defined minimum thresholds, organizing items by family member, and keeping a complete audit and refill history.

---

## Key Features

- **User Registration & Authentication:** Secure account creation, login, logout, salted `PBKDF2WithHmacSHA256` password hashing, and bearer-token session validation.
- **Household Medicine Inventory (Medicine Vault):** Add, view, edit, archive, search, filter (by category, family member, expiry/stock status), sort, and paginate medicine records.
- **PriorityQueue Expiry Monitoring:** Dynamically classifies medicines relative to `LocalDate.now()` (`EXPIRED`, `EXPIRING_7`, `EXPIRING_30`, `SAFE`) and maintains a per-user `PriorityQueue` sorted by earliest expiry date.
- **Custom Expiry Alert Settings:** Per-user preferences to toggle 7-day, 15-day, and 30-day alert windows, set a custom warning window (`1–365` days), configure default low-stock thresholds, and toggle low-stock alerts.
- **Low-Stock Detection & Refill Tracker:** Automatic low-stock flagging (`quantity <= minThreshold`), quick stock updates, and detailed **Purchase & Refill History** (purchase date, refill date, quantity purchased, optional price, supplier/pharmacy, and summary totals).
- **Family Member Management:** Create, edit, and safely delete family member profiles (deletion is blocked with `409 Conflict` while medicines are assigned), plus card-based inventory summaries.
- **Duplicate Medicine Detection:** Case-insensitive, whitespace-normalized detection of matching `medicineName` + `batchNumber` per user across manual entry, bulk CSV import, and backup restoration—prompting the user to cancel or proceed intentionally.
- **Bulk CSV Import:** Downloadable sample CSV template, row-by-row validation preview (required fields, dates, positive quantities, existing family members, duplicates), import summary, and downloadable rejected-rows CSV with error messages.
- **Activity History:** Chronological, newest-first audit timeline tracking `MEDICINE_ADDED`, `MEDICINE_EDITED`, `MEDICINE_DELETED`, `QUANTITY_UPDATED`, `MEDICINE_REFILLED`, `MEDICINE_ARCHIVED`, `MEDICINE_RESTORED`, `FAMILY_ADDED`, `FAMILY_DELETED`, and `BACKUP_RESTORED`, with search, type, and date filters.
- **Dashboard & Inventory Analytics:** Live KPI cards, upcoming expiry list, low-stock alerts, recent activity, and pure CSS/JS analytics visualizations (category distribution, family-wise inventory, expiry breakdown, and 6-month addition/refill trends).
- **Medicine Archive & Recovery:** Archive medicines out of active inventory and alerts while preserving historical refill and activity logs; restore anytime or permanently delete after confirmation.
- **Backup & Restore:** Export user-isolated household data (family members, medicines, refill history—never passwords or tokens) as a timestamped backup file; preview, detect duplicates, and restore transactionally in `merge` or `replace` mode with rollback on failure.
- **Printable Reports & Safe CSV Export:** View and export Inventory, Expired, Upcoming Expiry, Low-Stock, Family-Wise, and Purchase History reports as formula-injection-safe CSVs or clean print/Save-as-PDF layouts (`@media print`).

---

## Technology Stack

| Layer | Technologies Used |
| :--- | :--- |
| **Backend** | Core Java (JDK 17+), `com.sun.net.httpserver.HttpServer`, REST-style JSON/CSV APIs |
| **Collections & Time** | `PriorityQueue`, `HashMap`, `ArrayList`, `ConcurrentHashMap`, `java.time.LocalDate` |
| **Persistence** | Custom RFC-4180 CSV file handling (`CsvStore`, `CsvUtil`) |
| **Frontend** | HTML5, CSS3 (dark-mode design system with CSS variables), Vanilla JavaScript, Fetch API |
| **Deployment** | Docker (`eclipse-temurin:17-jdk-alpine` / `17-jre-alpine`), Render (Backend), Vercel (Frontend) |

---

## Architecture

MediVault follows a clean **layered architecture** separating HTTP transport, request validation, business logic, data persistence, and shared utilities:

```mermaid
flowchart TD
    A["Browser (HTML5 / CSS3 / Vanilla JS)"] -->|Fetch API HTTP/JSON & CSV| B["Java HTTP Server (com.sun.net.httpserver.HttpServer)"]
    B --> C["Controllers (Auth, Medicine, Family, Alert, Purchase, Analytics, Report, Import, Backup, Activity, AlertSettings, Health)"]
    C --> D["Services (Business Logic, PriorityQueue, Expiry & Low-Stock Calculations, Transactional Validation)"]
    D --> E["Repositories (User, Medicine, Family, Refill, Activity, AlertSettings)"]
    E --> F["CSV Storage (DATA_DIR/*.csv via CsvStore)"]
```

### Layer Responsibilities
- **Server (`server/`):** `HttpServerConfig` wires dependencies, binds `HttpServer` to `0.0.0.0:$PORT`, registers `/api/*` contexts, and attaches `StaticFileHandler` on `/` for unified local serving.
- **Controllers (`controller/`):** Authenticate requests via `AuthService`, parse JSON/query parameters, validate request shapes, and return appropriate HTTP status codes (`200`, `201`, `400`, `401`, `404`, `409`, `500`).
- **Services (`service/`):** Encapsulate domain logic—`PriorityQueue` expiry ordering, duplicate detection, bulk CSV validation, transactional backup/restore with rollback, analytics aggregation, and activity logging.
- **Repositories (`repository/`):** Maintain in-memory `HashMap` / `ArrayList` indexes backed by atomic temp-file CSV writes in `CsvStore`.
- **Models (`model/`):** Plain Java domain objects (`User`, `Session`, `Medicine`, `FamilyMember`, `RefillRecord`, `ActivityRecord`, `AlertSettings`) with safe DTO serialization (`toMap()`).
- **Utilities (`util/`):** Custom zero-dependency `JsonUtil`, `PasswordUtil` (PBKDF2), `CsvUtil` (RFC-4180 + formula-injection sanitization), `DateUtil` (`LocalDate`), `ValidationUtil`, and `HttpUtil` (CORS & responses).

---

## Core Java Concepts

MediVault is engineered to demonstrate practical Core Java fundamentals in a real full-stack system:

- **`PriorityQueue` (`MedicineService`):** Each user has a `PriorityQueue<Medicine>` ordered by `Comparator.comparing(Medicine::getExpiryDate).thenComparing(...)`. Whenever a medicine is added, edited, refilled, archived, restored, imported, or deleted, `refreshPriorityQueue(userId)` rebuilds the min-heap so earliest-expiring items are always surfaced first.
- **`HashMap` (`MedicineRepository`, `UserRepository`, `FamilyRepository`, `AlertSettingsRepository`, `AnalyticsService`):** Provides $O(1)$ lookup of medicines by ID, users by ID/email, family members by ID, and category/family aggregations.
- **`ArrayList` (`RefillRepository`, `ActivityRepository`, `ImportService`, `BackupService`):** Manages ordered lists of refill records, newest-first activity timelines, parsed CSV rows, and filtered query results.
- **`LocalDate` (`DateUtil`, `Medicine`, `AlertService`, `AnalyticsService`):** Calculates `ChronoUnit.DAYS.between(LocalDate.now(), expiryDate)` dynamically to classify `EXPIRED`, `EXPIRING_7`, `EXPIRING_30`, and `SAFE` states without storing stale status flags.
- **Object-Oriented Programming (OOP):** Encapsulated domain models with controlled getters/setters and `toPublicMap()`/`toMap()` projections, paired with single-responsibility services and controllers wired via constructor injection in `HttpServerConfig`.
- **File Handling (`CsvStore`, `CsvUtil`):** Auto-creates missing CSV files with headers, parses quoted/escaped RFC-4180 fields, and writes atomically to `.tmp` files before replacing targets (`Files.move` with `ATOMIC_MOVE` / `REPLACE_EXISTING`).
- **Exception Handling:** Maps domain exceptions cleanly to HTTP responses (`IllegalArgumentException` → `400`, `SecurityException` → `401`/`404`, `IllegalStateException` → `409`/`500`, `DuplicateMedicineException` → `409` with existing record payload).

---

## Project Structure

```text
MediVault/
├── .gitignore
├── README.md
├── backend/
│   ├── .dockerignore
│   ├── Dockerfile
│   └── src/
│       ├── main/java/com/medivault/
│       │   ├── Main.java
│       │   ├── server/
│       │   │   ├── HttpServerConfig.java
│       │   │   └── StaticFileHandler.java
│       │   ├── controller/
│       │   │   ├── ActivityController.java
│       │   │   ├── AlertController.java
│       │   │   ├── AlertSettingsController.java
│       │   │   ├── AnalyticsController.java
│       │   │   ├── AuthController.java
│       │   │   ├── BackupController.java
│       │   │   ├── FamilyController.java
│       │   │   ├── HealthController.java
│       │   │   ├── ImportController.java
│       │   │   ├── MedicineController.java
│       │   │   ├── PurchaseController.java
│       │   │   └── ReportController.java
│       │   ├── service/
│       │   │   ├── ActivityService.java
│       │   │   ├── AlertService.java
│       │   │   ├── AlertSettingsService.java
│       │   │   ├── AnalyticsService.java
│       │   │   ├── AuthService.java
│       │   │   ├── BackupService.java
│       │   │   ├── FamilyService.java
│       │   │   ├── ImportService.java
│       │   │   ├── MedicineService.java
│       │   │   ├── PurchaseService.java
│       │   │   └── ReportService.java
│       │   ├── repository/
│       │   │   ├── ActivityRepository.java
│       │   │   ├── AlertSettingsRepository.java
│       │   │   ├── CsvStore.java
│       │   │   ├── FamilyRepository.java
│       │   │   ├── MedicineRepository.java
│       │   │   ├── RefillRepository.java
│       │   │   └── UserRepository.java
│       │   ├── model/
│       │   │   ├── ActivityRecord.java
│       │   │   ├── AlertSettings.java
│       │   │   ├── FamilyMember.java
│       │   │   ├── Medicine.java
│       │   │   ├── RefillRecord.java
│       │   │   ├── Session.java
│       │   │   └── User.java
│       │   └── util/
│       │       ├── CsvUtil.java
│       │       ├── DateUtil.java
│       │       ├── HttpUtil.java
│       │       ├── JsonUtil.java
│       │       ├── PasswordUtil.java
│       │       └── ValidationUtil.java
│       └── test/java/com/medivault/
│           └── MediVaultTests.java
└── frontend/
    ├── vercel.json
    ├── index.html
    ├── login.html
    ├── register.html
    ├── dashboard.html
    ├── medicines.html
    ├── add-medicine.html
    ├── alerts.html
    ├── alert-settings.html
    ├── purchases.html
    ├── family.html
    ├── activity.html
    ├── analytics.html
    ├── reports.html
    ├── archived.html
    ├── settings.html
    ├── assets/
    │   └── logo.svg
    ├── css/
    │   └── styles.css
    └── js/
        ├── config.js
        ├── api.js
        ├── auth.js
        ├── layout.js
        ├── dashboard.js
        ├── medicines.js
        ├── add-medicine.js
        ├── alerts.js
        ├── alert-settings.js
        ├── purchases.js
        ├── family.js
        ├── activity.js
        ├── analytics.js
        ├── reports.js
        ├── archived.js
        └── settings.js
```

---

## Screenshots

> Screenshots are not yet stored in `frontend/assets/` (currently only `frontend/assets/logo.svg` is present). Add captured screenshots to `frontend/assets/screenshots/` and link them below:

| Screen | Placeholder |
| :--- | :--- |
| **Landing Page** | `<!-- Add: ![Landing Page](frontend/assets/screenshots/landing.png) -->` |
| **Login & Registration** | `<!-- Add: ![Login & Registration](frontend/assets/screenshots/auth.png) -->` |
| **Dashboard Overview** | `<!-- Add: ![Dashboard](frontend/assets/screenshots/dashboard.png) -->` |
| **Medicine Vault** | `<!-- Add: ![Medicine Vault](frontend/assets/screenshots/vault.png) -->` |
| **Add Medicine** | `<!-- Add: ![Add Medicine](frontend/assets/screenshots/add-medicine.png) -->` |
| **Expiry Alerts** | `<!-- Add: ![Expiry Alerts](frontend/assets/screenshots/alerts.png) -->` |
| **Analytics Dashboard** | `<!-- Add: ![Analytics](frontend/assets/screenshots/analytics.png) -->` |
| **Activity History** | `<!-- Add: ![Activity History](frontend/assets/screenshots/activity.png) -->` |

---

## Local Installation and Setup

### Prerequisites
- **Java JDK 17+** (`java` and `javac`)
- **Git**
- **Docker** (optional, for container builds)

### 1. Clone the Repository
```powershell
git clone https://github.com/SAIVINAY983/Medi_Vault.git
cd Medi_Vault
```

### 2. Configure Environment Variables (Optional for Local Dev)
By default, the server listens on `8080` and stores CSVs in `./data`. Override if needed:
```powershell
$env:PORT = "8080"
$env:DATA_DIR = "data"
```

### 3. Compile and Start the Java Backend
```powershell
New-Item -ItemType Directory -Force -Path backend/out | Out-Null
$files = Get-ChildItem -Path backend/src/main/java -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -d backend/out $files
java -cp backend/out com.medivault.Main
```

### 4. Open the Application
Because `HttpServerConfig` registers `StaticFileHandler` on `/`, the Java server serves both the frontend and `/api/*` endpoints from one URL:
- **App URL:** `http://localhost:8080/`
- **Health Check:** `http://localhost:8080/api/health`

*(Alternatively, you can serve `frontend/` separately with `cd frontend; python -m http.server 5500` and open `http://localhost:5500/index.html`.)*

---

## Environment Variables

| Variable | Default | Description |
| :--- | :--- | :--- |
| `PORT` | `8080` | Port the Java `HttpServer` binds to on `0.0.0.0`. |
| `DATA_DIR` | `data` | Directory path where CSV persistence files (`users.csv`, `medicines.csv`, etc.) are stored. |
| `ALLOWED_ORIGIN` | `*` (or request `Origin`) | Comma-separated allowed CORS origins for production (e.g., `https://your-app.vercel.app`). |

---

## API Documentation

### Authentication Mechanism
Protected endpoints require an `Authorization: Bearer <token>` header obtained from `POST /api/auth/register` or `POST /api/auth/login`. Sessions are stored server-side with a 7-day expiry (`Session.java`) and invalidated on `POST /api/auth/logout`.

### Endpoint Reference

| Method | Endpoint | Description | Auth |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/health` | Health check returning server status and timestamp | No |
| `POST` | `/api/auth/register` | Register a new household user and return session token | No |
| `POST` | `/api/auth/login` | Authenticate user credentials and return session token | No |
| `POST` | `/api/auth/logout` | Invalidate current bearer session token | Yes |
| `GET` | `/api/auth/me` | Get authenticated user profile | Yes |
| `GET` | `/api/dashboard` | Summary KPIs, upcoming expiry, low stock, recently added | Yes |
| `GET` | `/api/medicines` | List active medicines (`search`, `category`, `familyMemberId`, `sort`) | Yes |
| `POST` | `/api/medicines` | Create medicine (`409` on duplicate unless `allowDuplicate: true`) | Yes |
| `GET` | `/api/medicines/{id}` | Get medicine details and replenishment history | Yes |
| `PUT` | `/api/medicines/{id}` | Update medicine fields or refill stock | Yes |
| `DELETE` | `/api/medicines/{id}` | Permanently delete medicine and its refill records | Yes |
| `GET` | `/api/medicines/archived` | List archived medicines | Yes |
| `POST` | `/api/medicines/{id}/archive` | Archive a medicine (preserves history) | Yes |
| `POST` | `/api/medicines/{id}/restore` | Restore an archived medicine to active inventory | Yes |
| `GET` | `/api/medicines/import/template` | Download sample CSV import template | Yes |
| `POST` | `/api/medicines/import/preview` | Validate CSV rows, detect duplicates, generate rejected CSV | Yes |
| `POST` | `/api/medicines/import/confirm` | Import validated CSV rows into inventory | Yes |
| `GET` | `/api/family` | List household family members and assigned medicine counts | Yes |
| `POST` | `/api/family` | Add a family member | Yes |
| `PUT` | `/api/family/{id}` | Update family member details | Yes |
| `DELETE` | `/api/family/{id}` | Safely delete family member (`409` if medicines assigned) | Yes |
| `GET` | `/api/alerts/expiry` | Prioritized expiry groups (`expired`, 7d, 15d, 30d, custom, `safe`) | Yes |
| `GET` | `/api/alerts/low-stock` | List active low-stock medicines | Yes |
| `GET` | `/api/settings/alerts` | Get user's custom expiry & low-stock alert settings | Yes |
| `PUT` | `/api/settings/alerts` | Update user's custom expiry & low-stock alert settings | Yes |
| `GET` | `/api/purchases` | List purchase & refill history with totals (`medicineId`, `supplier`, `from`, `to`) | Yes |
| `POST` | `/api/purchases` | Record a purchase/refill with optional price and supplier | Yes |
| `GET` | `/api/activities` | List newest-first activity history (`search`, `type`, `from`, `to`) | Yes |
| `GET` | `/api/analytics` | Category, family, expiry, low-stock, and 6-month trend analytics | Yes |
| `GET` | `/api/reports/inventory` | Complete active inventory report (JSON) | Yes |
| `GET` | `/api/reports/expired` | Expired medicines report (JSON) | Yes |
| `GET` | `/api/reports/upcoming` | Upcoming expiry (≤ 30 days) report (JSON) | Yes |
| `GET` | `/api/reports/low-stock` | Low-stock medicines report (JSON) | Yes |
| `GET` | `/api/reports/family` | Family-wise sorted inventory report (JSON) | Yes |
| `GET` | `/api/reports/purchases` | Purchase & refill history report (JSON) | Yes |
| `GET` | `/api/reports/export?type=...` | Export report (`inventory`, `expired`, `upcoming`, `low-stock`, `family`) as CSV | Yes |
| `GET` | `/api/backup/export` | Export timestamped user backup CSV | Yes |
| `POST` | `/api/backup/preview` | Validate backup file and preview counts/duplicates | Yes |
| `POST` | `/api/backup/restore` | Transactional restore (`merge` or `replace` mode) | Yes |

---

## Testing

The Core Java integration and unit test suite lives in `backend/src/test/java/com/medivault/MediVaultTests.java`. It starts a live `HttpServerConfig` instance against a temporary directory and sends real HTTP requests via `java.net.http.HttpClient`.

### Run the Test Suite
```powershell
New-Item -ItemType Directory -Force -Path backend/out-test | Out-Null
$mainFiles = Get-ChildItem -Path backend/src/main/java -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$testFiles = Get-ChildItem -Path backend/src/test/java -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -d backend/out-test $mainFiles $testFiles
java -cp backend/out-test com.medivault.MediVaultTests
```

### Latest Verified Output
```text
ALL TESTS PASSED (92 assertions)
```

**Covered Areas:** Health check, registration & duplicate email rejection, login/logout & token invalidation, unauthenticated `401` protection, family CRUD & safe deletion, `PriorityQueue` expiry ordering & refresh, duplicate medicine detection, bulk CSV import validation & rejected CSV output, backup export/preview/rollback/restore, purchase history, custom alert settings, analytics, archive/restore/permanent delete, CSV formula-injection neutralization, cross-user data isolation, and CSV persistence across server restart.

---

## Deployment Guide

### 1. Backend Deployment — Render (Docker Web Service)
1. Push your repository to GitHub.
2. In [Render](https://render.com/), create a **New Web Service** connected to your GitHub repo.
3. Configure:
   - **Root Directory:** `backend`
   - **Runtime:** `Docker` (uses `backend/Dockerfile`)
   - **Health Check Path:** `/api/health`
4. Add Environment Variables:
   - `PORT`: `8080`
   - `DATA_DIR`: `/app/data`
   - `ALLOWED_ORIGIN`: `https://<your-vercel-domain>.vercel.app`
5. Deploy and verify `https://<your-render-service>.onrender.com/api/health` returns `200 OK`.

> **Important Render Storage Limitation:** Render's default container filesystem on the Free tier is **ephemeral**—CSV files stored in `/app/data` are reset when the service restarts, spins down, or redeploys. For durable production persistence, attach a Render Persistent Disk at `DATA_DIR` or migrate to a persistent storage backend.

### 2. Frontend Deployment — Vercel (Static Site)
1. Update the production URL in `frontend/js/config.js` with your live Render backend URL:
   ```js
   : 'https://<your-render-service>.onrender.com'
   ```
2. Commit and push the change to GitHub.
3. In [Vercel](https://vercel.com/), import your GitHub repository:
   - **Root Directory:** `frontend`
   - **Framework Preset:** `Other`
4. Deploy, then ensure `ALLOWED_ORIGIN` in Render matches your deployed Vercel URL.

---

## Security

- **Password Hashing:** Uses `PBKDF2WithHmacSHA256` with 16-byte `SecureRandom` salts, 65,536 iterations, and `MessageDigest.isEqual` constant-time verification (`PasswordUtil.java`). Plain-text passwords are never stored or returned.
- **Session Authentication:** 32-byte `SecureRandom` Base64URL tokens with 7-day expiration (`AuthService.java`).
- **User-Level Authorization & Data Isolation:** Every protected endpoint verifies the bearer token and filters/validates ownership by `userId` (`requireOwnedMedicine`, per-user `ActivityRepository`, `AlertSettingsRepository`, etc.).
- **CSV Formula Injection Protection:** `CsvUtil.sanitizeForExport()` prefixes values starting with `=`, `+`, `-`, `@`, `\t`, or `\r` (even after leading whitespace) with `'` in exported reports, rejected import CSVs, and backups.
- **Input Validation & CORS:** Validates required fields, positive/non-negative numbers, and `LocalDate` formats; restricts cross-origin requests via `ALLOWED_ORIGIN` (`HttpUtil.java`).

---

## Future Improvements

- Migrate CSV persistence to a durable relational database (e.g., PostgreSQL) for multi-instance cloud scaling.
- Add scheduled email or push notifications for expiring and low-stock medicines.
- Add barcode/QR scanning for faster medicine entry.
- Support role-based household sharing across multiple family member logins.

---

## Author & Project Information

- **Developer:** B Sai Vinay
- **Project:** MediVault – Household Medicine Expiry & Refill Tracker
- **Primary Language:** Java
- **Category:** Full Stack / Core Java
- **GitHub:** [SAIVINAY983](https://github.com/SAIVINAY983)
