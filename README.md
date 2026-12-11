# MediVault — Household Medicine Expiry & Refill Tracker

MediVault is a full-stack web application built with a **Core Java (`com.sun.net.httpserver.HttpServer`) REST backend** and a **responsive HTML5 / CSS3 / Vanilla JavaScript frontend**. It helps households organize medicine records by family member, prioritize upcoming expirations using a Java `PriorityQueue`, track low-stock thresholds and refill history, and export formula-injection-safe CSV reports.

> **Disclaimer:** MediVault is strictly an inventory management application. It does not provide medical diagnoses, dosage recommendations, or medicine substitutions.

---

## Core Java & Architecture Highlights

- **Built-in HTTP Server:** `com.sun.net.httpserver.HttpServer` bound to `0.0.0.0:$PORT` with a thread pool executor.
- **Layered Architecture:** `server` -> `controller` -> `service` -> `repository` -> `model` + `util`.
- **Java Collections Framework:**
  - `PriorityQueue<Medicine>`: Min-heap ordered by `expiryDate` (refreshed whenever records are added, edited, or deleted).
  - `HashMap<String, Medicine>`: $O(1)$ lookup by ID and per-user indexing.
  - `ArrayList`: Ordered inventory lists, family records, and replenishment logs.
- **`java.time.LocalDate`:** Dynamic expiry classification (`EXPIRED`, `EXPIRING_7`, `EXPIRING_30`, `SAFE`).
- **CSV Persistence:** Atomic temp-file writes (`CsvStore`), RFC-4180 quoted CSV parsing, and spreadsheet formula-injection sanitization (`=`, `+`, `-`, `@`, `\t`, `\r`) on exports.
- **Security:** Salted `PBKDF2WithHmacSHA256` password hashing, `SecureRandom` session tokens, strict per-user authorization, and configurable CORS.

---

## Project Structure

```text
MediVault/
├── .gitignore
├── README.md
├── backend/
│   ├── Dockerfile
│   ├── .dockerignore
│   └── src/
│       ├── main/java/com/medivault/
│       │   ├── Main.java
│       │   ├── server/HttpServerConfig.java
│       │   ├── controller/   (Auth, Medicine, Family, Alert, Report, Health)
│       │   ├── service/      (Auth, Medicine, Family, Alert, Report)
│       │   ├── model/        (User, Session, Medicine, FamilyMember, RefillRecord)
│       │   ├── repository/   (CsvStore, User, Medicine, Family, Refill)
│       │   └── util/         (JsonUtil, PasswordUtil, CsvUtil, DateUtil, HttpUtil, ValidationUtil)
│       └── test/java/com/medivault/MediVaultTests.java
└── frontend/
    ├── vercel.json
    ├── index.html, login.html, register.html
    ├── dashboard.html, medicines.html, add-medicine.html
    ├── alerts.html, family.html, reports.html, settings.html
    ├── css/styles.css
    ├── js/config.js, api.js, auth.js, layout.js, ...
    └── assets/logo.svg
```

---

## Local Setup & Running

### Prerequisites
- Java 17+ (`java` and `javac`)
- Any static file server (e.g., Python `http.server` or VS Code Live Server) for the frontend

### 1. Start the Java Backend

```powershell
# Compile
New-Item -ItemType Directory -Force -Path backend/out | Out-Null
$files = Get-ChildItem -Path backend/src/main/java -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -d backend/out $files

# Run (defaults to PORT=8080 and DATA_DIR=data)
java -cp backend/out com.medivault.Main
```

Verify health endpoint: `http://localhost:8080/api/health`

### 2. Start the Frontend

```powershell
cd frontend
python -m http.server 5500
```

Open `http://localhost:5500/index.html` in your browser. `frontend/js/config.js` automatically points to `http://localhost:8080` when running on `localhost`.

### 3. Run the Automated Test Suite

```powershell
New-Item -ItemType Directory -Force -Path backend/out-test | Out-Null
$mainFiles = Get-ChildItem -Path backend/src/main/java -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$testFiles = Get-ChildItem -Path backend/src/test/java -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -d backend/out-test $mainFiles $testFiles
java -cp backend/out-test com.medivault.MediVaultTests
```

---

## REST API Endpoints

| Group | Endpoints |
| :--- | :--- |
| **Health** | `GET /api/health` |
| **Auth** | `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/me` |
| **Dashboard** | `GET /api/dashboard` |
| **Medicines** | `GET /api/medicines`, `POST /api/medicines` (supports `allowDuplicate`), `GET /api/medicines/{id}`, `PUT /api/medicines/{id}`, `DELETE /api/medicines/{id}`, `GET /api/medicines/archived`, `POST /api/medicines/{id}/archive`, `POST /api/medicines/{id}/restore` |
| **Bulk Import** | `GET /api/medicines/import/template`, `POST /api/medicines/import/preview`, `POST /api/medicines/import/confirm` |
| **Purchase History** | `GET /api/purchases`, `POST /api/purchases` |
| **Family** | `GET /api/family`, `POST /api/family`, `PUT /api/family/{id}`, `DELETE /api/family/{id}` |
| **Activity History** | `GET /api/activities?search=&type=&from=&to=` |
| **Analytics** | `GET /api/analytics` |
| **Alert Settings** | `GET /api/settings/alerts`, `PUT /api/settings/alerts` |
| **Backup & Restore** | `GET /api/backup/export`, `POST /api/backup/preview`, `POST /api/backup/restore` |
| **Alerts** | `GET /api/alerts/expiry`, `GET /api/alerts/low-stock` |
| **Reports** | `GET /api/reports/inventory`, `GET /api/reports/expired`, `GET /api/reports/upcoming`, `GET /api/reports/low-stock`, `GET /api/reports/family`, `GET /api/reports/purchases`, `GET /api/reports/export?type=...` |

---

## Deployment Guide (Render + Vercel)

### 1. Deploy Backend to Render (Docker Web Service)
1. Push this repository to GitHub.
2. On [Render](https://render.com/), create a **New Web Service** connected to your GitHub repo.
3. Configure:
   - **Root Directory:** `backend`
   - **Environment / Runtime:** `Docker`
   - **Health Check Path:** `/api/health`
4. Set **Environment Variables**:
   - `PORT`: `8080` (Render also injects `PORT` automatically)
   - `DATA_DIR`: `/app/data` (or mount a persistent disk path if using Render Persistent Disks)
   - `ALLOWED_ORIGIN`: `https://your-vercel-app.vercel.app` (once your Vercel URL is created)
5. Deploy and copy your Render backend URL (e.g. `https://medivault-api.onrender.com`).

> **Important Render Storage Limitation:** Render's default container filesystem on the Free tier is **ephemeral**—CSV files stored in `/app/data` will be reset when the service restarts or redeploys. Reliable permanent storage requires attaching a persistent disk or using a durable storage solution.

### 2. Deploy Frontend to Vercel (Static Site)
1. Update `frontend/js/config.js` with your live Render backend URL:
   ```js
   : 'https://YOUR-RENDER-BACKEND.onrender.com'
   ```
   Commit and push to GitHub.
2. On [Vercel](https://vercel.com/), import your GitHub repo:
   - **Root Directory:** `frontend`
   - **Framework Preset:** `Other`
3. Deploy, then update `ALLOWED_ORIGIN` in Render to match your Vercel production domain.
