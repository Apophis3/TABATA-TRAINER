# Tasks 015 — Importar el pulso de un archivo .fit a una ruta

Reglas: el agente **no** compila ni instala (Clave 5). Se trabaja en `main`. Una tarea cada vez (Clave 4).
`spec.md` y `plan.md` aprobados el 2026-12-04. **La T-01 empieza cuando el usuario lo diga.**

- [ ] T-01 **Port en Python** (plan §1). Lector ya escrito (`herramientas/fit_records.py`); falta `fit_hr_port.py` con
  el alineado y el recálculo sobre `d5de7f7c`. Primeras cifras (2026-12-04): desfase +5 s (0,29 lpm de diferencia
  media; 1,66 sin alinear), 1696 s a rellenar (57 con fila sin pulso).
- [ ] T-02 **Lector FIT y fusión** (plan §2; D2–D4, D8). `FitHrReader`, `HrMerge`. Tests: `FitHrReaderTest`,
  `HrMergeTest`.
- [ ] T-03 **Guardar, recalcular y deshacer** (plan §3; D5, D6, D9; RF-1.3, RF-1.4, RF-2.1). Consultas de DAO,
  `LapHrRecalc`. Test: `LapHrRecalcTest`.
- [ ] T-04 **Pantalla** (plan §4; RF-1.1, RF-1.2, RF-3.1). Botón, selector, confirmación y deshacer. Test:
  `HrImportFormatterTest`.
- [ ] T-05 **Prueba del usuario.** Importar `MontanaArinaga.fit` en la ruta del 2026-12-04: capturas de la
  confirmación y del detalle (gráfica, medias, vueltas); quitarlo y volver a importarlo. El agente compara con el
  port (T-01) leyendo la base.
