# Lingua — Translation Services Agency System (Mini Project)

A simple web app for a small translation agency to manage **clients**,
**translators**, and **translation jobs** (documents) from request to delivery.

![screenshot](screenshot.png)

## Features

- **Dashboard** — total jobs, in-progress, delivered, earned revenue vs total value
- **Jobs** — create / edit / delete jobs, filter by status
  - fields: client, translator, title, source/target language, word count, rate/word, amount, due date, status, notes
  - amount is auto-calculated (`word_count × rate_per_word`)
  - status flow: `PENDING → IN_PROGRESS → COMPLETED → DELIVERED`
- **Clients** — add/list/delete clients (with job count)
- **Translators** — add/list/delete translators (languages + rate/word)
- **Safety** — cannot delete a client/translator that is assigned to jobs

## Tech stack

| Layer | Tech |
|---|---|
| Backend | Python 3 + Flask |
| Database | SQLite (`sqlite3` stdlib, no ORM) |
| Frontend | HTML + CSS + vanilla JS (served by Flask) |

No external DB server needed — data is stored in a single `agency.db` file.

## Project structure

```text
translation-agency/
├── app.py            # Flask app + REST API + SQLite access
├── schema.sql        # tables (clients, translators, jobs)
├── requirements.txt
├── README.md
├── templates/
│   └── index.html
└── static/
    ├── style.css
    └── app.js
```

## Database schema

```sql
clients(id, name, company, email, phone, created_at)
translators(id, name, email, phone, languages, rate_per_word, created_at)
jobs(id, client_id FK, translator_id FK, title, source_lang, target_lang,
     word_count, rate_per_word, amount, status, due_date, notes, created_at)
```

- `jobs.client_id` → `clients.id` (required)
- `jobs.translator_id` → `translators.id` (optional, can be unassigned)

## How to run

```bash
cd translation-agency
pip install -r requirements.txt
python3 app.py
# open http://127.0.0.1:5004
```

On first run it creates `agency.db` with sample clients, translators, and jobs.

### Configuration (env vars)

| Var | Default | Meaning |
|---|---|---|
| `PORT` | `5004` | Web server port |
| `AGENCY_DB` | `./agency.db` | SQLite database file path |

## REST API

- `GET  /api/stats`
- `GET/POST /api/clients`, `DELETE /api/clients/<id>`
- `GET/POST /api/translators`, `DELETE /api/translators/<id>`
- `GET/POST /api/jobs?status=`, `GET/PUT/DELETE /api/jobs/<id>`
- `PATCH /api/jobs/<id>/status`

## Notes

- Mini project: no login, single-user, local SQLite file.
- Amount is computed on the server from word count × rate.
- To reset demo data: delete `agency.db` and restart the app.
