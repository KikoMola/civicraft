package io.github.kikomola.civicraft.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Journey;
import io.github.kikomola.civicraft.core.Improvement;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Resource;
import io.github.kikomola.civicraft.core.Terrain;
import io.github.kikomola.civicraft.core.TerrainShape;
import io.github.kikomola.civicraft.core.Unit;
import io.github.kikomola.civicraft.core.UnitType;
import io.github.kikomola.civicraft.world.BoardBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Dibuja sobre el mundo lo que no son bloques: rejilla, resaltados y unidades. */
final class BoardRenderer {
    private static final float UNIT_SCALE = 3.4F;
    private static final float WILDLIFE_SCALE = 1.9F;
    /** Por debajo del bloque mas profundo que coloca el generador. */
    static final double UNDERGROUND_Y = 43;
    /** Trozos en que se parte cada lado para que las lineas se adapten al relieve. */
    /** Medio ancho del trazo de un camino y largo de cada tramo recto, en bloques. */
    private static final double LINE_WIDTH = 0.35;
    private static final double LINE_STEP = 1;
    /** Borde oscuro del trazo, para que se vea igual en la arena que en la nieve. */
    private static final double LINE_EDGE = 0.25;
    private static final int LINE_SHADE = 0x101420;
    /** Lo mas lejos que se teletransporta alguien por su cuenta. */
    private static final int LONGEST_LEAP = 3;
    private static final int EDGE_PARTS = 4;
    /** Medio lado del estanque de un portal. */
    private static final double POOL = 3.1;
    /** El color de la luz que sale de un portal del End abierto. */
    private static final int PORTAL_LIGHT = 0xFFB06CFF;

    private BoardRenderer() {
    }

    // --- Suelo provisional ---

    /**
     * El mapa plano, para las zonas cuyos chunks aun no han llegado. Se dibuja por debajo de todos los bloques,
     * pero ampliado desde la camara de forma que coincide en pantalla con el nivel del suelo.
     */
    static void ground(ClientGame game, Vec3 eye) {
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType type = RenderType.text(game.flatMap().location());
        VertexConsumer out = buffers.getBuffer(type);
        HexGrid grid = game.board().grid();
        double groundY = TerrainShape.LAND_Y + 1 - eye.y;
        double scale = (UNDERGROUND_Y - eye.y) / groundY;
        double reach = game.camera().distance() * 3;
        double west = eye.x - reach;
        double east = eye.x + reach;
        for (double[] corner : new double[][] {{west, 0}, {west, 1}, {east, 1}, {east, 0}}) {
            out.addVertex((float) ((corner[0] - eye.x) * scale), (float) (groundY * scale),
                            (float) ((corner[1] * grid.depthInBlocks() - eye.z) * scale))
                    .setColor(0xFFB8B8B8)
                    .setUv((float) (corner[0] / grid.widthInBlocks()), (float) corner[1])
                    .setLight(LightTexture.FULL_BRIGHT);
        }
        // La niebla se calcula en los vertices y, al ser un solo cuadrado enorme, lo cubriria entero.
        float fogStart = RenderSystem.getShaderFogStart();
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        buffers.endBatch(type);
        RenderSystem.setShaderFogStart(fogStart);
    }

    // --- El End ---

    /** Las estrellas que hay debajo de las islas del End y en los portales. */
    static void stars(ClientGame game, Vec3 eye) {
        if (game.board().map().world().hasSeas()) {
            return;
        }
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(RenderType.endPortal());
        double reach = game.camera().distance() * 3;
        square(out, 0, UNDERGROUND_Y - 0.5 - eye.y, 0, reach);
        Board board = game.board();
        for (int tile = 0; tile < board.grid().tileCount(); tile++) {
            if (board.map().isGateway(tile) && game.fog().isUncovered(tile)) {
                Vec3 at = tileCenter(board, tile);
                forEachCopy(board, at.x, eye.x, reach, x -> square(out, x - eye.x, TerrainShape.LAND_Y + 1.3 - eye.y, at.z - eye.z, POOL));
            }
        }
        buffers.endBatch(RenderType.endPortal());
    }

    /** Un cuadrado tumbado, con las esquinas recortadas en octogono si es pequeno. */
    private static void square(VertexConsumer out, double x, double y, double z, double half) {
        double cut = half == POOL ? half * 0.42 : half;
        for (double[] slab : new double[][] {{-half, -cut, half, cut}, {-cut, -half, cut, half}}) {
            out.addVertex((float) (x + slab[0]), (float) y, (float) (z + slab[1]));
            out.addVertex((float) (x + slab[0]), (float) y, (float) (z + slab[3]));
            out.addVertex((float) (x + slab[2]), (float) y, (float) (z + slab[3]));
            out.addVertex((float) (x + slab[2]), (float) y, (float) (z + slab[1]));
        }
    }

    // --- Unidades ---

    /** A cuantos bloques del suelo vuela quien sale de un nido. */
    private static final double ALTITUDE = 9;
    /** Flechas que dispara a la vez una ciudad. */
    private static final int VOLLEY = 5;

    static void units(ClientGame game, Vec3 eye) {
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        PoseStack pose = new PoseStack();
        double reach = game.camera().distance() * 1.6;
        float now = Clock.now() % 3_600_000L / 1000F;
        for (Battle.Actor actor : game.actors()) {
            Unit unit = actor.unit();
            if (actor.fall() > 0 && unit.type() == UnitType.CREEPER) {
                continue; // ha reventado
            }
            Vec3 at = position(game, actor);
            UnitModels.Stance stance = new UnitModels.Stance(heading(game, actor), now + unit.id() * 1.7F,
                    actor.walking() ? 1 : 0, actor.strike(), actor.hurt(),
                    unit.owner(), game.emerging(unit), unit.cargo() == null ? null : unit.cargo().type());
            forEachCopy(game.board(), at.x, eye.x, reach, x -> {
                pose.pushPose();
                pose.translate(x - eye.x, at.y - eye.y, at.z - eye.z);
                pose.scale(UNIT_SCALE, UNIT_SCALE, UNIT_SCALE);
                if (unit.type() == UnitType.DROWNED && game.board().shape().column((int) Math.floor(at.x), (int) Math.floor(at.z)).tile().terrain().water) {
                    pose.translate(0, -0.85, 0); // vadea con el agua al pecho
                }
                if (isLeap(game, actor)) {
                    // Se esfuma en una casilla y aparece en la otra.
                    float there = (float) Math.abs(1 - 2 * actor.t());
                    pose.scale(there, 0.4F + 0.6F * there, there);
                }
                if (actor.fall() > 0 && unit.type().sails) {
                    // Se va a pique de popa.
                    pose.translate(0, -3 * actor.fall(), 0);
                    pose.mulPose(Axis.XP.rotationDegrees(-50 * actor.fall()));
                } else if (actor.fall() > 0) {
                    // Cae de lado, como cualquier criatura del juego, y se encoge al desaparecer.
                    pose.mulPose(Axis.ZP.rotationDegrees(90 * Math.min(1, actor.fall() * 2)));
                    float size = Math.min(1, 2 - actor.fall() * 2);
                    pose.scale(size, size, size);
                }
                if (unit.type() == UnitType.MERCHANT && game.board().shape().column((int) Math.floor(at.x), (int) Math.floor(at.z)).tile().isNavigable()) {
                    UnitModels.unit(pose, buffers, UnitType.BOAT, game.faction(unit.owner()), stance.aboard(UnitType.MERCHANT)); // cruza en barca
                } else {
                    UnitModels.troop(pose, buffers, unit, game.faction(unit.owner()), stance);
                }
                pose.popPose();
            });
        }
        Battle battle = game.battle();
        if (battle != null && battle.beam() >= 0) {
            beam(game, battle, buffers, pose, eye, reach, now);
        }
        if (battle != null) {
            // De una muralla sale una andanada; lo demas va de uno en uno.
            for (int i = 0; i < (battle.attacker == null ? VOLLEY : 1); i++) {
                projectile(game, battle, i, buffers, pose, eye, reach);
            }
            fangs(game, battle, buffers, pose, eye, reach);
        }
        buffers.endBatch();
    }

    /** @param index cual es de los que salen seguidos */
    private static void projectile(ClientGame game, Battle battle, int index, MultiBufferSource buffers, PoseStack pose, Vec3 eye, double reach) {
        double t = battle.projectile(index * 70L);
        if (t < 0) {
            return;
        }
        UnitType type = battle.attacker == null ? null : battle.attacker.type();
        double spread = type == null ? 1.6 * ((index * 2) % VOLLEY - VOLLEY / 2) : 0;
        double height = type == null ? 12 : type == UnitType.WITHER ? ALTITUDE + 4 : type == UnitType.GHAST ? 9 : 5;
        Vec3 at = position(game, battle.along(t)).add(spread, Mth.lerp(t, height, 4) + 6 * t * (1 - t), 0);
        // Hacia donde vuela visto en pantalla: a una flecha se le nota.
        Vec3 path = position(game, battle.along(1)).subtract(position(game, battle.along(0))).add(0, 4 - height + 6 * (1 - 2 * t), 0);
        double pitch = Math.toRadians(game.camera().pitch());
        float course = (float) Math.atan2(path.y * Math.cos(pitch) - path.z * Math.sin(pitch), path.x);
        forEachCopy(game.board(), at.x, eye.x, reach, x -> {
            pose.pushPose();
            pose.translate(x - eye.x, at.y - eye.y, at.z - eye.z);
            pose.mulPose(game.camera().rotation());
            UnitModels.projectile(pose, buffers, type, course);
            pose.popPose();
        });
    }

    /** Los colmillos de un invocador, que van saliendo del suelo en linea hasta el objetivo y quien haya detras. */
    private static void fangs(ClientGame game, Battle battle, MultiBufferSource buffers, PoseStack pose, Vec3 eye, double reach) {
        double tiles = game.board().grid().distance(battle.strike.from(), battle.strike.target());
        double last = battle.second == null ? 1 : 1 + 1 / tiles;
        for (double share = 0.35 / tiles; share <= last + 0.01; share += 0.3 / tiles) {
            float progress = battle.fangs(share);
            if (progress < 0) {
                continue;
            }
            Vec3 at = position(game, battle.along(share));
            forEachCopy(game.board(), at.x, eye.x, reach, x -> {
                pose.pushPose();
                pose.translate(x - eye.x, at.y - eye.y, at.z - eye.z);
                pose.scale(UNIT_SCALE, UNIT_SCALE, UNIT_SCALE);
                IllagerModels.fangs(pose, buffers, heading(game, battle.along(0)), progress);
                pose.popPose();
            });
        }
    }

    /** El rayo de un guardian, desde su ojo hasta el objetivo. */
    private static void beam(ClientGame game, Battle battle, MultiBufferSource buffers, PoseStack pose, Vec3 eye, double reach, float now) {
        UnitType type = battle.attacker.type();
        int source = battle.strike.from();
        int target = battle.strike.target();
        Vec3 start = position(game, new Battle.Actor(battle.attacker, source, target, 0, false, 0, false, 0))
                .add(0, UnitModels.eye(type) * UNIT_SCALE, 0);
        Vec3 end = position(game, new Battle.Actor(battle.attacker, source, target, 1, false, 0, false, 0)).add(0, 3, 0);
        Vec3 path = end.subtract(start);
        Vec3 from = start.add(path.normalize().scale(type == UnitType.ELDER_GUARDIAN ? 3.6 : 2.2)); // sale de la pupila
        double length = end.subtract(from).length();
        forEachCopy(game.board(), from.x, eye.x, reach, x -> {
            pose.pushPose();
            pose.translate(x - eye.x, from.y - eye.y, from.z - eye.z);
            pose.mulPose(Axis.YP.rotation((float) Math.atan2(path.x, path.z)));
            pose.mulPose(Axis.XP.rotation((float) Math.acos(path.y / path.length())));
            pose.scale(UNIT_SCALE, UNIT_SCALE, UNIT_SCALE);
            UnitModels.beam(pose, buffers, type, (float) length / UNIT_SCALE, battle.beam(), now);
            pose.popPose();
        });
    }

    // --- Portales ---

    /** La luz que sale de los portales abiertos. La ve todo el mundo, por encima de la niebla. */
    static void portals(ClientGame game, Vec3 eye) {
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        PoseStack pose = new PoseStack();
        double reach = game.camera().distance() * 1.6;
        long now = Clock.now();
        for (City city : game.shownCities()) {
            if (!city.industry().has(Project.ENDER_EYES)) {
                continue;
            }
            Vec3 center = tileCenter(game.board(), city.industry().siteOf(Project.END_PORTAL)).add(0, 0, -BoardBuilder.PORTAL_SETBACK);
            int floor = game.board().shape().column(Mth.floor(center.x), Mth.floor(center.z)).topY() + 1;
            forEachCopy(game.board(), center.x, eye.x, reach, x -> {
                pose.pushPose();
                pose.translate(x - eye.x, floor + 0.75 - eye.y, center.z - eye.z);
                BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION, now % 50 / 50F, 1, now / 50, 0, 256, PORTAL_LIGHT, 0.5F, 0.9F);
                pose.popPose();
            });
        }
        buffers.endBatch();
    }

    // --- Animales de los recursos ---

    /** Si hay un campamento o un portal, hecho o en obras. */
    private static boolean isZone(ClientGame game, int tile) {
        return game.state().cities().stream().anyMatch(city -> city.industry().isZone(tile));
    }

    /** Ganado suelto o en sus pastos y peces que saltan: viven en su casilla y no cuentan para nada. */
    static void wildlife(ClientGame game, Vec3 eye) {
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        PoseStack pose = new PoseStack();
        Board board = game.board();
        double reach = game.camera().distance() * 1.4;
        double now = Clock.now() % 3_600_000L / 1000.0;
        for (int tile = 0; tile < board.grid().tileCount(); tile++) {
            Resource resource = board.map().tile(tile).resource();
            if (!resource.isLivestock() && resource != Resource.FISH || !game.fog().isUncovered(tile)
                    || game.state().cityAt(tile) != null || isZone(game, tile)) {
                continue;
            }
            Vec3 center = tileCenter(board, tile);
            if (Math.abs(center.z - eye.z) > reach + 40) {
                continue;
            }
            Improvement improvement = game.state().improvementAt(tile);
            if (improvement != null && improvement.pillaged()) {
                continue;
            }
            for (int i = 0; i < 3; i++) {
                double seed = tile * 2.399 + i * 2.094;
                if (resource == Resource.FISH) {
                    fish(game, buffers, pose, eye, reach, center, now, seed);
                } else {
                    grazer(game, buffers, pose, eye, reach, center, now, seed, resource);
                }
            }
        }
        buffers.endBatch();
    }

    /** Pasea alrededor de un punto y se para de vez en cuando. */
    private static void grazer(ClientGame game, MultiBufferSource buffers, PoseStack pose, Vec3 eye, double reach, Vec3 center,
            double now, double seed, Resource kind) {
        double cycle = now * 0.12 + seed;
        double phase = cycle - Math.floor(cycle);
        double turn = Math.floor(cycle) * 2.4 + Math.min(1, phase * 2) * 2.4;
        double x = center.x + Math.cos(seed) * 5 + Math.cos(turn) * 0.9;
        double z = center.z + Math.sin(seed) * 5 + Math.sin(turn) * 0.9;
        double y = game.surface().at(x, z);
        float yaw = (float) Math.toDegrees(Math.atan2(-Math.sin(turn), Math.cos(turn)));
        forEachCopy(game.board(), x, eye.x, reach, copy -> {
            pose.pushPose();
            pose.translate(copy - eye.x, y - eye.y, z - eye.z);
            pose.scale(WILDLIFE_SCALE, WILDLIFE_SCALE, WILDLIFE_SCALE);
            LivestockModels.animal(pose, buffers, kind, yaw, (float) (now + seed), phase < 0.5 ? 1 : 0);
            pose.popPose();
        });
    }

    /** Salta fuera del agua cada pocos segundos. */
    private static void fish(ClientGame game, MultiBufferSource buffers, PoseStack pose, Vec3 eye, double reach, Vec3 center,
            double now, double seed) {
        double cycle = now * 0.35 + seed;
        double t = (cycle - Math.floor(cycle)) * 2.6;
        if (t >= 1) {
            return;
        }
        double angle = Math.floor(cycle) * 2.4 + seed;
        double x = center.x + Math.cos(seed) * 3 + Math.cos(angle) * 4 * (t - 0.5);
        double z = center.z + Math.sin(seed) * 3 + Math.sin(angle) * 4 * (t - 0.5);
        double y = TerrainShape.WATER_Y + 8 * t * (1 - t);
        forEachCopy(game.board(), x, eye.x, reach, copy -> {
            pose.pushPose();
            pose.translate(copy - eye.x, y - eye.y, z - eye.z);
            pose.scale(3, 3, 3);
            float yaw = (float) Math.toDegrees(Math.PI / 2 - angle);
            if (Guise.isNether()) {
                NetherModels.hopper(pose, buffers, yaw, (float) t);
            } else {
                UnitModels.fish(pose, buffers, yaw, (float) (70 * (1 - 2 * t)), (float) now);
            }
            pose.popPose();
        });
    }

    private interface CopyConsumer {
        void accept(double x);
    }

    /** Llama una vez por cada repeticion del tablero en la que {@code x} queda a la vista. */
    private static void forEachCopy(Board board, double x, double center, double reach, CopyConsumer consumer) {
        double lap = board.grid().widthInBlocks();
        for (double copy = x + Math.ceil((center - reach - x) / lap) * lap; copy <= center + reach; copy += lap) {
            consumer.accept(copy);
        }
    }

    private static Vec3 position(ClientGame game, Battle.Actor segment) {
        Board board = game.board();
        Vec3 from = tileCenter(board, segment.from());
        Vec3 to = tileCenter(board, segment.to());
        if (isLeap(game, segment)) {
            Vec3 at = segment.t() < 0.5 ? from : to;
            return new Vec3(at.x, game.surface().at(at.x, at.z), at.z);
        }
        double x = Mth.lerp(segment.t(), from.x, board.grid().nearestCopyX(to.x, from.x));
        double z = Mth.lerp(segment.t(), from.z, to.z);
        // En vuelo no sube y baja con cada casa que tiene debajo.
        double ground = segment.lift() > 0 && !segment.walking() ? Mth.lerp(segment.t(), game.surface().at(from.x, from.z), game.surface().at(to.x, to.z))
                : game.surface().at(x, z);
        return new Vec3(x, ground + segment.lift() * ALTITUDE, z);
    }

    /** Si va de una casilla a otra que no es vecina suya: por un portal, con una perla o de un salto. */
    private static boolean isLeap(ClientGame game, Battle.Actor segment) {
        return segment.walking() && game.board().grid().distance(segment.from(), segment.to()) > 1;
    }

    private static float heading(ClientGame game, Battle.Actor segment) {
        if (segment.from() == segment.to()) {
            return 25; // en reposo, de cara a la camara
        }
        Vec3 from = tileCenter(game.board(), segment.from());
        Vec3 to = tileCenter(game.board(), segment.to());
        double dx = game.board().grid().nearestCopyX(to.x, from.x) - from.x;
        return (float) Math.toDegrees(Math.atan2(dx, to.z - from.z));
    }

    static Vec3 tileCenter(Board board, int tile) {
        int col = board.grid().col(tile);
        int row = board.grid().row(tile);
        return new Vec3(HexGrid.centerX(col, row), 0, HexGrid.centerZ(row));
    }

    // --- Rejilla y resaltados ---

    static void overlays(ClientGame game, Vec3 eye) {
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(RenderType.debugQuads());
        Matrix4f matrix = new Matrix4f();
        Ribbon ribbon = new Ribbon(game.surface()::at, eye, out, matrix);
        Ribbon onPaper = new Ribbon((x, z) -> TerrainShape.LAND_Y + 1, eye, out, matrix);

        double reach = game.camera().distance() * 1.3;
        HexGrid grid = game.board().grid();
        int firstCol = Mth.floor((game.camera().x() - reach) / HexGrid.TILE_WIDTH) - 1;
        int lastCol = Mth.floor((game.camera().x() + reach) / HexGrid.TILE_WIDTH) + 1;
        int firstRow = Math.max(0, Mth.floor((game.camera().z() - reach) / HexGrid.ROW_SPACING));
        int lastRow = Math.min(grid.rows() - 1, Mth.floor((game.camera().z() + reach) / HexGrid.ROW_SPACING));
        Map<Integer, City> owners = new HashMap<>();
        for (City city : game.shownCities()) {
            city.territory().forEach(tile -> owners.put(tile, city));
        }
        City inspected = game.selectedCity();
        List<Integer> worked = inspected == null ? List.of()
                : inspected.worked(game.board().map(), game.nation(inspected));
        List<Integer> sites = game.placementSites();
        Map<Integer, Integer> plots = game.plots();
        List<Integer> worksites = game.worksites();
        var reachable = game.reachable();
        List<Integer> landings = game.landings();
        var strikes = game.strikes().keySet();
        List<Integer> partners = game.fusions().stream().filter(fusion -> fusion.missing() == null).map(fusion -> fusion.partner().tile()).toList();
        Unit selected = game.selected();
        for (int row = firstRow; row <= lastRow; row++) {
            for (int col = firstCol; col <= lastCol; col++) {
                int tile = grid.index(col, row);
                if (!game.fog().isUncovered(tile)) {
                    if (game.showGrid()) {
                        onPaper.hexagon(col, row, 0.985, 1.015, 3, 0x50503820);
                    }
                    if (tile == game.hovered()) {
                        onPaper.hexagon(col, row, 0.93, 1.0, 6, 0xA0FFFFFF);
                    }
                    continue;
                }
                if (game.board().map().tile(tile).terrain() == Terrain.POLAR_ICE) {
                    continue;
                }
                if (game.showGrid()) {
                    ribbon.hexagon(col, row, 0.985, 1.015, 3, 0x50101820);
                }
                City owner = owners.get(tile);
                if (owner != null) {
                    borders(ribbon, grid, owners, col, row, owner.owner());
                }
                if (sites.contains(tile)) {
                    ribbon.hexagon(col, row, 0.70, 0.92, 6, tile == game.hovered() ? 0xF0F2CF7A : 0x90F2CF7A);
                } else if (plots.containsKey(tile)) {
                    int color = game.affords(plots.get(tile)) ? 0x41E07A : 0x8A93A5;
                    ribbon.hexagon(col, row, 0.70, 0.92, 6, (tile == game.hovered() ? 0xF0000000 : 0x90000000) | color);
                } else if (worked.contains(tile)) {
                    ribbon.hexagon(col, row, 0.10, 0.22, 6, 0xE09BD05A);
                }
                if (worksites.contains(tile)) {
                    ribbon.hexagon(col, row, 0.74, 0.80, 6, 0xC0F2CF7A);
                }
                if (reachable.containsKey(tile)) {
                    ribbon.hexagon(col, row, 0.86, 0.95, 6, 0xC05CE0C8);
                }
                if (landings.contains(tile)) {
                    ribbon.hexagon(col, row, 0.80, 0.95, 6, tile == game.hovered() ? 0xF09BD05A : 0xA09BD05A);
                }
                if (partners.contains(tile)) {
                    ribbon.hexagon(col, row, 0.80, 0.95, 6, tile == game.hovered() ? 0xFFF2CF7A : 0xA0F2CF7A);
                }
                if (strikes.contains(tile)) {
                    ribbon.hexagon(col, row, 0.80, 0.95, 6, tile == game.hovered() ? 0xFFFF5040 : 0xC0E03A30);
                }
                if (tile == game.hovered()) {
                    ribbon.hexagon(col, row, 0.93, 1.0, 6, 0xE0FFFFFF);
                }
            }
        }
        ClientGame.Route route = game.route();
        if (route != null) {
            forEachCopy(game.board(), tileCenter(game.board(), route.unit().tile()).x, eye.x, reach, x -> route(ribbon, game, route, x));
        }
        List<Integer> road = game.caravanPath();
        if (!road.isEmpty()) {
            forEachCopy(game.board(), tileCenter(game.board(), road.getFirst()).x, eye.x, reach, x -> caravan(ribbon, game, road, x));
        }
        for (Battle.Actor actor : game.actors()) {
            Unit unit = actor.unit();
            Vec3 at = position(game, actor);
            int color = GameSetup.playerColor(unit.owner());
            boolean active = selected != null && selected.id() == unit.id();
            forEachCopy(game.board(), at.x, eye.x, reach, x -> {
                ribbon.hexagon(x, at.z, 0.30, 0.40, 6, 0xFF000000 | color);
                if (active) {
                    double pulse = 0.46 + 0.03 * Math.sin(Clock.now() / 200.0);
                    ribbon.hexagon(x, at.z, pulse, pulse + 0.05, 6, 0xFFFFF2C0);
                }
            });
        }
        buffers.endBatch(RenderType.debugQuads());
    }

    /** El camino de la unidad seleccionada: mas vivo lo que anda este turno, con un anillo donde acaba cada uno. @param x donde esta la copia de la unidad de la que sale */
    private static void route(Ribbon ribbon, ClientGame game, ClientGame.Route route, double x) {
        HexGrid grid = game.board().grid();
        double z = tileCenter(game.board(), route.unit().tile()).z;
        int from = route.unit().tile();
        for (int i = 0; i < route.legs().size(); i++) {
            Journey.Leg leg = route.legs().get(i);
            boolean ends = i + 1 == route.legs().size() || route.legs().get(i + 1).turn() > leg.turn();
            Vec3 to = tileCenter(game.board(), leg.tile());
            double nx = grid.nearestCopyX(to.x, x);
            int color = (!route.active() ? 0x90000000 : leg.turn() == 0 ? 0xF0000000 : 0xB0000000) | (leg.turn() == 0 ? 0xFFF2C0 : 0xF2CF7A);
            if (grid.distance(from, leg.tile()) <= LONGEST_LEAP) { // por un portal o con una perla no hay linea que valga
                ribbon.line(x, z, nx, to.z, i == 0 ? 0.42 : route.legs().get(i - 1).turn() < leg.turn() ? 0.29 : 0.15, ends ? 0.29 : 0.15, color);
            }
            double edge = ends ? 0.26 : 0.12;
            ribbon.hexagon(nx, to.z, ends ? 0.18 : 0, edge, 6, color);
            ribbon.hexagon(nx, to.z, edge, edge + 0.03, 6, color & 0xC0000000 | LINE_SHADE);
            if (ends) {
                ribbon.hexagon(nx, to.z, 0.15, 0.18, 6, color & 0xC0000000 | LINE_SHADE);
            }
            x = nx;
            z = to.z;
            from = leg.tile();
        }
        if (route.target() >= 0) {
            Vec3 to = tileCenter(game.board(), route.target());
            ribbon.line(x, z, grid.nearestCopyX(to.x, x), to.z, route.legs().isEmpty() ? 0.42 : 0.29, 0.42, 0xF0FF5040);
        }
    }

    /** La ruta comercial del comerciante seleccionado, de ciudad a ciudad. @param x donde esta la copia de la primera */
    private static void caravan(Ribbon ribbon, ClientGame game, List<Integer> road, double x) {
        double z = tileCenter(game.board(), road.getFirst()).z;
        for (int tile : road.subList(1, road.size())) {
            Vec3 to = tileCenter(game.board(), tile);
            double nx = game.board().grid().nearestCopyX(to.x, x);
            ribbon.line(x, z, nx, to.z, 0.12, 0.12, 0xD05FE08A);
            ribbon.hexagon(nx, to.z, 0, 0.12, 6, 0xD05FE08A);
            ribbon.hexagon(nx, to.z, 0.12, 0.15, 6, 0xC0000000 | LINE_SHADE);
            x = nx;
            z = to.z;
        }
    }

    /** Frontera: solo los lados que dan a una casilla que no es del mismo jugador. */
    private static void borders(Ribbon ribbon, HexGrid grid, Map<Integer, City> owners, int col, int row, int player) {
        int color = GameSetup.playerColor(player);
        for (int side = 0; side < HexGrid.DIRECTIONS; side++) {
            int nb = grid.neighbor(grid.index(col, row), side);
            City other = nb < 0 ? null : owners.get(nb);
            if (other == null || other.owner() != player) {
                ribbon.side(HexGrid.centerX(col, row), HexGrid.centerZ(row), side, 0.90, 0.99, 0xFF000000 | color);
                ribbon.side(HexGrid.centerX(col, row), HexGrid.centerZ(row), side, 0.74, 0.90, 0x50000000 | color);
            }
        }
    }

    /** Banda con forma de hexagono pegada al terreno. */
    private record Ribbon(DoubleBinaryOperator surface, Vec3 eye, VertexConsumer out, Matrix4f matrix) {
        void hexagon(int col, int row, double inner, double outer, int sides, int argb) {
            hexagon(HexGrid.centerX(col, row), HexGrid.centerZ(row), inner, outer, sides, argb);
        }

        /** @param inner radio interior, siendo 1 el borde de la casilla */
        void hexagon(double cx, double cz, double inner, double outer, int sides, int argb) {
            for (int side = 0; side < sides; side++) {
                side(cx, cz, side, inner, outer, argb);
            }
        }

        void side(double cx, double cz, int side, double inner, double outer, int argb) {
            double[] a = HexGrid.CORNERS[side];
            double[] b = HexGrid.CORNERS[(side + 1) % 6];
            for (int part = 0; part < EDGE_PARTS; part++) {
                double t0 = (double) part / EDGE_PARTS;
                double t1 = (double) (part + 1) / EDGE_PARTS;
                double x0 = Mth.lerp(t0, a[0], b[0]);
                double z0 = Mth.lerp(t0, a[1], b[1]);
                double x1 = Mth.lerp(t1, a[0], b[0]);
                double z1 = Mth.lerp(t1, a[1], b[1]);
                double y = 0.06 + Math.max(highest(cx, cz, x0, z0, x1, z1, inner), highest(cx, cz, x0, z0, x1, z1, outer));
                vertex(cx + x0 * inner, y, cz + z0 * inner, argb);
                vertex(cx + x0 * outer, y, cz + z0 * outer, argb);
                vertex(cx + x1 * outer, y, cz + z1 * outer, argb);
                vertex(cx + x1 * inner, y, cz + z1 * inner, argb);
            }
        }

        /** Trazo recto entre dos puntos. @param start lo que se deja sin pintar al principio, siendo 1 el radio de una casilla */
        void line(double x0, double z0, double x1, double z1, double start, double end, int argb) {
            stroke(x0, z0, x1, z1, start, end, LINE_WIDTH + LINE_EDGE, 0.06, argb & 0xC0000000 | LINE_SHADE);
            stroke(x0, z0, x1, z1, start, end, LINE_WIDTH, 0.12, argb);
        }

        private void stroke(double x0, double z0, double x1, double z1, double start, double end, double width, double lift, int argb) {
            double length = Math.hypot(x1 - x0, z1 - z0);
            double dx = (x1 - x0) / length;
            double dz = (z1 - z0) / length;
            double from = start * HexGrid.TILE_WIDTH / 2;
            double span = length - from - end * HexGrid.TILE_WIDTH / 2;
            int parts = Math.max(1, (int) Math.ceil(span / LINE_STEP));
            double[] heights = new double[parts + 1];
            for (int i = 0; i <= parts; i++) {
                double x = x0 + dx * (from + span * i / parts);
                double z = z0 + dz * (from + span * i / parts);
                heights[i] = lift + Math.max(surface.applyAsDouble(x - dz * width, z + dx * width), surface.applyAsDouble(x + dz * width, z - dx * width));
            }
            for (int i = 0; i < parts; i++) {
                double xa = x0 + dx * (from + span * i / parts);
                double za = z0 + dz * (from + span * i / parts);
                double xb = x0 + dx * (from + span * (i + 1) / parts);
                double zb = z0 + dz * (from + span * (i + 1) / parts);
                double y = Math.max(heights[i], heights[i + 1]);
                vertex(xa - dz * width, y, za + dx * width, argb);
                vertex(xa + dz * width, y, za - dx * width, argb);
                vertex(xb + dz * width, y, zb - dx * width, argb);
                vertex(xb - dz * width, y, zb + dx * width, argb);
            }
        }

        private double highest(double cx, double cz, double x0, double z0, double x1, double z1, double radius) {
            return Math.max(surface.applyAsDouble(cx + x0 * radius, cz + z0 * radius),
                    Math.max(surface.applyAsDouble(cx + x1 * radius, cz + z1 * radius),
                            surface.applyAsDouble(cx + (x0 + x1) / 2 * radius, cz + (z0 + z1) / 2 * radius)));
        }

        private void vertex(double x, double y, double z, int argb) {
            out.addVertex(matrix, (float) (x - eye.x), (float) (y - eye.y), (float) (z - eye.z)).setColor(argb);
        }
    }
}
