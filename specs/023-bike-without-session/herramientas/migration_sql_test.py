"""Spec 023 T-02: prueba el SQL de la migración 15 → 16 (tabla `bike_minutes`) sobre una COPIA de la base.

Uso: python -I migration_sql_test.py <carpeta_con_copia_de_la_base> <carpeta_de_trabajo> [DatabaseMigrations.kt]

- La carpeta de la copia (tabata_trainer_db + -wal + -shm) no se toca: se copia entera a la de trabajo.
- Si se pasa DatabaseMigrations.kt y ya tiene MIGRATION_15_16_STATEMENTS, se prueban esas sentencias; si no, las del
  plan §2. Comprueba: ningún dato de las tablas que ya había cambia, la tabla nueva tiene las columnas que espera Room
  (`BikeMinuteEntity`), sumar vueltas al mismo minuto dos veces las acumula (las dos sentencias de
  `BikeMinuteDao.addRevolutions`), la consulta del día devuelve lo esperado y la base sigue íntegra.
"""
import hashlib
import os
import re
import shutil
import sqlite3
import sys

PLAN_STATEMENTS = [
    "CREATE TABLE IF NOT EXISTS `bike_minutes` (`minuteStartMs` INTEGER NOT NULL, `revolutions` INTEGER NOT NULL, "
    "PRIMARY KEY(`minuteStartMs`))",
]
# Las dos sentencias de BikeMinuteDao.addRevolutions (sin UPSERT: Android 8–10 traen SQLite < 3.24)
ADD_IGNORE = "INSERT OR IGNORE INTO bike_minutes (minuteStartMs, revolutions) VALUES (?, 0)"
ADD_UPDATE = "UPDATE bike_minutes SET revolutions = revolutions + ? WHERE minuteStartMs = ?"
GET_BETWEEN = ("SELECT minuteStartMs, revolutions FROM bike_minutes WHERE minuteStartMs >= ? AND minuteStartMs < ? "
               "ORDER BY minuteStartMs")
DAY = 1796774400000  # 09/12/2026 00:00 UTC
MIN = 60000


def statements_from_kt(path):
    if not path:
        return None
    text = open(path, encoding="utf-8").read()
    m = re.search(r"MIGRATION_15_16_STATEMENTS\s*=\s*listOf\((.*?)\n\s*\)", text, re.S)
    if not m:
        return None
    # Une los trozos "a" + "b" de cada sentencia
    body = re.sub(r'"\s*\+\s*"', "", m.group(1))
    return re.findall(r'"([^"]+)"', body)


def table_hashes(con):
    out = {}
    names = [r[0] for r in con.execute("SELECT name FROM sqlite_master WHERE type='table' ORDER BY name")]
    for t in names:
        h = hashlib.md5()
        for row in con.execute(f"SELECT * FROM `{t}` ORDER BY rowid" if t != "room_master_table"
                               else f"SELECT * FROM `{t}`"):
            h.update(repr(row).encode())
        out[t] = h.hexdigest()
    return out


def check(cond, msg):
    print(("OK   " if cond else "FALLO ") + msg)
    if not cond:
        check.failed = True


check.failed = False

src_dir, work_dir = sys.argv[1:3]
kt = sys.argv[3] if len(sys.argv) > 3 else None
stmts = statements_from_kt(kt)
print("Sentencias:", "DatabaseMigrations.kt" if stmts else "plan §2")
stmts = stmts or PLAN_STATEMENTS
for s in stmts:
    print("  ", s)

os.makedirs(work_dir, exist_ok=True)
for f in ("tabata_trainer_db", "tabata_trainer_db-wal", "tabata_trainer_db-shm"):
    if os.path.exists(os.path.join(src_dir, f)):
        shutil.copy2(os.path.join(src_dir, f), os.path.join(work_dir, f))
db = os.path.join(work_dir, "tabata_trainer_db")

con = sqlite3.connect(db)
check(con.execute("PRAGMA user_version").fetchone()[0] == 15, "la copia está en la versión 15")
before = table_hashes(con)
counts = {t: con.execute(f"SELECT COUNT(*) FROM `{t}`").fetchone()[0] for t in before}

# Migración (Room la hace dentro de una transacción y luego pone user_version)
with con:
    for s in stmts:
        con.execute(s)
    con.execute("PRAGMA user_version = 16")

after = table_hashes(con)
check(set(after) == set(before) | {"bike_minutes"}, "solo aparece la tabla bike_minutes")
for t, h in before.items():
    check(after[t] == h, f"{t}: sin cambios ({counts[t]} filas)")

cols = [(r[1], r[2], r[3], r[5]) for r in con.execute("PRAGMA table_info(bike_minutes)")]
check(cols == [("minuteStartMs", "INTEGER", 1, 1), ("revolutions", "INTEGER", 1, 0)],
      f"columnas como BikeMinuteEntity: {cols}")
check(con.execute("SELECT COUNT(*) FROM bike_minutes").fetchone()[0] == 0, "la tabla nueva empieza vacía")

# addRevolutions dos veces al mismo minuto y una a otro
def add(minute, revolutions):
    with con:
        con.execute(ADD_IGNORE, (minute,))
        con.execute(ADD_UPDATE, (revolutions, minute))

add(DAY + 8 * 60 * MIN, 50)
add(DAY + 8 * 60 * MIN, 30)
add(DAY + 9 * 60 * MIN, 120)
add(DAY + 24 * 60 * MIN, 7)  # mañana a las 0:00: fuera del día
rows = con.execute(GET_BETWEEN, (DAY, DAY + 24 * 60 * MIN)).fetchall()
check(rows == [(DAY + 8 * 60 * MIN, 80), (DAY + 9 * 60 * MIN, 120)], f"suma por minuto y consulta del día: {rows}")

check(con.execute("PRAGMA integrity_check").fetchone()[0] == "ok", "integrity_check")
check(con.execute("PRAGMA foreign_key_check").fetchall() == [], "foreign_key_check")
check(con.execute("PRAGMA user_version").fetchone()[0] == 16, "versión 16")
con.close()

print("\nRESULTADO:", "FALLOS" if check.failed else "todo bien")
sys.exit(1 if check.failed else 0)
