# Tasks 023 — Bici sin sesión

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Rama `main`. Una tarea cada vez, con permiso del
usuario para empezar cada una. Spec aprobada por el usuario el 2026-12-09 (14.º hilo).

- [ ] T-00 **Comprobación previa** (sin código): en el S22, por `adb` y solo lectura, qué cadenciómetros hay
  memorizados y cuáles tienen señal Bluetooth (el de la estática tiene que estar).
- [ ] T-01 **Cálculos** (plan §1): `CrankRevolutionCounter` y vueltas sin sesión en el resumen del día. Usuario: solo
  los tests.
- [ ] T-02 **Tabla de vueltas por minuto** (plan §2): migración 15 → 16 probada en Python sobre una copia; copia de la
  base del S22 antes de instalar.
- [ ] T-03 **Escucha en el podómetro** (plan §3): conexión en espera, ceder a las sesiones, interruptor en Ajustes,
  widget cada minuto pedaleando. Antes: análisis de impacto en `CadenceHub` / `SensorManager`.
  Usuario: 5 min en la estática sin abrir la app (Logcat: conectado, vueltas); el widget sube cada minuto; luego un
  Tabata con cadencia (Logcat: «cedo a la sesión», la sesión conecta el sensor) y al terminar vuelve a «en espera».
- [ ] T-04 **Prueba del usuario:** un día con el interruptor encendido; gasto de batería frente a un día sin él.
