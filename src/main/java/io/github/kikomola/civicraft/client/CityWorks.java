package io.github.kikomola.civicraft.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

import io.github.kikomola.civicraft.core.Camp;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Road;
import io.github.kikomola.civicraft.world.BoardBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.lighting.LightEngine;

/**
 * Construye en el mundo de este cliente las ciudades y los campamentos que conoce su jugador. El servidor manda el terreno virgen, asi que
 * nadie puede ver en los bloques mas de lo que sabe. El tablero se repite en X y sus copias se cargan y descargan a su
 * aire: cada chunk se viste al llegar y se rehace cuando cambia una ciudad cercana.
 */
final class CityWorks {
    private static final int CHUNKS_PER_TICK = 4;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private final ClientGame game;
    private final BoardBuilder builder;
    /** Obras que esperan a que se vea el golpe que las causa. */
    private final List<Delayed> delayed = new ArrayList<>();
    /** Chunks por rehacer. */
    private final Set<ChunkPos> pending = new LinkedHashSet<>();

    /** @param tile donde esta el centro de la obra @param touches los chunks que toca, contando lo que hay que borrar */
    private record Delayed(long due, int tile, Predicate<ChunkPos> touches) {
    }

    CityWorks(ClientGame game) {
        this.game = game;
        this.builder = new BoardBuilder(game.board(), CityWorks::template);
    }

    /** Las casas de aldea vienen en el propio juego, tambien cuando el mundo es de otro ordenador. */
    static StructureTemplate template(ResourceLocation id) {
        var resource = Minecraft.getInstance().getVanillaPackResources()
                .getResource(PackType.SERVER_DATA, id.withPath(path -> "structure/" + path + ".nbt"));
        if (resource == null) {
            throw new IllegalStateException("Falta el edificio de aldea " + id);
        }
        try (InputStream in = resource.get()) {
            CompoundTag tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            StructureTemplate template = new StructureTemplate();
            template.load(BuiltInRegistries.BLOCK.asLookup(),
                    DataFixTypes.STRUCTURE.updateToCurrentVersion(DataFixers.getDataFixer(), tag, NbtUtils.getDataVersion(tag, 500)));
            return template;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Rehace lo que cambia entre lo que se sabia y lo que se sabe. @param when cuando debe verse */
    void rebuild(GameState before, GameState now, long when) {
        for (City old : before.cities()) {
            if (now.cityAt(old.tile()) == null) {
                delayed.add(new Delayed(when, old.tile(), pos -> builder.touches(old, pos)));
            }
        }
        for (City city : now.cities()) {
            City old = before.cityAt(city.tile());
            if (old == null || !old.looksLike(city)) {
                delayed.add(new Delayed(when, city.tile(), pos -> builder.touches(city, pos) || old != null && builder.touches(old, pos)));
            }
        }
        Stream.concat(before.camps().stream().filter(camp -> now.campAt(camp.tile()) == null),
                now.camps().stream().filter(camp -> before.campAt(camp.tile()) == null))
                .forEach(camp -> delayed.add(new Delayed(when, camp.tile(), pos -> builder.touches(camp, pos))));
        if (before.roads() != now.roads()) {
            Set<Road> old = new HashSet<>(before.roads());
            now.roads().stream().filter(road -> !old.contains(road)).forEach(road -> delayed.add(new Delayed(when, road.tile(), pos -> builder.touches(road, pos))));
        }
    }

    void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        delayed.removeIf(work -> {
            boolean due = Clock.now() >= work.due;
            if (due) {
                enqueue(level, work);
            }
            return due;
        });
        int budget = CHUNKS_PER_TICK;
        for (Iterator<ChunkPos> it = pending.iterator(); it.hasNext() && budget > 0;) {
            ChunkPos pos = it.next();
            it.remove();
            LevelChunk chunk = level.getChunkSource().getChunk(pos.x, pos.z, false);
            if (chunk != null) {
                builder.build(chunk, citiesAt(pos), campsAt(pos), roadsAt(pos), (at, state) -> level.setBlock(at, state, FLAGS));
                budget--;
            }
        }
    }

    /** Apunta las copias cargadas de los chunks que toca una obra. */
    private void enqueue(ClientLevel level, Delayed work) {
        HexGrid grid = game.board().grid();
        int tile = work.tile;
        double x = grid.nearestCopyX(HexGrid.centerX(grid.col(tile), grid.row(tile)), game.camera().x());
        double z = HexGrid.centerZ(grid.row(tile));
        for (int copy = -1; copy <= 1; copy++) {
            for (int cx = chunk(x - BoardBuilder.REACH); cx <= chunk(x + BoardBuilder.REACH); cx++) {
                for (int cz = chunk(z - BoardBuilder.REACH); cz <= chunk(z + BoardBuilder.REACH); cz++) {
                    ChunkPos pos = new ChunkPos(cx + copy * grid.cols(), cz);
                    if (level.getChunkSource().getChunk(pos.x, pos.z, false) != null
                            && work.touches.test(pos)) {
                        pending.add(pos);
                    }
                }
            }
        }
    }

    private static int chunk(double block) {
        return (int) Math.floor(block) >> 4;
    }

    private List<City> citiesAt(ChunkPos pos) {
        return game.shownCities().stream().filter(city -> builder.touches(city, pos)).toList();
    }

    private List<Camp> campsAt(ChunkPos pos) {
        return game.state().camps().stream().filter(camp -> builder.touches(camp, pos)).toList();
    }

    private List<Road> roadsAt(ChunkPos pos) {
        return game.state().roads().stream().filter(road -> builder.touches(road, pos)).toList();
    }

    /** Viste un chunk recien llegado antes de que se dibuje. */
    void dress(ClientLevel level, LevelChunk chunk) {
        List<City> cities = citiesAt(chunk.getPos());
        List<Camp> camps = campsAt(chunk.getPos());
        List<Road> roads = roadsAt(chunk.getPos());
        if (cities.isEmpty() && camps.isEmpty() && roads.isEmpty()) {
            return;
        }
        List<BlockPos> lit = new ArrayList<>();
        builder.build(chunk, cities, camps, roads, (pos, state) -> {
            BlockState old = chunk.getBlockState(pos);
            chunk.setBlockState(pos, state, false);
            if (LightEngine.hasDifferentLightProperties(level, pos, old, state)) {
                lit.add(pos);
            }
        });
        // La luz del terreno virgen llega detras, en la misma cola: la de las casas se calcula despues de ella.
        level.queueLightUpdate(() -> level.queueLightUpdate(() -> lit.forEach(level.getChunkSource().getLightEngine()::checkBlock)));
    }
}
