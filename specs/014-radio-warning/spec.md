# Spec 014 — Aviso antes de Iniciar sin Bluetooth ni pincho ANT+ (y sin GPS en Ruta Libre)

Estado: **aprobada por el usuario en el chat (2026-12-04, ~12:15)**: «sí o sí, cada vez que le voy a dar al play, que
me pregunte hasta en 2 ocasiones que no tengo ni puesto el pincho de ANT+ ni el Bluetooth activado». Rama: `main`.
La interfaz la decide el agente (el usuario se lo deja).

## Motivo (evidencia)
Ruta del 2026-12-04 (`d5de7f7c`, 11:29–12:08, 39:27, 9,14 km, Auto → Bici, BUILD 192): el Bluetooth del S22 estaba
apagado al darle a Iniciar y la app no dijo nada. Sin pulso ni cadencia hasta las 11:58 (encendió el Bluetooth a
mitad):
- Auto se quedó **A pie** 28 minutos (sin cadenciómetro no puede pasar a Bici) y las vueltas por actividad salieron
  «Corriendo» / «Andando» en una ruta en bici.
- Las vueltas por zonas (spec 013) empezaron al llegar el primer pulso (11:57:48).
- El Garmin del usuario sí grabó el pulso de toda la ruta (`documentos/rutas/MontanaArinaga.fit`): es la misma
  banda (XOSS), con diferencias de ±1 lpm de media donde coinciden.

## Decisiones (agente)
- **D1** Solo avisa cuando **no hay ninguna vía** para los sensores: Bluetooth apagado **y** ningún pincho ANT+
  enchufado. Con una de las dos, nada (los sensores pueden llegar por esa).
- **D2** Pincho ANT+ = un aparato USB del fabricante de los pinchos ANT (Dynastream / Garmin, `0x0FCF`). Los
  móviles con ANT+ integrado (el S22 y la Tab S9 no lo tienen) no se detectan: con el Bluetooth apagado saldría el
  aviso igual (aceptado).
- **D3** Dos avisos seguidos, los dos al darle a Iniciar (RF-1):
  1. «Sin Bluetooth ni ANT+» con **Activar Bluetooth** (botón principal), **Iniciar sin sensores** y Cancelar.
  2. Si se elige «Iniciar sin sensores»: «¿Iniciar sin sensores?» con **Activar Bluetooth** (principal) e
     **Iniciar igualmente**.
- **D4** «Activar Bluetooth» abre la petición del sistema para encenderlo. Si queda encendido, la sesión **empieza
  sola**; si no, no empieza (se puede volver a pulsar Iniciar y salen otra vez los avisos).
- **D6** (2026-12-04, tras la primera prueba) Los botones van **uno debajo de otro, a todo el ancho**: «Activar
  Bluetooth» (relleno), justo debajo «Iniciar sin sensores» / «Iniciar igualmente» (con borde) y «Cancelar» (texto).
  Antes «Iniciar sin sensores» y «Cancelar» se veían poco y «Cancelar» salía cortado.
- **D5** Vale para **Ruta Libre** y para el **Timer Tabata** (los dos botones de Iniciar). Reanudar tras una pausa no
  avisa.
- **D7** (2026-12-04, ~12:55, pedido por el usuario tras la segunda prueba: había apagado también la ubicación, la
  activó a mitad, tardó más de 20 s y no cogió el GPS hasta pulsar refrescar) **Aviso de GPS, solo en Ruta Libre**
  (en Tabata no): si la ubicación del móvil está apagada, al pulsar Iniciar sale **antes** que el de Bluetooth un
  aviso «Sin GPS» con **Activar GPS** (principal), **Iniciar sin GPS** y Cancelar, con los botones como en D6.
  - «Activar GPS» abre la ventana del sistema de Google Play para encender la ubicación (un toque, como la del
    Bluetooth); si no se puede, abre los ajustes de ubicación. Si al volver está encendida, sigue con el Bluetooth
    (RF-1) y, si no hace falta aviso, empieza sola; si sigue apagada, no empieza.
  - «Iniciar sin GPS» sigue con el Bluetooth (RF-1): si también falta, salen sus avisos; si no, empieza.
  - Un solo aviso de GPS (no dos): el doble era para los sensores, que es lo que pidió el usuario.

## Requisitos
- **RF-1.1** Al pulsar Iniciar, si se cumple D1, sale el primer aviso y la sesión no empieza hasta elegir.
- **RF-1.2** Textos: aviso 1, título «Sin Bluetooth ni ANT+» (cambiado a petición del usuario, 2026-12-04), texto «No vas a tener pulso ni cadencia (ni
  vueltas por zonas). Enciende el Bluetooth o enchufa el pincho.»; aviso 2, título «¿Iniciar sin sensores?», texto
  «Esta sesión se grabará sin pulso ni cadencia.»
- **RF-1.3** Con Bluetooth o pincho, Iniciar arranca como siempre, sin ningún aviso.
- **RF-1.4** Logcat (etiqueta `RadioWarning`): «Iniciar: sin Bluetooth ni ANT+ → aviso 1», «→ aviso 2»,
  «→ iniciada sin sensores» y «→ Bluetooth activado, iniciada».

- **RF-2.1** Ruta Libre, ubicación apagada: al pulsar Iniciar sale el aviso de GPS (D7) antes que nada.
- **RF-2.2** Textos: título «Sin GPS», texto «Sin ubicación no hay distancia, velocidad, mapa ni vueltas por
  kilómetro. Activa el GPS antes de salir.»; botones «Activar GPS», «Iniciar sin GPS», «Cancelar».
- **RF-2.3** Logcat (`RadioWarning`): «Iniciar: sin GPS → aviso GPS», «→ GPS activado», «→ GPS sin activar, no se
  inicia» y «→ sigue sin GPS».

## Fuera de alcance
- Avisos con la sesión en marcha (por ejemplo, si se apaga el Bluetooth a mitad o si no llega pulso).
- **Unir el pulso de otra grabación (.fit de Garmin) a una sesión**: posible (mismos segundos y misma banda), pero es
  otra spec (importar un archivo, tocar lecturas y vueltas guardadas).
