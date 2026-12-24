# CiviCraft

Mod para Minecraft 1.21.1 con NeoForge. Sin dependencias de otros mods.

Añade **Meridiano**, un juego de estrategia 4X por turnos sobre un tablero hexagonal hecho de bloques y visto
desde arriba. Se abre con el botón dorado de la pantalla de título.

## Estado

Hecho: creación de partida (forma, tamaño, jugadores, semilla), dos facciones, mapa cilíndrico con polos, cámara de
tablero, minimapa, movimiento de unidades, turnos, guardado y ciudades que crecen.

Pendiente: producción, recursos, combate, niebla de guerra, tecnologías, multijugador e IA (los rivales aparecen en el
mapa, pero no juegan).

## Turnos

Un turno pasa cuando el jugador quiere o, con **Auto** activado, solo: en cuanto ninguna unidad espera órdenes. Una
unidad deja de esperarlas al gastar sus movimientos, al esperar (hasta el turno siguiente) o al dormir (hasta que se la
despierta o se la mueve). Con una ciudad abierta, el paso automático se detiene.

## Ciudades

- Las funda un colono, que se gasta al hacerlo, a 4 casillas o más de cualquier otra ciudad.
- Empiezan con su casilla y las vecinas. Cada habitante trabaja la casilla que más comida da y consume 2 por turno.
- Con la comida que sobra nacen habitantes. Cada uno añade una casilla de territorio (hasta 3 de distancia) y, hasta
  llegar a diez, una casa de aldea del bioma de la facción.

## Controles

| Acción | Control |
| --- | --- |
| Mover la cámara | WASD, flechas, arrastrar o clic en el minimapa |
| Zoom | Rueda |
| Seleccionar / mover unidad | Clic izquierdo / clic derecho |
| Fundar ciudad | B, o el botón del colono |
| Siguiente pendiente / centrar en la selección | Tab / C |
| Esperar / dormir o despertar | Espacio / F |
| Pasar turno | Intro |
| Mostrar u ocultar la rejilla | G |

## Código

| Paquete | Contenido |
| --- | --- |
| `core` | Reglas y generación de mapas en Java puro, con tests. No depende de Minecraft |
| `world` | Convierte el mapa y las ciudades en bloques. El mundo se repite cada vuelta en el eje X |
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
