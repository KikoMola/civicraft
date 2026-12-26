package io.github.kikomola.civicraft.core;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Decide con quien estar en guerra y con quien en paz, con lo que sabe un jugador que lleva la maquina. */
final class Envoy {
    /** Cada cuantos turnos se plantea declarar una guerra. */
    private static final int COUNCIL = 3;
    /** Turnos que aguanta una guerra antes de que le pese. */
    private static final double STAMINA = 12;
    /** Lo que tienen que pesar los motivos para firmar la paz si se la ofrecen, y para pedirla. */
    static final double RELIEF = 1;
    private static final double PLEA = 1.5;
    /** Los agravios que quitan tantas ganas de paz como las que da una derrota. */
    private static final double GRUDGE = 60;
    /** Lo que pide por ir a la guerra contra alguien de su talla. */
    private static final double FEE = 120;
    /** Las ganas de paz que da que otro este a punto de ganar. */
    private static final double COMMON_CAUSE = 2;

    /** Pasos hacia la victoria cientifica con los que un rival da miedo: la tecnologia, el portal y los ojos. */
    private static final int ALARM = 3;

    private final GameState view;
    private final Race race;
    private final GameSetup setup;
    private final int player;
    private final BoardMap map;
    private final Ambition ambition;
    private final Skill skill;

    Envoy(GameState view, Race race, GameSetup setup, int player, BoardMap map, Ambition ambition, Skill skill) {
        this.view = view;
        this.race = race;
        this.setup = setup;
        this.player = player;
        this.map = map;
        this.ambition = ambition;
        this.skill = skill;
    }

    /** Lo fuerte que es uno mismo frente a otro: 1 si estan a la par. */
    double edge(int rival) {
        return (race.standings().get(player).might().army() + 20.0) / (race.standings().get(rival).might().army() + 20.0);
    }

    Opinion opinion(int rival) {
        return Opinion.of(view, race, setup, map, player, rival);
    }

    /** Si alguien ya solo tiene que preparar su expedicion al End, o la tiene de camino. Con un mar por medio, despues seria tarde. */
    private boolean isLeaving(int rival) {
        return race.standings().get(rival).steps() >= ALARM;
    }

    /** Si hay que pararle los pies a alguien antes de que gane, o si ya se ha quedado con la fe de los propios. */
    private boolean isWinning(int rival) {
        int alive = (int) race.standings().stream().filter(Race.Standing::alive).count();
        long capitals = view.cities().stream().filter(city -> race.isCapital(city.tile()) && city.owner() == rival).count();
        return isLeaving(rival) || race.standings().get(player).religion() == rival || race.peoplesOf(rival) >= Math.max(2, Victory.flocks(alive) - 1)
                || capitals >= Math.max(2, Victory.capitals(race.standings().size()) - 1);
    }

    /** Si se haria amigo de alguien, o aliado: con quien le cae bien y no esta a punto de ganarle. */
    boolean trusts(int rival, Bond.Kind kind) {
        return !isWinning(rival) && opinion(rival).total() >= kind.trust;
    }

    /** Si hay que dejar tirado a un amigo porque va a ganar. */
    boolean betrays(int friend) {
        return isWinning(friend);
    }

    /** Lo fuerte que es frente a otro y a los que saldrian en su defensa, que tardarian en llegar. */
    private double odds(int prey) {
        double help = view.diplomacy().defenders(prey, player).stream().filter(race::isAlive).mapToInt(ally -> Math.max(0, race.standings().get(ally).might().army())).sum();
        return (race.standings().get(player).might().army() + 20.0) / (race.standings().get(prey).might().army() + help / 2 + 20.0);
    }

    /** @param pleading si es uno mismo quien da el paso */
    boolean wantsPeace(int rival, boolean pleading) {
        return weariness(rival) >= (pleading ? PLEA : RELIEF);
    }

    /** Las ganas que tiene de dejar una guerra. Con quien hay que pararle los pies, ninguna. */
    double weariness(int rival) {
        Relation relation = view.diplomacy().between(player, rival);
        if (isWinning(rival) || relation == null) {
            return Double.NEGATIVE_INFINITY;
        }
        double reasons = (view.turn() - relation.since()) / STAMINA - Math.log(edge(rival)) / Math.log(2);
        // Cada guerra mas pesa, y cada ciudad que se ha perdido, tambien.
        reasons += view.diplomacy().enemies(player).stream().filter(other -> other != rival && race.isAlive(other)).count();
        reasons += view.cities().stream().filter(city -> city.founder() == player && city.owner() == rival).count();
        reasons -= view.cities().stream().filter(city -> city.owner() == rival && isBesieged(city)).count() * 2;
        reasons -= ambition == Ambition.CONQUEST ? 1 : 0;
        reasons -= relation.stand(player).grudge() / GRUDGE;
        // Mejor juntarse contra quien va a ganar.
        reasons += IntStream.range(0, race.standings().size()).anyMatch(other -> other != player && race.isAlive(other) && isLeaving(other))
                ? COMMON_CAUSE : 0;
        return reasons;
    }

    /** Si las tropas propias ya estan haciendo caer una ciudad. */
    private boolean isBesieged(City city) {
        return city.health() < City.MAX_HEALTH && view.units().stream().filter(unit -> unit.owner() == player && unit.type().isTroop()
                && map.grid().distance(unit.tile(), city.tile()) <= General.CAMP_FAR).count() >= 2;
    }

    /** Si deja pasar a otro por su tierra: a quien le deja pasar a el, si se fia de el, y a quien le cae bien. */
    boolean welcomes(int guest) {
        Opinion.Mood mood = opinion(guest).mood();
        return mood.compareTo(Opinion.Mood.KIND) >= 0 || mood != Opinion.Mood.HOSTILE && view.diplomacy().between(player, guest).isOpen(guest);
    }

    /** Lo que cobra por meterse en una guerra contra alguien, en esmeraldas, o -1 si no lo haria por nada. */
    double fee(int foe) {
        if (view.diplomacy().warProblem(player, foe, view.turn()) != null) {
            return -1;
        }
        double taste = switch (opinion(foe).mood()) {
            case HOSTILE -> 0.5;
            case WARY -> 0.8;
            case NEUTRAL -> 1;
            case KIND -> 2;
            case FRIENDLY -> -1;
        };
        long busy = view.diplomacy().enemies(player).stream().filter(race::isAlive).count();
        return isWinning(foe) ? 10 : taste < 0 ? -1 : Math.clamp(FEE * taste * (1 + busy) / edge(foe), 40, 500);
    }

    /** Si le conviene denunciar a alguien antes de atacarlo, para que los demas no se lo tengan en cuenta. Un conquistador no se entretiene. */
    boolean warns(int prey) {
        return ambition != Ambition.CONQUEST && !isWinning(prey) && view.diplomacy().cause(player, prey, view.turn(), false) == Relation.Cause.SURPRISE;
    }

    /** Si no soporta a alguien y quiere que se sepa. */
    boolean loathes(int rival) {
        return opinion(rival).mood() == Opinion.Mood.HOSTILE;
    }

    /**
     * A quienes declara la guerra este turno: a quien este a punto de ganar y, si no tiene otra entre manos, al que mas a mano
     * le quede de los que puede vencer.
     *
     * @param army tropas con las que cuenta
     */
    List<Integer> prey(List<Unit> army) {
        List<Integer> open = view.diplomacy().relations().stream().filter(relation -> relation.involves(player) && !relation.war())
                .map(relation -> relation.other(player)).filter(race::isAlive)
                .filter(rival -> view.diplomacy().warProblem(player, rival, view.turn()) == null).toList();
        List<Integer> winning = open.stream().filter(this::isWinning).toList();
        if (!winning.isEmpty()) {
            return winning;
        }
        boolean busy = view.diplomacy().enemies(player).stream().anyMatch(race::isAlive);
        if (busy || view.turn() <= skill.truce || Math.floorMod(view.turn() + player, COUNCIL) != 0) {
            return List.of();
        }
        return open.stream().filter(rival -> odds(rival) >= nerve() * patience(rival)).map(rival -> new Plan(rival, campaign(rival, army)))
                // La flota se arma con la guerra ya en marcha: basta con que haya a donde ir y con quien.
                .filter(plan -> plan.campaign != null && (plan.campaign.isOverseas() || plan.campaign.stage() != General.Stage.MUSTER))
                .min(Comparator.<Plan>comparingInt(plan -> plan.campaign.isOverseas() ? 1 : 0).thenComparingInt(plan -> plan.campaign.isOverseas() ? 0
                        : plan.campaign.steps()[plan.campaign.base().tile()]).thenComparingInt(plan -> plan.rival))
                .map(plan -> List.of(plan.rival)).orElse(List.of());
    }

    private record Plan(int rival, General.Campaign campaign) {
    }

    /** Cuanto mas fuerte que otro tiene que ser para atacarlo. */
    private double nerve() {
        return ambition == Ambition.CONQUEST ? 0.9 : 1.6;
    }

    /** Cuanto se lo piensa segun lo que opina de el. A los amigos no los ataca. */
    private double patience(int rival) {
        return switch (opinion(rival).mood()) {
            case HOSTILE -> 0.75;
            case WARY -> 0.9;
            case NEUTRAL -> 1;
            case KIND -> 1.3;
            case FRIENDLY -> Double.POSITIVE_INFINITY;
        };
    }

    /** Por donde empezaria una guerra con alguien, o {@code null} si no puede con ninguna de sus ciudades. */
    private General.Campaign campaign(int rival, List<Unit> army) {
        GameState war = view.with(view.diplomacy().declaring(player, rival, view.turn()));
        Set<Integer> others = view.cities().stream().filter(city -> city.owner() != rival).map(City::tile).collect(Collectors.toSet());
        General general = new General(war, race, setup.players(), player, map);
        General.Campaign march = general.march(army, others);
        return march != null ? march : general.invasion(army, List.of(), others);
    }
}
