# Spec 012 — Ajustes (un único sitio para configurar la app)

Estado: **borrador, pendiente de aprobación del usuario**. Idea del usuario en el chat (2026-12-03): «cuando pico en la
pantalla principal en Perfil no están todas las configuraciones; debería haber algo donde ponga Ajustes, donde pueda
configurar los pulsómetros, los cadenciómetros, si quiero sonido, el modo Auto…». El usuario pide que el diseño lo
decida el agente («tú sabes más que yo cómo hacer el frontend»): las decisiones de abajo son del agente y se explican.
Rama: `main`. **Empieza cuando la Spec 011 esté cerrada** (las dos tocan la pantalla de Ruta y los servicios).

## Problema
1. El botón **«Perfil»** de la pantalla principal no hace nada: `NavGraph.kt` tiene `// TODO: Settings screen` y la
   ruta `settings` está declarada sin pantalla.
2. Los ajustes están repartidos: sensores en la hoja «Dispositivos» (se abre desde Home, Ruta, Tabata y el
   entrenamiento); Deporte, Vueltas por actividad y Registro bruto solo en las pastillas de la pantalla de Ruta.
3. Sonido y vibración no se pueden configurar: suenan y vibran siempre, en Ruta y en Tabata.

## Decisiones (del agente, 2026-12-03)
- **D1** El botón pasa a llamarse **«Ajustes»** con icono de engranaje. La app no guarda datos personales que enseñar,
  así que «Perfil» confunde.
- **D2** Una pantalla **«Ajustes»** de una columna con cuatro apartados, en orden de uso: Sensores, Ruta Libre, Sonido y
  vibración, Acerca de.
- **D3** Las pastillas de la pantalla de Ruta **se quedan** como acceso rápido antes de Iniciar (cambiar el deporte
  justo antes de salir es habitual). Ajustes y pastillas cambian el mismo valor.
- **D4** Sonido y vibración: **dos interruptores globales**. Configurar cada aviso por separado (voz, vibración, pitido
  o silencio por tipo, visión de la Spec 010) es otra spec.
- **D5** Sin perfil personal (edad, peso, FC máx) en esta spec: hoy nada lo usa. Entrará con las vueltas por zonas de
  pulso.

## Requisitos

### R1 — Acceso
- **RF-1.1** En la pantalla principal, el botón «Perfil» pasa a ser **«Ajustes»** (icono de engranaje) y abre la
  pantalla Ajustes.
- **RF-1.2** Atrás (botón de la pantalla o del sistema) vuelve a la principal. Pulsar dos veces seguidas no abre dos
  pantallas.
- **RF-1.3** Funciona en vertical y horizontal, en el S22 y en la Tab S9.

### R2 — Sensores
- **RF-2.1** Una fila por hueco: **HR1, HR2, C1, C2**, con el nombre (o alias) del aparato asignado a ese hueco, o
  «Sin asignar».
- **RF-2.2** Tocar cualquier fila abre la hoja **«Dispositivos»** que ya existe (asignar hueco, renombrar, olvidar,
  emparejar ANT+/BLE). No se duplica su lógica.
- **RF-2.3** Al cerrar la hoja, las filas enseñan lo nuevo sin salir de Ajustes.

### R3 — Ruta Libre
- **RF-3.1** **Deporte** (Auto / A pie / Bici), **Vueltas por actividad** (Apagado / Suave / Normal / Nerviosa) y
  **Registro bruto** (Sí / No), cada uno con una línea que explica qué hace.
- **RF-3.2** Son los mismos ajustes que las pastillas de la pantalla de Ruta: cambiar uno en Ajustes se ve en la
  pastilla, y al revés. Se aplican al Iniciar la siguiente ruta, como hoy.
- **RF-3.3** Cuando exista el criterio de vueltas de bici (Spec 011, fase B), sale aquí también.

### R4 — Sonido y vibración
- **RF-4.1** Interruptor **«Sonidos»**: apagado, la app no reproduce ningún sonido (pitidos de Tabata, aviso de km de
  la Ruta…). Encendido por defecto.
- **RF-4.2** Interruptor **«Vibración»**: apagado, la app no vibra (km, vuelta manual, cambio de actividad, Tabata).
  Encendido por defecto.
- **RF-4.3** Se guardan en el móvil y valen para Ruta y Tabata, también con una sesión en marcha (desde el siguiente
  aviso).
- **RF-4.4** No cambian los avisos en pantalla (textos arriba).

### R5 — Acerca de
- **RF-5.1** Enseña la versión instalada (la misma que la pantalla principal).

## Fuera de alcance (anotado)
- Perfil personal y zonas de pulso (D5).
- Avisos configurables uno a uno (D4).
- Valores por defecto de Tabata (son la configuración de cada sesión y ya tienen su pantalla).
- Vuelta AUTO configurable (1 / 5 / 10 km).
- Unidades, idioma, tema.
