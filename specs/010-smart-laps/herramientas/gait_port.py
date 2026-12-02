"""Port 1:1 de GaitSeriesBuilder + GaitClassifier + GaitSegmenter + mergeShort (spec 010) para analizar una sesión."""
import math, sqlite3, sys

DB = sys.argv[1]
LEVELS = {"SOFT": (25, 20, 45), "NORMAL": (15, 10, 30), "TWITCHY": (8, 6, 15)}

def hav(a, b):
    la1, lo1, la2, lo2 = map(math.radians, (a[0], a[1], b[0], b[1]))
    h = math.sin((la2 - la1) / 2) ** 2 + math.cos(la1) * math.cos(la2) * math.sin((lo2 - lo1) / 2) ** 2
    return 6371000 * 2 * math.atan2(math.sqrt(h), math.sqrt(1 - h))

def build(points, readings):
    pts = sorted(points, key=lambda p: p[0])
    cum = [0.0]
    for i in range(1, len(pts)):
        span = pts[i][0] - pts[i - 1][0]
        d = hav(pts[i - 1][1:3], pts[i][1:3])
        ok = 1 <= span <= 10000 and d / (span / 1000) <= 50
        cum.append(cum[-1] + (d if ok else 0))
    by = {}
    for ts, spm, hr in readings:
        by[ts // 1000] = (spm, hr)
    out = []
    wall = pts[0][0]
    for i in range(len(pts) - 1):
        a, b = pts[i], pts[i + 1]
        span = b[0] - a[0]
        if span > 10000:
            steps = (b[0] - wall + 999) // 1000
            wall += max(steps, 0) * 1000
            continue
        seg = ((cum[i + 1] - cum[i]) / (span / 1000) * 3.6) if span > 0 else 0
        sa = a[3] * 3.6 if a[3] is not None and a[3] >= 0 else seg
        sb = b[3] * 3.6 if b[3] is not None and b[3] >= 0 else seg
        while wall <= b[0]:
            f = (wall - a[0]) / span if span > 0 else 0
            r = by.get(wall // 1000)
            spm = r[0] if r and r[0] and r[0] > 0 else None
            hr = r[1] if r and r[1] and r[1] > 0 else None
            out.append((len(out), cum[i] + f * (cum[i + 1] - cum[i]), sa + f * (sb - sa), spm, hr))
            wall += 1000
    return out

def classify(s, prev):
    sp, spm = s[2], s[3]
    if spm is None:
        if sp < 1.5: return "S"
        if sp >= 8: return "R"
        if 2 <= sp <= 7: return "W"
        return prev or "W"
    if sp < 1.5 and spm < 60: return "S"   # RF-1.5 (< 60 desde la T-05)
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
    return raw, out

c = sqlite3.connect(DB)
sid = c.execute("select id from workout_sessions order by startTime desc limit 1").fetchone()[0]
pts = c.execute("select timestamp, latitude, longitude, speed from gps_points where sessionId=?", (sid,)).fetchall()
rds = c.execute("select timestamp, stepCadence, heartRate from sensor_readings where sessionId=?", (sid,)).fetchall()
samples = build(pts, rds)
fmt = lambda t: f"{t // 60}:{t % 60:02d}"
prev = None
cls = []
for s in samples:
    prev = classify(s, prev); cls.append(prev)
print("samples", len(samples))
print("clase por segundo (cada línea = 60 s):")
for i in range(0, len(cls), 60):
    print(fmt(i), "".join(cls[i:i + 60]))
print("detalle 3:55-4:45 (t, v km/h, spm):")
for s in samples[235:285]:
    print(fmt(s[0]), round(s[2], 1), s[3], cls[s[0]])
for lvl in LEVELS:
    raw, out = segment(samples, lvl)
    print(f"== {lvl}  bruto: " + " ".join(f"{r[0]}{r[2]-r[1]}" for r in raw))
    print("   final: " + " | ".join(f"{r[0]} {fmt(r[1])}-{fmt(r[2])} ({fmt(r[2]-r[1])}, {(r[4]-r[3])/1000:.2f} km)" for r in out))
