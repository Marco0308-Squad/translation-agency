# Lingua — Translation Services Agency System (JDBC + MySQL + Web App)

Simple mini project for a small translation agency to manage **clients**,
**translators**, and **translation jobs** from request to delivery.

Backend is plain **Java + JDBC** (no Spring) with a small REST API, and a lightweight web dashboard.

![screenshot](screenshot.png)

## Features

- **Dashboard** — total jobs, in-progress, delivered, earned revenue vs total value
- **Jobs** — create / edit / delete jobs, filter by status
  - fields: client, translator, title, source/target language, word count, rate/word, amount, due date, status, notes
  - amount is auto-calculated (`word_count × rate_per_word`)
  - status flow: `PENDING → IN_PROGRESS → COMPLETED → DELIVERED`
- **Clients** — add/list/delete clients (with job count; can't delete if has jobs)
- **Translators** — add/list/delete translators (languages + rate/word; can't delete if assigned)

## Tech stack

| Layer | Tech |
|---|---|
| Language | Java 17+ |
| Database | MySQL 8.4 |
| DB access | JDBC (`mysql-connector-j`) |
| API | JDK `com.sun.net.httpserver` (no framework) |
| JSON | Gson |
| Frontend | HTML + CSS + vanilla JS (served by the Java app) |
| Build | Maven |

## Project structure

```text
translation-agency/
├── pom.xml
├── README.md
└── src/main/
    ├── java/com/agency/
    │   ├── App.java
    │   ├── db/DB.java            # JDBC connection + schema bootstrap/seed
    │   ├── model/                # Client, Translator, Job
    │   ├── dao/                  # JDBC CRUD
    │   └── web/ApiServer.java    # REST API + static file server
    └── resources/
        ├── schema.sql
        ├── seed.sql
        └── static/ (index.html, style.css, app.js)
```

## Database schema (MySQL)

```sql
clients(id, name, company, email, phone, created_at)
translators(id, name, email, phone, languages, rate_per_word, created_at)
jobs(id, client_id FK, translator_id FK NULL, title, source_lang, target_lang,
     word_count, rate_per_word, amount, status, due_date, notes, created_at)
```

- `jobs.client_id` → `clients.id` (required)
- `jobs.translator_id` → `translators.id` (optional, can be unassigned)

## How to run

### 1) Start MySQL (Docker)

```bash
docker run -d --name agency-mysql \
  -e MYSQL_ROOT_PASSWORD=root \
  -e MYSQL_DATABASE=translation_agency_db \
  -p 3307:3306 mysql:8.4
```

> Uses host port **3307**. You can reuse an existing MySQL and just create the DB.

### 2) Build and run

```bash
mvn -q -DskipTests package
mvn -q exec:java
# open http://127.0.0.1:5004
```

On first run the app creates tables and inserts demo data automatically.

### Configuration (env vars)

| Var | Default | Meaning |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3307/translation_agency_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` | JDBC URL |
| `DB_USER` | `root` | DB user |
| `DB_PASS` | `root` | DB password |
| `PORT` | `5004` | Web server port |

## REST API

- `GET  /api/stats`
- `GET/POST /api/clients`, `DELETE /api/clients/{id}`
- `GET/POST /api/translators`, `DELETE /api/translators/{id}`
- `GET/POST /api/jobs?status=`, `GET/PUT/DELETE /api/jobs/{id}`
- `PATCH /api/jobs/{id}/status`

## Notes

- Mini project: no login, single-user.
- Amount is computed on the server from word count × rate.
- JDBC is explicit (PreparedStatement + ResultSet) so it's easy to explain in viva.
- To reset demo data: drop/recreate `translation_agency_db` and restart the app.
