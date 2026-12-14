"""
Translation Services Agency System — simple mini project.
Stack: Python + Flask + SQLite (stdlib sqlite3).

Run:
    python3 app.py
Open: http://127.0.0.1:5004
"""

from __future__ import annotations

import os
import sqlite3
from datetime import datetime
from pathlib import Path

from flask import Flask, g, jsonify, render_template, request

BASE_DIR = Path(__file__).resolve().parent
DB_PATH = Path(os.environ.get("AGENCY_DB", BASE_DIR / "agency.db"))
PORT = int(os.environ.get("PORT", "5004"))

app = Flask(__name__)


# ------------------------------------------------------------------- database

def get_db() -> sqlite3.Connection:
    if "db" not in g:
        conn = sqlite3.connect(DB_PATH)
        conn.row_factory = sqlite3.Row
        conn.execute("PRAGMA foreign_keys = ON")
        g.db = conn
    return g.db


@app.teardown_appcontext
def close_db(_exc):
    conn = g.pop("db", None)
    if conn is not None:
        conn.close()


def init_db():
    DB_PATH.parent.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(DB_PATH)
    conn.execute("PRAGMA foreign_keys = ON")
    conn.executescript((BASE_DIR / "schema.sql").read_text())
    if conn.execute("SELECT COUNT(*) FROM clients").fetchone()[0] == 0:
        seed(conn)
    conn.commit()
    conn.close()


def seed(conn: sqlite3.Connection):
    clients = [
        ("Arun Publishers", "Arun Kumar", "arun@publishers.com", "9876543210"),
        ("GreenLeaf Legal", "Meera Iyer", "meera@greenleaf.in", "9123456780"),
        ("Nova Tech Solutions", "Sanjay Patel", "sanjay@novatech.io", "9988776655"),
        ("City Hospital", "Dr. Priya", "admin@cityhospital.org", "9001122334"),
    ]
    conn.executemany("INSERT INTO clients (name, company, email, phone) VALUES (?,?,?,?)", clients)

    translators = [
        ("Divya R", "divya@lang.com", "9811111111", "English -> Tamil", 1.20),
        ("Karthik S", "karthik@lang.com", "9822222222", "English -> Hindi", 1.00),
        ("Fathima N", "fathima@lang.com", "9833333333", "Tamil -> English", 1.30),
        ("Joseph M", "joseph@lang.com", "9844444444", "English -> Malayalam", 1.10),
        ("Anita Rao", "anita@lang.com", "9855555555", "Hindi -> English", 1.15),
    ]
    conn.executemany(
        "INSERT INTO translators (name,email,phone,languages,rate_per_word) VALUES (?,?,?,?,?)",
        translators,
    )

    # (client_id, translator_id, title, source, target, words, rate, amount, status, due, notes)
    jobs = [
        (1, 1, "Children's Story Book", "English", "Tamil", 4500, 1.20, 5400.00, "DELIVERED", "2026-04-20",
         "Keep simple language for kids."),
        (2, 3, "Court Affidavit", "Tamil", "English", 1200, 1.30, 1560.00, "COMPLETED", "2026-05-02",
         "Certified translation needed."),
        (3, 2, "Product User Manual", "English", "Hindi", 8000, 1.00, 8000.00, "IN_PROGRESS", "2026-06-10",
         "Technical terms glossary provided."),
        (4, 1, "Patient Consent Forms", "English", "Tamil", 2000, 1.20, 2400.00, "PENDING", "2026-06-18",
         "5 forms, same template."),
        (1, 5, "Author Bio & Blurb", "Hindi", "English", 600, 1.15, 690.00, "DELIVERED", "2026-04-28",
         ""),
        (3, 4, "Mobile App UI Strings", "English", "Malayalam", 1500, 1.10, 1650.00, "PENDING", "2026-06-25",
         "JSON file, keep placeholders."),
    ]
    conn.executemany(
        """INSERT INTO jobs
           (client_id,translator_id,title,source_lang,target_lang,word_count,rate_per_word,amount,status,due_date,notes)
           VALUES (?,?,?,?,?,?,?,?,?,?,?)""",
        jobs,
    )


# ------------------------------------------------------------------- helpers

def row(r):
    return {k: r[k] for k in r.keys()} if r else None


def rows(rs):
    return [row(r) for r in rs]


def compute_amount(word_count, rate_per_word) -> float:
    return round(float(word_count) * float(rate_per_word), 2)


def parse_positive_number(value, name: str, allow_zero: bool = False) -> float:
    try:
        n = float(value)
    except (TypeError, ValueError):
        raise ValueError(f"{name} must be a number")
    if allow_zero:
        if n < 0:
            raise ValueError(f"{name} cannot be negative")
    else:
        if n <= 0:
            raise ValueError(f"{name} must be greater than 0")
    return n


VALID_STATUS = {"PENDING", "IN_PROGRESS", "COMPLETED", "DELIVERED"}


# ---------------------------------------------------------------------- page

@app.get("/")
def index():
    return render_template("index.html")


# ---------------------------------------------------------------------- API

@app.get("/api/stats")
def api_stats():
    db = get_db()
    s = db.execute(
        """
        SELECT
            COUNT(*) AS total,
            SUM(CASE WHEN status='PENDING' THEN 1 ELSE 0 END) AS pending,
            SUM(CASE WHEN status='IN_PROGRESS' THEN 1 ELSE 0 END) AS in_progress,
            SUM(CASE WHEN status='COMPLETED' THEN 1 ELSE 0 END) AS completed,
            SUM(CASE WHEN status='DELIVERED' THEN 1 ELSE 0 END) AS delivered,
            COALESCE(SUM(amount), 0) AS total_value,
            COALESCE(SUM(CASE WHEN status IN ('COMPLETED','DELIVERED') THEN amount ELSE 0 END), 0) AS earned_value
        FROM jobs
        """
    ).fetchone()
    clients = db.execute("SELECT COUNT(*) AS n FROM clients").fetchone()["n"]
    translators = db.execute("SELECT COUNT(*) AS n FROM translators").fetchone()["n"]
    return jsonify({
        "total": s["total"],
        "pending": s["pending"],
        "inProgress": s["in_progress"],
        "completed": s["completed"],
        "delivered": s["delivered"],
        "totalValue": float(s["total_value"]),
        "earnedValue": float(s["earned_value"]),
        "clients": clients,
        "translators": translators,
    })


# ---- clients

@app.get("/api/clients")
def api_clients():
    db = get_db()
    rs = db.execute(
        """
        SELECT c.*, COUNT(j.id) AS job_count,
               COALESCE(SUM(j.amount), 0) AS total_amount
        FROM clients c
        LEFT JOIN jobs j ON j.client_id = c.id
        GROUP BY c.id
        ORDER BY c.id DESC
        """
    ).fetchall()
    return jsonify(rows(rs))


@app.post("/api/clients")
def api_create_client():
    data = request.get_json(silent=True) or {}
    name = (data.get("name") or "").strip()
    if not name:
        return jsonify({"error": "Client name is required"}), 400
    company = (data.get("company") or "").strip()
    email = (data.get("email") or "").strip()
    phone = (data.get("phone") or "").strip()
    db = get_db()
    cur = db.execute(
        "INSERT INTO clients (name,company,email,phone) VALUES (?,?,?,?)",
        (name, company, email, phone),
    )
    db.commit()
    r = db.execute("SELECT * FROM clients WHERE id=?", (cur.lastrowid,)).fetchone()
    return jsonify(row(r)), 201


@app.delete("/api/clients/<int:cid>")
def api_delete_client(cid: int):
    db = get_db()
    used = db.execute("SELECT COUNT(*) FROM jobs WHERE client_id=?", (cid,)).fetchone()[0]
    if used:
        return jsonify({"error": "Cannot delete client with existing jobs"}), 400
    cur = db.execute("DELETE FROM clients WHERE id=?", (cid,))
    db.commit()
    if cur.rowcount == 0:
        return jsonify({"error": "Client not found"}), 404
    return jsonify({"ok": True})


# ---- translators

@app.get("/api/translators")
def api_translators():
    db = get_db()
    rs = db.execute(
        """
        SELECT t.*, COUNT(j.id) AS job_count
        FROM translators t
        LEFT JOIN jobs j ON j.translator_id = t.id
        GROUP BY t.id
        ORDER BY t.id DESC
        """
    ).fetchall()
    return jsonify(rows(rs))


@app.post("/api/translators")
def api_create_translator():
    data = request.get_json(silent=True) or {}
    name = (data.get("name") or "").strip()
    languages = (data.get("languages") or "").strip()
    if not name:
        return jsonify({"error": "Translator name is required"}), 400
    if not languages:
        return jsonify({"error": "Languages are required (e.g. English -> Tamil)"}), 400
    try:
        rate = parse_positive_number(data.get("rate_per_word") or 0, "Rate per word", allow_zero=True)
    except ValueError as e:
        return jsonify({"error": str(e)}), 400
    email = (data.get("email") or "").strip()
    phone = (data.get("phone") or "").strip()
    db = get_db()
    cur = db.execute(
        "INSERT INTO translators (name,email,phone,languages,rate_per_word) VALUES (?,?,?,?,?)",
        (name, email, phone, languages, rate),
    )
    db.commit()
    r = db.execute("SELECT * FROM translators WHERE id=?", (cur.lastrowid,)).fetchone()
    return jsonify(row(r)), 201


@app.delete("/api/translators/<int:tid>")
def api_delete_translator(tid: int):
    db = get_db()
    used = db.execute("SELECT COUNT(*) FROM jobs WHERE translator_id=?", (tid,)).fetchone()[0]
    if used:
        return jsonify({"error": "Cannot delete translator assigned to jobs"}), 400
    cur = db.execute("DELETE FROM translators WHERE id=?", (tid,))
    db.commit()
    if cur.rowcount == 0:
        return jsonify({"error": "Translator not found"}), 404
    return jsonify({"ok": True})


# ---- jobs

JOB_SELECT = """
    SELECT j.*,
           c.name AS client_name, c.company AS client_company,
           t.name AS translator_name, t.languages AS translator_languages
    FROM jobs j
    JOIN clients c ON c.id = j.client_id
    LEFT JOIN translators t ON t.id = j.translator_id
"""


@app.get("/api/jobs")
def api_jobs():
    status = (request.args.get("status") or "").strip().upper()
    db = get_db()
    sql = JOB_SELECT
    params: list = []
    if status:
        sql += " WHERE j.status = ?"
        params.append(status)
    sql += " ORDER BY j.id DESC"
    return jsonify(rows(db.execute(sql, params).fetchall()))


@app.get("/api/jobs/<int:jid>")
def api_job_detail(jid: int):
    db = get_db()
    r = db.execute(JOB_SELECT + " WHERE j.id = ?", (jid,)).fetchone()
    if not r:
        return jsonify({"error": "Job not found"}), 404
    return jsonify(row(r))


def _validate_job(data: dict) -> dict:
    title = (data.get("title") or "").strip()
    source = (data.get("source_lang") or "").strip()
    target = (data.get("target_lang") or "").strip()
    if not title:
        raise ValueError("Job title is required")
    if not source or not target:
        raise ValueError("Source and target languages are required")

    try:
        client_id = int(data.get("client_id"))
    except (TypeError, ValueError):
        raise ValueError("Client is required")
    translator_id = data.get("translator_id")
    if translator_id in ("", None, 0, "0"):
        translator_id = None
    else:
        try:
            translator_id = int(translator_id)
        except (TypeError, ValueError):
            raise ValueError("Invalid translator")

    try:
        word_count = int(float(data.get("word_count") or 0))
    except (TypeError, ValueError):
        raise ValueError("Word count must be a number")
    if word_count < 0:
        raise ValueError("Word count cannot be negative")

    try:
        rate = float(data.get("rate_per_word") or 0)
    except (TypeError, ValueError):
        raise ValueError("Rate must be a number")
    if rate < 0:
        raise ValueError("Rate cannot be negative")

    status = (data.get("status") or "PENDING").strip().upper()
    if status not in VALID_STATUS:
        raise ValueError("Invalid status")

    due_date = (data.get("due_date") or "").strip() or None
    notes = (data.get("notes") or "").strip()
    amount = compute_amount(word_count, rate)

    return {
        "client_id": client_id,
        "translator_id": translator_id,
        "title": title,
        "source_lang": source,
        "target_lang": target,
        "word_count": word_count,
        "rate_per_word": rate,
        "amount": amount,
        "status": status,
        "due_date": due_date,
        "notes": notes,
    }


@app.post("/api/jobs")
def api_create_job():
    data = request.get_json(silent=True) or {}
    try:
        p = _validate_job(data)
    except ValueError as e:
        return jsonify({"error": str(e)}), 400

    db = get_db()
    if not db.execute("SELECT 1 FROM clients WHERE id=?", (p["client_id"],)).fetchone():
        return jsonify({"error": "Selected client not found"}), 400
    if p["translator_id"] and not db.execute("SELECT 1 FROM translators WHERE id=?", (p["translator_id"],)).fetchone():
        return jsonify({"error": "Selected translator not found"}), 400

    cur = db.execute(
        """INSERT INTO jobs
           (client_id,translator_id,title,source_lang,target_lang,word_count,rate_per_word,amount,status,due_date,notes)
           VALUES (:client_id,:translator_id,:title,:source_lang,:target_lang,:word_count,:rate_per_word,:amount,:status,:due_date,:notes)""",
        p,
    )
    db.commit()
    r = db.execute(JOB_SELECT + " WHERE j.id = ?", (cur.lastrowid,)).fetchone()
    return jsonify(row(r)), 201


@app.put("/api/jobs/<int:jid>")
def api_update_job(jid: int):
    data = request.get_json(silent=True) or {}
    try:
        p = _validate_job(data)
    except ValueError as e:
        return jsonify({"error": str(e)}), 400
    p["id"] = jid
    db = get_db()
    exists = db.execute("SELECT 1 FROM jobs WHERE id=?", (jid,)).fetchone()
    if not exists:
        return jsonify({"error": "Job not found"}), 404
    if not db.execute("SELECT 1 FROM clients WHERE id=?", (p["client_id"],)).fetchone():
        return jsonify({"error": "Selected client not found"}), 400
    if p["translator_id"] and not db.execute("SELECT 1 FROM translators WHERE id=?", (p["translator_id"],)).fetchone():
        return jsonify({"error": "Selected translator not found"}), 400
    db.execute(
        """UPDATE jobs SET
           client_id=:client_id, translator_id=:translator_id, title=:title, source_lang=:source_lang,
           target_lang=:target_lang, word_count=:word_count, rate_per_word=:rate_per_word, amount=:amount,
           status=:status, due_date=:due_date, notes=:notes
           WHERE id=:id""",
        p,
    )
    db.commit()
    r = db.execute(JOB_SELECT + " WHERE j.id = ?", (jid,)).fetchone()
    return jsonify(row(r))


@app.patch("/api/jobs/<int:jid>/status")
def api_update_job_status(jid: int):
    data = request.get_json(silent=True) or {}
    status = (data.get("status") or "").strip().upper()
    if status not in VALID_STATUS:
        return jsonify({"error": "Invalid status"}), 400
    db = get_db()
    cur = db.execute("UPDATE jobs SET status=? WHERE id=?", (status, jid))
    db.commit()
    if cur.rowcount == 0:
        return jsonify({"error": "Job not found"}), 404
    r = db.execute(JOB_SELECT + " WHERE j.id = ?", (jid,)).fetchone()
    return jsonify(row(r))


@app.delete("/api/jobs/<int:jid>")
def api_delete_job(jid: int):
    db = get_db()
    cur = db.execute("DELETE FROM jobs WHERE id=?", (jid,))
    db.commit()
    if cur.rowcount == 0:
        return jsonify({"error": "Job not found"}), 404
    return jsonify({"ok": True})


# --------------------------------------------------------------------- main

if __name__ == "__main__":
    init_db()
    print(f"Translation Agency running at http://127.0.0.1:{PORT}")
    print(f"Database: {DB_PATH}")
    app.run(host="127.0.0.1", port=PORT, debug=False)
