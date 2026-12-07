"""Spec 019 T-02: prueba el SQL de la migración (papelera, tramos y enlace del tramo nuevo) sobre una COPIA de la base.

Uso: python -I migration_sql_test.py <carpeta_con_copia_de_la_base> <carpeta_de_trabajo> [DatabaseMigrations.kt]

- La carpeta de la copia (tabata_trainer_db + -wal + -shm) no se toca: se copia entera a la de trabajo.
- Si se pasa DatabaseMigrations.kt y ya tiene MIGRATION_13_14_STATEMENTS, se prueban esas sentencias; si no, las del
  plan §2. Comprueba: no se pierde ni cambia ningún dato, columnas nuevas con su tipo y valor por defecto, las 8
  consultas de Historial/Inicio/estadísticas dan lo mismo que antes, y la papelera y el tramo oculto se comportan
  como dice el plan.
"""
import hashlib
import os
import re
import shutil
import sqlite3
import sys

PLAN_STATEMENTS = [
    "ALTER TABLE workout_sessions ADD COLUMN deletedAt INTEGER",
    "ALTER TABLE gps_points ADD COLUMN segment INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE workout_sessions ADD COLUMN continuesSessionId TEXT",
]
VISIBLE = "deletedAt IS NULL AND continuesSessionId IS NULL"

# Las 8 consultas de SessionDao (plan §0) tal como están hoy y con el filtro doble (plan §2). Parámetros fijos.
QUERIES = {
    "getAllSessions": ("SELECT * FROM workout_sessions {w} ORDER BY startTime DESC", ()),
    "getRecentSessions": ("SELECT * FROM workout_sessions {w} ORDER BY startTime DESC LIMIT 10", ()),
    "getCompletedSessions": ("SELECT * FROM workout_sessions WHERE isCompleted = 1 {a} ORDER BY startTime DESC", ()),
    "getAverageHeartRateAllTime": ("SELECT AVG(avgHeartRate) FROM workout_sessions WHERE avgHeartRate IS NOT NULL {a}", ()),
    "getMaxHeartRateEver": ("SELECT MAX(maxHeartRate) FROM workout_sessions {w}", ()),
    "getCompletedSessionsCount": ("SELECT COUNT(*) FROM workout_sessions WHERE isCompleted = 1 {a}", ()),
    "getSessionsCountForDay": ("SELECT COUNT(*) FROM workout_sessions WHERE startTime >= ? AND startTime < ? {a}",
                               (1796598000000, 1796684400000)),   # 2026-12-07 00:00 → 2026-12-08 00:00 (UTC+1)
    "getHighestRecordedHeartRate": (
        "SELECT bpm, startTimeMs FROM (SELECT MAX(COALESCE(maxHeartRate, 0), COALESCE(maxHeartRate2, 0)) AS bpm, "
        "startTime AS startTimeMs FROM workout_sessions {w}) WHERE bpm > 0 AND bpm <= 230 "
        "ORDER BY bpm DESC, startTimeMs DESC LIMIT 1", ()),
}


OLD_SESSION_COLS = []   # columnas de workout_sessions antes de migrar: `SELECT *` traería también las nuevas


def q(name, filtered):
    sql, args = QUERIES[name]
    sql = sql.replace("SELECT * ", "SELECT " + ",".join(OLD_SESSION_COLS) + " ")
    return sql.format(w=f"WHERE {VISIBLE}" if filtered else "", a=f"AND {VISIBLE}" if filtered else ""), args


def statements_from_kt(path):
    if not path:
        return None
    text = open(path, encoding="utf-8").read()
    m = re.search(r"MIGRATION_13_14_STATEMENTS\s*=\s*listOf\((.*?)\n\s*\)", text, re.S)
    return re.findall(r'"([^"]+)"', m.group(1)) if m else None


src_dir, work_dir = sys.argv[1:3]
kt = sys.argv[3] if len(sys.argv) > 3 else None
stmts = statements_from_kt(kt) or PLAN_STATEMENTS
print("sentencias:", "DatabaseMigrations.kt" if statements_from_kt(kt) else "plan §2")
for s in stmts:
    print("   ", s)

if os.path.exists(work_dir):
    shutil.rmtree(work_dir)
shutil.copytree(src_dir, work_dir)
db = os.path.join(work_dir, "tabata_trainer_db")
c = sqlite3.connect(db, isolation_level=None)   # transacciones explícitas, como Room

ok = True


def check(name, cond, extra=""):
    global ok
    ok &= bool(cond)
    print(("OK  " if cond else "MAL ") + name, extra)


def tables():
    return [r[0] for r in c.execute("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' "
                                    "AND name NOT IN ('android_metadata','room_master_table') ORDER BY name")]


def columns(t):
    return [r[1] for r in c.execute(f"PRAGMA table_info({t})")]


def fingerprint(cols_by_table):
    """Recuento y huella de cada tabla, solo con las columnas de antes (orden fijo por todas las columnas)."""
    out = {}
    for t, cols in cols_by_table.items():
        sel = ",".join(cols)
        h = hashlib.sha256()
        n = 0
        for row in c.execute(f"SELECT {sel} FROM {t} ORDER BY {sel}"):
            h.update(repr(row).encode())
            n += 1
        out[t] = (n, h.hexdigest()[:16])
    return out


version = c.execute("PRAGMA user_version").fetchone()[0]
check("versión de la copia = 13", version == 13, f"(es {version})")
check("integrity_check antes", c.execute("PRAGMA integrity_check").fetchone()[0] == "ok")
cols_before = {t: columns(t) for t in tables()}
OLD_SESSION_COLS.extend(cols_before["workout_sessions"])
fp_before = fingerprint(cols_before)
for t, (n, _) in fp_before.items():
    print(f"     {t}: {n} filas")
queries_before = {k: c.execute(*q(k, False)).fetchall() for k in QUERIES}

# --- La migración, en una transacción como Room (que además pone user_version) ---
c.execute("BEGIN")
for s in stmts:
    c.execute(s)
c.execute("PRAGMA user_version = 14")
c.execute("COMMIT")

check("versión después = 14", c.execute("PRAGMA user_version").fetchone()[0] == 14)
check("integrity_check después", c.execute("PRAGMA integrity_check").fetchone()[0] == "ok")
check("mismas tablas", set(tables()) == set(cols_before))
check("ningún dato cambiado (recuento y huella)", fingerprint(cols_before) == fp_before)


def col_info(t, name):
    for cid, n, typ, notnull, default, pk in c.execute(f"PRAGMA table_info({t})"):
        if n == name:
            return typ, notnull, default
    return None


check("workout_sessions.deletedAt INTEGER, nullable",
      col_info("workout_sessions", "deletedAt") == ("INTEGER", 0, None), col_info("workout_sessions", "deletedAt"))
check("workout_sessions.continuesSessionId TEXT, nullable",
      col_info("workout_sessions", "continuesSessionId") == ("TEXT", 0, None),
      col_info("workout_sessions", "continuesSessionId"))
check("gps_points.segment INTEGER NOT NULL DEFAULT 0",
      col_info("gps_points", "segment") == ("INTEGER", 1, "0"), col_info("gps_points", "segment"))
n_sess = fp_before["workout_sessions"][0]
check("todas las sesiones con deletedAt y continuesSessionId a null",
      c.execute("SELECT COUNT(*) FROM workout_sessions WHERE deletedAt IS NULL AND continuesSessionId IS NULL")
      .fetchone()[0] == n_sess)
check("todos los puntos GPS con segment = 0",
      c.execute("SELECT COUNT(*) FROM gps_points WHERE segment <> 0").fetchone()[0] == 0)

for k in QUERIES:
    check(f"{k}: con el filtro da lo mismo que antes", c.execute(*q(k, True)).fetchall() == queries_before[k])

# --- Papelera y tramo oculto (plan §2): sobre la copia, dentro de una transacción que se deshace ---
c.execute("BEGIN")
latest = c.execute(f"SELECT id FROM workout_sessions WHERE {VISIBLE} ORDER BY startTime DESC LIMIT 1").fetchone()[0]
n_vis = len(queries_before["getAllSessions"])

c.execute("UPDATE workout_sessions SET deletedAt = ?, continuesSessionId = NULL WHERE id = ?", (1, latest))  # moveToTrash
vis = [r[0] for r in c.execute(*q("getAllSessions", True))]
trash = [r[0] for r in c.execute("SELECT id FROM workout_sessions WHERE deletedAt IS NOT NULL")]               # getTrash
check("a la papelera: sale del Historial", latest not in vis and len(vis) == n_vis - 1)
check("a la papelera: está en la Papelera", trash == [latest])
c.execute("UPDATE workout_sessions SET deletedAt = NULL WHERE id = ?", (latest,))                              # restore
check("recuperar: vuelve al Historial", len(c.execute(*q("getAllSessions", True)).fetchall()) == n_vis)

# Tramo nuevo de «Seguir esta salida»: alta con el enlace (plan §5), más reciente y con pulso alto
c.execute("INSERT INTO workout_sessions (id, startTime, warmupSeconds, workSeconds, restSeconds, totalRounds, "
          "completedRounds, maxHeartRate, totalTimeSeconds, workTimeSeconds, restTimeSeconds, warmupTimeSeconds, "
          "rating, isCompleted, gpsEnabled, activityType, continuesSessionId) "
          "VALUES ('tramo-prueba', 1999999999999, 0, 0, 0, 0, 0, 229, 0, 0, 0, 0, 0, 1, 1, 'FREE_RIDE', ?)", (latest,))
check("tramo a medias: no sale en ninguna de las 8 consultas",
      all(c.execute(*q(k, True)).fetchall() == queries_before[k] for k in QUERIES))
check("tramo a medias: no sale en la Papelera",
      c.execute("SELECT COUNT(*) FROM workout_sessions WHERE deletedAt IS NOT NULL").fetchone()[0] == 0)
check("la última ruta visible sigue siendo la original",
      c.execute(f"SELECT id FROM workout_sessions WHERE {VISIBLE} ORDER BY startTime DESC LIMIT 1").fetchone()[0] == latest)
c.execute("UPDATE workout_sessions SET deletedAt = ?, continuesSessionId = NULL WHERE id = 'tramo-prueba'", (2,))
check("tramo a la papelera (No / Descartar): sale en la Papelera, no en el Historial",
      [r[0] for r in c.execute("SELECT id FROM workout_sessions WHERE deletedAt IS NOT NULL")] == ['tramo-prueba']
      and len(c.execute(*q("getAllSessions", True)).fetchall()) == n_vis)
c.execute("ROLLBACK")
check("prueba de papelera deshecha: datos como tras la migración", fingerprint(cols_before) == fp_before
      and c.execute("SELECT COUNT(*) FROM workout_sessions WHERE id = 'tramo-prueba'").fetchone()[0] == 0)

c.close()
print("\nRESULTADO:", "TODO OK" if ok else "HAY FALLOS")
sys.exit(0 if ok else 1)
