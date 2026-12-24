# CiviCraft

Mod para Minecraft 1.21.1 con NeoForge. Sin dependencias de otros mods.

Añade **Meridiano**, un juego de estrategia 4X por turnos sobre un tablero hexagonal hecho de bloques y visto
desde arriba. Se abre con el botón dorado de la pantalla de título.

## Estado

Hecho: creación de partida (forma, tamaño, jugadores, semilla), dos facciones, mapa cilíndrico con polos, cámara de
tablero, minimapa, movimiento de unidades, turnos, guardado, ciudades que crecen y producción con colas, zonas y tropas.

Pendiente: combate (las tropas ya se mueven, pero no luchan), recursos, niebla de guerra, tecnologías, multijugador e IA (los rivales aparecen en el
mapa, pero no juegan).

## Turnos

Un turno pasa cuando el jugador quiere o, con **Auto** activado, solo: en cuanto ninguna unidad espera órdenes y todas
las ciudades tienen trabajo. Una unidad deja de esperarlas al gastar sus movimientos, al esperar (hasta el turno siguiente) o al dormir (hasta que se la
despierta o se la mueve). Con una ciudad abierta, el paso automático se detiene.

## Ciudades

- Las funda un colono, que se gasta al hacerlo, a 4 casillas o más de cualquier otra ciudad.
- Empiezan con su casilla y las vecinas. Cada habitante trabaja la casilla que más comida da y consume 2 por turno.
- Con la comida que sobra nacen habitantes. Cada uno añade una casilla de territorio (hasta 3 de distancia) y, hasta
  llegar a diez, una casa de aldea del bioma de la facción.

## Producción

Cada ciudad avanza por turno el primer trabajo de su cola (hasta cinco) con su producción: 3 de base más lo que den su
casilla y las que trabaja. Colina, bosque y llanura dan 1 cada uno. Los turnos son los de una ciudad recién fundada en
el desierto; con más producción bajan.

| Proyecto | Coste | Turnos | Requiere | Efecto |
| --- | --- | --- | --- | --- |
| Colono | 9 | 3 | 2 habitantes | Se lleva un habitante y funda otra ciudad |
| Unidad propia de la facción | 8 | 3 | | Exploradora |
| Campamento | 30 | 10 | Una casilla propia | Zona militar: permite tropas y cuartel |
| Miliciano | 12 | 4 | Campamento | Tropa básica |
| Cuartel | 24 | 8 | Campamento | Permite gólems de hierro |
| Gólem de hierro | 24 | 8 | Cuartel | Tropa pesada |
| Granero | 18 | 6 | | +2 de comida |
| Taller | 24 | 8 | | +2 de producción |

Al quitar un trabajo de la cola se guarda lo avanzado. Los costes están en `core/Project.java`.

## Controles

| Acción | Control |
| --- | --- |
| Mover la cámara | WASD, flechas, arrastrar o clic en el minimapa |
| Zoom | Rueda |
| Seleccionar / mover unidad | Clic izquierdo / clic derecho |
| Fundar ciudad | B, o el botón del colono |
| Siguiente pendiente / centrar en la selección | Tab / C |
| Esperar / dormir o despertar | Espacio / F |
| Encargar algo a una ciudad | Clic en la ciudad y en la lista; Mayús + clic para seguir encargando |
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
