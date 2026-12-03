"""Spec 011, R5 (RF-5.1 a RF-5.3, D5): port 1:1 de GaitSeriesBuilder con las paradas con el GPS callado.

Uso (base copiada del S22 en modo lectura):
    python -I stop_gap_port.py <ruta/tabata_trainer_db> <prefijo_sesión> [<prefijo_sesión> ...]

Un hueco de más de 10 s entre puntos GPS es una parada si (a) los dos puntos que lo rodean están a <= 25 m y (b) hay
lecturas grabadas (pulso, cadencia o pasos) en >= 80 % de sus segundos. Entonces cada segundo del hueco es una
muestra con velocidad 0 y la distancia del último punto. Si no, el hueco no genera muestras (como en la 010).
También repite el segmentador de la 010 (Normal) para ver las paradas como tramos.
"""
import math, sqlite3, sys

MAX_GAP_MS = 10_000
MAX_JUMP_SPEED_MS = 50.0
STOP_GAP_MAX_M = 25.0
STOP_GAP_MIN_COVERAGE = 0.8
LEVELS = {"NORMAL": (15, 10, 30)}


def hav(a, b):
    la1, lo1, la2, lo2 = map(math.radians, (a[0], a[1], b[0], b[1]))
    h = math.sin((la2 - la1) / 2) ** 2 + math.cos(la1) * math.cos(la2) * math.sin((lo2 - lo1) / 2) ** 2
    return 6371000 * 2 * math.atan2(math.sqrt(h), math.sqrt(1 - h))


def build(points, readings, with_stops=True):
    """points: (ts, lat, lon, speed); readings: (ts, spm, hr, hr2, cadence). Devuelve (muestras, huecos)."""
    pts = sorted(points, key=lambda p: p[0])
    if len(pts) < 2:
        return [], []
    cum = [0.0]
    for i in range(1, len(pts)):
        span = pts[i][0] - pts[i - 1][0]
        d = hav(pts[i - 1][1:3], pts[i][1:3])
        ok = 1 <= span <= MAX_GAP_MS and d / (span / 1000) <= MAX_JUMP_SPEED_MS
        cum.append(cum[-1] + (d if ok else 0))
    by = {}
    for r in readings:
        by[r[0] // 1000] = r   # como associateBy: gana la última del segundo
    out, gaps = [], []
    wall = pts[0][0]
    for i in range(len(pts) - 1):
        a, b = pts[i], pts[i + 1]
        span = b[0] - a[0]
        if span > MAX_GAP_MS:
            secs = []
            w = wall
            while w <= b[0]:
                secs.append(w)
                w += 1000
            with_reading = sum(1 for s in secs if s // 1000 in by)
            dist = hav(a[1:3], b[1:3])
            cov = with_reading / len(secs) if secs else 0.0
            is_stop = with_stops and dist <= STOP_GAP_MAX_M and cov >= STOP_GAP_MIN_COVERAGE
            gaps.append(dict(start=len(out), span_s=span / 1000, dist=dist, cov=cov, stop=is_stop,
                             at_ms=a[0] - pts[0][0]))
            if is_stop:
                for s in secs:
                    r = by.get(s // 1000)
                    spm = r[1] if r and r[1] and r[1] > 0 else None
                    hr = r[2] if r and r[2] and r[2] > 0 else None
                    out.append((len(out), cum[i], 0.0, spm, hr))
                wall = w
            else:
                steps = (b[0] - wall + 999) // 1000
                wall += max(steps, 0) * 1000
            continue
        seg = ((cum[i + 1] - cum[i]) / (span / 1000) * 3.6) if span > 0 else 0
        sa = a[3] * 3.6 if a[3] is not None and a[3] >= 0 else seg
        sb = b[3] * 3.6 if b[3] is not None and b[3] >= 0 else seg
        while wall <= b[0]:
            f = (wall - a[0]) / span if span > 0 else 0
            r = by.get(wall // 1000)
            spm = r[1] if r and r[1] and r[1] > 0 else None
            hr = r[2] if r and r[2] and r[2] > 0 else None
            out.append((len(out), cum[i] + f * (cum[i + 1] - cum[i]), sa + f * (sb - sa), spm, hr))
            wall += 1000
    return out, gaps


# --- Segmentador de la 010 (copiado de specs/010-smart-laps/herramientas/gait_port.py) ---
def classify(s, prev):
    sp, spm = s[2], s[3]
    if spm is None:
        if sp < 1.5: return "S"
        if sp >= 8: return "R"
        if 2 <= sp <= 7: return "W"
        return prev or "W"
    if sp < 1.5 and spm < 60: return "S"
    if spm >= 145 and sp < 3: return "W"
    if spm >= 145: return "R"
    if 60 <= spm <= 135: return "W"
    return prev or "W"


def segment(samples, lvl):
    conf, stopmin, minseg = LEVELS[lvl]
    win = lambda k: stopmin if k == "S" else conf
    mind = lambda k: stopmin if k == "S" else minseg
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
    return out


fmt = lambda t: f"{int(t) // 60}:{int(t) % 60:02d}"


def report(c, prefix):
    sid, total, sport, avgcad = c.execute(
        "select id, totalTimeSeconds, sport, avgCadence from workout_sessions where id like ?", (prefix + "%",)).fetchone()
    pts = c.execute("select timestamp, latitude, longitude, speed from gps_points where sessionId=?", (sid,)).fetchall()
    rds = c.execute("select timestamp, stepCadence, heartRate, heartRate2, cadence from sensor_readings "
                    "where sessionId=?", (sid,)).fetchall()
    print(f"\n===== {sid}  cronómetro {fmt(total)}  sport={sport}  avgCadence={avgcad}")
    print(f"puntos GPS {len(pts)}, lecturas {len(rds)}, lecturas con cadencia {sum(1 for r in rds if r[4])}")
    before, _ = build(pts, rds, with_stops=False)
    after, gaps = build(pts, rds)
    print(f"muestras antes (010): {len(before)} = {fmt(len(before))}   después (011): {len(after)} = {fmt(len(after))}")
    print(f"huecos > 10 s: {len(gaps)}  (parada = <= {STOP_GAP_MAX_M:.0f} m y lecturas >= {STOP_GAP_MIN_COVERAGE:.0%})")
    for g in gaps:
        print(f"  en {fmt(g['at_ms'] / 1000)}  {g['span_s']:5.1f} s  {g['dist']:6.1f} m  lecturas {g['cov']:4.0%}  "
              f"-> {'PARADO' if g['stop'] else 'sin muestras'}")
    stops = [g for g in gaps if g["stop"]]
    if stops:
        print(f"  paradas: {len(stops)}, distancia {min(g['dist'] for g in stops):.1f}-{max(g['dist'] for g in stops):.1f} m, "
              f"lecturas {min(g['cov'] for g in stops):.0%}-{max(g['cov'] for g in stops):.0%}")
    if after:
        segs = segment(after, "NORMAL")
        print("tramos 010 Normal sobre la serie nueva: " +
              " | ".join(f"{s[0]} {fmt(s[1])}-{fmt(s[2])} ({fmt(s[2] - s[1])})" for s in segs))
    laps = c.execute("select lapNumber, type, avgCadence from lap_records where sessionId=? order by lapNumber",
                     (sid,)).fetchall()
    print(f"vueltas {len(laps)}, con cadencia {sum(1 for l in laps if l[2] and l[2] > 0)}: " +
          ", ".join(f"{l[1]}{l[0]}={l[2]:.0f}" for l in laps if l[2] is not None))


if __name__ == "__main__":
    conn = sqlite3.connect("file:" + sys.argv[1] + "?mode=ro", uri=True)
    for p in sys.argv[2:]:
        report(conn, p)
