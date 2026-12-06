# Traspaso — 2026-12-06 (noche, 4.º hilo): BUILD 213 instalada; T-02e y T-04b validadas

Para el hilo nuevo. Leer antes `AGENTS.md` (5 Claves), `docs/constitution.md`, `00_estado_proyecto_y_memoria.md`
(entradas «2026-12-06 (noche, 3.er hilo, cierre)» y «… 3.er hilo») y `specs/012-settings/` (`spec.md`, `plan.md`, `tasks.md`). Todo en español
con el usuario. El usuario abre los hilos nuevos; avisar y dejar esto al día hacia los ~200 000 tokens.

## Estado de git
- Se trabaja en **`main`** (GitHub al día). Regla: `git status` + `git pull` al empezar en cualquier PC; commit y push
  al acabar cada tarea.
- **Otro PC:** `git fetch`, `git switch main`, `git pull`; y **no instalar desde allí** hasta copiar la clave (abajo).

## App en el S22
- **BUILD 213** instalada desde este PC (sin desinstalar), tests **673/673**. Lleva todo lo de abajo.
- **T-02e validada** (zona Reposo, BUILD 211). **T-04b validada** con la prueba corta (BUILD 213): vuelta automática
  puesta en Apagada con la ruta en marcha → «📏 Vuelta automática en 81s: apagada (A pie)»; al Detener, sin tramo AUTO.
  Falta ver en la salida en bici las vueltas de 2 / 5 km y el aviso del km con el intervalo.
- Lo que llevaba la BUILD 211 (para recordar qué falta probar):
  1. 007 R6.1: texto del hueco del sensor del color de su recuadro (azul BLE, verde ANT+).
  2. **012 T-02d:** criterio de vueltas **«Auto»** (a pie Velocidad, en bici Pulso; sin FC máx ni fecha de nacimiento
     en el Perfil, en bici Velocidad). Por defecto para quien no tenga nada guardado; **el usuario debe elegirlo una
     vez** en la hoja o en Ajustes (su criterio guardado se conserva). +3 tests.
  3. **012 T-04:** Deporte y Vueltas cambiados con la ruta en marcha se aplican en el tic siguiente (el tramo en
     curso se cierra como vuelta si dura ≥ 5 s); deporte guardado = el de más tiempo. +9 tests.
     **Validada en parte en la BUILD 211** (compilada en el otro PC, 19:11, sin desinstalar): ruta `25f09889`,
     cambio de sensibilidad en marcha a los 36 s, paso a Bici por cadencia a los 258 s con «Bici · Auto: Pulso», deporte
     guardado A pie (257 s vs 15 s), sin cierres. Falta un cambio de zona real (pulso > 130) y el total de tests.
  4. **012 T-02e:** zona **Reposo** («Rep», < 60 % de la FC máx; con 185 y FC en reposo 60 → 60–110) por debajo de R0,
     que pasa a 60–70 % (111–129). Vibración larga al entrar. +2 tests → **total esperado 662**.
- Observación de la prueba (para la T-05): al pasar Auto a Bici se descarta el tramo a pie sin vuelta (011 RF-9.3) y la
  vuelta de bici empieza en 0 s; proponer cerrarlo como vuelta, igual que los cambios de ajuste.
- Compila e instala el usuario (Clave 5): sincronizar Gradle, Ctrl+F9, Mayús+F10, sin desinstalar nunca.
- Si falla la compilación: el agente lee el error y lo arregla (no se pudo compilar al escribirlo).

## Prueba pendiente: salida en bici (cierra T-02c, T-02d y T-04; repasa T-04b)
- Vueltas → **Auto**; Deporte → **Auto**. Empezar andando, luego bici (cadenciómetro C1 y pulsómetro HR1).
- En marcha, desde el engranaje: cambiar la sensibilidad; Deporte Bici → Auto.
- Logcat que debe leer el agente: «Vueltas por actividad: A pie · Auto: Velocidad», al pasar a bici «Bici · Auto:
  Pulso · … (FC ref. 185)», «Cambio confirmado a R…» (T-02c), «Vueltas por actividad cambiadas en Ns», «Tramo de
  actividad cerrado en Ns por cambio de ajustes», «Deporte: pasa a … (ajuste)», «Deporte guardado: … (a pie N s,
  bici N s)».

## Pendiente de la 012 (por orden; Clave 4: una cada vez y con permiso del usuario)
1. Salida en bici con pulso > 130 («Cambio confirmado a R…»): cierra T-02c, T-02d y T-04.
2. En esa misma salida: poner Bici en 2 km (o 5 km) y ver «⚡ AUTO-LAP» solo en esos km y el aviso «KM 2».
3. **T-05** Auto abierto (vuelta de Bici a A pie): port con las rutas reales para W y P.

## Propuestas (borradores escritos, sin aprobar; Clave 2)
- **Spec 017 · copia automática** (`specs/017-auto-backup/spec.md`): tras cada sesión, copia de la base en
  Documentos/TabataTrainer/Copias (sobrevive a desinstalar); en Ajustes, «Importar copia…» que junta sin duplicar.
  Dos preguntas al usuario al final del archivo.
- **Spec 018 · detección de vehículo** (`specs/018-vehicle-detection/spec.md`): con Auto, coche → pausa automática
  con «No, sigo» y reanudación sola. Va después de la T-05. Dos preguntas al usuario.
- Clave de firma compartida en el repo (`signingConfigs`): necesita spec; de momento basta copiar el keystore.

## Claves de firma (causa de la pérdida de datos)
- Este PC firma con `5d2f6c10…` (la del S22); el otro PC con `583a55c0…`. Instalar con la otra obliga a desinstalar y
  borra todo (pasó el 2026-12-06 a las 11:44).
- **Falta (usuario):** copiar `C:\Users\Apo\.android\debug.keystore` de este PC al otro (renombrando antes la de allí).

## Datos
- Copias de la base (ignoradas por git) en `backup_db_*`; la buena es `backup_db_20261206_unida_27rutas/`.
- La ruta de la mañana del 2026-12-06 (~8:30) se perdió; solo podría estar en el otro PC (`backup_db_20261206*`
  anterior a las 11:44).
