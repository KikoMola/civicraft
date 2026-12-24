# CiviCraft

Mod para Minecraft 1.21.1 con NeoForge. Sin dependencias de otros mods.

Añade **Meridiano**, un juego de estrategia 4X por turnos sobre un tablero hexagonal hecho de bloques y visto
desde arriba. Se abre con el botón dorado de la pantalla de título.

## Estado

Hecho: creación de partida (forma, tamaño, jugadores, semilla), dos facciones, mapa cilíndrico con polos, cámara de
tablero, minimapa, movimiento de unidades, turnos y guardado.

Pendiente: ciudades, recursos, combate, niebla de guerra, tecnologías, multijugador e IA (los rivales aparecen en el
mapa, pero no juegan).

## Controles

| Acción | Control |
| --- | --- |
| Mover la cámara | WASD, flechas, arrastrar o clic en el minimapa |
| Zoom | Rueda |
| Seleccionar / mover unidad | Clic izquierdo / clic derecho |
| Siguiente unidad / centrar en ella | Tab / C |
| Pasar turno | Intro |
| Mostrar u ocultar la rejilla | G |

## Código

| Paquete | Contenido |
| --- | --- |
| `core` | Reglas y generación de mapas en Java puro, con tests. No depende de Minecraft |
| `world` | Convierte el mapa en bloques. El mundo se repite cada vuelta en el eje X |
| `game`, `network` | Partida en el servidor, guardado y mensajes |
| `client` | Cámara, dibujo del tablero y pantallas |

Basado en la plantilla oficial [MDK-1.21.1-ModDevGradle](https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle).

## Desarrollo

Requiere JDK 21. En Windows, usa `gradlew.bat` en lugar de `./gradlew`.

| Comando | Qué hace |
| --- | --- |
| `./gradlew runClient` | Abre Minecraft con el mod cargado |
| `./gradlew runServer` | Arranca un servidor dedicado con el mod |
| `./gradlew test` | Pasa los tests del núcleo |
| `./gradlew build` | Genera el `.jar` en `build/libs/` |

Documentación de NeoForge para 1.21.1: https://docs.neoforged.net/docs/1.21.1/gettingstarted/
