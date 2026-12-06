# Tasks 016 — Ventana «Vueltas»

Reglas: el agente **no** compila ni instala (Clave 5). Se trabaja en `main`.

- [ ] T-01 **Casillas nuevas y distancia de la vuelta a 0 al pulsar NUEVA VUELTA** (RF-1 a RF-3, D1–D5).
  `CurrentLapModel`, `FreeRideScreen`, `FreeRideService.addLap`. Test: `CurrentLapModelTest` (15: salen 3 de
  ritmo / velocidades de la vuelta, entran 3 de las casillas). Colores de D2 pedidos por el usuario durante la tarea.
  **Total esperado junto con la 014 T-02: 616** (613 + 3).
  - Usuario: ejecutar solo los tests (el agente lee el total del XML), instalar y, en Ruta Libre, ir a la ventana
    «Vueltas»: ver las 8 casillas (9 con HR2) en vertical y en horizontal; pulsar NUEVA VUELTA y comprobar que
    Tiempo vuelta y Distancia vuelta empiezan en 0 mientras los totales siguen. Evidencia: captura.
