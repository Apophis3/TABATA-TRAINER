"""Spec 011, fase B (R7, R8; RF-7.2 a RF-7.4, D6): port de los clasificadores de bici con el segmentador de la 010.

Uso (base copiada del S22 en modo lectura):
    python -I bike_port.py <ruta/tabata_trainer_db> <prefijo_sesión> [<prefijo_sesión> ...]

Por cada sesión:
- Serie de un segundo: con GPS, la de GaitSeriesBuilder (paradas con el GPS callado incluidas, RF-5.1) más la cadencia
  de bici de la lectura de ese segundo; sin GPS (spinning), una muestra por lectura con velocidad 0 y distancia 0.
- Reparto de velocidad y cadencia (para fijar los umbrales).
- Tramos con Velocidad y con Cadencia en Suave / Normal / Nerviosa (mismas reglas de corte de la 010, RF-8.1).

Los umbrales son los de BikeClassifier (Kotlin): cambiar los dos a la vez.
"""
import os, sqlite3, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import stop_gap_port as sg  # noqa: E402  (mismo directorio; build() es el port de GaitSeriesBuilder)

# --- BikeClassifier (RF-7.2, RF-7.3) ---
RIDE_MIN_SPEED_KMH = 5.0
STOP_MAX_SPEED_KMH = 3.0
INTERVAL_MIN_RPM = 75.0
RECOVERY_MAX_RPM = 70.0

LEVELS = {"SOFT": (25, 20, 45), "NORMAL": (15, 10, 30), "TWITCHY": (8, 6, 15)}
NAMES = {"RIDE": "Rodando", "STOPPED": "Parado", "INTERVAL": "Intervalo", "RECOVERY": "Recuperación"}


def by_speed(s, prev):
    """RF-7.2: Rodando >= 5 km/h; Parado < 3 km/h sin cadencia; si no, se mantiene (al principio, Rodando)"""
    sp, cad = s[2], s[5]
    if sp >= RIDE_MIN_SPEED_KMH: return "RIDE"
    if sp < STOP_MAX_SPEED_KMH and not (cad and cad > 0): return "STOPPED"
    return prev or "RIDE"


def by_cadence(s, prev):
    """RF-7.3: Intervalo >= 75; Recuperación 1-70 o sin cadencia rodando a >= 3 km/h; Parado sin cadencia y < 3 km/h"""
    sp, cad = s[2], s[5]
    if cad and cad > 0:
        if cad >= INTERVAL_MIN_RPM: return "INTERVAL"
        if cad <= RECOVERY_MAX_RPM: return "RECOVERY"
        return "INTERVAL" if prev == "INTERVAL" else "RECOVERY"   # 70-75: se mantiene el Intervalo
    return "RECOVERY" if sp >= STOP_MAX_SPEED_KMH else "STOPPED"


def segment(samples, lvl, classify):
    """El segmentador de la 010 (stop_gap_port.segment) con el clasificador como parámetro (plan §7)"""
    conf, stopmin, minseg = LEVELS[lvl]
    win = lambda k: stopmin if k == "STOPPED" else conf
    mind = lambda k: stopmin if k == "STOPPED" else minseg
    raw, tail = [], []
    cur = None; prev = None
    for s in samples:
        k = classify(s, prev); prev = k
        if cur is None:
            cur, st, sm = k, s[0], s[1]; continue
        tail.append((s, k))
        while True:
            while tail and tail[0][1] == cur: tail.pop(0)
            if not tail: break
            cand = tail[0]; w = win(cand[1])
            if len(tail) < w: break
            hits = sum(1 for x in tail[:w] if x[1] == cand[1])
            if hits * 5 >= w * 4:
                raw.append([cur, st, cand[0][0], sm, cand[0][1]])
                cur, st, sm = cand[1], cand[0][0], cand[0][1]
            tail.pop(0)
    last = samples[-1]
    raw.append([cur, st, last[0], sm, last[1]])
    out, lead = [], None
    for seg in raw:
        short = seg[2] - seg[1] < mind(seg[0])
        if short and out: out[-1][2], out[-1][4] = seg[2], seg[4]
        elif short:
            if lead is None: lead = (seg[1], seg[3])
        elif out and out[-1][0] == seg[0]: out[-1][2], out[-1][4] = seg[2], seg[4]
        else:
            if lead: seg = [seg[0], lead[0], seg[2], lead[1], seg[4]]; lead = None
            out.append(seg)
    if not out:
        tot = {}
        for seg in raw: tot[seg[0]] = tot.get(seg[0], 0) + seg[2] - seg[1]
        out = [[max(tot, key=tot.get), raw[0][1], raw[-1][2], raw[0][3], raw[-1][4]]]
    return out


def series(c, sid):
    """(t, dist, speed, spm, hr, cadence) por segundo"""
    pts = c.execute("select timestamp, latitude, longitude, speed from gps_points where sessionId=?", (sid,)).fetchall()
    rds = c.execute("select timestamp, stepCadence, heartRate, heartRate2, cadence from sensor_readings "
                    "where sessionId=? order by timestamp", (sid,)).fetchall()
    cad_by = {r[0] // 1000: r[4] for r in rds}
    if len(pts) >= 2:
        base, _ = sg.build(pts, rds)
        # build() no devuelve la hora: se rehace la rejilla de segundos igual que build() para casar la cadencia
        walls = grid_walls(pts, rds)
        return [s + (cad_by.get(w // 1000),) for s, w in zip(base, walls)], True
    return [(i, 0.0, 0.0, None, r[2], r[4]) for i, r in enumerate(rds)], False


def grid_walls(points, readings):
    """La hora de cada muestra de stop_gap_port.build (mismo recorrido, solo las horas)"""
    pts = sorted(points, key=lambda p: p[0])
    by = {r[0] // 1000 for r in readings}
    out, wall = [], pts[0][0]
    for i in range(len(pts) - 1):
        a, b = pts[i], pts[i + 1]
        span = b[0] - a[0]
        if span > sg.MAX_GAP_MS:
            secs, w = [], wall
            while w <= b[0]:
                secs.append(w); w += 1000
            cov = sum(1 for s in secs if s // 1000 in by) / len(secs) if secs else 0.0
            if sg.hav(a[1:3], b[1:3]) <= sg.STOP_GAP_MAX_M and cov >= sg.STOP_GAP_MIN_COVERAGE:
                out += secs; wall = w
            else:
                wall += max((b[0] - wall + 999) // 1000, 0) * 1000
            continue
        while wall <= b[0]:
            out.append(wall); wall += 1000
    return out


def hist(values, edges):
    cnt = [0] * (len(edges) + 1)
    for v in values:
        i = 0
        while i < len(edges) and v >= edges[i]: i += 1
        cnt[i] += 1
    labels = [f"<{edges[0]:g}"] + [f"{edges[i]:g}-{edges[i + 1]:g}" for i in range(len(edges) - 1)] + [f">={edges[-1]:g}"]
    return "  ".join(f"{l}: {n}" for l, n in zip(labels, cnt))


fmt = sg.fmt


def report(c, prefix):
    sid, total, sport = c.execute(
        "select id, totalTimeSeconds, sport from workout_sessions where id like ?", (prefix + "%",)).fetchone()
    s, gps = series(c, sid)
    print(f"\n===== {sid[:8]}  cronómetro {fmt(total)}  sport={sport}  {'GPS' if gps else 'sin GPS'}  muestras {len(s)}")
    if not s: return
    if gps:
        print("  velocidad km/h: " + hist([x[2] for x in s], [3, 5, 10, 15, 20, 25]))
    cads = [x[5] for x in s if x[5] and x[5] > 0]
    print(f"  cadencia > 0 en {len(cads)} de {len(s)} s; rpm: " + hist(cads, [40, 60, 70, 75, 80, 90]))
    for name, fn in (("Velocidad", by_speed), ("Cadencia", by_cadence)):
        if name == "Velocidad" and not gps:
            print("  Velocidad: sin GPS, no crea vueltas (RF-9.4)"); continue
        for lvl in ("SOFT", "NORMAL", "TWITCHY"):
            segs = segment(s, lvl, fn)
            print(f"  {name:9} {lvl:7} {len(segs):2} tramos: " +
                  " | ".join(f"{NAMES[g[0]]} {fmt(g[1])}-{fmt(g[2])}" for g in segs))


if __name__ == "__main__":
    conn = sqlite3.connect("file:" + sys.argv[1] + "?mode=ro", uri=True)
    for p in sys.argv[2:]:
        report(conn, p)
