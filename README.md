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

## Implementado en la base Android actual

- Pantalla Kotlin nativa.
- Servicio de accesibilidad para gestos.
- Botones INICIAR, DETENER y COORDENADAS.
- Campos de coordenadas X/Y.
- Campo de intervalo entre clics (50 a 60000 ms).
- Campo de cantidad de clics; 0 significa ejecución continua.
- Contador de clics y estado de ejecución.
- Solicitud de permisos de accesibilidad y ventana flotante.
- Compilación automatizada mediante GitHub Actions.

## Pendiente

- Panel flotante real y controles para manejarlo sobre otras aplicaciones.
- Pausa configurable y validación de su semántica frente al EXE.
- Funciones Ping y Clicks + Ping.
- Delay y dispersión, después de verificar su comportamiento.
- Guardar/cargar los ocho perfiles.
- Revisar qué funciones de Windows tienen equivalencia posible en Android.

Las prioridades de procesos y el launcher incrustado de Windows no se pueden trasladar literalmente. No se implementarán funciones destinadas a ocultar automatización o evadir sistemas de detección.

**Estado:** la compilación de la estructura inicial fue exitosa. La nueva secuencia de clics está en proceso de compilación y todavía requiere pruebas reales en el teléfono. Una compilación verde no equivale a una aplicación completa.
