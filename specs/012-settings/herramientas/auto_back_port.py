"""Port de la T-05 (spec 012, R7; plan §5): Auto «abierto», vuelta de Bici a A pie.

Simula `RideSportDetector` en Auto sobre las rutas guardadas en la base copiada del S22 (solo lectura):
- A pie → Bici: cadencia de bici > 0 en >= 3 de los últimos 10 s (011 RF-1.3, lo de hoy).
- Bici → A pie (nuevo, RF-7.2): ventana llena de W s sin cadencia de bici y con pasos/min > 0 en >= P s.

Por segundo usa `sensor_readings.cadence` (C1 o C2, lo que vio el detector) y `stepCadence` (pasos/min, media de
10 s de `FreeRideService.updateSteps`). El servicio no guarda la fila si todo es nulo: ese segundo cuenta como
(sin cadencia, sin pasos). Los huecos de pausa también (no se distinguen; solo alargan una parada).

Uso: python -I auto_back_port.py <ruta a tabata_trainer_db> [id1 id2 ...]
"""
import sqlite3
import sys
from datetime import datetime

FWD_WINDOW, FWD_MIN = 10, 3
COMBOS = [(20, 10), (20, 20), (30, 10), (30, 20), (45, 10), (45, 20)]


def seconds_of(conn, sid, start_ms, total_sec):
    rows = conn.execute(
        "select timestamp, cadence, stepCadence from sensor_readings where sessionId=? order by timestamp", (sid,)
    ).fetchall()
    if not rows:
        return []
    last = max(total_sec, round((rows[-1][0] - start_ms) / 1000))
    secs = [(False, False)] * (last + 1)
    for ts, cad, spm in rows:
        i = round((ts - start_ms) / 1000)
        if 0 <= i <= last:
            secs[i] = ((cad or 0) > 0, (spm or 0) > 0)
    return secs[1:]  # el primer tic es el segundo 1


def simulate(secs, w, p):
    """Devuelve la lista de cambios (segundo, deporte)."""
    sport, changes = "FOOT", []
    fwd, back = [], []
    for t, (cad, steps) in enumerate(secs, start=1):
        if sport == "FOOT":
            fwd.append(cad)
            if len(fwd) > FWD_WINDOW:
                fwd.pop(0)
            if sum(fwd) >= FWD_MIN:
                sport = "BIKE"
                changes.append((t, sport))
                fwd, back = [], []
        else:
            back.append((cad, steps))
            if len(back) > w:
                back.pop(0)
            if len(back) == w and not any(c for c, _ in back) and sum(1 for _, s in back if s) >= p:
                sport = "FOOT"
                changes.append((t, sport))
                fwd, back = [], []
    return changes


def timeline(secs, block=30):
    """Por bloques de 30 s: «c»=segundos con cadencia, «p»=segundos con pasos."""
    out = []
    for i in range(0, len(secs), block):
        b = secs[i:i + block]
        c = sum(1 for x, _ in b if x)
        s = sum(1 for _, y in b if y)
        out.append(f"{i + 1:>5}s c{c:>2} p{s:>2}")
    return out


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    conn = sqlite3.connect(f"file:{sys.argv[1]}?mode=ro", uri=True)
    wanted = sys.argv[2:]
    sessions = conn.execute(
        "select id, startTime, totalTimeSeconds, sport from workout_sessions "
        "where activityType='FREE_RIDE' and startTime > 1764633600000 order by startTime"
    ).fetchall()
    for sid, start, total, sport in sessions:
        if wanted and not any(sid.startswith(x) for x in wanted):
            continue
        secs = seconds_of(conn, sid, start, total)
        n_cad = sum(1 for c, _ in secs if c)
        if not wanted and n_cad == 0:
            continue
        both = sum(1 for c, s in secs if c and s)
        when = datetime.fromtimestamp(start / 1000).strftime("%m-%d %H:%M")
        print(f"\n== {sid[:8]} {when} {total}s guardado={sport} cad={n_cad}s pasos={sum(1 for _, s in secs if s)}s "
              f"cad+pasos a la vez={both}s")
        for w, p in COMBOS:
            ch = simulate(secs, w, p)
            txt = ", ".join(f"{t}s→{'Bici' if s == 'BIKE' else 'A pie'}" for t, s in ch) or "sin cambios"
            print(f"  W={w:>2} P={p:>2}: {txt}")
        if wanted:
            print("  " + "\n  ".join(timeline(secs)))


if __name__ == "__main__":
    main()
