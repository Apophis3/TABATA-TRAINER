# ⚠️ LEER PRIMERO — 2026-12-09 (16.º hilo): T-04 EMPEZADA

- Spec 023 «Bici sin sesión». Leer `spec.md` (P4 cambiada el 09/12), `plan.md` (§1, §3, §3.1) y `tasks.md`.
- **T-00 a T-03 completadas.** En el S22: **1.6.292** (17:18), tests **814/814** (17:16, APOHP).
- **T-04 en marcha** (prueba del usuario, sin código). Guion en `tasks.md`:
  - Día A **10/12 interruptor ENCENDIDO**, día B **11/12 APAGADO**; cargar al 100 % de noche, no cargar de día.
  - Cada noche, antes de cargar, S22 por USB → el agente lee (solo lectura) `dumpsys batterystats --charged
    com.tuapp.tabatatrainer`, `dumpsys battery`, `logcat -d -s Pedometer` y copia de la base (`bike_minutes` del día).
  - Criterio: cuenta sin abrir la app, sin filas > 300 vueltas/min; gasto extra (A − B) ≤ 3 % de batería al día.
  - adb en este PC: `$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe` (no está en el PATH de bash).
- Cómo funciona hoy:
  - Sin la app usando sensores: GATT en espera (`autoConnect`) a los 2 cadenciómetros memorizados
    (`XOSS_C6277_Spinning_Sergio` `BLE:C8:83:4A:35:B2:44`, `CAD-BLE0381956_eMTB` `BLE:D2:4B:3A:38:1D:07`; dirección
    aleatoria estática → `getRemoteLeDevice(RANDOM)`).
  - Con los sensores de la app en marcha (la portada los retiene mientras la app sigue en memoria): cuenta con el
    contador de esa conexión (`CadenceHub.crankPackets`).
  - Día: en cada minuto, el **mayor** de sesión y contador (nunca la suma); minutos de más de 300 vueltas se ignoran.
  - Contador: hueco > 10 s = reconexión (regla P3); contador que baja = nada.
  - Logcat: etiqueta `Pedometer`, líneas `🚴 Sin sesión: …`.
- **Aparte, sin empezar (pedir permiso):** desde Tabata no se puede ir a Ajustes. Otra spec (toca `NavGraph.kt`:
  análisis de impacto del grafo antes, Clave 3).
- Versionado: BUILD = nº de commits + 100, `version.properties` solo MAJOR/MINOR. `git pull` antes de compilar.
- Copias de la base del S22 solo en ApoHP (git las ignora): `backup_db_20261209_antes245/` (v15).
