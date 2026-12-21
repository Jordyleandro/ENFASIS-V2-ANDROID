# ENFASIS V2 para Android

Proyecto independiente para adaptar el programa Windows **SOFTWARE ENFA$I$ [V2]** a Android y al teléfono Motorola Moto G54 5G.

## Equivalencias de controles

- F1 se reemplaza por el botón **INICIAR**.
- F2 se reemplaza por el botón **DETENER**.
- F3 se reemplaza por el botón **COORDENADAS**.
- BoomBang se ejecuta por separado; no se incrusta dentro de esta aplicación.
- Este proyecto no comparte código con AUTOCLIKER SCG-92.

## Funciones identificadas en el EXE original

La inspección de cadenas del ejecutable confirma referencias a:

- Interval, Clicks, Pausa y Ping.
- Clicks + Ping y MouseEvent.
- Forzar coordenadas.
- Delay, AntiBlock y Dispersion.
- Ocho perfiles CONFIG[1] a CONFIG[8].
- Selector de prioridad y lista/refresco de procesos.
- Lanzador de BoomBang.

La inspección de cadenas no revela por sí sola la lógica exacta de cada control. Se debe verificar el comportamiento antes de afirmar que una equivalencia Android es idéntica.

## Implementado en la base Android

- Pantalla Kotlin nativa.
- Servicio de accesibilidad para gestos.
- Botones INICIAR, DETENER y COORDENADAS.
- Campos de coordenadas X/Y.
- Intervalo configurable entre 50 y 60000 ms.
- Cantidad de clics; 0 significa ejecución continua.
- Contador de clics y estado de ejecución.
- Panel flotante arrastrable con INICIAR, PAUSAR/REANUDAR, DETENER, acceso a COORDENADAS, acceso a BoomBang.TV y cierre.
- Indicador de conexión TCP a boombang.tv también visible en el panel flotante; es una medición de conexión HTTPS, no el ping interno del juego ni un ajuste automático de clics.
- Acceso directo para abrir BoomBang.TV en el navegador desde la pantalla principal.
- Permisos de accesibilidad y ventana flotante.
- Guardado y recuperación de los últimos ajustes.
- Ocho perfiles CONFIG[1] a CONFIG[8], con botones separados para guardar y cargar; ahora también guardan la configuración de pausa automática.
- Un único motor de clics compartido por la pantalla principal y el panel flotante.
- Compilación automatizada mediante GitHub Actions.

## Pendiente de adaptación y pruebas

- Pausa manual y reanudación implementadas. Se añadió una adaptación Android de pausa automática: descansar durante una duración configurada después de cada cantidad de clics. Su equivalencia exacta con el control Pausa del EXE queda pendiente de contrastar con el comportamiento original.
- Indicador de tiempo de conexión TCP hacia boombang.tv (no equivale al ping interno del juego); queda pendiente reconstruir Clicks + Ping.
- Delay y dispersión, después de verificar su comportamiento.
- Revisar qué funciones de Windows tienen equivalencia posible en Android.
- Pruebas de funcionamiento real en el teléfono y mejoras del panel flotante.

Las prioridades de procesos y el launcher incrustado de Windows no se pueden trasladar literalmente. No se implementarán funciones destinadas a ocultar automatización o evadir sistemas de detección.

**Estado:** la compilación de la estructura y del panel flotante fue exitosa. Los cambios más recientes de motor compartido y perfiles están en proceso de compilación y todavía requieren pruebas reales en el teléfono. Una compilación verde no equivale a una aplicación completa.
