package io.github.kikomola.civicraft.core;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Decide con quien estar en guerra y con quien en paz, con lo que sabe un jugador que lleva la maquina. */
final class Envoy {
    /** Cada cuantos turnos se plantea declarar una guerra. */
    private static final int COUNCIL = 3;
    /** Turnos que aguanta una guerra antes de que le pese. */
    private static final double STAMINA = 12;
    /** Lo que tienen que pesar los motivos para firmar la paz si se la ofrecen, y para pedirla. */
    private static final double RELIEF = 1;
    private static final double PLEA = 1.5;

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
    private double edge(int rival) {
        return (race.standings().get(player).might().army() + 20.0) / (race.standings().get(rival).might().army() + 20.0);
    }

    /** Si hay que pararle los pies a alguien antes de que gane, o si ya se ha quedado con la fe de los propios. */
    private boolean isWinning(int rival) {
        int alive = (int) race.standings().stream().filter(Race.Standing::alive).count();
        long capitals = view.cities().stream().filter(city -> race.isCapital(city.tile()) && city.owner() == rival).count();
        return race.standings().get(rival).journey() > 0 || race.standings().get(player).religion() == rival || race.peoplesOf(rival) >= Math.max(2, Victory.flocks(alive) - 1)
                || capitals >= Math.max(2, Victory.capitals(race.standings().size()) - 1);
    }

    /** @param pleading si es uno mismo quien da el paso */
    boolean wantsPeace(int rival, boolean pleading) {
        Relation relation = view.diplomacy().between(player, rival);
        if (isWinning(rival) || relation == null) {
            return false;
        }
        double reasons = (view.turn() - relation.since()) / STAMINA - Math.log(edge(rival)) / Math.log(2);
        // Cada guerra mas pesa, y cada ciudad que se ha perdido, tambien.
        reasons += view.diplomacy().enemies(player).stream().filter(other -> other != rival && race.isAlive(other)).count();
        reasons += view.cities().stream().filter(city -> city.founder() == player && city.owner() == rival).count();
        reasons -= view.cities().stream().filter(city -> city.owner() == rival && isBesieged(city)).count() * 2;
        reasons -= ambition == Ambition.CONQUEST ? 1 : 0;
        return reasons >= (pleading ? PLEA : RELIEF);
    }

    /** Si las tropas propias ya estan haciendo caer una ciudad. */
    private boolean isBesieged(City city) {
        return city.health() < City.MAX_HEALTH && view.units().stream().filter(unit -> unit.owner() == player && unit.type().isTroop()
                && map.grid().distance(unit.tile(), city.tile()) <= General.CAMP_FAR).count() >= 2;
    }

    /** Si deja pasar a otro por su tierra: a quien le deja pasar a el. */
    boolean welcomes(int guest) {
        return view.diplomacy().between(player, guest).stand(guest).opens();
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
        return open.stream().filter(rival -> edge(rival) >= nerve()).map(rival -> new Plan(rival, campaign(rival, army)))
                .filter(plan -> plan.campaign != null && plan.campaign.stage() != General.Stage.MUSTER)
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

    /** Por donde empezaria una guerra con alguien, o {@code null} si no puede con ninguna de sus ciudades. */
    private General.Campaign campaign(int rival, List<Unit> army) {
        GameState war = view.with(view.diplomacy().declaring(player, rival, view.turn()));
        Set<Integer> others = view.cities().stream().filter(city -> city.owner() != rival).map(City::tile).collect(Collectors.toSet());
        General general = new General(war, race, setup.players(), player, map);
        General.Campaign march = general.march(army, others);
        return march != null ? march : general.invasion(army, List.of(), others);
    }
}
