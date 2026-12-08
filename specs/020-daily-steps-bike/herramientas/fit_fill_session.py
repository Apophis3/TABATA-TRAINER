"""Completa una ruta de la app con el .fit del Garmin de la misma salida (uso puntual, sobre una COPIA de la base).

Solo rellena huecos (como la spec 015, D2): pulso (HR1) donde la app no tiene ni HR1 ni HR2, y cadencia donde la app
no tiene cadencia. Lo que ya grabó la app no cambia. Alinea los relojes con el pulso (desfase -30..+30 s, D3).
- Segundo con fila sin el dato  -> se rellena y la fila pasa a phase 'GARMIN_FILL'.
- Segundo sin fila              -> fila nueva con phase 'GARMIN'.
Después recalcula pulso medio / máx / mín y cadencia media / máx de la sesión (como las consultas de SessionDao) y de
las vueltas tocadas, y añade una línea a la nota. Deshacer = volver a poner la copia previa.

Uso:  python -I fit_fill_session.py BASE.db ARCHIVO.fit [--session ID] [--hr-only] [--write]
Sin --write solo enseña lo que haría. Con --hr-only solo rellena pulso: no rellena cadencia en filas de la app ni
recalcula las medias de cadencia de sesión y vueltas (útil cuando la cadencia de la app ya cuadra con el Garmin);
las filas nuevas sí llevan la cadencia del Garmin de ese segundo para no cortar la cuenta de vueltas de pedal.
"""
import os
import sqlite3
import sys
from collections import defaultdict

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', '015-fit-hr-import', 'herramientas'))
import fit_records  # noqa: E402

MIN_COMMON = 60


def fit_seconds(path):
    recs, _ = fit_records.read(path)
    out = {}
    for r in recs:
        ts = r.get(253)
        if ts is None:
            continue
        sec = ts + fit_records.FIT_EPOCH
        hr = r.get(3) or None
        cad = r.get(4)
        out[sec] = (hr, None if cad is None else float(cad))
    return out


def pick_session(con, fit_start, fit_end, wanted):
    # Tramo de la sesión = desde su inicio (o su primera lectura) hasta su fin (o su última lectura)
    rows = con.execute(
        "SELECT s.id, MIN(s.startTime, COALESCE(MIN(r.timestamp), s.startTime)), "
        "MAX(COALESCE(s.endTime, 0), COALESCE(MAX(r.timestamp), 0)) "
        "FROM workout_sessions s LEFT JOIN sensor_readings r ON r.sessionId = s.id "
        "WHERE s.activityType='FREE_RIDE' AND s.deletedAt IS NULL GROUP BY s.id"
    ).fetchall()
    best = None
    for sid, st, en in rows:
        if wanted and sid != wanted:
            continue
        if not en:
            continue
        s, e = st // 1000, en // 1000
        ov = max(0, min(e, fit_end) - max(s, fit_start))
        frac = ov / max(1, e - s)
        if best is None or frac > best[3]:
            best = (sid, st, en, frac)
    return best


def best_offset(app_hr, fit):
    best = (0, None, 0)
    for off in range(-30, 31):
        diffs = [abs(h - fit[s + off][0]) for s, h in app_hr.items() if s + off in fit and fit[s + off][0]]
        if len(diffs) >= MIN_COMMON:
            m = sum(diffs) / len(diffs)
            if best[1] is None or m < best[1]:
                best = (off, m, len(diffs))
    return best


def main():
    args = sys.argv[1:]
    write = '--write' in args
    hr_only = '--hr-only' in args
    wanted = args[args.index('--session') + 1] if '--session' in args else None
    db, fitp = [a for a in args if not a.startswith('--') and a != wanted][:2]

    fit = fit_seconds(fitp)
    fs, fe = min(fit), max(fit)
    con = sqlite3.connect(db)
    ses = pick_session(con, fs, fe, wanted)
    if not ses or ses[3] < 0.5:
        print('Este archivo no es de ninguna ruta (solape < 50 %).', ses)
        return 1
    sid, st, en, frac = ses
    print(f'Sesión {sid}  {st}..{en}  solape {frac:.0%}')

    rows = con.execute(
        "SELECT id, timestamp, heartRate, heartRate2, cadence, phase, round FROM sensor_readings "
        "WHERE sessionId=? ORDER BY timestamp", (sid,)).fetchall()
    by_sec = {}
    for r in rows:
        by_sec.setdefault(r[1] // 1000, r)
    app_hr = {s: (r[2] or r[3]) for s, r in by_sec.items() if (r[2] or r[3])}
    off, mdiff, n = best_offset(app_hr, fit)
    print(f'Desfase Garmin {off:+d} s, diferencia media de pulso '
          f'{"—" if mdiff is None else f"{mdiff:.2f} lpm"} ({n} s en común)')

    updates, inserts = [], []
    hr_filled = cad_filled = 0
    last_round = rows[0][6] if rows else 1
    for sec in range(st // 1000, en // 1000 + 1):
        f = fit.get(sec + off)
        r = by_sec.get(sec)
        if r:
            last_round = r[6]
        if not f:
            continue
        fhr, fcad = f
        new_row_cad = fcad          # una fila nueva lleva también la cadencia del Garmin (si no, corta la cuenta de vueltas)
        if hr_only:
            fcad = None
        if r:
            new_hr = fhr if (r[2] is None and r[3] is None and fhr) else None
            new_cad = fcad if (r[4] is None and fcad is not None) else None
            if new_hr is not None or new_cad is not None:
                updates.append((new_hr, new_cad, r[0]))
                hr_filled += new_hr is not None
                cad_filled += new_cad is not None
        elif fhr or fcad is not None:
            inserts.append((sid, sec * 1000 + 500, fhr, None, new_row_cad, 'GARMIN', last_round, None))
            hr_filled += bool(fhr)
            cad_filled += new_row_cad is not None

    def revs(samples):
        tot = 0.0
        for (t0, _), (t1, c) in zip(samples, samples[1:]):
            if c and c > 0:
                tot += c / 60.0 * min(max(t1 - t0, 0), 5000) / 1000.0
        return tot
    before = revs([(r[1], r[4]) for r in rows])
    print(f'Filas: {len(rows)} -> rellenas {len(updates)}, nuevas {len(inserts)}; '
          f'segundos con pulso añadido {hr_filled}, con cadencia añadida {cad_filled}')

    if not write:
        merged = {r[0]: (r[1], r[4]) for r in rows}
        for hr, cad, rid in updates:
            if cad is not None:
                merged[rid] = (merged[rid][0], cad)
        after = revs(sorted(list(merged.values()) + [(i[1], i[4]) for i in inserts]))
        print(f'Vueltas de pedal: {before:.0f} -> {after:.0f}  (pasos de bici {2 * before:.0f} -> {2 * after:.0f})')
        print('Simulación: no se ha escrito nada (añade --write).')
        return 0

    with con:
        for hr, cad, rid in updates:
            con.execute(
                "UPDATE sensor_readings SET heartRate=COALESCE(heartRate, ?), cadence=COALESCE(cadence, ?), "
                "phase='GARMIN_FILL' WHERE id=?", (hr, cad, rid))
        con.executemany(
            "INSERT INTO sensor_readings (sessionId, timestamp, heartRate, heartRate2, cadence, phase, round, "
            "stepCadence) VALUES (?,?,?,?,?,?,?,?)", inserts)
        # Sesión: mismas cuentas que SessionDao.getAvg/Max/MinHeartRate y getAvg/MaxCadence
        q = lambda sql: con.execute(sql, (sid,)).fetchone()[0]  # noqa: E731
        avg_hr = q("SELECT AVG(heartRate) FROM sensor_readings WHERE sessionId=? AND heartRate IS NOT NULL")
        max_hr = q("SELECT MAX(heartRate) FROM sensor_readings WHERE sessionId=? AND heartRate IS NOT NULL")
        min_hr = q("SELECT MIN(heartRate) FROM sensor_readings WHERE sessionId=? AND heartRate > 0")
        if hr_only:
            avg_c, max_c = con.execute("SELECT avgCadence, maxCadence FROM workout_sessions WHERE id=?", (sid,)).fetchone()
        else:
            avg_c = q("SELECT AVG(cadence) FROM sensor_readings WHERE sessionId=? AND cadence IS NOT NULL")
            max_c = q("SELECT MAX(cadence) FROM sensor_readings WHERE sessionId=? AND cadence IS NOT NULL")
        note = (f'Completada con {os.path.basename(fitp)}: pulso {hr_filled} s, cadencia {cad_filled} s, '
                f'desfase {off:+d} s')
        con.execute(
            "UPDATE workout_sessions SET avgHeartRate=?, maxHeartRate=?, minHeartRate=?, avgCadence=?, maxCadence=?, "
            "notes=CASE WHEN notes IS NULL OR notes='' THEN ? ELSE notes || char(10) || ? END WHERE id=?",
            (None if avg_hr is None else int(avg_hr), max_hr, min_hr, avg_c, max_c, note, note, sid))
        # Vueltas: se recalculan con todas las lecturas de su intervalo (pulso HR1, si no HR2)
        laps = con.execute("SELECT id, startTimestamp, endTimestamp FROM lap_records WHERE sessionId=?",
                           (sid,)).fetchall()
        touched = 0
        for lid, a, b in laps:
            if not con.execute(
                    "SELECT COUNT(*) FROM sensor_readings WHERE sessionId=? AND timestamp>=? AND timestamp<? "
                    "AND phase IN ('GARMIN', 'GARMIN_FILL')", (sid, a, b)).fetchone()[0]:
                continue   # vuelta sin nada del Garmin: se queda como la guardó la app
            touched += 1
            hr = con.execute(
                "SELECT AVG(COALESCE(heartRate, heartRate2)), MAX(COALESCE(heartRate, heartRate2)) FROM sensor_readings "
                "WHERE sessionId=? AND timestamp>=? AND timestamp<? AND COALESCE(heartRate, heartRate2) > 0",
                (sid, a, b)).fetchone()
            cad = con.execute("SELECT avgCadence FROM lap_records WHERE id=?", (lid,)).fetchone()[0] if hr_only else con.execute(
                "SELECT AVG(cadence) FROM sensor_readings WHERE sessionId=? AND timestamp>=? AND timestamp<? "
                "AND cadence IS NOT NULL", (sid, a, b)).fetchone()[0]
            con.execute("UPDATE lap_records SET avgHeartRate=?, maxHeartRate=?, avgCadence=? WHERE id=?",
                        (None if hr[0] is None else int(round(hr[0])), hr[1], cad, lid))
    rows2 = con.execute("SELECT timestamp, cadence FROM sensor_readings WHERE sessionId=? ORDER BY timestamp",
                        (sid,)).fetchall()
    print(f'Escrito. Vueltas de pedal: {before:.0f} -> {revs(rows2):.0f}. Sesión: FC media {avg_hr and int(avg_hr)}, '
          f'máx {max_hr}, cadencia media {avg_c and round(avg_c, 1)}; {touched} de {len(laps)} vueltas recalculadas.')
    print('integrity_check:', con.execute('PRAGMA integrity_check').fetchone()[0])
    con.close()
    return 0


if __name__ == '__main__':
    sys.exit(main())
