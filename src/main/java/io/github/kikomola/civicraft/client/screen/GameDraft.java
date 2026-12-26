package io.github.kikomola.civicraft.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.core.CityState;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.MapShape;
import io.github.kikomola.civicraft.core.MapSize;
import io.github.kikomola.civicraft.core.World;
import io.github.kikomola.civicraft.core.Skill;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.WorldOptions;

/** Partida a medio configurar, compartida por las dos pantallas de creacion. */
final class GameDraft {
    World world = World.OVERWORLD;
    MapSize size = MapSize.SMALL;
    MapShape shape = MapShape.CONTINENTS;
    String seedText = randomSeedText();
    Skill rivals = Skill.NORMAL;
    boolean barbarians;
    boolean totalWar;
    CityState.Share cityStates = CityState.Share.ONE;
    /** Una entrada por jugador; {@code null} es faccion aleatoria. El humano es la 0. */
    final List<Faction> factions = new ArrayList<>();

    GameDraft() {
        factions.add(Faction.SIROCCO);
        setPlayers(size.defaultPlayers);
    }

    static String randomSeedText() {
        return Integer.toString(new Random().nextInt(100_000_000));
    }

    long seed() {
        return WorldOptions.parseSeed(seedText).orElse(0);
    }

    int players() {
        return factions.size();
    }

    void setPlayers(int count) {
        int target = Mth.clamp(count, MapSize.MIN_PLAYERS, size.maxPlayers);
        while (factions.size() > target) {
            factions.removeLast();
        }
        while (factions.size() < target) {
            factions.add(null);
        }
    }

    void setSize(MapSize newSize) {
        size = newSize;
        setPlayers(newSize.defaultPlayers);
    }

    /** Aleatoria, primera, segunda... y vuelta a empezar. */
    void cycleFaction(int player) {
        Faction now = factions.get(player);
        List<Faction> all = Faction.PLAYABLE;
        factions.set(player, next(now, all));
    }

    @Nullable
    private static Faction next(@Nullable Faction now, List<Faction> all) {
        if (now == null) {
            return all.getFirst();
        }
        return now == all.getLast() ? null : all.get(all.indexOf(now) + 1);
    }

    GameSetup finish() {
        Random random = new Random();
        List<Faction> resolved = factions.stream()
                .map(f -> f != null ? f : Faction.PLAYABLE.get(random.nextInt(Faction.PLAYABLE.size()))).toList();
        return new GameSetup(world, size, shape, seed(), resolved, rivals, barbarians, totalWar, cityStates);
    }
}
