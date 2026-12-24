# CiviCraft

Mod para Minecraft 1.21.1 con NeoForge. Sin dependencias de otros mods.

Añade **Meridiano**, un juego de estrategia 4X por turnos sobre un tablero hexagonal hecho de bloques y visto
desde arriba. Se abre con el botón dorado de la pantalla de título.

## Estado

Hecho: creación de partida (forma, tamaño, jugadores, semilla), dos facciones, mapa cilíndrico con polos, cámara de
tablero, minimapa, movimiento de unidades, turnos, guardado, ciudades que crecen, recursos y constructores,
producción con colas, zonas y tropas, combate, conquista de ciudades, murallas, unidades de asedio y niebla de guerra.

Pendiente: tecnologías, condiciones de victoria, multijugador e IA (los rivales aparecen en el mapa, pero no
juegan; ver [Probar contra alguien](#probar-contra-alguien)).

## Turnos

Un turno pasa cuando el jugador quiere o, con **Auto** activado, solo: en cuanto ninguna unidad espera órdenes y todas
las ciudades tienen trabajo. Una unidad deja de esperarlas al gastar sus movimientos, al esperar (hasta el turno
siguiente), al dormir (hasta que se la despierta o se la mueve) o al explorar sola. Con una ciudad abierta, el paso
automático se detiene.

## Niebla de guerra

- Lo que nadie ha explorado es papel en blanco. Lo explorado que ya no se ve queda en penumbra: se recuerdan el terreno
  y las ciudades como estaban, pero no las unidades.
- Las unidades ven a 2 casillas; el jinete de camello, el gólem de nieve y el ghast, a 3. Las ciudades ven su territorio
  y lo que lo rodea.
- Colinas, bosques, selvas y montañas tapan lo que tienen detrás. Desde una colina se ve por encima de colinas y bosques
  llanos; las montañas asoman por encima de todo lo demás, y el ghast mira por encima de cualquier cosa.
- El jinete de camello y el gólem de nieve pueden **explorar solos** (E): cada turno van hacia donde más descubran por
  punto de movimiento, guiándose solo por lo que su jugador conoce. Lo dejan al recibir un golpe, al moverlos a mano o
  cuando no les queda nada a su alcance.
- Solo se puede ordenar ir a casillas exploradas y atacar lo que se ve. Si una unidad topa con alguien oculto, se detiene
  delante. Si una ciudad que no se conocía impide fundar otra, se descubre al intentarlo.

El servidor solo envía a cada jugador lo que sabe. Los bloques también muestran las ciudades como las recuerda.

## Ciudades

- Las funda un colono, que se gasta al hacerlo, a 4 casillas o más de cualquier otra ciudad.
- Empiezan con su casilla y las vecinas. Cada habitante trabaja la casilla que más comida da y consume 2 por turno.
- Con la comida que sobra nacen habitantes. Cada uno añade una casilla de territorio (hasta 3 de distancia) y, hasta
  llegar a diez, una casa de aldea del bioma de la facción.

## Recursos y mejoras

Un constructor mejora hasta 3 casillas del territorio propio y se gasta con la última. Cada obra ocupa su turno. En cada
casilla solo cabe una mejora: la de su recurso o, si no tiene, una mina en colinas y una granja en pradera, llanura o la
tierra natal de la facción. Donde hay bosque, selva, pantano u oasis no se construye.

| Mejora | Efecto | Dónde |
| --- | --- | --- |
| Granja | +1 de comida | Trigo, calabazas y tierra fértil |
| Pasto | +1 de comida y +1 de producción | Cerdos |
| Mina | +1 de producción | Hierro, sculk, lágrimas de ghast y colinas |

| Recurso | La casilla da, además | Dónde aparece |
| --- | --- | --- |
| Trigo | +1 de comida | Pradera, llanura y desierto |
| Calabazas | +1 de comida | Llanura, tundra y nieve |
| Cerdos | +1 de producción | Pradera y llanura |
| Pescado | +2 de comida | Costa y lagos. No tiene mejora |
| Hierro | +1 de producción | Colinas |
| Sculk | +1 de producción | Al pie de las montañas |
| Lágrimas de ghast | +1 de producción | Llanos de desierto, tundra y nieve |

- Los tres últimos son estratégicos: sin explotar al menos uno no se forman gólems de hierro, wardens ni ghasts. Se
  explotan con una mina o fundando encima. El jugador ve arriba cuántos tiene.
- Las tropas de tierra pueden saquear una mejora enemiga al pisarla: gastan el turno y recuperan 25 de vida. En ruinas no
  da nada ni cuenta como explotada, hasta que un constructor la repara (sin gastar obras).
- Si una ciudad se queda sin el recurso de lo que está formando, lo aparta con lo avanzado y sigue con lo siguiente.
- Cada jugador empieza con al menos dos recursos básicos a 2 casillas o menos. Los estratégicos hay que buscarlos.
- Los recursos tienen su propio azar: el terreno de cada semilla es el mismo que antes de que existieran. Las partidas
  guardadas sin ellos también los reciben.

## Producción

Cada ciudad avanza por turno el primer trabajo de su cola (hasta cinco) con su producción: 3 de base más lo que den su
casilla y las que trabaja. Colina, bosque y llanura dan 1 cada uno. Los turnos son los de una ciudad recién fundada en
el desierto; con más producción bajan.

| Proyecto | Coste | Turnos | Requiere | Efecto |
| --- | --- | --- | --- | --- |
| Colono | 9 | 3 | 2 habitantes | Se lleva un habitante y funda otra ciudad |
| Constructor | 10 | 4 | | Mejora casillas |
| Unidad propia de la facción | 8 | 3 | | Exploradora |
| Campamento | 30 | 10 | Una casilla propia | Zona militar: permite tropas y cuartel |
| Miliciano | 12 | 4 | Campamento | Tropa básica |
| Cuartel | 24 | 8 | Campamento | Permite gólems de hierro, wardens y ghasts |
| Gólem de hierro | 24 | 8 | Cuartel y hierro | Tropa pesada |
| Warden | 36 | 12 | Cuartel y sculk | Rompemurallas |
| Ghast domado | 40 | 14 | Cuartel y lágrimas de ghast | Bombardero volador |
| Murallas | 30 | 10 | | Protegen la ciudad hasta que caen |
| Granero | 18 | 6 | | +2 de comida |
| Taller | 24 | 8 | | +2 de producción |

Al quitar un trabajo de la cola se guarda lo avanzado. Los costes están en `core/Project.java`.

## Combate

Con una unidad seleccionada, sus objetivos se marcan en rojo. Al pasar el ratón se ve el resultado exacto (no hay azar) y
con clic derecho se ataca. Atacar gasta todo el movimiento que quede.

| Unidad | Fuerza | Alcance |
| --- | --- | --- |
| Jinete de camello | 10 | Cuerpo a cuerpo |
| Gólem de nieve | 10 | 2 casillas |
| Miliciano | 20 | Cuerpo a cuerpo |
| Warden | 30 | Cuerpo a cuerpo |
| Ghast domado | 25 | 2 casillas |
| Gólem de hierro | 35 | Cuerpo a cuerpo |

- El daño depende de la diferencia de fuerza: `30 · e^(diferencia / 25)`. Colina y bosque dan +3 cada uno a quien
  defiende, y se pierde 1 de fuerza por cada 10 de vida perdida.
- Quien ataca cuerpo a cuerpo recibe la respuesta; a distancia, no.
- Los civiles no luchan: quien los alcanza cuerpo a cuerpo se los queda.
- Una unidad que no se mueve ni ataca recupera 10 de vida por turno, 15 en territorio propio y 20 en una ciudad propia.
- Las ciudades tienen 200 de vida, reparan 20 por turno y se defienden mejor con habitantes y guarnición. Solo una tropa
  cuerpo a cuerpo puede tomarlas: cambian de dueño, pierden un habitante y la cola, y conservan edificios y casas.

### Asedio

- Mientras la muralla (100 de vida) siga en pie, se lleva ella todo el daño y la ciudad se defiende con 8 más de fuerza.
- El warden le hace 1,5 veces su daño, el ghast 0,8 y las demás unidades 0,2.
- Se repara 10 por turno. Si cae, hay que construirla otra vez. Los destrozos se ven en los bloques.
- El ghast vuela: cruza mares y montañas a 1 de movimiento por casilla. No toma ciudades ni captura civiles.

La 1.21.1 no tiene los ghasts domesticables de la 1.21.6, así que se dibuja el ghast clásico con un arnés del color del
jugador y un aldeano encima.

### Probar contra alguien

Mientras no haya IA, `/meridiano jugador 2` (T abre el chat; requiere trucos u operador) te sienta en el lugar de otro
jugador. El turno es común: al pasarlo, pasa para todos.

## Controles

| Acción | Control |
| --- | --- |
| Mover la cámara | WASD, flechas, arrastrar o clic en el minimapa |
| Zoom | Rueda |
| Seleccionar / mover unidad | Clic izquierdo / clic derecho |
| Atacar | Clic derecho en una casilla marcada en rojo |
| Fundar, construir, reparar o saquear | B, o el botón de la unidad |
| Siguiente pendiente / centrar en la selección | Tab / C |
| Esperar / dormir o despertar | Espacio / F |
| Explorar en automático, o dejar de hacerlo | E |
| Encargar algo a una ciudad | Clic en la ciudad y en la lista; Mayús + clic para seguir encargando |
| Pasar turno | Intro |
| Mostrar u ocultar la rejilla / los recursos | G / R |
| Abrir el chat | T |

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
