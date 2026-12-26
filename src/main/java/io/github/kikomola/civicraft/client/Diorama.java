package io.github.kikomola.civicraft.client;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import io.github.kikomola.civicraft.core.CityState;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.Unit;
import io.github.kikomola.civicraft.core.UnitType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.ChorusPlantBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Pequenas escenas de bloques en 3D para la interfaz. */
public final class Diorama {
    private record Placed(BlockPos pos, BlockState state) {
    }

    private static final List<Placed> DESERT = desert();
    private static final List<Placed> SNOW = snow();
    private static final List<Placed> MEADOW = meadow();
    private static final List<Placed> SAVANNA = savanna();
    private static final List<Placed> TAIGA = taiga();
    private static final List<Placed> RAIDERS = raiders();
    private static final List<Placed> PIGLINS = piglins();
    private static final List<Placed> ENDERMEN = endermen();

    private Diorama() {
    }

    private static List<Placed> scene(Faction faction) {
        return switch (faction) {
            case SIROCCO -> DESERT;
            case BLIZZARD -> SNOW;
            case MEADOW -> MEADOW;
            case SAVANNA -> SAVANNA;
            case TAIGA -> TAIGA;
            case PIGLINS -> PIGLINS;
            case ENDERMEN -> ENDERMEN;
            case NEUTRAL -> MEADOW;
            case RAIDERS, BARBARIANS -> RAIDERS; // los barbaros no tienen ni lideres ni ciudades
        };
    }

    /** El lider de una faccion en su tierra. {@code (x, y)} es el punto de la pantalla bajo sus pies. */
    public static void leader(GuiGraphics g, Faction faction, float x, float y, float scale, float time) {
        leader(g, faction, Look.of(faction).leader(), x, y, scale, time);
    }

    /** Quien gobierna una ciudad-estado, en la tierra en la que esta. */
    public static void mayor(GuiGraphics g, CityState city, Faction kin, float x, float y, float scale, float time) {
        leader(g, kin, switch (city.trade) {
            case SMITHS -> "toolsmith";
            case SCHOLARS -> "librarian";
            case PRIESTS -> "cleric";
            case FARMERS -> "farmer";
            case MAPMAKERS -> "cartographer";
            case MASONS -> "mason";
        }, x, y, scale, time);
    }

    private static void leader(GuiGraphics g, Faction faction, String profession, float x, float y, float scale, float time) {
        PoseStack pose = begin(g, x, y, scale, 22, -28);
        for (Placed placed : scene(faction)) {
            pose.pushPose();
            pose.translate(placed.pos.getX() - 0.5F, placed.pos.getY(), placed.pos.getZ() - 0.5F);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(placed.state, pose, g.bufferSource(),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.pushPose();
        pose.scale(1.6F, 1.6F, 1.6F);
        UnitModels.leader(pose, g.bufferSource(), faction, profession, 22, time);
        pose.popPose();
        end(g);
    }

    /** Una unidad suelta. @param cargo lo que lleva a bordo, o {@code null} */
    public static void unit(GuiGraphics g, UnitType type, @Nullable UnitType cargo, Faction faction, int player, float x, float y,
            float scale, float time) {
        PoseStack pose = begin(g, x, y, scale, 15, 0);
        UnitModels.unit(pose, g.bufferSource(), type, faction, UnitModels.Stance.idle(35, time, player, cargo));
        end(g);
    }

    /** Una unidad en un recuadro de 30 por 34. {@code (x, y)} es su esquina de arriba a la izquierda. */
    public static void portrait(GuiGraphics g, UnitType type, @Nullable UnitType cargo, Faction faction, int player, float x, float y, float time) {
        unit(g, type, cargo, faction, player, x + 15, y + ground(type), UnitModels.portrait(type), time);
    }

    /** Lo mismo con una unidad del tablero, que puede ser una manada. @param size cuantas veces mas grande es el recuadro */
    public static void portrait(GuiGraphics g, Unit unit, Faction faction, float x, float y, float size, float time) {
        PoseStack pose = begin(g, x + 15 * size, y + ground(unit.type()) * size, UnitModels.portrait(unit.type()) * size * (unit.herd() ? 0.62F : 1), 15, 0);
        UnitModels.troop(pose, g.bufferSource(), unit, faction,
                UnitModels.Stance.idle(35, time, unit.owner(), unit.cargo() == null ? null : unit.cargo().type()));
        end(g);
    }

    /** Los guardianes cuelgan por debajo de su punto de apoyo. */
    private static float ground(UnitType type) {
        return type == UnitType.ENDERMITES ? 24 : type.sails && !type.isTransport() ? 27 : 31;
    }

    private static PoseStack begin(GuiGraphics g, float x, float y, float scale, float pitch, float yaw) {
        g.flush();
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 200);
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        Lighting.setupFor3DItems();
        return pose;
    }

    private static void end(GuiGraphics g) {
        g.flush();
        g.pose().popPose();
    }

    private static final class Builder {
        final List<Placed> blocks = new ArrayList<>();

        Builder put(int x, int y, int z, BlockState state) {
            blocks.removeIf(p -> p.pos.equals(new BlockPos(x, y, z)));
            blocks.add(new Placed(new BlockPos(x, y, z), state));
            return this;
        }

        Builder put(int x, int y, int z, Block block) {
            return put(x, y, z, block.defaultBlockState());
        }

        Builder floor(Block top, Block below) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 2; z++) {
                    put(x, -1, z, top);
                    if (z == 2 || x == 3) {
                        put(x, -2, z, below);
                    }
                }
            }
            return this;
        }
    }

    private static BlockState stairs(Block block, Direction facing) {
        return block.defaultBlockState().setValue(StairBlock.FACING, facing);
    }

    private static List<Placed> desert() {
        Builder b = new Builder().floor(Blocks.SAND, Blocks.SANDSTONE);
        // Casa de arenisca con toldo
        for (int x = -3; x <= 0; x++) {
            b.put(x, 0, -3, Blocks.CUT_SANDSTONE).put(x, 1, -3, Blocks.SMOOTH_SANDSTONE)
                    .put(x, 2, -3, Blocks.CUT_SANDSTONE);
            b.put(x, 2, -2, x % 2 == 0 ? Blocks.ORANGE_WOOL : Blocks.WHITE_WOOL);
        }
        b.put(-3, 0, -2, Blocks.SANDSTONE_WALL).put(-3, 1, -2, Blocks.SANDSTONE_WALL);
        b.put(-1, 1, -3, Blocks.CHISELED_SANDSTONE).put(-2, 0, -2, Blocks.CARTOGRAPHY_TABLE);
        b.put(2, 0, -3, Blocks.CACTUS).put(2, 1, -3, Blocks.CACTUS).put(2, 2, -3, Blocks.CACTUS);
        b.put(3, 0, 0, Blocks.DEAD_BUSH);
        b.put(-3, 0, 1, Blocks.ORANGE_TERRACOTTA).put(-3, 1, 1, Blocks.POTTED_CACTUS);
        b.put(1, -1, 0, Blocks.SMOOTH_SANDSTONE).put(0, -1, 1, Blocks.SMOOTH_SANDSTONE);
        return b.blocks;
    }

    private static List<Placed> snow() {
        Builder b = new Builder().floor(Blocks.SNOW_BLOCK, Blocks.PACKED_ICE);
        // Forja de abeto
        for (int x = -3; x <= 0; x++) {
            b.put(x, 0, -3, Blocks.COBBLESTONE).put(x, 1, -3, Blocks.SPRUCE_PLANKS)
                    .put(x, 2, -3, Blocks.SPRUCE_PLANKS);
            b.put(x, 3, -3, Blocks.SNOW);
            b.put(x, 2, -2, stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH));
        }
        b.put(-3, 0, -3, Blocks.SPRUCE_LOG).put(-3, 1, -3, Blocks.SPRUCE_LOG).put(-3, 2, -3, Blocks.SPRUCE_LOG);
        b.put(0, 0, -3, Blocks.SPRUCE_LOG).put(0, 1, -3, Blocks.SPRUCE_LOG).put(0, 2, -3, Blocks.SPRUCE_LOG);
        b.put(-2, 0, -2, Blocks.BLAST_FURNACE).put(-3, 0, 1, Blocks.BARREL).put(-3, 1, 1, Blocks.LANTERN);
        // Abeto
        b.put(2, 0, -2, Blocks.SPRUCE_LOG);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 || dz == 0) {
                    b.put(2 + dx, 1, -2 + dz, Blocks.SPRUCE_LEAVES);
                    b.put(2 + dx, 3, -2 + dz, dx == 0 && dz == 0 ? Blocks.SPRUCE_LEAVES : Blocks.AIR);
                }
            }
        }
        b.put(2, 2, -2, Blocks.SPRUCE_LEAVES).put(2, 4, -2, Blocks.SNOW);
        b.put(2, -1, 1, Blocks.BLUE_ICE).put(3, -1, 1, Blocks.PACKED_ICE).put(2, -1, 2, Blocks.PACKED_ICE);
        return b.blocks;
    }

    /** Fachada de cuatro de ancho y tres de alto con tejadillo de escaleras y un tronco en cada punta. */
    private static void front(Builder b, Block log, Block base, Block wall, Block roof) {
        for (int x = -3; x <= 0; x++) {
            boolean post = x == -3 || x == 0;
            b.put(x, 0, -3, post ? log : base).put(x, 1, -3, post ? log : wall).put(x, 2, -3, post ? log : wall);
            b.put(x, 2, -2, stairs(roof, Direction.NORTH)).put(x, 3, -3, stairs(roof, Direction.NORTH));
        }
    }

    private static List<Placed> meadow() {
        Builder b = new Builder().floor(Blocks.GRASS_BLOCK, Blocks.DIRT);
        front(b, Blocks.OAK_LOG, Blocks.COBBLESTONE, Blocks.OAK_PLANKS, Blocks.OAK_STAIRS);
        b.put(-2, 0, -2, Blocks.COMPOSTER).put(-3, 0, 1, Blocks.HAY_BLOCK).put(-3, 1, 1, Blocks.LANTERN).put(-3, 0, 0, Blocks.HAY_BLOCK);
        // Huerto con su acequia
        for (int z = -3; z <= 0; z++) {
            b.put(2, -1, z, Blocks.FARMLAND).put(2, 0, z, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7 - (z & 1)));
            b.put(3, -1, z, Blocks.FARMLAND);
        }
        b.put(3, 0, -3, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7)).put(3, 0, -2, Blocks.PUMPKIN)
                .put(3, 0, -1, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 6)).put(3, 0, 0, Blocks.CARVED_PUMPKIN
                        .defaultBlockState().setValue(CarvedPumpkinBlock.FACING, Direction.SOUTH));
        b.put(3, 0, 2, Blocks.POPPY).put(-1, 0, 2, Blocks.DANDELION).put(2, 0, 2, Blocks.CORNFLOWER);
        return b.blocks;
    }

    private static List<Placed> savanna() {
        Builder b = new Builder().floor(Blocks.COARSE_DIRT, Blocks.TERRACOTTA);
        front(b, Blocks.ACACIA_LOG, Blocks.ORANGE_TERRACOTTA, Blocks.YELLOW_TERRACOTTA, Blocks.ACACIA_STAIRS);
        b.put(-2, 0, -2, Blocks.CAULDRON).put(-3, 0, 1, Blocks.RED_WOOL).put(-3, 1, 1, Blocks.WHITE_CARPET).put(-3, 0, 0, Blocks.BARREL);
        // Acacia de copa plana
        b.put(2, 0, -2, Blocks.ACACIA_LOG).put(2, 1, -2, Blocks.ACACIA_LOG).put(2, 2, -2, Blocks.ACACIA_LOG);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                b.put(2 + dx, 3, -2 + dz, Blocks.ACACIA_LEAVES);
            }
        }
        b.put(2, 4, -2, Blocks.ACACIA_LEAVES);
        b.put(3, 0, 1, Blocks.SHORT_GRASS).put(2, 0, 2, Blocks.DEAD_BUSH).put(1, 0, -2, Blocks.SHORT_GRASS);
        b.put(1, -1, 0, Blocks.PACKED_MUD).put(0, -1, 1, Blocks.PACKED_MUD).put(-1, -1, 0, Blocks.PACKED_MUD);
        return b.blocks;
    }

    private static List<Placed> taiga() {
        Builder b = new Builder().floor(Blocks.PODZOL, Blocks.DIRT);
        front(b, Blocks.SPRUCE_LOG, Blocks.MOSSY_COBBLESTONE, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_STAIRS);
        b.put(-2, 0, -2, Blocks.FLETCHING_TABLE).put(-3, 0, 1, Blocks.TARGET).put(-3, 1, 1, Blocks.LANTERN);
        // Dos abetos, el de delante mas bajo
        spruce(b, 2, -3, 3);
        b.put(3, 0, 0, Blocks.SPRUCE_LEAVES).put(3, 1, 0, Blocks.SPRUCE_LEAVES);
        b.put(2, 0, 1, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3)).put(-1, 0, 2, Blocks.FERN)
                .put(1, 0, -2, Blocks.FERN).put(3, 0, 2, Blocks.BROWN_MUSHROOM);
        b.put(1, -1, 0, Blocks.COARSE_DIRT).put(0, -1, 1, Blocks.COARSE_DIRT).put(2, -1, 2, Blocks.MOSS_BLOCK);
        return b.blocks;
    }

    /** Un puesto en lo alto de una colina: la torre, una jaula y la hoguera. */
    private static List<Placed> raiders() {
        Builder b = new Builder().floor(Blocks.COARSE_DIRT, Blocks.STONE);
        front(b, Blocks.DARK_OAK_LOG, Blocks.COBBLESTONE, Blocks.BIRCH_PLANKS, Blocks.DARK_OAK_STAIRS);
        b.put(-2, 0, -2, Blocks.SMITHING_TABLE).put(-3, 0, 1, Blocks.TARGET).put(-3, 0, 0, Blocks.BARREL).put(-3, 1, 0, Blocks.LANTERN);
        for (int y = 0; y <= 3; y++) {
            b.put(2, y, -3, Blocks.DARK_OAK_FENCE);
        }
        b.put(1, 3, -3, Blocks.GRAY_WOOL).put(1, 2, -3, Blocks.LIGHT_GRAY_WOOL).put(1, 1, -3, Blocks.GRAY_WOOL);
        b.put(3, 0, -2, Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, Direction.SOUTH)).put(3, 0, -3, Blocks.HAY_BLOCK);
        b.put(2, 0, 1, Blocks.CAMPFIRE).put(3, -1, 2, Blocks.STONE).put(1, -1, 0, Blocks.GRAVEL).put(0, -1, 1, Blocks.COBBLESTONE)
                .put(-1, -1, 2, Blocks.GRAVEL);
        return b.blocks;
    }

    /** Un rincon de un bastion, con su tesoro, bajo un hongo carmesi. */
    private static List<Placed> endermen() {
        Builder b = new Builder().floor(Blocks.END_STONE, Blocks.END_STONE);
        for (int x = -3; x <= 0; x++) {
            boolean post = x == -3 || x == 0;
            b.put(x, 0, -3, post ? Blocks.PURPUR_PILLAR : Blocks.END_STONE_BRICKS).put(x, 1, -3, post ? Blocks.PURPUR_PILLAR : Blocks.MAGENTA_STAINED_GLASS)
                    .put(x, 2, -3, post ? Blocks.PURPUR_PILLAR : Blocks.MAGENTA_STAINED_GLASS).put(x, 3, -3, stairs(Blocks.PURPUR_STAIRS, Direction.NORTH));
        }
        b.put(-3, 4, -3, Blocks.END_ROD).put(0, 4, -3, Blocks.END_ROD);
        BlockState stem = Blocks.CHORUS_PLANT.defaultBlockState().setValue(ChorusPlantBlock.UP, true).setValue(ChorusPlantBlock.DOWN, true);
        for (int y = 0; y <= 2; y++) {
            b.put(2, y, -2, y == 1 ? stem.setValue(ChorusPlantBlock.EAST, true) : stem);
        }
        b.put(2, 3, -2, Blocks.CHORUS_FLOWER).put(3, 2, -2, Blocks.CHORUS_FLOWER)
                .put(3, 1, -2, Blocks.CHORUS_PLANT.defaultBlockState().setValue(ChorusPlantBlock.WEST, true).setValue(ChorusPlantBlock.UP, true));
        b.put(-3, 0, 0, Blocks.OBSIDIAN).put(-3, 1, 0, Blocks.DRAGON_HEAD).put(-3, 0, 1, Blocks.CRYING_OBSIDIAN).put(-2, 0, -2, Blocks.PURPLE_SHULKER_BOX);
        b.put(3, -1, 2, Blocks.OBSIDIAN).put(2, -1, 2, Blocks.CRYING_OBSIDIAN).put(3, -1, 1, Blocks.MYCELIUM).put(1, -1, -2, Blocks.MYCELIUM).put(2, -1, -2, Blocks.MYCELIUM);
        return b.blocks;
    }

    private static List<Placed> piglins() {
        Builder b = new Builder().floor(Blocks.CRIMSON_NYLIUM, Blocks.NETHERRACK);
        for (int x = -3; x <= 0; x++) {
            boolean post = x == -3 || x == 0;
            b.put(x, 0, -3, post ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.GILDED_BLACKSTONE)
                    .put(x, 1, -3, post ? Blocks.POLISHED_BASALT : Blocks.POLISHED_BLACKSTONE_BRICKS)
                    .put(x, 2, -3, post ? Blocks.POLISHED_BASALT : Blocks.POLISHED_BLACKSTONE_BRICKS)
                    .put(x, 3, -3, stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.NORTH));
        }
        b.put(-2, 0, -2, Blocks.GOLD_BLOCK).put(-1, 0, -2, Blocks.GOLD_BLOCK).put(-2, 1, -2, Blocks.RAW_GOLD_BLOCK).put(-3, 0, 0, Blocks.GOLD_BLOCK)
                .put(-3, 0, 1, Blocks.BARREL).put(-3, 1, 0, Blocks.LANTERN);
        for (int y = 0; y <= 2; y++) {
            b.put(2, y, -2, Blocks.CRIMSON_STEM);
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                b.put(2 + dx, 3, -2 + dz, dx == 1 && dz == 1 ? Blocks.SHROOMLIGHT : Blocks.NETHER_WART_BLOCK);
            }
        }
        b.put(2, 4, -2, Blocks.NETHER_WART_BLOCK).put(2, 0, 1, Blocks.CRIMSON_FUNGUS).put(-1, 0, 2, Blocks.CRIMSON_ROOTS).put(3, 0, 0, Blocks.CRIMSON_ROOTS);
        b.put(1, -1, 0, Blocks.NETHERRACK).put(0, -1, 1, Blocks.NETHERRACK).put(3, -1, 2, Blocks.MAGMA_BLOCK).put(2, -1, 2, Blocks.MAGMA_BLOCK);
        return b.blocks;
    }

    private static void spruce(Builder b, int x, int z, int height) {
        b.put(x, 0, z, Blocks.SPRUCE_LOG);
        for (int y = 1; y <= height; y += 2) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                b.put(x + side.getStepX(), y, z + side.getStepZ(), Blocks.SPRUCE_LEAVES);
            }
            b.put(x, y, z, Blocks.SPRUCE_LEAVES).put(x, y + 1, z, Blocks.SPRUCE_LEAVES);
        }
    }
}
