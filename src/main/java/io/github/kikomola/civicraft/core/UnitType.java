package io.github.kikomola.civicraft.core;

import java.util.Locale;

public enum UnitType {
    SETTLER(2, 0, 0, 2),
    /** Mejora casillas del territorio propio. */
    BUILDER(2, 0, 0, 2),
    /** Predica en las ciudades, propias o ajenas. */
    CLERIC(3, 0, 0, 2),
    /** Va y viene con su llama por una ruta comercial. */
    MERCHANT(3, 0, 0, 2),

    // Exploradores, uno por faccion.
    CAMEL_SCOUT(4, 10, 1, 3),
    /** Lanza bolas de nieve: ataca a distancia y no recibe respuesta. */
    SNOW_GOLEM(3, 10, 2, 3),
    HORSE_RIDER(5, 10, 1, 3),
    /** Vuela: ni los mares ni las montanas lo detienen. */
    PARROT(4, 8, 1, 3, 0.1, Medium.AIR, Trait.NONE),
    FOX(4, 10, 1, 3, Trait.THIEF),
    /** Tres ballestas: tambien ataca a distancia. */
    PATROL(3, 10, 2, 3),
    /** Camina sobre la lava, y tambien sobre el agua, menos en alta mar. */
    STRIDER(3, 10, 1, 3, 0.2, Medium.AMPHIBIOUS, Trait.NONE),
    /** Se teletransporta: salta por encima de lo que sea, tambien del vacio, pero tiene que caer en tierra. */
    ENDERMAN(3, 10, 1, 3, Trait.TELEPORT),
    /** Explora los mares, en todas las facciones. */
    DOLPHIN(6, 8, 1, 3, 0.1, Medium.SEA, Trait.NONE),

    MILITIA(2, 20, 1, 2),

    // Tropas tempranas, una por faccion.
    CAT(3, 18, 1, 2, Trait.STEALTH),
    GOAT(2, 19, 1, 2, Trait.RAM),
    BEES(3, 14, 1, 2, 0.1, Medium.AIR, Trait.VENOM),
    /** Escupe desde lejos y no recibe respuesta. */
    LLAMA(2, 15, 2, 2),
    WOLVES(3, 17, 1, 2, Trait.PACK),
    VINDICATOR(2, 18, 1, 2, Trait.FRENZY),

    HOGLIN(2, 20, 1, 2, Trait.RAMPAGE),
    ENDERMITES(3, 15, 1, 2, Trait.LEECH),

    // Tropas pesadas, una por faccion.
    SNIFFER(2, 34, 1, 2, 0.4, Medium.LAND, Trait.FORAGER),
    POLAR_BEAR(2, 32, 1, 2, 0.4, Medium.LAND, Trait.TERRITORIAL),
    COWS(3, 30, 1, 2, 0.4, Medium.LAND, Trait.CHARGE),
    ARMADILLO(2, 28, 1, 2, 0.4, Medium.LAND, Trait.ARMOR),
    /** No hay tropa pesada mas fuerte ni mas lenta. */
    PANDA(1, 40, 1, 2, 0.5, Medium.LAND, Trait.NONE),
    /** Embiste las murallas con todo su peso. */
    RAVAGER(2, 30, 1, 2, 1, Medium.LAND, Trait.NONE),
    PIGLIN_BRUTE(2, 34, 1, 2, 0.4, Medium.LAND, Trait.RELENTLESS),
    /** Dispara desde su caja, que apenas se mueve. */
    SHULKER(1, 28, 2, 2, 0.4, Medium.LAND, Trait.LEVITATION),

    IRON_GOLEM(2, 42, 1, 2, 0.3, Medium.LAND, Trait.NONE),
    /** Rompemurallas: su estampido sonico las derriba. */
    WARDEN(2, 30, 1, 2, 1.5, Medium.LAND, Trait.NONE),
    /** Bombardero: vuela sobre mares y montanas, pero no puede tomar nada. */
    GHAST(4, 25, 2, 3, 0.8, Medium.AIR, Trait.NONE),
    /** El bombardero mas grande: sale de su nido, descarga a mucha distancia y vuelve a el. Solo hay uno por pueblo. */
    DRAGON(12, 55, 10, 3, 1, Medium.AIR, Trait.NONE),
    /** El caza: tambien ataca sin dejar su nido, y ademas sale al paso de quienes atacan volando cerca de el. */
    WITHER(10, 45, 5, 3, 0.4, Medium.AIR, Trait.NONE),
    /** Vuela junto a las tropas y las cura. No lucha. */
    ALLAY(3, 0, 0, 2, 0, Medium.AIR, Trait.NONE),
    /** Tira pociones: la primera tropa a distancia que tienen todos. */
    WITCH(2, 18, 2, 2, Trait.VENOM),
    BREEZE(3, 28, 2, 2, Trait.RAM),
    /** Ve mas alla de su objetivo: ahi es donde siguen los colmillos. */
    EVOKER(2, 32, 2, 3, Trait.FANGS),

    // Monturas, una por faccion. No las forma ninguna ciudad: salen de juntar a dos unidades.
    DUNE_LANCER(4, 26, 1, 2),
    /** Tan firme como un oso y con la punteria de un golem. */
    BEAR_GUNNER(2, 28, 2, 2, 0.4, Medium.LAND, Trait.NONE),
    CAVALRY(4, 24, 1, 2, Trait.SKIRMISH),
    /** Su guacamayo le cuenta lo que hay detras de las montanas. */
    FALCONER(3, 26, 1, 5),
    TRACKER(3, 25, 1, 2, Trait.HUNTER),
    /** Asedia sin acercarse. */
    SIEGE_BEAST(2, 26, 2, 2, 0.8, Medium.LAND, Trait.NONE),
    /** La carga mas fuerte que hay. */
    BRUTE_RIDER(3, 36, 1, 2, 0.4, Medium.LAND, Trait.CHARGE),
    /** Con la caja en brazos ya no se teletransporta, pero la lleva a donde haga falta. */
    PORTER(3, 26, 2, 2, 0.4, Medium.LAND, Trait.LEVITATION),

    // Los de los campamentos.
    /** A quien captura lo convierte en otro como el. */
    ZOMBIE(2, 16, 1, 2),
    SKELETON(2, 12, 2, 2),
    /** Trepa: las montanas no la detienen. */
    SPIDER(3, 14, 1, 2, 0.1, Medium.LAND, Trait.CLIMBER),
    /** Revienta con lo que ataca, y a las murallas les hace mas dano que a nadie. No se acerca a los gatos. */
    CREEPER(2, 32, 1, 2, 1.5, Medium.LAND, Trait.EXPLOSIVE),
    /** Anda por el fondo tan bien como por la orilla. */
    DROWNED(2, 17, 1, 2, 0.2, Medium.AMPHIBIOUS, Trait.NONE),
    SPIDER_JOCKEY(3, 15, 2, 2, 0.1, Medium.LAND, Trait.CLIMBER),
    /** Lo que toca se marchita. Solo los hay en el Nether. */
    WITHER_SKELETON(2, 27, 1, 2, 0.2, Medium.LAND, Trait.VENOM),

    /** Cruza el vacio. Solo los hay en el End. */
    PHANTOM(3, 15, 1, 2, 0.1, Medium.AIR, Trait.NONE),

    /** Barca con cofre: lleva a una unidad de tierra. Tan indefensa como un civil. */
    BOAT(4, 0, 0, 2, 0, Medium.SEA, Trait.NONE),
    /** Barco ligero: escolta y caza barcas con su rayo. */
    GUARDIAN(5, 22, 2, 2, 0.3, Medium.SEA, Trait.NONE),
    /** Barco pesado: asedia desde el mar y deja a la ciudad con fatiga minera. */
    ELDER_GUARDIAN(3, 35, 3, 2, 0.8, Medium.SEA, Trait.NONE);

    /** Por donde se mueve. */
    public enum Medium {
        LAND, SEA, AIR,
        /** Tierra y mar, menos el oceano. */
        AMPHIBIOUS
    }

    /** Lo que hace distinta a una tropa de una faccion. Una por tropa como mucho: asi se entiende de un vistazo. */
    public enum Trait {
        NONE,
        /** Los rivales solo la ven desde la casilla de al lado. */
        STEALTH,
        /** Empuja una casilla a la tropa que aguanta su golpe. */
        RAM,
        /** Desentierra comida para la ciudad en cuyo territorio esta. */
        FORAGER,
        /** Lucha mejor en las tierras de su jugador. */
        TERRITORIAL,
        /** Envenena a quien sobrevive a su golpe: durante unos turnos pierde vida y no se cura. */
        VENOM,
        /** Golpea mas fuerte cuanta mas carrerilla coge. */
        CHARGE,
        /** Se hace una bola: al defenderse recibe la mitad de dano. */
        ARMOR,
        /** Lo que saquea lo aprovecha una de sus ciudades. */
        THIEF,
        /** Cercando vale por dos, tanto si ataca como si ayuda. */
        PACK,
        /** Tras atacar aun puede moverse un poco. */
        SKIRMISH,
        /** Lucha mejor cuanto mas herida este su presa. */
        HUNTER,
        /** Pega mas fuerte de lo que aguanta. */
        FRENZY,
        /** Si acaba con su presa puede volver a atacar. */
        RAMPAGE,
        /** Las heridas no le quitan fuerza. */
        RELENTLESS,
        /** Se cura con la mitad del dano que hace. */
        LEECH,
        /** Deja flotando a quien sobrevive a su golpe: en su siguiente turno solo podra dar un paso. */
        LEVITATION,
        /** Va de un salto a cualquier casilla de tierra a su alcance, haya lo que haya en medio. */
        TELEPORT,
        /** Sus colmillos salen en linea y alcanzan tambien a quien este detras. */
        FANGS,
        /** Cruza montanas. */
        CLIMBER,
        /** Muere al atacar. */
        EXPLOSIVE;

        /** Si se aprovecha mejor sin salir de casa. */
        boolean isDomestic() {
            return this == FORAGER || this == TERRITORIAL;
        }
    }

    public final int movement;
    /** Fuerza de combate. Los civiles tienen 0: no atacan y se les captura. */
    public final int strength;
    /** Alcance del ataque en casillas. Con mas de 1 es a distancia. */
    public final int range;
    /** Hasta cuantas casillas ve. */
    public final int sight;
    /** Cuanto de su dano recibe una muralla. Sin armas de asedio, casi nada. */
    public final double siege;
    public final Medium medium;
    public final Trait trait;
    /** Si pasa por encima de cualquier terreno. */
    public final boolean flies;
    /** Si es un barco. */
    public final boolean sails;

    UnitType(int movement, int strength, int range, int sight) {
        this(movement, strength, range, sight, Trait.NONE);
    }

    UnitType(int movement, int strength, int range, int sight, Trait trait) {
        this(movement, strength, range, sight, 0.2, Medium.LAND, trait);
    }

    UnitType(int movement, int strength, int range, int sight, double siege, Medium medium, Trait trait) {
        this.sight = sight;
        this.siege = siege;
        this.medium = medium;
        this.trait = trait;
        this.flies = medium == Medium.AIR;
        this.sails = medium == Medium.SEA;
        this.movement = movement;
        this.strength = strength;
        this.range = range;
    }

    public boolean isCivilian() {
        return strength == 0;
    }

    /** Obras o sermones que puede hacer antes de gastarse. */
    public int charges() {
        return this == BUILDER || this == CLERIC ? 3 : 0;
    }

    /** Si sabe explorar sola. */
    public boolean isScout() {
        return switch (this) {
            case CAMEL_SCOUT, SNOW_GOLEM, HORSE_RIDER, PARROT, FOX, PATROL, STRIDER, ENDERMAN, DOLPHIN, BOAT -> true;
            default -> false;
        };
    }

    /** Si es una tropa de verdad: ni civil ni explorador. */
    public boolean isTroop() {
        return !isCivilian() && !isScout();
    }

    public boolean isRanged() {
        return range > 1;
    }

    /** Si puede entrar en una ciudad vencida o quedarse con un civil. Desde lejos o desde el aire, no. */
    public boolean canSeize() {
        return !flies && !isRanged();
    }

    /** Si vive en un nido: ataca desde el y solo se posa en otro. */
    public boolean isAircraft() {
        return this == DRAGON || this == WITHER;
    }

    /** Cuantas puede tener a la vez un pueblo. */
    public int limit() {
        return switch (this) {
            case DRAGON -> 1;
            case WITHER -> 3;
            default -> Integer.MAX_VALUE;
        };
    }

    /** Si puede llevar a otra unidad a bordo. */
    public boolean isTransport() {
        return this == BOAT;
    }

    /** Si es una montura: dos unidades que ya no se separan. */
    public boolean isMount() {
        return switch (this) {
            case DUNE_LANCER, BEAR_GUNNER, CAVALRY, FALCONER, TRACKER, SIEGE_BEAST, BRUTE_RIDER, PORTER, SPIDER_JOCKEY -> true;
            default -> false;
        };
    }

    /** Si con otra igual puede formar una manada. */
    public boolean isGregarious() {
        return isTroop() && !isMount() && !isAircraft();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
