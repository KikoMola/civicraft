package io.github.kikomola.civicraft.client;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.UnitType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Pequenas escenas de bloques en 3D para la interfaz. */
public final class Diorama {
    private record Placed(BlockPos pos, BlockState state) {
    }

    private static final List<Placed> DESERT = desert();
    private static final List<Placed> SNOW = snow();

    private Diorama() {
    }

    private static List<Placed> scene(Faction faction) {
        return switch (faction) {
            case SIROCCO -> DESERT;
            case BLIZZARD -> SNOW;
        };
    }

    /** El lider de una faccion en su tierra. {@code (x, y)} es el punto de la pantalla bajo sus pies. */
    public static void leader(GuiGraphics g, Faction faction, float x, float y, float scale, float time) {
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
        UnitModels.leader(pose, g.bufferSource(), faction, 22, time);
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
        // Los guardianes cuelgan por debajo de su punto de apoyo.
        boolean hangs = type.sails && !type.isTransport();
        unit(g, type, cargo, faction, player, x + 15, y + (hangs ? 27 : 31), UnitModels.portrait(type), time);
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
}
