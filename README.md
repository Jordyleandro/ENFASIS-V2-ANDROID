# ENFASIS V2 para Android

Proyecto independiente para adaptar el programa Windows **SOFTWARE ENFA$I$ [V2]** a Android.

## Reglas de adaptación confirmadas

- F1 se reemplaza por el botón **INICIAR**.
- F2 se reemplaza por el botón **DETENER**.
- F3 se reemplaza por el botón **COORDENADAS**.
- BoomBang se ejecutará por separado; no se incrusta dentro de la aplicación.
- Este proyecto no comparte código con AUTOCLIKER SCG-92.

## Elementos identificados en el ejecutable original

La inspección de cadenas del EXE confirma controles y funciones llamados:

- Interval, Clicks, Pausa y Ping.
- Clicks + Ping y MouseEvent.
- Forzar coordenadas.
- Delay, AntiBlock y Dispersion.
- Ocho perfiles CONFIG[1] a CONFIG[8].
- Selector de prioridad y lista/refresco de procesos.
- Lanzador de BoomBang.

La adaptación Android debe revisar cada elemento antes de decidir cómo representarlo. Las funciones propias de Windows (prioridad de procesos, lista de procesos y launcher incrustado) no se trasladan literalmente.

## Estado actual

Primera estructura Android creada:
- Kotlin / Android Gradle.
- Paquete `com.enfasis.v2`.
- Servicio de accesibilidad con capacidad de gestos.
- Pantalla inicial con los tres botones equivalentes a F1/F2/F3.
- Campos iniciales X/Y y acceso a ajustes de permisos.
- Flujo de GitHub Actions para compilar APK debug.

**Todavía no es una versión funcional completa ni se ha validado una compilación.** El botón INICIAR de esta base ejecuta un toque de prueba en las coordenadas indicadas; DETENER aún no controla una secuencia. El panel flotante, los perfiles y el resto de opciones se implementarán después de verificar el comportamiento original y probar cada etapa.
