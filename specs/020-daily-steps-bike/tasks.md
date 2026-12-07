# Tasks 020 — Pasos del día con la bici

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Rama `main`. Una tarea cada vez.

- [ ] T-01 **Pasos del día y widget** (plan §1–§7): Health Connect, cálculo con tests, widget de la pantalla de
  inicio, sección en Ajustes, franja en Inicio, actualizar tras guardar una sesión.
  Usuario: tests; instalar sin desinstalar; Ajustes → Pasos del día → dar permiso; poner el widget; ver que la cifra
  del móvil coincide con la de Samsung; una sesión con cadenciómetro → al guardar, el widget suma la bici.
  **Estado:** código hecho (2026-12-07, 10.º hilo), sin compilar. Tests esperados 747. Falta la prueba en el S22.
- [ ] T-02 **Vueltas contadas con el contador del sensor** (spec P3): guardar las vueltas acumuladas que mandan los
  cadenciómetros (BLE y ANT+) en vez de sumar rpm. Toca `SensorManager` / `CadenceHub` y la base (migración con
  copia previa). Sin empezar.
