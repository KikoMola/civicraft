package io.github.kikomola.civicraft.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.Camp;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Rehearsal;
import io.github.kikomola.civicraft.world.BoardBiomeSource;
import io.github.kikomola.civicraft.world.BoardBuilder;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BeaconBeamBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;

/**
 * El terreno del {@link Playground}. Como no hay ningun mundo cargado, los bloques se pintan en memoria con el mismo pincel que una
 * partida y de ellos sale una malla por chunk, que se rehace cuando cambia lo construido encima.
 */
final class Landscape implements AutoCloseable {
    /** Lo que se puede dedicar en cada fotograma a hacer mallas. */
    private static final long BUDGET = 14;
    private static final List<RenderType> OPAQUE = List.of(RenderType.solid(), RenderType.cutoutMipped(), RenderType.cutout());
    /** De donde salen los tonos de la hierba y del agua. Se cargan la primera vez que hacen falta. */
    private static HolderLookup.RegistryLookup<Biome> biomes;

    private final Map<ChunkPos, BoardBuilder.Picture> pictures = new HashMap<>();
    private final Map<ChunkPos, Mesh> meshes = new HashMap<>();
    /** Las que esperan a que esten todas, para que lo construido no cambie a trozos. */
    private final Map<ChunkPos, Mesh> waiting = new HashMap<>();
    private final Map<RenderType, ByteBufferBuilder> scratch = new HashMap<>();
    private Rehearsal.Decor decor;
    private Board board;
    private BoardBuilder builder;
    private List<City> cities = List.of();
    private List<Camp> camps = List.of();
    /** Los chunks por hacer, del mas cercano al centro al mas lejano. */
    private final List<ChunkPos> pending = new ArrayList<>();

    /** Un bloque que no tiene modelo, como los cofres. */
    private record Prop(BlockPos pos, BlockState state) {
    }

    /** El haz de un faro. */
    private record Beam(BlockPos pos, int color) {
    }

    private record Mesh(Map<RenderType, VertexBuffer> layers, List<Prop> props, List<Beam> beams) {
        void close() {
            layers.values().forEach(VertexBuffer::close);
        }
    }

    /** Cambia de escenario. Si el terreno es el mismo, solo se rehace lo que estaba construido. */
    void show(Rehearsal rehearsal, List<City> newCities, List<Camp> newCamps) {
        if (board == rehearsal.board() && cities.equals(newCities) && camps.equals(newCamps)) {
            return;
        }
        boolean fresh = !rehearsal.cast().decor().equals(decor);
        BoardBuilder before = builder;
        List<City> oldCities = cities;
        List<Camp> oldCamps = camps;
        if (board != rehearsal.board()) {
            decor = rehearsal.cast().decor();
            board = rehearsal.board();
            builder = new BoardBuilder(board, CityWorks::template);
        }
        boolean restyled = before != builder;
        cities = List.copyOf(newCities);
        camps = List.copyOf(newCamps);
        HexGrid grid = board.grid();
        Vec3 center = BoardRenderer.tileCenter(board, rehearsal.center());
        for (int x = 0; x < grid.cols(); x++) {
            for (int z = 0; z <= grid.depthInBlocks() >> 4; z++) {
                ChunkPos pos = new ChunkPos(x, z);
                if (fresh || restyled && (touched(before, pos, oldCities, oldCamps) || touched(builder, pos, cities, camps))
                        || !restyled && (changes(pos, oldCities, cities) || !oldCamps.equals(camps) && (touched(builder, pos, List.of(), oldCamps) || touched(builder, pos, List.of(), camps)))) {
                    pictures.remove(pos);
                    if (!pending.contains(pos)) {
                        pending.add(pos);
                    }
                }
            }
        }
        pending.sort(Comparator.comparingDouble(pos -> center.distanceToSqr(pos.getMiddleBlockX(), 0, pos.getMiddleBlockZ())));
        if (fresh) {
            discard();
        }
    }

    private void discard() {
        meshes.values().forEach(Mesh::close);
        meshes.clear();
        waiting.values().forEach(Mesh::close);
        waiting.clear();
    }

    private static boolean touched(BoardBuilder by, ChunkPos pos, List<City> some, List<Camp> dens) {
        return some.stream().anyMatch(city -> by.touches(city, pos)) || dens.stream().anyMatch(camp -> by.touches(camp, pos));
    }

    /** Si alguna ciudad que cae en ese chunk ha cambiado de aspecto. */
    private boolean changes(ChunkPos pos, List<City> before, List<City> now) {
        if (before.size() != now.size()) {
            return touched(builder, pos, before, List.of()) || touched(builder, pos, now, List.of());
        }
        for (int i = 0; i < now.size(); i++) {
            if (!now.get(i).looksLike(before.get(i)) && (builder.touches(now.get(i), pos) || builder.touches(before.get(i), pos))) {
                return true;
            }
        }
        return false;
    }

    /** Si ya se ve todo. */
    boolean isReady() {
        return pending.isEmpty();
    }

    /** Hace las mallas que den tiempo. */
    void build() {
        long start = Util.getMillis();
        while (!pending.isEmpty() && Util.getMillis() - start < BUDGET) {
            ChunkPos pos = pending.removeFirst();
            put(meshes.containsKey(pos) ? waiting : meshes, pos, mesh(pos));
        }
        if (pending.isEmpty()) {
            waiting.forEach((pos, mesh) -> put(meshes, pos, mesh));
            waiting.clear();
        }
    }

    private static void put(Map<ChunkPos, Mesh> where, ChunkPos pos, Mesh mesh) {
        Mesh old = where.put(pos, mesh);
        if (old != null) {
            old.close();
        }
    }

    private BoardBuilder.Picture picture(ChunkPos pos) {
        BoardBuilder.Picture picture = pictures.get(pos);
        if (picture == null) {
            picture = builder.picture(pos, cities.stream().filter(city -> builder.touches(city, pos)).toList(),
                    camps.stream().filter(camp -> builder.touches(camp, pos)).toList());
            pictures.put(pos, picture);
        }
        return picture;
    }

    // --- Mallas ---

    private Mesh mesh(ChunkPos pos) {
        BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
        View view = new View();
        Map<RenderType, BufferBuilder> layers = new HashMap<>();
        List<Prop> props = new ArrayList<>();
        List<Beam> beams = new ArrayList<>();
        PoseStack pose = new PoseStack();
        RandomSource random = RandomSource.create();
        BoardBuilder.Picture picture = picture(pos);
        for (int y = 0; y < BoardBuilder.HEIGHT; y++) {
            for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) {
                for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
                    BlockState state = picture.at(x, y, z);
                    if (state.isAir()) {
                        continue;
                    }
                    BlockPos at = new BlockPos(x, y, z);
                    if (state.is(Blocks.BEACON)) {
                        beams.add(new Beam(at, picture.at(x, y + 1, z).getBlock() instanceof BeaconBeamBlock glass ? glass.getColor().getTextureDiffuseColor() : -1));
                    }
                    FluidState fluid = state.getFluidState();
                    if (!fluid.isEmpty()) {
                        blocks.renderLiquid(at, view, new Raised(layer(layers, ItemBlockRenderTypes.getRenderLayer(fluid)), y & ~15), state, fluid);
                    }
                    if (state.is(Blocks.END_PORTAL) || state.getRenderShape() == RenderShape.ENTITYBLOCK_ANIMATED) {
                        props.add(new Prop(at, state));
                    } else if (state.getRenderShape() == RenderShape.MODEL) {
                        pose.pushPose();
                        pose.translate(x & 15, y, z & 15);
                        random.setSeed(state.getSeed(at));
                        for (RenderType type : blocks.getBlockModel(state).getRenderTypes(state, random, ModelData.EMPTY)) {
                            blocks.renderBatched(state, at, view, pose, layer(layers, type), true, random, ModelData.EMPTY, type);
                        }
                        pose.popPose();
                    }
                }
            }
        }
        Map<RenderType, VertexBuffer> uploaded = new HashMap<>();
        layers.forEach((type, layer) -> {
            MeshData data = layer.build();
            if (data != null) {
                VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
                buffer.bind();
                buffer.upload(data);
                uploaded.put(type, buffer);
            }
        });
        VertexBuffer.unbind();
        return new Mesh(uploaded, props, beams);
    }

    private BufferBuilder layer(Map<RenderType, BufferBuilder> layers, RenderType type) {
        return layers.computeIfAbsent(type, key -> new BufferBuilder(scratch.computeIfAbsent(key, k -> new ByteBufferBuilder(1 << 18)),
                VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK));
    }

    /** Los liquidos se dibujan como si cada 16 bloques empezase otra vez el mundo. */
    private record Raised(VertexConsumer out, int height) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            out.addVertex(x, y + height, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            out.setColor(red, green, blue, alpha);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            out.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            out.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            out.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            out.setNormal(x, y, z);
            return this;
        }
    }

    /** Los bloques pintados, vistos como un trozo de mundo a pleno sol. */
    private final class View implements BlockAndTintGetter {
        @Override
        public BlockState getBlockState(BlockPos pos) {
            int x = Math.floorMod(pos.getX(), board.grid().widthInBlocks());
            int depth = (board.grid().depthInBlocks() >> 4) + 1 << 4;
            return pos.getY() < 0 || pos.getY() >= BoardBuilder.HEIGHT || pos.getZ() < 0 || pos.getZ() >= depth ? Blocks.AIR.defaultBlockState()
                    : picture(new ChunkPos(x >> 4, pos.getZ() >> 4)).at(x, pos.getY(), pos.getZ());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public int getHeight() {
            return BoardBuilder.HEIGHT;
        }

        @Override
        public int getMinBuildHeight() {
            return 0;
        }

        /** Como en la superficie de cualquier mundo. */
        @Override
        public float getShade(Direction direction, boolean shade) {
            return !shade ? 1 : switch (direction) {
                case UP -> 1;
                case DOWN -> 0.5F;
                case NORTH, SOUTH -> 0.8F;
                case WEST, EAST -> 0.6F;
            };
        }

        @Override
        public LevelLightEngine getLightEngine() {
            throw new UnsupportedOperationException("Aqui no hay sombras que calcular");
        }

        @Override
        public int getBrightness(LightLayer layer, BlockPos pos) {
            return LightLayer.SKY.equals(layer) ? 15 : 0;
        }

        @Override
        public int getRawBrightness(BlockPos pos, int amount) {
            return 15 - amount;
        }

        /** Mezcla los tonos de alrededor, para que de una casilla a otra no haya un corte. */
        @Override
        public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            int red = 0;
            int green = 0;
            int blue = 0;
            for (int dx = -2; dx <= 2; dx += 2) {
                for (int dz = -2; dz <= 2; dz += 2) {
                    HexGrid.Cell cell = HexGrid.cellAt(pos.getX() + dx + 0.5, pos.getZ() + dz + 0.5);
                    int color = resolver.getColor(biome(cell), pos.getX(), pos.getZ());
                    red += color >> 16 & 0xFF;
                    green += color >> 8 & 0xFF;
                    blue += color & 0xFF;
                }
            }
            return red / 9 << 16 | green / 9 << 8 | blue / 9;
        }
    }

    private Biome biome(HexGrid.Cell cell) {
        if (biomes == null) {
            biomes = VanillaRegistries.createLookup().lookupOrThrow(Registries.BIOME);
        }
        return biomes.getOrThrow(BoardBiomeSource.biomeOf(board.setup().world(), board.map().tile(cell.col(), cell.row()))).value();
    }

    // --- Dibujo ---

    void drawLand(Vec3 eye, double reach, Matrix4f view, Matrix4f projection) {
        OPAQUE.forEach(type -> draw(type, eye, reach, view, projection));
    }

    void drawWater(Vec3 eye, double reach, Matrix4f view, Matrix4f projection) {
        draw(RenderType.translucent(), eye, reach, view, projection);
    }

    private interface Copy {
        void at(Mesh mesh, float x, float z);
    }

    /** Las copias de cada chunk que quedan cerca, porque el tablero da la vuelta. */
    private void forEachCopy(Vec3 eye, double reach, Copy action) {
        int lap = board.grid().widthInBlocks();
        meshes.forEach((pos, mesh) -> {
            for (double x = pos.getMinBlockX() + Math.ceil((eye.x - reach - 16 - pos.getMinBlockX()) / lap) * lap; x <= eye.x + reach; x += lap) {
                action.at(mesh, (float) (x - eye.x), (float) (pos.getMinBlockZ() - eye.z));
            }
        });
    }

    private void draw(RenderType type, Vec3 eye, double reach, Matrix4f view, Matrix4f projection) {
        type.setupRenderState();
        forEachCopy(eye, reach, (mesh, x, z) -> {
            VertexBuffer buffer = mesh.layers.get(type);
            if (buffer != null) {
                buffer.bind();
                buffer.drawWithShader(new Matrix4f(view).translate(x, (float) -eye.y, z), projection, Objects.requireNonNull(RenderSystem.getShader()));
            }
        });
        VertexBuffer.unbind();
        type.clearRenderState();
    }

    /** Los haces de los faros. Suben mas alla de lo que se ve. */
    void drawBeams(Vec3 eye, double reach, MultiBufferSource.BufferSource buffers) {
        PoseStack pose = new PoseStack();
        long time = Clock.now() / 50;
        float part = Clock.now() % 50 / 50F;
        forEachCopy(eye, reach, (mesh, x, z) -> {
            for (Beam beam : mesh.beams) {
                pose.pushPose();
                pose.translate(x + (beam.pos.getX() & 15), beam.pos.getY() - eye.y, z + (beam.pos.getZ() & 15));
                BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION, part, 1, time, 0, 256, beam.color, 0.2F, 0.25F);
                pose.popPose();
            }
        });
        buffers.endBatch();
    }

    /** Lo que Minecraft no dibuja como un bloque normal: los cofres y el interior de los portales. */
    void drawProps(Vec3 eye, double reach, MultiBufferSource buffers) {
        BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
        PoseStack pose = new PoseStack();
        forEachCopy(eye, reach, (mesh, x, z) -> {
            for (Prop prop : mesh.props) {
                pose.pushPose();
                pose.translate(x + (prop.pos.getX() & 15), prop.pos.getY() - eye.y, z + (prop.pos.getZ() & 15));
                if (prop.state.is(Blocks.END_PORTAL)) {
                    VertexConsumer out = buffers.getBuffer(RenderType.endPortal());
                    Matrix4f at = pose.last().pose();
                    out.addVertex(at, 0, 0.75F, 1);
                    out.addVertex(at, 1, 0.75F, 1);
                    out.addVertex(at, 1, 0.75F, 0);
                    out.addVertex(at, 0, 0.75F, 0);
                } else {
                    Direction facing = prop.state.getOptionalValue(BlockStateProperties.HORIZONTAL_FACING).orElse(Direction.SOUTH);
                    pose.rotateAround(Axis.YP.rotationDegrees(-facing.toYRot()), 0.5F, 0, 0.5F);
                    blocks.renderSingleBlock(prop.state, pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
                }
                pose.popPose();
            }
        });
    }

    @Override
    public void close() {
        discard();
        scratch.values().forEach(ByteBufferBuilder::close);
        scratch.clear();
        pictures.clear();
        pending.clear();
    }
}
