# ⚠️ LEER PRIMERO — 2026-12-09 (15.º hilo → 16.º): T-03 COMPLETADA

- Spec 023 «Bici sin sesión». Leer `spec.md` (P4 cambiada el 09/12), `plan.md` (§1, §3, §3.1) y `tasks.md`.
- **T-00, T-01, T-02 y T-03 completadas.** En el S22: **1.6.292** (17:18), tests **814/814** (17:16, APOHP).
- Cómo funciona hoy:
  - Sin la app usando sensores: GATT en espera (`autoConnect`) a los 2 cadenciómetros memorizados
    (`XOSS_C6277_Spinning_Sergio` `BLE:C8:83:4A:35:B2:44`, `CAD-BLE0381956_eMTB` `BLE:D2:4B:3A:38:1D:07`; dirección
    aleatoria estática → `getRemoteLeDevice(RANDOM)`).
  - Con los sensores de la app en marcha (la portada los retiene mientras la app sigue en memoria): cuenta con el
    contador de esa conexión (`CadenceHub.crankPackets`).
  - Día: en cada minuto, el **mayor** de sesión y contador (nunca la suma); minutos de más de 300 vueltas se ignoran.
  - Contador: hueco > 10 s = reconexión (regla P3); contador que baja = nada (el XOSS lo pone a 0 al dormirse; el
    09/12 a las 17:05 eso dio 65.069 vueltas falsas, ya arreglado; la fila sigue en `bike_minutes` pero no cuenta).
  - Logcat: etiqueta `Pedometer`, líneas `🚴 Sin sesión: …`.
- **Siguiente:** nada sin permiso del usuario.
  - **T-04** (prueba de un día con el interruptor y gasto de batería frente a un día sin él).
  - Aparte, pedido del usuario: **desde Tabata no se puede ir a Ajustes**. Otra spec (toca `NavGraph.kt`: análisis de
    impacto del grafo antes, Clave 3).
- Versionado nuevo (16.º hilo, otro PC): BUILD = nº de commits + 100, `version.properties` solo MAJOR/MINOR; nombre
  del archivo de la APK sin la hora. `git pull` antes de compilar en cualquiera de los dos PCs.
- Copias de la base del S22 solo en ApoHP (git las ignora): `backup_db_20261209_antes245/` (v15).
