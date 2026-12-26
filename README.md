# CiviCraft

Mod para Minecraft 1.21.1 con NeoForge. Sin dependencias de otros mods.

Añade **Meridiano**, un juego de estrategia 4X por turnos sobre un tablero hexagonal hecho de bloques y visto
desde arriba. Se abre con el botón dorado de la pantalla de título.

Descárgalo en [Releases](https://github.com/KikoMola/civicraft/releases/latest) y cópialo en la carpeta `mods`. Las
reglas, explicadas para jugar, están en la [wiki](https://civicraft-wiki.vercel.app/).

*In English: a turn-based 4X inside Minecraft. The mod is fully translated, and so is the
[wiki](https://civicraft-wiki.vercel.app/en/).*

## Estado

Hecho: creación de partida ([mundo](#mundos), forma, tamaño, jugadores, semilla), [facciones](#facciones) con tropas y
habilidades propias, mapa cilíndrico con polos, cámara de tablero, minimapa, movimiento de unidades, turnos, guardado,
ciudades que crecen, recursos y constructores, producción con colas, zonas, [maravillas](#maravillas) y tropas, combate,
conquista de ciudades, murallas, unidades de asedio, niebla de guerra, tecnologías, barcos, religión, victorias militar,
científica y religiosa, [diplomacia](#diplomacia), [multijugador](#multijugador), [rivales que lleva la
máquina](#rivales), que hacen la guerra y buscan la victoria, [bárbaros](#bárbaros) para quien los quiera,
[ciudades-estado](#ciudades-estado) neutrales y una [enciclopedia](#ayuda) con consejos para quien empieza.

## Facciones

Todas comparten el árbol de tecnologías y casi todas tienen una **tierra de origen**, donde moverse cuesta siempre 1 y
cada casilla da al menos 2 de comida. Las distinguen una habilidad y tres tropas propias: un explorador, una tropa
temprana y una pesada. Cada tropa tiene como mucho una rareza.

| Facción | Tierra | Habilidad |
| --- | --- | --- |
| Liga del Siroco | Desierto | Cada ciudad gana 1 de producción por cada recurso distinto que explote |
| Hermandad de la Ventisca | Tundra y nieve | Ciudades con 2 de comida y 5 de fuerza más, que reparan el doble (también murallas) |
| Comuna de la Pradera | Pradera | Sus ciudades necesitan una cuarta parte menos de comida para crecer |
| Clanes de la Sabana | Llanura | Sus colonos no le quitan ningún habitante a la ciudad (que sigue necesitando dos) |
| Custodios de la Taiga | Bosque, en cualquier clima | Sus tropas luchan con 5 de fuerza más dentro de un bosque |
| Hueste del Estandarte (saqueadores) | Colinas, en cualquier clima | Saquear una mejora adelanta 6 de producción en su ciudad más cercana; tomar una ciudad, 20. Necesitan un 15 % más de comida para crecer |
| Tesoro de Hocicorroto (piglins) | Selva, en cualquier clima | Paga la mitad por todo lo que compra con [esmeraldas](#economía), y saca 2 más de cada ciudad y 1 de cada mina sin saquear |
| Cónclave del Vacío (endermen) | Ninguna: las casillas difíciles le cuestan 1 menos | Sus civiles y exploradores van de una ciudad suya a otra por 1 de movimiento |

| Facción | Explorador | Tropa temprana | Tropa pesada |
| --- | --- | --- | --- |
| Siroco | Jinete de camello: rápido | Gatos callejeros: sigilosos | Sniffer: desentierra comida |
| Ventisca | Gólem de nieve: ataca a 2 casillas | Cabra montesa: empuja | Oso polar: más fuerte en casa |
| Pradera | Jinete: el más rápido | Abejas: vuelan y envenenan | Vacas: cargan |
| Sabana | Guacamayo: vuela | Llama: ataca a 2 casillas | Armadillo: encaja los golpes |
| Taiga | Zorro: ladrón | Lobos: cazan en grupo | Panda: lento y demoledor |
| Saqueadores | Patrulla: ataca a 2 casillas | Vindicador: furia | Devastador: rompe murallas |
| Piglins | Jinete de strider: anda sobre el agua y la lava | Hoglin: estampida | Piglin bruto: implacable |
| Endermen | Enderman: se teletransporta | Endermites: parásitos | Shulker: hace levitar |

- **Sigilo** (gatos): los rivales solo los ven desde la casilla de al lado, también junto a sus ciudades.
- **Embestida** (cabra): si la tropa atacada aguanta el golpe y detrás hay sitio, retrocede una casilla.
- **Olfato** (sniffer): en el territorio de una ciudad propia, le da 3 de comida por turno. Dos no encuentran más.
- **Territorial** (oso polar): 8 de fuerza más dentro del territorio propio, ataque o defienda.
- **Veneno** (abejas): la víctima pierde 10 de vida al empezar cada uno de sus 2 turnos siguientes, y no se cura
  mientras tanto. No remata a nadie: siempre deja 1 de vida.
- **Carga** (vacas): 4 de fuerza más por cada casilla que recorran antes de embestir, hasta 8.
- **Caza en grupo** (lobos): al [cercar](#cerco) a su presa valen por dos.
- **Coraza** (armadillo): cuando le atacan, recibe la mitad de daño.
- **Ladrón** (zorro): al saquear una mejora, adelanta 8 de producción de lo que esté haciendo la ciudad propia más
  cercana.
- **Furia** (vindicador): 4 de fuerza más cuando ataca él.
- **Pies de strider** (jinete): cruza costas y lagos a pie, sin embarcar, y la orilla de la lava no le quema.
- **Estampida** (hoglin): si mata a quien ataca, conserva 1 de movimiento y puede volver a atacar.
- **Implacable** (piglin bruto): las heridas no le quitan fuerza.
- **Teletransporte** (enderman): salta por encima de mares, montañas y tropas. Cuesta 1 por casilla de distancia y tiene
  que caer en tierra libre.
- **Parásitos** (endermites): al atacar a una unidad recuperan la mitad del daño que le hacen.
- **Levitación** (shulker y porteador): dispara a 2 casillas, y su víctima empieza el turno siguiente con 1 solo de
  movimiento.

Las **perlas de ender** de los endermen: un civil o un explorador que esté en una de sus ciudades puede pasar a
cualquier otra de las suyas como si estuviera al lado. Las tropas van andando. Su bombardero no es un ghast, sino una
cría de dragón, que hace lo mismo.

Al pasar el ratón por la ficha de una unidad se lee lo que hace.

## Mundos

Se elige al crear la partida, y no se pasa de uno a otro: cada partida se juega entera en uno. Los terrenos, los
recursos y las tropas comunes son los mismos y rinden igual, aunque cambien de aspecto y de nombre, y cualquier facción
puede jugar en cualquiera.

| Mundo | Mares | Clima | Regla propia |
| --- | --- | --- | --- |
| Superficie | Agua | En franjas, de los polos al ecuador | |
| Nether | Lava | Repartido al azar, sin franjas | La orilla quema |
| El End | Vacío, sin barcos | Repartido al azar, sin franjas | Portales entre las islas |

En el **Nether**, una tropa de tierra que acabe el turno pegada a la lava pierde 10 de vida y no descansa. No remata a
nadie: siempre deja 1. En territorio propio no quema, ni a quien vuela, navega o va en strider, ni a los bárbaros. La
ficha de cada casilla avisa de las que queman, y las rutas las rodean si el rodeo cuesta 1 de movimiento o menos.

En **El End** el mar es vacío: solo lo cruza quien vuela o se teletransporta, y no hay barcos, peces ni prismarina. Cada
isla de 8 casillas o más tiene un **portal**, y las grandes, dos o más (uno por cada 250 casillas). Todos están unidos
entre sí:

- Quien esté en un portal puede pasar a cualquier otro que conozca y esté libre por 1 de movimiento. Sirve para atacar:
  quien vigila un portal vigila la entrada a su isla.
- Desde un portal se ven todos los demás y las casillas que los rodean.
- En su casilla no se funda ni se levanta ninguna zona.

| En la superficie | En el Nether | En El End |
| --- | --- | --- |
| Pradera, llanura, desierto | Nilio carmesí, páramo de netherrack, valle de almas | Micelio, piedra del End, llano de calcita |
| Tundra, nieve | Piedra negra, deltas de basalto | Tierra umbría, campo de amatista |
| Bosque, selva | Bosque distorsionado, bosque carmesí | Bosque coral, bosque de cristal |
| Pantano, oasis | Magma, claro de luz | Grietas de ender, jardín de luz |
| Trigo, calabazas, ganado | Verrugas, hongos, hoglins | Fruta coral, flores corales, vacas seta |
| Hierro, peces, prismarina | Restos ancestrales, crema de magma, núcleos de magma | Obsidiana llorosa |
| Barca, delfín, guardianes | Strider de carga, cría de strider, guardianes de magma | |

## Turnos

Un turno pasa cuando el jugador quiere o, con **Auto** activado, solo: en cuanto ninguna unidad espera órdenes, todas
las ciudades tienen trabajo y hay algo en investigación. Una unidad deja de esperarlas al gastar sus movimientos, al
esperar (hasta el turno siguiente), al dormir (hasta que se la despierta o se la mueve), al explorar sola o al ir de
camino a un sitio lejano. Con una ciudad abierta, el paso automático se detiene.

Con una unidad seleccionada, pasar el ratón por una casilla dibuja el **camino** hasta ella: lo que cuesta cada paso, un
anillo donde acaba cada turno y, en un panel, lo que gasta o en cuántos turnos llega. Lo que se anda este turno sale en
claro y el resto en dorado; si se va a atacar, el último tramo es rojo. El clic derecho en una casilla a varios turnos
**manda la unidad hasta allí**: sigue sola cada turno, por donde sea más corto según lo que su jugador conoce. Se para
al llegar, al recibir un golpe, si no puede seguir o si aparece una tropa ajena a 2 casillas o en mitad del camino.

Con más gente, los turnos son simultáneos: todos juegan a la vez y el turno pasa cuando han terminado todos los que
están conectados y siguen en la partida. El botón dice cuántos han acabado y, al pasar el ratón, a quién se espera.
Mientras tanto se puede volver al turno (Intro o el mismo botón). Si dos quieren lo mismo, se lo lleva el primero.

## Rivales

A los jugadores que no lleva nadie los lleva la máquina. Juegan cuando han terminado todas las personas, justo antes de
que pase el turno, con las mismas reglas y las mismas órdenes. No hacen trampas: deciden solo con lo que sabe su
jugador, así que lo que tapa la niebla también se lo tapa a ellos, y no reciben ninguna ventaja.

- **Exploran** por tierra y, en cuanto saben navegar, por mar.
- **Fundan** donde hay buena comida, producción y recursos estratégicos que les falten. Si no les queda sitio en su
  costa, cruzan a otra en barca.
- **Producen** según lo que necesiten: colonos mientras haya sitio, constructores, edificios, un campamento cada tres
  ciudades y tropas para cubrirlas. Las ciudades que hacen frontera con otro pueblo levantan murallas.
- **Investigan** antes lo que más aporta a sus tierras para lo que cuesta.
- **Se defienden**: dejan una tropa en cada ciudad, retiran a los civiles del peligro y atacan a quien entre en sus
  tierras si les compensa.
- **Hacen la guerra**: eligen la ciudad ajena que más vale para lo que cuesta llegar a ella y tomarla (antes una capital
  o una con un portal del End), se reúnen en su ciudad más próxima, salen cuando son bastantes y no la asaltan hasta que
  están delante las que hacen falta. Contra una ciudad muy defendida insisten si son más del doble. Si les sobran
  tropas, van a por varias a la vez. Primero atacan las que disparan y después las que se pegan a la ciudad, y las que
  no caben a su alrededor se unen. Saquean lo que pisan, y las heridas vuelven a casa. A sus exploradores, cuando ya no
  les queda nada por ver, les buscan una montura.
- **Invaden por mar** cuando no hay ningún objetivo al que ir a pie y conocen la ruta. Arman hasta ocho barcas y tres
  guardianes que las escoltan, y embarcan antes a las tropas más fuertes. La flota espera cerca de casa hasta que lleva
  cinco tropas (o tres, si se le hace tarde), zarpa junta, desembarca en las playas próximas a la ciudad y la asalta
  desde allí. Los barcos de guerra disparan a lo que se ponga a tiro.
- **Buscan la victoria** cada uno a su manera, que depende de la semilla y se reparte entre los jugadores: el
  conquistador forma el triple de tropas, el sabio va directo a El End y el predicador manda clérigos a las ciudades de
  los demás, también en barca. Desde el turno 160, quien no haya ganado así prueba también con la ciencia.

Los ataques de los rivales se ven uno detrás de otro. Mientras tanto, el botón de pasar turno dice **Juegan los
rivales…**: con él, o con Intro, te saltas los que falten. Los que hagan entre ellos solo se representan si los tienes
en pantalla. Los paneles de la ciudad y de la unidad se apartan hasta que terminan, para que se vea el ataque.

Al crear la partida se elige cómo juegan todos. El nivel no cambia las reglas ni les da nada, solo cómo deciden:

| Nivel | Van a por las ciudades ajenas | Encargan algo a una ciudad parada | Tropas |
| --- | --- | --- | --- |
| Tranquilos | Desde el turno 81 | Cada 4 turnos | La mitad |
| Normales | Desde el turno 41 | Cada 2 turnos | Todas |
| Despiadados | En cuanto pueden | Cada turno | Todas |

Si les atacan una ciudad o les quitan una, empiezan antes. Están en `core/Skill.java`.

A quien se desconecta no lo sustituye la máquina: su sitio sigue siendo suyo. Al liberarlo pasa a llevarlo ella, y quien
entra después se queda con su imperio como esté.

## Diplomacia

Los pueblos están en paz cuando se encuentran, es decir, cuando uno ve una unidad o una ciudad del otro. Con N se abre
la lista de los que conoces: ciudades, tropas y tecnologías de cada uno, con quién está en guerra y qué se le puede
decir.

- **En paz** no se ataca a nadie: ni unidades, ni ciudades, ni mejoras. La excepción son los clérigos ajenos, a los que
  una tropa puede apartar si están en la tierra de su pueblo.
- **Fronteras**: empiezan cerradas, y cada pueblo se las abre o se las cierra a cada uno de los demás cuando quiere. Si
  están cerradas no entran tropas, civiles ni barcos; solo los exploradores, los clérigos y los comerciantes. Al
  cerrarlas, quien estuviera dentro sale por el sitio más cercano, igual que si la ciudad crece y le pilla dentro. Los
  clérigos de un pueblo que tiene la frontera cerrada convencen a uno menos en cada sermón.
- **Guerra**: se declara y empieza en el momento, después de que cada uno saque sus tropas de la tierra del otro.
- **Paz**: se puede ofrecer desde el quinto turno de guerra. La oferta dura 3 turnos; si la rechazan, hay que esperar
  otros 3 para repetirla. Al firmarla cada uno vuelve a su tierra y hay **10 turnos de tregua**, en los que nadie puede
  declarar la guerra al otro.
- **Agravios**: lo que un pueblo te hace se lo guardas, hasta 150 puntos, y baja 1 por turno. Los demás pueblos que
  os conozcan a los dos guardan la mitad, salvo los que estén en guerra con la víctima.
- **Denuncia**: dice ante todos que no soportas a otro. A los 5 turnos ya le puedes declarar una guerra formal, y vale
  durante 30.
- **Bárbaros**: no hablan con nadie.
- **Ciudades-estado**: se les puede hacer un regalo, declarar la guerra u ofrecer la paz. Ver [más
  abajo](#ciudades-estado).

| Lo que haces | Agravios |
| --- | --- |
| Declarar la guerra por sorpresa | 50 |
| Declararla habiéndolo denunciado 5 turnos antes | 20 |
| Declararla con causa justa: le guardas 50 o más, o tiene una expedición de camino a El End | 0 |
| Tomar su capital | 50 |
| Tomar otra ciudad suya, si no era tuya de origen | 25 |
| Tomar una ciudad-estado: te lo guardan, a la mitad, los pueblos que la conozcan | 40 |
| Convertir a tu fe una ciudad suya | 10 |
| Saquear una mejora | 3 |

### Tratos

Con **Negociar**, debajo del retrato de cada líder, se abre la mesa: a un lado lo que das y al otro lo que pides. La
máquina dice en el momento si acepta o cuántas esmeraldas le faltan, y con «¿Qué lo haría justo?» ajusta ella el precio.
A una persona le llega como aviso y tiene 3 turnos para contestar.

| Se puede poner | Cómo funciona | Llega con |
| --- | --- | --- |
| Esmeraldas | De una vez, las que tengas | Trueque |
| Esmeraldas cada turno | Hasta 30 por turno, durante 15 turnos | Trueque |
| Hierro, sculk, lágrimas de ghast o prismarina | Un yacimiento que explotes, durante 15 turnos. No se revende | Trueque |
| Mapas | Todo lo que ha explorado quien los da | Trueque |
| Abrir la frontera | 15 turnos sin poder cerrarla | Primeros gobiernos |
| Ciudades | Cualquiera menos la capital. Sigue como estaba | Censo |
| Entrar en una guerra | Contra un pueblo con el que ya luche quien lo pide | Mercenarios |

La idea la tiene que saber quien propone. En guerra, desde el quinto turno, un trato es también la paz: así se cobra una
victoria, o se compra una salida. Declarar la guerra con un trato en marcha suma **30 agravios**. Lo que regalas de más
le cae bien, 1 punto por cada 10 esmeraldas hasta 20, y se le va olvidando.

Los rivales también proponen: compran lo que les falta, venden lo que les sobra, pagan por una paz que necesitan y
buscan quien les ayude en una guerra. Está en `core/Deal.java`, `core/Haggler.java` (cuánto vale cada cosa para cada
uno) y `core/Broker.java` (qué se les ocurre).

### Amistades y alianzas

En la misma mesa de negociar, en la franja **Entre los dos**:

- **Amistad** (con la idea Primeros gobiernos, 15 turnos): no se pueden atacar ni denunciar. Una máquina la firma con
  una opinión de +25 o más.
- **Alianza** (con Nobleza, 20 turnos, solo entre amigos): ven lo mismo, se dejan pasar y, si atacan a uno, el otro
  entra en la guerra. Una máquina la firma con +45. Al acabar siguen siendo amigos, y en los 5 últimos turnos se puede
  renovar.

| Alianza | Lo que da a los dos |
| --- | --- |
| De saber | Un 10 % más de ciencia |
| De comercio | 4 esmeraldas por turno |
| De armas | 3 de fuerza contra los enemigos comunes |
| De fe | Sus clérigos no se quitan ciudades, y a los de los demás les cuesta más |

Cada pueblo puede tener una de cada clase. No cabe con denuncias ni con 20 agravios o más entre los dos. Romperla antes
de tiempo son **40 agravios** y 5 turnos de tregua, salvo que el otro tenga una expedición de camino al End: entonces
nadie lo tiene en cuenta, y quien esté en guerra con él lucha con 3 más de fuerza. La victoria no se comparte.

### Carácter

Cada líder dice qué piensa de ti, de hostil a amistoso, y por qué. Suman o restan los agravios que te guarda, las
guerras, las denuncias, las fronteras abiertas, el tiempo en paz, las rutas comerciales, los enemigos comunes y la fe. Y
además tiene algo que le gusta y algo que le molesta, siempre lo mismo y a la vista de todos:

| Líder | Le gusta quien | Le molesta quien |
| --- | --- | --- |
| Amsira, la Cartógrafa | Ha cerrado un trato con ella hace menos de 20 turnos | No tiene tratos con nadie |
| Yorvik, el Forjahielos | Amuralla todas sus ciudades | Funda en la nieve o la tundra |
| Olmera, la Labradora | Lleva 20 turnos sin guerras | Declara guerras |
| Tarok, el Caminante | Le abre su frontera | No se la abre a nadie |
| Nerea, la Montera | Aleja las tropas de sus bosques | Acerca tropas a su frontera |
| Morwen, voz de los vexes | Tiene un ejército mayor que el suyo | Tiene uno pequeño |
| Grunda, la que pesa el oro | Le hace regalos | Ha rechazado una oferta suya hace menos de 20 turnos |
| Umbría, la que no parpadea | Vive lejos de ella | Tiene ciudades a la vista de las suyas |

Solo cuenta lo que el líder ve: un ejército que no ha visto no le molesta. A Grunda los regalos le gustan el doble. Está
en `core/Opinion.java` y `core/Agenda.java`.

### Los rivales

La máquina contesta en el momento. Declara la guerra a quien está a punto de ganar (en la carrera al End, en cuanto pone
los ojos al portal) o le ha convertido el pueblo y, si no tiene otra guerra, a quien le queda a mano y es bastante más
débil; los conquistadores se conforman con que sea parecido. No atacan a quien les cae bien, y se atreven antes con
quien no soportan, después de denunciarlo. Pide o acepta la paz cuando la guerra se alarga, cuando la va perdiendo o
cuando tiene varias a la vez. Abre su frontera a quien le abre la suya y a quien le cae bien. Está en `core/Envoy.java`,
y las reglas, en `core/Diplomacy.java` y `core/Relation.java`.

Con **Guerra total**, al elegir facción, o `totalWar` en el [servidor](#multijugador), nada de esto cuenta: todos contra
todos desde el primer turno hasta el final. Las partidas guardadas de antes de la 1.3 siguen en guerra con todos, pero
ya se puede firmar la paz.

## Ciudades-estado

Ciudades neutrales, de una sola ciudad cada una, que no crecen más allá de sus muros ni ganan partidas. Hay una por
jugador, y al elegir facción se pueden quitar o poner el doble. También con `cityStates` en el
[servidor](#multijugador). Con **Guerra total** no hay, y en las partidas guardadas de antes de la 1.4, tampoco.

- **Dónde**: a 7 casillas o más de la salida de cualquiera y a 6 de otra, procurando que cada jugador tenga alguna
  cerca. Si no caben todas, hay menos. Las casas y los trajes son los de la tierra en la que están, y en el Nether y El
  End son de piglins y de endermen.
- **Cómo son**: empiezan con 3 habitantes, muralla, una milicia y el edificio de su oficio. Mejoran su tierra, que llega
  como mucho a 13 casillas, y saben lo que sepan al menos la mitad de los pueblos.
- **Se defienden**: están en guerra con los bárbaros y con quien se la declare. Disparan desde la muralla, tienen hasta
  3 tropas, que cambian por otras mejores con los años, y nunca se alejan más de 2 casillas. No declaran la guerra a
  nadie, y si se les ofrece la paz, la firman.
- **Comercio**: valen como destino de una [ruta comercial](#rutas-comerciales).
- **Se pueden tomar**, y quien lo hace se queda con la ciudad y su edificio. No cuentan como capital para la victoria
  militar ni como pueblo para la religiosa, y los demás te lo tendrán en cuenta.

Al encontrar una aparece un aviso, y están todas en la pantalla **Pueblos** (N), en la pestaña **Ciudades**.

| Oficio | Ciudades | Edificio |
| --- | --- | --- |
| Herreros | Yunquera, Fragual | Taller |
| Bibliotecarios | Tintal, Legajo | Biblioteca |
| Clérigos | Vísperas, Maitines | Templo |
| Granjeros | Espigal, Trojes | Granero |
| Cartógrafos | Portulano, Astrolabio | Mercado |
| Canteros | Sillares, Canteral | Murallas reforzadas |

Las reglas están en `core/CityStates.java`.

### Favor

Cada ciudad-estado le tiene a cada pueblo que conoce entre 0 y 100 de favor. Se ve en **Pueblos** (N), en la pestaña
**Ciudades**.

| Favor | Qué pasa |
| --- | --- |
| 30 | Es tu **amiga**: abre la frontera a tus tropas, tus rutas con ella dan 1 esmeralda más y tienes la ventaja de su oficio |
| 60, y más que nadie | Es tu **protegida**: además ves lo que ella ve, usas sus recursos estratégicos y tienes la segunda ventaja. Solo la protege uno: para quitársela a otro hay que pasarlo |

El favor se pierde a razón de 1 cada 2 turnos, y se gana así:

- **Regalos**: cuestan tantas esmeraldas como turnos lleve la partida, y al menos 10. El primero da 12 de favor, el
  siguiente 6 y los demás 3. Cada 10 turnos sin regalarle nada vuelve a valorarlos el doble.
- **Rutas**: 1 por turno mientras un comerciante tuyo vaya a ella.
- **Encargos**: cada 20 turnos pide algo que nadie haya hecho aún: una ruta, un campamento bárbaro arrasado, un recurso
  estratégico, la paz con un amigo suyo, que la conviertan o cierto edificio. El primero que lo haga gana 25.

Declararle la guerra a una lo deja en 0 con ella y quita 30 con todas las demás.

| Oficio | Amiga | Protegida, además |
| --- | --- | --- |
| Herreros | Tus tropas cuestan un 10 % menos | Te manda una tropa cada 15 turnos |
| Bibliotecarios | +2 de ciencia en la capital | Una chispa cada 15 turnos |
| Clérigos | Tus clérigos dan un sermón más | Predica tu fe a las ciudades de alrededor |
| Granjeros | +2 de comida en la capital | +2 de comida en todas tus ciudades |
| Cartógrafos | Te enseña el mapa a 8 casillas a la redonda | Tus barcos mueven 1 más y se curan 20 por turno en su costa |
| Canteros | Tus murallas cuestan un 15 % menos | Zonas y maravillas, un 10 % menos |

### Llevarlas a la guerra, unirlas y liberarlas

- **Tu guerra**: si es amiga tuya y estás en guerra con alguien, puedes pagarle por entrar. Cuesta 3 regalos, o la mitad
  si la proteges, y dura 15 turnos. Eliges a por qué ciudad va, a 20 pasos por tierra como mucho, y puedes cambiar de
  objetivo gratis. Forma 2 tropas más, 3 si la proteges, y las mueve ella. Ataca, pero no toma ciudades.
- Se niega si tu enemigo la protege o le tiene más ley que a ti, y si ya está en otra guerra. Si tú firmas la paz, ella
  también.
- **Unirla a ti**: tras 15 turnos protegiéndola, por 8 regalos pasa a ser tuya para siempre, con sus tropas. Cada una
  que ya tengas sube el precio un 50 %, y sus otros amigos te guardan 10 agravios.
- **Liberarla**: si le quitas a otro pueblo una ciudad que fue ciudad-estado, con ella seleccionada puedes devolverle la
  libertad. Vuelve a ser neutral, en paz con todos y con 75 de favor hacia ti.
- Si alguien ataca a tu protegida, tienes causa justa contra él. Y quien toma una se gana 40 agravios de cada uno de sus
  amigos.

## Bárbaros

Vienen apagados: se encienden al elegir facción, con **Bárbaros**, o con `barbarians` en el
[servidor](#multijugador). Desde el turno 3 aparecen campamentos en tierra de nadie, uno por cada 120 casillas de tierra
(12 como mucho), a 5 casillas o más de cualquier ciudad o unidad y a 7 de otro campamento.

- Cada campamento tiene un guardia, que no se mueve de él, y saca a alguien cada 12 turnos. Mientras haya más asaltantes
  que campamentos, no salen más.
- Los asaltantes van a por lo que tengan más cerca: unidades, ciudades y mejoras, que saquean. Atacan a todos por igual,
  no toman ciudades y no cuentan para ninguna victoria.
- Para acabar con un campamento basta con **pisarlo** con una tropa de tierra o un explorador. Quien lo hace adelanta 20
  de producción en su ciudad más cercana que esté produciendo algo.
- Desde el turno 40 salen peores, y desde el 90 los zombis salen de dos en dos, como una [manada](#uniones).

| Monstruo | Fuerza | Alcance | Movimiento | |
| --- | --- | --- | --- | --- |
| Zombis | 16 | Cuerpo a cuerpo | 2 | Convierten en zombis a los civiles que atrapan |
| Esqueletos | 12 | 2 casillas | 2 | |
| Araña | 14 | Cuerpo a cuerpo | 3 | Trepa: cruza montañas, y cualquier terreno le cuesta 1 |
| Ahogados | 17 | Cuerpo a cuerpo | 2 | Cruzan costas y lagos a pie. Salen de los campamentos junto al agua |
| Creepers | 32 | Cuerpo a cuerpo | 2 | Mueren al atacar y rompen murallas mejor que nadie. No atacan nada que tenga un gato al lado |
| Jinete arácnido | 15 | 2 casillas | 3 | Trepa, como la araña |
| Esqueletos del Wither | 27 | Cuerpo a cuerpo | 2 | Solo en el Nether, desde el turno 40. Envenenan |
| Phantoms | 15 | Cuerpo a cuerpo | 3 | Solo en El End. Vuelan |

En el [Nether](#mundos), los zombis son piglins zombificados, los esqueletos son blazes y los ahogados, cubos de magma.
No hay arañas ni creepers: en su lugar salen esqueletos del Wither.

En [El End](#mundos), los zombis son lepismas, los esqueletos son breezes y los creepers, cristales del End. No hay
arañas ni ahogados: en su lugar salen phantoms, que cruzan el vacío de isla en isla.

Los rivales también los sufren: sus civiles dan un rodeo para no acercarse, y mandan a arrasar los campamentos que
tengan a 9 casillas o menos de casa.

## Niebla de guerra

- Lo que nadie ha explorado es papel en blanco. Lo explorado que ya no se ve queda en penumbra: se recuerdan el terreno,
  las ciudades como estaban y los campamentos, pero no las unidades.
- Las unidades ven a 2 casillas; el jinete de camello, el gólem de nieve, el invocador y el ghast, a 3. Con cartografía,
  una más. Las ciudades ven su territorio y lo que lo rodea.
- Colinas, bosques, selvas y montañas tapan lo que tienen detrás. Desde una colina se ve por encima de colinas y bosques
  llanos; las montañas asoman por encima de todo lo demás, y el ghast mira por encima de cualquier cosa.
- El jinete de camello, el gólem de nieve y la barca con cofre pueden **explorar solos** (E): cada turno van hacia donde
  más descubran por punto de movimiento, guiándose solo por lo que su jugador conoce. Lo dejan al recibir un golpe, al
  moverlos a mano o cuando no les queda nada a su alcance.
- Solo se puede ordenar ir a casillas exploradas y atacar lo que se ve. Si una unidad topa con alguien oculto, se
  detiene en la última casilla libre. Si una ciudad que no se conocía impide fundar otra, se descubre al intentarlo.

El servidor solo envía a cada jugador lo que sabe. En el mundo solo está el terreno: las ciudades las construye cada
cliente, como las recuerda su jugador.

## Ciudades

- Las funda un colono, que se gasta al hacerlo, a 4 casillas o más de cualquier otra ciudad.
- Empiezan con su casilla y las vecinas. Cada habitante trabaja la casilla que más comida da y consume 2 por turno.
- Con la comida que sobra nacen habitantes. Cada uno añade, hasta llegar a diez, una casa de aldea del bioma de la
  facción.
- Las fronteras crecen solas, una casilla cada 10 turnos y hasta 3 de distancia. Las demás se compran con
  [esmeraldas](#economía).

## Economía

La moneda es la **esmeralda**. Arriba se ve cuántas hay y cuántas entran por turno; las de los rivales no se saben.

| Entra por turno | |
| --- | --- |
| Cada ciudad | 1 |
| Cada 4 habitantes de una ciudad | 1 |
| Cada recurso distinto que explote una ciudad | 1 |
| Puerto | 1, y 3 con faro |
| Mercado | 3; con banco, 6, y con gran bazar, 10 |
| Barrio comercial | 1, y 1 más por cada zona de la ciudad que toque |
| Cada [ruta comercial](#rutas-comerciales) con otro pueblo | 3 para quien la abre y 1 para quien la recibe |

- **Terminar algo ya:** cuesta 3 por cada punto de producción que le falte, 2 con cofres de ender. En el panel de la
  ciudad, la esmeralda junto a la cola paga la unidad o el edificio en marcha, que sale al pasar turno. No se venden las
  zonas ni las gestas.
- **Comprar casillas:** la otra esmeralda del panel las enseña en el tablero con su precio. Tienen que estar pegadas al
  territorio. A 2 casillas de la ciudad cuestan 15 y a 3, 30, más 3 por cada una que la ciudad tenga ya por encima de
  las siete del principio. Comprar no retrasa la que llega sola.
- **Sueldos:** cada ciudad mantiene 2 tropas gratis, y las demás cobran 1 por turno. Civiles, exploradores y barcas no
  cobran. Un ejército enorme nunca se lleva más de la mitad de lo que entra, ni toca lo ahorrado, y nadie se marcha ni
  lucha peor.
- Los piglins lo pagan todo a mitad de precio y sacan 2 más por turno de cada ciudad y 1 de cada mina sin saquear.

### Rutas comerciales

Una ciudad con mercado puede formar **comerciantes**: un aldeano con una llama cargada. Cada mercado da para uno.
Desde una ciudad propia, o a su lado, se elige a qué ciudad va: propia o ajena, de las que conoces y a 15 casillas de
camino como mucho. A partir de ahí va y viene él solo, prefiere los caminos y deja uno por donde pasa.

| Hacia | Lo que da cada turno |
| --- | --- |
| Una ciudad de otro pueblo | 3 esmeraldas para ti y 1 para él, que además te mira con mejores ojos (+5) |
| Otra ciudad tuya | +2 de comida y +2 de producción en la ciudad de destino |

- Solo cabe una ruta tuya por ciudad de destino, y las fronteras cerradas no le importan.
- Cruza el agua en barca si las dos ciudades tienen salida al mar.
- Una guerra entre los dos pueblos corta la ruta, igual que si alguna de las ciudades cambia de manos. El comerciante
  vuelve entonces a casa.
- **Asaltos:** quien esté en guerra contigo puede atacarlo por el camino. Se lleva 40 esmeraldas y te quedas sin
  comerciante. Los bárbaros también lo atacan.

Los rivales comercian igual, y solo abren rutas en las que no vean peligro. Está en `core/Caravan.java`.

## Tecnologías

Cada ciudad da por turno 2 de ciencia, más 1 por habitante y 3 con biblioteca. Un [campus](#barrios) y los demás niveles
de la biblioteca suman más. Toda va a la tecnología en curso. El árbol se abre con I o pulsando el panel de arriba a la
izquierda.

Van por edades, y todas las de una edad cuestan lo mismo:

| Madera | Piedra | Cobre | Hierro | Redstone | Diamante | Netherita | El End |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 12 | 35 | 85 | 160 | 260 | 400 | 560 | 900 |

| Edad | Tecnología | Antes | Efecto | Chispa |
| --- | --- | --- | --- | --- |
| Madera | Pesca | | Barcas con cofre, delfines, puertos, plataformas y +1 de comida en costa y lagos | Funda una ciudad junto al agua |
| Madera | Ganadería | | Pastos y [monturas](#uniones) | Descubre un rebaño |
| Madera | Alfarería | | Granero | Ten una ciudad con 3 habitantes |
| Madera | Senderos | | Las ciudades se unen solas con [caminos](#caminos) | Ten 2 ciudades |
| Madera | Minería | | Minas | Descubre un yacimiento |
| Madera | Adiestramiento | | Campamento, milicianos y la tropa temprana de la facción | Encuentra tropas ajenas o un campamento de monstruos |
| Madera | Hogueras | | Las unidades que descansan recuperan 5 de vida más | Ten una unidad herida |
| Piedra | Carpintería | Pesca | Astillero, guardianes, y los bosques dan +1 de producción | Ten 2 bosques dentro de tus fronteras |
| Piedra | Regadío | Ganadería y alfarería | Las granjas dan +1 de comida | Construye 2 granjas |
| Piedra | Escritura | Alfarería | Biblioteca | Conoce a otro pueblo |
| Piedra | Comercio | Alfarería y senderos | Mercado y comerciantes | Explota 2 recursos distintos |
| Piedra | Cantería | Minería | Murallas y pirámide del desierto | Construye una mina |
| Piedra | Tiro con arco | Adiestramiento | Las ciudades amuralladas y los cuarteles [disparan](#disparos) | Vence a una tropa |
| Piedra | Ritos | Hogueras | Templo, clérigos y templo de la selva | Descubre una montaña |
| Cobre | Enseñanza | Escritura | Campus | Construye una biblioteca |
| Cobre | Acuñación | Comercio | Barrio comercial | Reúne 60 esmeraldas |
| Cobre | Cartografía | Carpintería | Cruzar el océano y ver una casilla más lejos | Explora un tercio del mapa |
| Cobre | Molienda | Regadío | Molino | Construye un granero |
| Cobre | Fundición | Cantería y tiro con arco | Cuartel y la tropa pesada de la facción | Explota hierro |
| Cobre | Armaduras | Tiro con arco | +2 de fuerza a todas las tropas | Ten 3 tropas a la vez |
| Cobre | Herbología | Ritos y adiestramiento | Brujas | Ten un pantano o una selva en tus tierras |
| Hierro | Encantamiento | Enseñanza y herbología | Sala de encantamientos | Construye un campus |
| Hierro | Banca | Acuñación y enseñanza | Banco | Construye 2 mercados |
| Hierro | Faros | Cartografía | Faro | Construye un puerto |
| Hierro | Silvicultura | Molienda | Aserraderos | Ten 6 mejoras en pie |
| Hierro | Herrería | Fundición | Taller y gólems de hierro | Construye 3 minas |
| Hierro | Fortificación | Armaduras y fundición | Murallas reforzadas y armería | Amuralla 2 ciudades |
| Hierro | Alquimia | Herbología | Allays, y las unidades que descansan recuperan 10 de vida más | Forma una bruja |
| Redstone | Monumentos | Faros | Guardianes ancianos y monumento oceánico | Hunde un barco ajeno |
| Redstone | Cría selectiva | Silvicultura | Los pastos dan +1 de comida y +1 de producción | Construye 3 pastos |
| Redstone | Imprenta | Encantamiento | Cada biblioteca da +2 de ciencia, y la gran biblioteca | Construye 3 bibliotecas |
| Redstone | Raíles | Banca y herrería | Los [caminos](#caminos) llevan vías | Ten 10 casillas de camino |
| Redstone | Redstone | Herrería | Barrio industrial, y las minas dan +1 de producción | Construye 2 talleres |
| Redstone | Resonancia | Fortificación | Wardens y ciudad antigua | Explota sculk o derriba una muralla |
| Redstone | Doma de ghasts | Herrería y alquimia | Ghasts y [manadas](#uniones) | Une dos unidades |
| Diamante | Astronomía | Imprenta | Observatorio | Ten un campus junto a una montaña |
| Diamante | Rutas del bazar | Raíles | Gran bazar | Construye 2 bancos |
| Diamante | Altos hornos | Redstone | Alto horno | Ten un barrio industrial junto a 2 minas |
| Diamante | Diques secos | Monumentos y redstone | Dique seco | Ten 3 barcos de guerra a la vez |
| Diamante | Invernaderos | Cría selectiva | Invernadero | Ten una ciudad con 12 habitantes |
| Diamante | Armas de diamante | Redstone y resonancia | Otros +3 de fuerza a las tropas, y la academia militar | Construye 2 armerías |
| Diamante | Cámaras del desafío | Doma de ghasts | Breezes y cámara ominosa | Vence a una tropa más fuerte que la tuya, atacando o al defenderte |
| Netherita | Automatización | Altos hornos | Fábrica de redstone | Construye 2 altos hornos |
| Netherita | Conductos | Diques secos | Los barcos tienen +1 de movimiento y ven 2 casillas más lejos | Explota prismarina |
| Netherita | Harina de hueso | Invernaderos | Las granjas dan otro +1 de comida, y los constructores nuevos hacen 4 obras en vez de 3 | Ten 8 granjas |
| Netherita | Cartas estelares | Astronomía | Se descubre el mapa entero, con todas sus ciudades | Construye 2 observatorios |
| Netherita | Cofres de ender | Rutas del bazar | Cada punto de producción se paga a 2 esmeraldas en vez de a 3 | Gasta 200 esmeraldas de una vez |
| Netherita | Netherita | Armas de diamante y altos hornos | Otros +3 de fuerza a las tropas, las murallas de obsidiana y el faro de netherita | Construye una academia militar |
| Netherita | Invocación | Cámaras del desafío y astronomía | Invocadores y [nido](#dragones-y-withers) | Ten un warden o un ghast |
| El End | Fortalezas perdidas | Cartas estelares | El portal, primer paso de la [victoria científica](#victoria) | Reúne 40 habitantes entre todas tus ciudades |
| El End | Ojos de ender | Cofres de ender | Los ojos de ender, segundo paso | Reúne 300 esmeraldas |
| El End | El End | Automatización | La expedición, último paso, y sus suministros | Pon los ojos al portal |
| El End | Rito de las almas | Netherita e invocación | [Withers](#dragones-y-withers) | Ten 2 invocadores a la vez |
| El End | Cristales del End | Invocación | El [dragón](#dragones-y-withers) | Construye un nido |

- Cada tecnología tiene una **chispa**: algo concreto que, una vez hecho, la deja un 40 % más barata para siempre,
  aunque después se pierda. Está en su explicación, con lo que falta para conseguirla, y las que ya han saltado llevan
  una llama. Si ya se había gastado más de lo que ahora cuesta, lo que sobra pasa a la siguiente.
- El árbol no cabe entero: se mueve con la rueda, arrastrándolo, con las flechas o pulsando en la franja de abajo.
  Arriba hay un buscador que encuentra por nombre, por efecto y por lo que cada una permite hacer.
- La armadura la llevan puesta las tropas, no los civiles ni los exploradores, y la ve todo el mundo. Los monstruos se
  arman cuando ya lo han hecho todos los jugadores.
- En El End no hay mar, así que tampoco están las tecnologías que solo sirven para los barcos.
- Al elegir una lejana se planean también las que hacen falta. Con Mayús + clic se añade al final del plan.
- Lo dedicado a una tecnología se guarda al cambiar de plan, y lo que sobra al terminarla pasa a la siguiente. Sin plan,
  la ciencia se acumula.
- Lo aprendido se nota a partir del turno siguiente. Nadie sabe qué investigan los demás.
- Conquistar una ciudad no enseña nada: se conservan sus edificios y mejoras, pero no se pueden hacer otros iguales sin
  su tecnología. Tampoco hace falta para reparar una mejora.
- En las partidas guardadas de antes, cada jugador conoce lo necesario para lo que ya sabía, tenía hecho o en marcha.

La lista está en `core/Technology.java`.

## Cultura

Cada ciudad da por turno 1 de cultura, más 1 por cada 2 habitantes. Una gramola, una [plaza de las artes](#barrios) y un
lugar sagrado suman más. Con ella maduran las **ideas**, que tienen su propio árbol: se abre con O o pulsando el panel
de debajo del de las tecnologías, y se maneja igual. Tiene cuatro ramas: el estado, la economía, la guerra y las artes.

| Edad | Idea | Coste | Antes | Trae |
| --- | --- | --- | --- | --- |
| Madera | Código de la aldea | 8 |  | Carta Disciplina, carta Obras públicas |
| Madera | Trueque | 8 |  | Carta Puestos de trueque |
| Madera | Rondas | 8 |  | Carta Ronda nocturna |
| Madera | Cuentos junto al fuego | 8 |  | Gramola |
| Piedra | Primeros gobiernos | 22 | código de la aldea | Gobiernos: autocracia, oligarquía, república |
| Piedra | Colonización | 22 | trueque | Carta Tierras para colonos |
| Piedra | Levas | 22 | rondas | Carta Levas |
| Piedra | Teología | 22 | cuentos junto al fuego | Lugar sagrado |
| Cobre | Censo | 52 | primeros gobiernos y colonización | Carta Registro |
| Cobre | Gremios | 52 | colonización | Carta Maestros de gremio |
| Cobre | Mercenarios | 52 | levas | Carta Soldada |
| Cobre | Festivales | 52 | teología | Plaza de las artes |
| Hierro | Nobleza | 105 | censo | Mansión del bosque |
| Hierro | Urbanismo | 105 | censo y gremios | Carta Planificación |
| Hierro | Logística | 105 | gremios y mercenarios | Carta Logística |
| Hierro | Clausura | 105 | festivales | Monasterio |
| Redstone | Reinos | 180 | nobleza y clausura | Gobiernos: monarquía, teocracia, liga de mercaderes |
| Redstone | Ferias | 180 | urbanismo | Carta Días de feria |
| Redstone | Asedios | 180 | logística | Carta Zapadores |
| Redstone | Drama | 180 | clausura | Teatro |
| Diamante | Burocracia | 290 | reinos y ferias | Un hueco comodín más |
| Diamante | Ilustración | 290 | ferias y drama | Carta Mecenas del saber |
| Diamante | Guardia real | 290 | reinos y asedios | Carta Guardia real |
| Diamante | Liturgia | 290 | drama | Catedral |
| Netherita | Legado | 430 | burocracia | Carta Legado |
| Netherita | Carrera al End | 430 | ilustración | Carta Fondo de la expedición |
| Netherita | Guerra total | 430 | guardia real | Carta Botín de guerra |
| Netherita | Arqueología | 430 | ilustración y liturgia | Museo |

Nadie sabe qué ideas tienen los demás ni cómo se gobiernan. En las partidas guardadas de antes, todos empiezan de cero y
como tribu.

### Gobierno

Con L se eligen el gobierno y las cartas. Cada gobierno tiene una ventaja y unos huecos: de guerra, de economía y
comodines, en los que cabe cualquier carta.

| Gobierno | Idea | Guerra | Economía | Comodín | Ventaja |
| --- | --- | --- | --- | --- | --- |
| Tribu | Al empezar | 1 | 1 | 0 | Ninguna |
| Autocracia | Primeros gobiernos | 2 | 1 | 0 | La capital da 2 más de producción, ciencia, cultura y esmeraldas |
| Oligarquía | Primeros gobiernos | 1 | 1 | 1 | +3 de fuerza a las tropas de cuerpo a cuerpo |
| República | Primeros gobiernos | 0 | 2 | 1 | Los edificios cuestan un 10 % menos |
| Monarquía | Reinos | 3 | 1 | 1 | Las murallas se reparan el doble de rápido y cada ciudad mantiene una tropa más gratis |
| Teocracia | Reinos | 1 | 2 | 2 | Los clérigos cuestan la mitad |
| Liga de mercaderes | Reinos | 1 | 3 | 1 | Todo lo que pagas con esmeraldas cuesta un 25 % menos, casillas incluidas |

| Carta | Clase | Idea | Efecto |
| --- | --- | --- | --- |
| Ronda nocturna | Guerra | Rondas | +5 de fuerza contra los monstruos, y las tropas ven 1 casilla más lejos |
| Disciplina | Guerra | Código de la aldea | +2 de fuerza al defenderse |
| Levas | Guerra | Levas | Las tropas cuestan un 25 % menos |
| Soldada | Guerra | Mercenarios | 2 tropas más no cobran |
| Logística | Guerra | Logística | En tu territorio, cada casilla cuesta 1 de movimiento |
| Zapadores | Guerra | Asedios | +50 % de daño a las murallas |
| Guardia real | Guerra | Guardia real | +6 de fuerza a tus ciudades |
| Botín de guerra | Guerra | Guerra total | 40 esmeraldas por cada ciudad que tomes |
| Obras públicas | Economía | Código de la aldea | Los constructores cuestan un 30 % menos |
| Puestos de trueque | Economía | Trueque | +1 esmeralda por cada recurso distinto que explote cada ciudad |
| Tierras para colonos | Economía | Colonización | Los colonos cuestan un 50 % menos |
| Registro | Economía | Censo | +1 esmeralda por cada 4 habitantes de cada ciudad |
| Maestros de gremio | Economía | Gremios | Los edificios cuestan un 15 % menos |
| Planificación | Economía | Urbanismo | Los barrios cuestan un 25 % menos |
| Días de feria | Economía | Ferias | +2 esmeraldas en cada ciudad con mercado |
| Mecenas del saber | Economía | Ilustración | +2 de ciencia en cada ciudad con campus |
| Fondo de la expedición | Economía | Carrera al End | Lo que lleva a la victoria científica cuesta un 15 % menos |
| Legado | Comodín | Legado | Cada [maravilla](#maravillas) da a su ciudad 1 más de ciencia, de cultura y de esmeraldas |

- Llenar un hueco vacío es gratis siempre. Quitar una carta, solo en el turno en que se descubre una idea; en otro
  momento cuesta un turno entero sin las ventajas del gobierno ni de las cartas.
- Cambiar de gobierno cuesta lo mismo. Se quedan las cartas que quepan, y ese turno se pueden reordenar todas.
- El turno no pasa solo mientras quede un hueco libre y una carta que poner en él.
- Los descuentos se suman entre sí, y también al de la armería y al del dique seco.

Todo está en `core/Idea.java`, `core/Government.java`, `core/Policy.java` y `core/Culture.java`.

## Caminos

Nadie los construye: se abren solos. Con los **senderos**, cada ciudad añade un tramo por turno hacia la más cercana de
las que su jugador fundó antes, hasta quedar unidas. Eligen el terreno más fácil, aprovechan lo que ya esté abierto y no
cruzan tierras ajenas, mares ni montañas. Si harían falta más de 12 tramos nuevos, no se intenta.

- De un tramo a otro se paga 1 de movimiento, sea cual sea el terreno. Las ciudades cuentan como camino.
- Los puede usar cualquiera, también quien viene a atacar.
- Con los **raíles**, los tramos nuevos llevan vías y los viejos se van cambiando, uno por ciudad y turno. Entre dos
  ciudades propias unidas por ellas, una unidad de tierra viaja por 1 de movimiento, por lejos que estén. No se
  pasa si hay alguna unidad ajena a la vista sobre la vía.
- Los [comerciantes](#rutas-comerciales) también los abren a su paso, y estos sí cruzan tierras ajenas.
- Los propios se conocen siempre; de los ajenos se recuerda lo que se vio.

## Recursos y mejoras

Las granjas se saben hacer desde el principio; las demás mejoras piden su tecnología. Un constructor mejora hasta 3
casillas del territorio propio y se gasta con la última. Cada obra ocupa su turno. En cada casilla solo cabe una mejora:
la de su recurso o, si no tiene, una mina en colinas y una granja en pradera, llanura o la tierra natal de la facción.
En bosques y selvas solo cabe un aserradero, que deja los árboles en pie, y en pantanos y oasis no se construye nada.
Las plataformas se levantan desde una [barca](#barcos) con el constructor a bordo.

| Mejora | Efecto | Dónde |
| --- | --- | --- |
| Granja | +1 de comida | Trigo, calabazas y tierra fértil |
| Pasto | +1 de comida y +1 de producción | Cerdos, vacas, ovejas y gallinas |
| Mina | +1 de producción | Hierro, sculk, lágrimas de ghast y colinas |
| Plataforma | +1 de comida | Pescado y prismarina |
| Aserradero | +2 de producción | Bosques y selvas |

| Recurso | La casilla da, además | Dónde aparece |
| --- | --- | --- |
| Trigo | +1 de comida | Pradera, llanura y desierto |
| Calabazas | +1 de comida | Llanura, tundra y nieve |
| Cerdos | +1 de producción | Pradera y sus colinas, y colinas de llanura |
| Vacas | +1 de comida | Llanos de pradera y llanura |
| Ovejas | +1 de producción | Llanura y colinas |
| Gallinas | +1 de comida | Llanos de pradera y llanura |
| Pescado | +2 de comida | Costa y lagos |
| Hierro | +1 de producción | Colinas |
| Sculk | +1 de producción | Al pie de las montañas |
| Lágrimas de ghast | +1 de producción | Llanos de desierto, tundra y nieve |
| Prismarina | +1 de producción | Costa |

- Los cuatro últimos son estratégicos: sin explotar al menos uno no se forman gólems de hierro, wardens, ghasts ni
  guardianes ancianos. Se explotan con su mejora o fundando encima. El jugador ve arriba cuántos tiene.
- Las tropas de tierra y los barcos de guerra pueden saquear una mejora enemiga al pisarla: gastan el turno y recuperan
  25 de vida. En ruinas no da nada ni cuenta como explotada, hasta que un constructor la repara (sin gastar obras).
- Si una ciudad se queda sin el recurso de lo que está formando, lo aparta con lo avanzado y sigue con lo siguiente.
- Cada jugador empieza con al menos dos recursos básicos a 2 casillas o menos. Los estratégicos hay que buscarlos.
- Los recursos tienen su propio azar: el terreno de cada semilla es el mismo que antes de que existieran. Las partidas
  guardadas sin ellos también los reciben.

## Producción

Cada ciudad avanza por turno el primer trabajo de su cola (hasta cinco) con su producción: 3 de base más lo que den su
casilla y las que trabaja. Colina, bosque y llanura dan 1 cada uno. Los turnos son los de una ciudad recién fundada en
el desierto; con más producción bajan. Todo menos el colono, el constructor y el explorador pide además su
[tecnología](#tecnologías) o su [idea](#cultura).

En la ciudad, la lista va por apartados plegables: unidades, edificios, zonas y gestas (el camino al End). Cada cabecera
dice cuántas cosas de dentro se pueden encargar ya, y lo que falta por investigar se resume en una línea que se abre. Lo
ya construido queda arriba, en una fila de iconos.

| Proyecto | Coste | Turnos | Requiere | Efecto |
| --- | --- | --- | --- | --- |
| Colono | 9 | 3 | 2 habitantes | Se lleva un habitante y funda otra ciudad |
| Constructor | 10 | 4 | | Mejora casillas |
| Explorador de la facción | 8 | 3 | | Explora solo |
| Campamento | 30 | 10 | Una casilla propia | Zona militar: permite tropas y cuartel |
| Miliciano | 12 | 4 | Campamento | Tropa básica |
| Tropa temprana de la facción | 13 | 5 | Campamento | [Según la facción](#facciones) |
| Bruja | 24 | 8 | Campamento | Envenena a 2 casillas |
| Cuartel | 24 | 8 | Campamento | Permite tropas pesadas, gólems de hierro, wardens y ghasts |
| Tropa pesada de la facción | 24 | 8 | Cuartel y hierro | [Según la facción](#facciones) |
| Gólem de hierro | 36 | 12 | Cuartel y hierro | La tropa más fuerte |
| Warden | 36 | 12 | Cuartel y sculk | Rompemurallas |
| Ghast domado | 40 | 14 | Cuartel y lágrimas de ghast | Bombardero volador |
| Breeze | 40 | 14 | Cuartel | Empuja a 2 casillas |
| Invocador | 54 | 18 | Cuartel | Muerde a dos tropas en fila |
| Nido | 120 | 40 | Una casilla propia | Zona en la que viven el dragón y los withers |
| Wither | 160 | 54 | Nido | Caza volador, a 5 casillas. Hasta 3 a la vez |
| Dragón | 320 | 107 | Nido | Bombardero, a 10 casillas. Solo uno a la vez |
| Allay | 18 | 6 | | Cura 10 de vida por turno a las tropas propias de al lado |
| Puerto | 26 | 9 | Una casilla propia de costa | Salida al mar para una ciudad de interior, +2 de comida y +1 esmeralda |
| Astillero | 34 | 12 | Una casilla propia de costa | Permite los guardianes, también es salida al mar y da +2 de producción |
| Campus | 40 | 14 | Una casilla propia y [3 habitantes por barrio](#barrios) | Ciencia, y permite mejorar la biblioteca |
| Barrio industrial | 50 | 17 | Lo mismo | Producción, y permite mejorar el taller |
| Barrio comercial | 45 | 15 | Lo mismo | Esmeraldas, y permite mejorar el mercado |
| Plaza de las artes | 45 | 15 | Lo mismo | Cultura, y permite mejorar la gramola |
| Lugar sagrado | 40 | 14 | Lo mismo | Cultura, y permite mejorar el templo |
| Barca con cofre | 14 | 5 | Agua navegable al lado, puerto o astillero | Lleva a una unidad de tierra |
| Delfín | 9 | 3 | Mar al lado, puerto o astillero | Explorador del mar |
| Guardián | 28 | 10 | Astillero | Barco ligero |
| Guardián anciano | 60 | 20 | Astillero y prismarina | Barco pesado |
| Murallas | 30 | 10 | | Protegen la ciudad hasta que caen |
| Granero | 18 | 6 | | +2 de comida |
| Biblioteca | 20 | 7 | | +3 de ciencia |
| Taller | 24 | 8 | | +2 de producción |
| Mercado | 28 | 10 | | +3 [esmeraldas](#economía) por turno |
| Gramola | 20 | 7 | | +2 de cultura |
| Templo | 22 | 8 | | Convierte la ciudad a tu [fe](#religión) y la defiende de otras |
| Clérigo | 16 | 6 | Templo | Predica en cualquier ciudad |
| Comerciante | 20 | 7 | Mercado | Abre una [ruta comercial](#rutas-comerciales) |
| Portal del End | 350 | 117 | Una casilla propia | Primer paso de la [victoria científica](#victoria): enseña las capitales de todos |
| Ojos de ender | 550 | 184 | Portal del End | Abren el portal: +10 % de ciencia, y todos ven dónde está |
| Expedición al End | 500 | 167 | Ojos de ender | Gana la partida al llegar, 10 turnos después |
| Suministros | 300 | 100 | Una expedición de camino | Llega un turno antes. Se pueden repetir, desde cualquier ciudad |

Algunos se mejoran después. La lista enseña solo el nivel que toca, y las cifras son lo que dan en total, no lo que
suman:

| Nivel 1 | Nivel 2 | Nivel 3 |
| --- | --- | --- |
| Granero: 2 de comida | Molino (50): 4 de comida | Invernadero (120): 7 de comida |
| Biblioteca: 3 de ciencia | Sala de encantamientos (60): 6 de ciencia | Observatorio (140): 10 de ciencia |
| Taller: 2 de producción | Alto horno (70): 5 de producción | Fábrica de redstone (160): 9 de producción |
| Mercado: 3 esmeraldas | Banco (70): 6 esmeraldas | Gran bazar (150): 10 esmeraldas |
| Gramola: 2 de cultura | Teatro (65): 5 de cultura | Museo (140): 9 de cultura |
| Templo | Monasterio (60): los clérigos de la ciudad dan un sermón más | Catedral (140): su fe se contagia hasta a 16 casillas |
| Murallas: 100 de vida | Murallas reforzadas (70): 150 de vida | Murallas de obsidiana (140): 220 de vida |
| Cuartel: tropas pesadas | Armería (65): las tropas de la ciudad cuestan un 20 % menos | Academia militar (140): las que forme desde entonces tienen 4 más de fuerza |
| Puerto: 2 de comida y 1 esmeralda | Faro (60): 4 de comida, 3 esmeraldas y +1 de movimiento a todos tus barcos | |
| Astillero: 2 de producción | Dique seco (90): 4 de producción, y los barcos de guerra de la ciudad cuestan un 25 % menos | |

Se ven en el tablero: el molino, el invernadero, la forja de la armería, el patio de la academia, el faro y cada
muralla. Los de la biblioteca, el taller, el mercado, la gramola y el templo se levantan en su barrio, y sin él no se
pueden construir.

### Barrios

Son zonas que especializan una ciudad. Cabe uno por cada 3 habitantes; el campamento, el puerto y el astillero no
cuentan, y uno en obras ya ocupa su sitio. Cada uno da 1 por turno y otro tanto por cada cosa buena que toque:

| Barrio | Da | Le suma 1 cada | Permite |
| --- | --- | --- | --- |
| Campus | Ciencia | Montaña al lado, sea de quien sea | Sala de encantamientos y observatorio |
| Barrio industrial | Producción | Mina de la ciudad al lado, si no está saqueada | Alto horno y fábrica de redstone |
| Barrio comercial | Esmeraldas | Zona terminada de la ciudad al lado, sea o no un barrio | Banco y gran bazar |
| Plaza de las artes | Cultura | Granja de la ciudad al lado, si no está saqueada. Cada maravilla suya, 2 | Teatro y museo |
| Lugar sagrado | Cultura | Bosque al lado sin ninguna zona encima | Monasterio y catedral |

Al colocarlo se ve en cada casilla lo que daría, con las mejores en dorado. Después no se puede mover.

### Maravillas

Son ocho estructuras de Minecraft, y de cada una solo hay una en toda la partida. Se encargan como cualquier zona, en
una casilla de la ciudad sin recurso ni mejora, y cada una pide su paisaje:

| Maravilla | Coste | La abre | Va en | Ventaja para todo el pueblo |
| --- | --- | --- | --- | --- |
| Pirámide del desierto | 90 | Cantería | Desierto llano | Los constructores que formes hacen una obra más |
| Templo de la selva | 90 | Ritos | Selva | Las selvas de tus ciudades dan 1 de comida más |
| Monumento oceánico | 200 | Monumentos | Mar | Tus barcos tienen 1 de movimiento más |
| Mansión del bosque | 160 | Nobleza (idea) | Bosque | Un hueco comodín más en tu gobierno |
| Gran biblioteca | 200 | Imprenta | Junto al campus | Al terminarla, 2 tecnologías que ya puedas investigar reciben su chispa |
| Ciudad antigua | 220 | Resonancia | Junto a una montaña | Los warden te cuestan la mitad |
| Cámara ominosa | 260 | Cámaras del desafío | Colina | Todas tus tropas tienen 2 de fuerza más |
| Faro de netherita | 350 | Netherita | Terreno llano sin vegetación | Tus tropas tienen 4 de fuerza más a 6 casillas o menos |

- Se la queda quien la termine antes, y de eso se entera todo el mundo. A los demás se les van las obras, y recuperan
  1 esmeralda por cada 2 de producción que llevaran.
- Cada una da además 2 de cultura por turno a su ciudad. No cuentan como barrio y no se pueden comprar con esmeraldas.
- Un pueblo solo puede levantar cada una en una ciudad a la vez, pero puede haber varios pueblos compitiendo.
- Quien toma la ciudad se queda con la maravilla y con su ventaja.
- La gran biblioteca elige las dos tecnologías más caras de las que se pueden investigar.
- En el Nether y en El End, cada una va en el paisaje que hace las veces del suyo. En El End no hay monumento.

Mientras se construye se ve la planta baja, con sus andamios. El haz del faro es del color de su dueño.

Al quitar un trabajo de la cola se guarda lo avanzado. Los costes están en `core/Project.java`.

## Combate

Con una unidad seleccionada, sus objetivos se marcan en rojo. Al pasar el ratón se ve el resultado exacto (no hay azar)
y con clic derecho se ataca. Se ataca una vez por turno, y eso gasta todo el movimiento que quede.

| Unidad | Fuerza | Alcance | Movimiento |
| --- | --- | --- | --- |
| Jinete de camello | 10 | Cuerpo a cuerpo | 4 |
| Gólem de nieve | 10 | 2 casillas | 3 |
| Jinete | 10 | Cuerpo a cuerpo | 5 |
| Guacamayo | 8 | Cuerpo a cuerpo | 4 |
| Zorro | 10 | Cuerpo a cuerpo | 4 |
| Patrulla | 10 | 2 casillas | 3 |
| Miliciano | 20 | Cuerpo a cuerpo | 2 |
| Gatos callejeros | 18 | Cuerpo a cuerpo | 3 |
| Cabra montesa | 19 | Cuerpo a cuerpo | 2 |
| Abejas | 14 | Cuerpo a cuerpo | 3 |
| Llama | 15 | 2 casillas | 2 |
| Lobos | 17 | Cuerpo a cuerpo | 3 |
| Vindicador | 18 | Cuerpo a cuerpo | 2 |
| Lancero de dunas | 26 | Cuerpo a cuerpo | 4 |
| Oso artillero | 28 | 2 casillas | 2 |
| Caballería | 24 | Cuerpo a cuerpo | 4 |
| Cetrero | 26 | Cuerpo a cuerpo | 3 |
| Rastreador | 25 | Cuerpo a cuerpo | 3 |
| Bestia de asedio | 26 | 2 casillas | 2 |
| Sniffer | 34 | Cuerpo a cuerpo | 2 |
| Oso polar | 32 | Cuerpo a cuerpo | 2 |
| Vacas | 30 | Cuerpo a cuerpo | 3 |
| Armadillo | 28 | Cuerpo a cuerpo | 2 |
| Panda | 40 | Cuerpo a cuerpo | 1 |
| Devastador | 30 | Cuerpo a cuerpo | 2 |
| Gólem de hierro | 42 | Cuerpo a cuerpo | 2 |
| Warden | 30 | Cuerpo a cuerpo | 2 |
| Ghast domado | 25 | 2 casillas | 4 |
| Bruja | 18 | 2 casillas | 2 |
| Breeze | 28 | 2 casillas | 3 |
| Invocador | 32 | 2 casillas | 2 |
| Wither | 45 | 5 casillas | 10, entre nidos |
| Dragón | 55 | 10 casillas | 12, entre nidos |
| Delfín | 8 | Cuerpo a cuerpo | 6 |
| Guardián | 22 | 2 casillas | 5 |
| Guardián anciano | 35 | 3 casillas | 3 |

- El daño depende de la diferencia de fuerza: `30 · e^(diferencia / 25)`. Colina y bosque dan +3 cada uno a quien
  defiende, y se pierde 1 de fuerza por cada 10 de vida perdida.
- Quien ataca cuerpo a cuerpo recibe la respuesta; a distancia, no.
- Los civiles y las barcas no luchan: se los queda quien pueda entrar en su casilla. Desde el mar a tierra, desde tierra
  al mar o desde el aire solo se les puede disparar. A los [clérigos](#religión) no se les captura: se les aparta.
- Se pasa entre las unidades propias, pero no se puede acabar el movimiento en la casilla de otra.
- Una unidad que no se mueve ni ataca recupera 10 de vida por turno, 15 en territorio propio y 20 en una ciudad propia.
- Las ciudades tienen 200 de vida, reparan 20 por turno y se defienden con 10 de fuerza, más la mitad de sus habitantes
  (hasta 10) y la mitad de la fuerza de su guarnición. Solo una tropa cuerpo a cuerpo puede tomarlas: cambian de dueño,
  pierden un habitante y la cola, y conservan edificios y casas.

La **bruja** envenena a quien le da. El **breeze** echa atrás a su objetivo una casilla, si hay sitio. Los colmillos del
**invocador** salen del suelo en línea recta: muerden al objetivo y también a la tropa enemiga que tenga justo detrás,
con la misma fuerza.

### Disparos

Con tiro con arco, las ciudades amuralladas y los cuarteles disparan **una vez por turno cada uno**, a 2 casillas como
mucho, a la tropa que elija su dueño. Se selecciona la ciudad y se hace clic derecho en una de las marcadas en rojo; al
pasar el ratón por ella se ve el daño y desde dónde sale el disparo. Los que quedan por hacer salen en la lista de
pendientes.

- Disparan con 15 de fuerza, 20 con la muralla o el cuartel de nivel 2 y 25 con los de nivel 3, más lo que dé la
  armadura. No reciben respuesta.
- Sin muralla, el centro de la ciudad no dispara. El cuartel sí, aunque la haya perdido.
- Las ciudades ven todo lo que tengan a 2 casillas del centro y del cuartel. No se puede disparar a los civiles ni a
  quien esté dentro de una ciudad.

### Cerco

Quien ataca gana 3 de fuerza por cada otra tropa propia que esté pegada a su objetivo, hasta 6. Cuentan tropas y barcos
de guerra, no los civiles, y vale para todos los ataques: cuerpo a cuerpo, a distancia y contra ciudades. Los lobos
valen por dos, ataquen ellos o acompañen. Al pasar el ratón por el objetivo se lee cuánto suma.

### Uniones

Dos unidades vecinas que hagan buena pareja pueden unirse **para siempre**: con U, con el botón de la unidad o con clic
derecho en la compañera, marcada en dorado. Antes de hacerlo se ve en qué se convierten. La que resulta se queda en la
casilla de la segunda, con la media de vida de las dos y sin movimientos hasta el turno siguiente. Lo que ya está unido
no se une otra vez.

- **Manadas**, con doma de ghasts: dos tropas iguales pasan a ser una con 8 de fuerza más. No valen exploradores, barcos
  de transporte ni monturas.
- **Monturas**, con ganadería: cada facción tiene la suya.

| Facción | Se unen | Resulta | Rareza |
| --- | --- | --- | --- |
| Siroco | Miliciano y camello | Lancero de dunas | Rápido como un explorador, y pega |
| Ventisca | Gólem de nieve y oso polar | Oso artillero | Dispara a 2 casillas y aguanta cuerpo a cuerpo |
| Pradera | Miliciano y jinete | Caballería | Después de atacar aún puede moverse 2 casillas |
| Sabana | Miliciano y guacamayo | Cetrero | Ve a 5 casillas por encima de bosques y montañas |
| Taiga | Miliciano y lobos | Rastreador | Gana 2 de fuerza por cada 10 de vida que le falten a su presa, hasta 10 |
| Saqueadores | Patrulla y devastador | Bestia de asedio | Rompe murallas a 2 casillas |
| Piglins | Hoglin y piglin bruto | Bruto montado | Carga: 4 de fuerza más por casilla recorrida, hasta 8 |
| Endermen | Enderman y shulker | Porteador | Anda, dispara a 2 casillas y hace levitar |

### Asedio

- Mientras la muralla (100, 150 o 220 de vida, según su nivel) siga en pie, se lleva ella todo el daño y la ciudad se
  defiende con 8 más de fuerza.
- El warden le hace 1,5 veces su daño, el devastador todo, el ghast, la bestia de asedio y el guardián anciano 0,8, el
  panda 0,5, las demás tropas pesadas y el oso artillero 0,4, el gólem de hierro y el guardián 0,3, las abejas, el
  guacamayo y el delfín 0,1 y el resto 0,2.
- Se repara 10 por turno. Si cae, se pierde con todos sus niveles y hay que empezarla de nuevo. Los destrozos se ven en
  los bloques.
- El ghast vuela, como las abejas, el guacamayo y el allay: cruzan mares y montañas a 1 de movimiento por casilla. No
  toman ciudades ni capturan civiles.

La 1.21.1 no tiene los ghasts domesticables de la 1.21.6, así que se dibuja el ghast clásico con un arnés del color del
jugador y alguien de su pueblo encima.

### Dragones y withers

Son lo último de la rama de las criaturas, y no andan por el tablero: tienen su sitio en un **nido**, una zona que se
levanta en una casilla propia. Se posan en ella, en las seis de alrededor o en el centro de una ciudad de su dueño.

- **Atacan sin mudarse**: salen, descargan y vuelven, una vez por turno. El **dragón** es el bombardero, con 10 casillas
  de alcance; el **wither** es el caza, con 5. Alguien tiene que ver el objetivo, que no puede responder.
- Cada jugador puede tener **un dragón y tres withers** a la vez, contando los que estén en cola.
- **Intercepción**: cuando un ghast, un wither o un dragón ataca algo que esté a 5 casillas o menos de un wither rival,
  este le sale al paso y le hace el daño que le toque por fuerza. La descarga llega igual, pero quien la lleva puede no
  volver. Si se sabe que hay un wither cerca, se avisa antes de atacar.
- Cambiar de nido o de ciudad les cuesta el turno entero. Vuelan por encima de todo, a 1 de movimiento por casilla.
- **Posados son vulnerables**: se defienden con 15 de fuerza menos, y no refuerzan la ciudad en la que estén.
- A las murallas, el dragón les hace todo su daño y el wither 0,4. Ninguno toma ciudades ni forma manadas.

## Barcos

| Barco | Movimiento | Tecnología |
| --- | --- | --- |
| Barca con cofre | 6 | Pesca |
| Delfín | 6 | Pesca |
| Guardián | 5 | Carpintería |
| Guardián anciano | 3 | Monumentos |

- Navegar cuesta 1 por casilla. Sin cartografía no se sale de la costa y los lagos, y el hielo marino no se cruza nunca.
- Salen al agua junto a la ciudad que los hace. Pueden entrar en las ciudades propias. En un lago solo se hacen barcas.
- Una ciudad de interior saca barcos si tiene un **puerto** o un **astillero**. Los dos ocupan una casilla de costa de
  su territorio pegada a tierra, sin recurso ni obra, y dejan de trabajarla. Los de guerra piden astillero.
- **Embarcar**: se mueve una unidad de tierra a una barca vacía que tenga al alcance. Gasta su movimiento.
- **Desembarcar**: desde el turno siguiente, con la barca seleccionada, clic derecho en una casilla verde de la orilla.
- **Asaltar la costa**: si en la orilla hay un enemigo, una tropa de cuerpo a cuerpo puede atacarlo sin bajar de la
  barca, con 8 de fuerza menos. Si lo vence salta a tierra, y si es una ciudad sin defensas, la toma. Los golpes se los
  lleva la tropa, no la barca. Quien dispara necesita pisar tierra firme, pero sí puede capturar a un civil, que ocupa
  su sitio a bordo.
- Con un constructor a bordo, B levanta una plataforma sobre el pescado o la prismarina que haya debajo.
- Una barca capturada cambia de dueño con su pasajero; una hundida se lo lleva al fondo.
- Los guardianes disparan un rayo que tarda en cargarse. No toman ciudades.
- El del anciano deja a la ciudad con **fatiga minera**: produce la mitad durante 3 turnos.

## Religión

Cada jugador tiene su fe, con su nombre y su símbolo. Los habitantes de una ciudad pueden seguir una o ninguna, y la
ciudad sigue la de más de la mitad: su símbolo sale junto al nombre. Quien nace sigue la fe de su ciudad.

- **Templo:** al terminarlo, toda la ciudad pasa a seguir la fe de su dueño.
- **Clérigo:** tiene tres sermones, o cuatro si sale de una ciudad con monasterio, uno por turno. A 2 casillas o menos
  de una ciudad convierte a uno de cada tres habitantes, hasta 3, antes a los que no creen en nada. En una ciudad con
  templo que sigue otra fe, a uno menos. Siempre convence al menos a uno. Nadie le levanta la mano: una tropa solo puede
  apartarlo una casilla, a costa de su turno, y si no hay sitio detrás, desaparece. Los monstruos no tienen tantos
  miramientos.
- **Contagio:** cada 5 turnos, un habitante de cada ciudad se pasa a la fe que más influye en ella. Influyen las
  ciudades a 8 casillas o menos, ella incluida: 1 cada una, o 3 si tiene templo. Las que tienen catedral llegan a 16.
  Con un empate no cambia nadie.

Conquistar una ciudad no cambia la fe de nadie. Las reglas están en `core/Faith.java`.

## Victoria

Gana quien antes cumpla una de estas condiciones. La corona junto a las tecnologías (V) abre cómo va cada jugador.

- **Militar:** controlar la capital de todos los jugadores, incluida la propia; con 4 a 7 jugadores se perdona una, y
  con 8, dos. La capital es la primera ciudad que fundó cada uno, lleva una corona y lo sigue siendo aunque cambie de
  manos. Un rival que no fundó ninguna cuenta como vencido cuando no le queda nada.
- **Científica:** hallar una fortaleza, levantar un portal, llenarlo de ojos de ender y enviar la expedición. Cada cosa
  pide su tecnología, y juntas necesitan menos de la mitad del árbol. Los tres proyectos van en la misma ciudad y el
  portal ocupa una casilla de su territorio. En una partida en El End es al revés: el portal lleva a la Superficie.
  Cada hito tiene lo suyo:
  - El **portal** enseña las capitales de todos los pueblos mientras se tenga.
  - Los **ojos** lo abren: la ciencia sube un 10 %, pero el portal echa un rayo de luz y todos ven esa ciudad.
  - La **expedición** no gana al terminarla: sale de viaje y tarda 10 turnos en llegar. Cada envío de suministros le
    ahorra uno, y lo puede preparar cualquier ciudad del jugador. Arriba, en la partida, sale lo que le falta a cada
    una; al pulsarlo, la cámara va a su portal.
- **Religiosa:** que más de la mitad de las ciudades de cada pueblo, el propio incluido, siga tu fe. Se perdona a un
  pueblo si quedan entre 4 y 7, y a dos si quedan 8. Los pueblos eliminados no cuentan, pero a uno que aún no tiene
  ciudades no se le puede convertir.

De la carrera al End se entera todo el mundo: hay un aviso cada vez que un rival da un paso. Quien toma la ciudad se
queda con el portal, pero no puede seguir hasta saber lo que hace falta. La expedición que hubiera de camino se pierde.
También se avisa cuando a la fe de un rival le falta un solo pueblo. Las capitales rivales no aparecen hasta que se
exploran o se levanta el portal.

Al acabar se puede seguir jugando, pero el resultado ya no cambia. Quien se queda sin ciudades ni unidades ha perdido y
puede seguir mirando. Las reglas están en `core/Victory.java`.

## Multijugador

De 2 a 8 jugadores, según el tamaño del mapa. Todos necesitan el mod.

- **En red local**: en la partida, pantalla **Jugadores** (P) y **Abrir en red local**. Los demás la encuentran en el
  menú Multijugador de Minecraft; si no sale, con la dirección del ordenador y el puerto que indica la pantalla.
- **En un servidor dedicado**: pon `level-type=civicraft\:board` en `server.properties` antes de que se cree el mundo.
  La partida se configura en `config/civicraft-new-game.toml` (mundo, forma, tamaño, jugadores, facciones, nivel de los
  rivales, bárbaros, ciudades-estado y semilla), que aparece al arrancar por primera vez. Los cambios valen para la
  siguiente partida: para empezarla, borra la carpeta de la anterior con el servidor parado.

Quien entra ocupa el primer jugador libre, y lo conserva aunque se vaya: al volver sigue donde estaba. A quien no está
no se le espera, y sus ciudades siguen con lo que tenían encargado. Si no queda sitio, se entra de observador y se ve
todo el mapa. Durante el primer turno se puede cambiar a cualquier jugador libre desde la pantalla Jugadores.

Quien recibe un ataque ve quién se lo hace, aunque saliera de la niebla, y el sitio parpadea en su minimapa. Los demás
solo lo ven si tienen a la vista a la víctima.

| Comando (operadores, o con trucos) | Qué hace |
| --- | --- |
| `/meridiano jugador <n>` o `player <n>` | Juegas con ese jugador. Si lo llevaba alguien, os cambiáis el sitio |
| `/meridiano liberar <n>` o `free <n>` | Deja libre su sitio: lo lleva la máquina hasta que lo ocupe otra persona |

## Ayuda

La **enciclopedia** se abre con H, con el botón **?** de arriba o, antes de empezar, con **¿Cómo se juega?**. Tiene las
reglas, las facciones, las unidades, las obras, las tecnologías y el terreno, con enlaces de unas páginas a otras y con
los nombres del [mundo](#mundos) de la partida. Los datos salen de las propias reglas; lo único escrito aparte son los
textos, y un test comprueba que no falte ninguno en ningún idioma.

El juego está en español y en inglés. Los textos van en `src/main/resources/assets/civicraft/lang/`; las variantes del
español de América salen de `es_es.json` al compilar.

Los **consejos** salen al pie del tablero la primera vez que vienen a cuento: qué hacer con el colono, un bárbaro a la
vista, una tropa herida, dos unidades que hacen buena pareja… Hay 21, y se quedan hasta que se les hace caso, se
cierran o pasan 3 turnos. Los peligros se cuelan delante de los demás. Con H, o con **Saber más**, la enciclopedia se
abre por la página que lo explica. Se apagan allí mismo, y al volver a encenderlos se repiten todos. Cuáles salen y
cuándo está en `core/Tip.java`, y los ya leídos se guardan en `config/civicraft-client.toml`.

## Campo de pruebas

El botón **Pruebas** del menú principal abre un escenario sin partida ni mundo detrás, para ver animaciones y efectos.
Se elige quién **actúa** y quién está **enfrente**: cualquier unidad de las ocho facciones o de los bárbaros, sola o en
manada, o una ciudad con murallas o sin ellas. La ciudad puede tener al lado cualquier zona, barrio o maravilla, y ser
**grande**, con todos los edificios al último nivel. También puede ser una de las doce
[ciudades-estado](#ciudades-estado). Otro botón cambia la armadura de las tropas. Arriba se cambia de mundo, y abajo
están las escenas:

- **Atacar** y **Defender**. Con **Mortal**, a quien recibe el golpe le queda un punto de vida, así que se ve cómo cae.
- **Andar**, **Unirse**, **Emerger**, **Veneno**, **Levitar**, **Arrasar** un campamento, **Predicar**, **Partir** por
  el portal, **Llegar** de vuelta y **Levantar** lo que la ciudad tiene al lado. Las que no se pueden con ese reparto
  salen apagadas y dicen qué falta.

Se puede pausar, repetir y ver a ¼, a ½ o al doble de velocidad. Con las teclas: espacio para la pausa, R para repetir y
del 1 al 0 las escenas, con las dos teclas siguientes para las últimas. La rueda acerca y arrastrar mueve la vista.

Las escenas pasan por las mismas reglas y el mismo dibujo que una partida (`core/Rehearsal` y `client/Playground`), así
que también sirve para depurar.

## Controles

| Acción | Control |
| --- | --- |
| Mover la cámara | WASD, flechas, arrastrar o clic en el minimapa |
| Zoom | Rueda |
| Seleccionar / mover unidad | Clic izquierdo / clic derecho |
| Atacar, o disparar desde una ciudad | Clic derecho en una casilla marcada en rojo |
| Embarcar / desembarcar | Clic derecho en una barca propia vacía / en una casilla verde |
| Fundar, construir, reparar, saquear o predicar | B, o el botón de la unidad |
| Unir dos unidades | U, el botón de la unidad o clic derecho en la compañera, marcada en dorado |
| Siguiente pendiente / centrar en la selección | Tab / C |
| Esperar / dormir o despertar | Espacio / F |
| Explorar en automático, o dejar de hacerlo | E |
| Encargar algo a una ciudad | Clic en la ciudad y en la lista; Mayús + clic para seguir encargando |
| Pagar lo que hace una ciudad / comprar casillas | La esmeralda junto a la cola / junto a sus casillas |
| Abrir el árbol de tecnologías / el de ideas / el gobierno | I / O / L |
| Ver cómo va la victoria | V |
| Abrir la enciclopedia | H |
| Ver los demás pueblos y hablar con ellos | N, o clic derecho sobre algo suyo si estáis en paz |
| Ver los jugadores, cambiar de sitio o abrir en red local | P |
| Pasar turno, volver a él mientras se espera a los demás, o saltarse los ataques de los rivales | Intro |
| Mostrar u ocultar la rejilla / los recursos | G / R |
| Abrir el chat | T |

## Código

| Paquete | Contenido |
| --- | --- |
| `core` | Reglas, generación de mapas y rivales en Java puro, con tests. No depende de Minecraft |
| `world` | Convierte el mapa en bloques, y construye las ciudades donde se le pida. El mundo se repite cada vuelta en el eje X |
| `game`, `network` | Partida en el servidor, guardado y mensajes |
| `client` | Cámara, dibujo del tablero, ciudades que conoce el jugador y pantallas |

Basado en la plantilla oficial [MDK-1.21.1-ModDevGradle](https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle).

## Desarrollo

Requiere JDK 21. En Windows, usa `gradlew.bat` en lugar de `./gradlew`.

| Comando | Qué hace |
| --- | --- |
| `./gradlew runClient` | Abre Minecraft con el mod cargado |
| `./gradlew runServer` | Arranca un servidor dedicado con el mod |
| `./gradlew test` | Pasa los tests del núcleo |
| `./gradlew build` | Genera el `.jar` en `build/libs/` |

Para publicar una versión: se cambia `mod_version` en `gradle.properties`, se cuenta en `CHANGELOG.md` bajo un título
con ese número y, ya en `main`, se sube la etiqueta `v` más el número. GitHub pasa las pruebas, genera el `.jar` y lo
cuelga en Releases; si los números no coinciden, no cuelga nada.

También vale crear la etiqueta desde la web, en Releases, con una versión nueva sobre `main`: el título, las notas y el
`.jar` se ponen solos unos minutos después.

Documentación de NeoForge para 1.21.1: https://docs.neoforged.net/docs/1.21.1/gettingstarted/
