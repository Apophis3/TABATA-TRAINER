"""Spec 019 T-01: prueba las plantillas de ContinuationMergeSql.kt sobre una COPIA de la base del S22.
Une la ruta corta 2471e302 (original) con la larga af005438 (tramo nuevo) del 2026-12-07.
Uso: python -I merge_sql_test.py <ContinuationMergeSql.kt> <base_origen> <copia_destino>"""
import re
import shutil
import sqlite3
import sys

kt, src, dst = sys.argv[1:4]
text = open(kt, encoding="utf-8").read()
block = text.split("val TEMPLATES: List<String> = listOf(", 1)[1].split("\n    )", 1)[0]
templates = re.findall(r'"""(.*?)"""', block, re.S)
print("plantillas:", len(templates))

shutil.copyfile(src, dst)
c = sqlite3.connect(dst)
c.execute("ALTER TABLE gps_points ADD COLUMN segment INTEGER NOT NULL DEFAULT 0")   # lo que hará la migración (§2)
c.commit()


def full(prefix):
    return c.execute("select id from workout_sessions where id like ?", (prefix + "%",)).fetchone()[0]


orig, temp = full("2471e302"), full("af005438")
dist, secs = c.execute("select totalDistanceMeters, totalTimeSeconds from workout_sessions where id=?", (orig,)).fetchone()


def counts():
    return {t: dict(c.execute(f"select sessionId, count(*) from {t} where sessionId in (?,?) group by sessionId",
                              (orig, temp)).fetchall())
            for t in ["gps_points", "sensor_readings", "poi_points", "lap_records"]}


# Las rutas reales no tienen puntos de interés: uno inventado en el tramo nuevo (solo en la copia)
c.execute("insert into poi_points(sessionId,timestamp,latitude,longitude,altitude,name,description,phase,round,"
          "heartRate,speedKmh,distanceMeters,elapsedSeconds) values(?,0,0,0,null,'x',null,'FREE_RIDE',3,null,null,1000,60)",
          (temp,))
c.commit()
before = counts()
laps_before = c.execute("select lapNumber,type,typeNumber,startDistanceMeters,endDistanceMeters from lap_records "
                        "where sessionId=? order by lapNumber", (temp,)).fetchall()
rounds_before = c.execute("select min(round),max(round) from gps_points where sessionId=?", (temp,)).fetchone()
params = {"orig": orig, "temp": temp, "dist": float(dist or 0), "secs": secs}
with c:   # una transacción, como en la app
    for t in templates:
        c.execute(t, params)
after = counts()

ok = True


def check(name, cond, extra=""):
    global ok
    ok &= bool(cond)
    print(("OK  " if cond else "MAL ") + name, extra)


for t, b in before.items():
    total = sum(b.values())
    check(f"{t}: todo en el original", after[t].get(orig, 0) == total and temp not in after[t], f"{b} -> {after[t]}")
check("sesión temporal borrada", c.execute("select count(*) from workout_sessions where id=?", (temp,)).fetchone()[0] == 0)
segs = c.execute("select segment, count(*) from gps_points where sessionId=? group by segment", (orig,)).fetchall()
check("tramos GPS 0 y 1", [s for s, _ in segs] == [0, 1], str(segs))
nums = [r[0] for r in c.execute("select lapNumber from lap_records where sessionId=? order by lapNumber", (orig,))]
check("vueltas 1..N sin repetir", nums == list(range(1, len(nums) + 1)), f"{len(nums)} vueltas")
per_type = c.execute("select type, group_concat(typeNumber) from (select type,typeNumber from lap_records "
                     "where sessionId=? order by type,typeNumber) group by type", (orig,)).fetchall()
for typ, seq in per_type:
    s = [int(x) for x in seq.split(",")]
    check(f"serie {typ} seguida", s == list(range(1, len(s) + 1)), seq if len(seq) < 60 else f"{len(s)} vueltas")
moved = c.execute("select startDistanceMeters,endDistanceMeters from lap_records where sessionId=? and lapNumber>1 "
                  "order by lapNumber", (orig,)).fetchall()
check("distancias desplazadas", all(abs(m[0] - (b[3] + dist)) < 0.01 and abs(m[1] - (b[4] + dist)) < 0.01
                                    for m, b in zip(moved, laps_before)), f"+{dist:.1f} m")
rounds_after = c.execute("select min(round),max(round) from gps_points where sessionId=? and segment=1", (orig,)).fetchone()
check("round GPS desplazado +1", rounds_after == (rounds_before[0] + 1, rounds_before[1] + 1), f"{rounds_before} -> {rounds_after}")
poi = c.execute("select round,distanceMeters,elapsedSeconds from poi_points where sessionId=?", (orig,)).fetchone()
check("punto de interés desplazado", poi[0] == 4 and abs(poi[1] - (1000 + dist)) < 0.01 and poi[2] == 60 + secs, str(poi))
check("integrity_check", c.execute("pragma integrity_check").fetchone()[0] == "ok")
print("TODO OK" if ok else "HAY FALLOS")
