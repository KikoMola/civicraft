package io.github.kikomola.civicraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import io.github.kikomola.civicraft.client.UnitModels.Stance;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.world.BoardWorld;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Lo que en el Nether hace las veces de barcas, delfines y monstruos. */
final class NetherModels {
    private static final float FERRY_SIZE = 1.5F;
    private static final float CUB_SIZE = 0.75F;

    private static ModelPart blaze;
    private static ModelPart magmaCube;

    private NetherModels() {
    }

    static void bake(EntityModelSet models) {
        blaze = models.bakeLayer(ModelLayers.BLAZE);
        magmaCube = models.bakeLayer(ModelLayers.MAGMA_CUBE);
    }

    /** Un strider que lleva encima una plataforma, con su guia y, detras, a quien transporte. */
    static void ferry(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance, Runnable cargo) {
        PiglinModels.strider(pose, buffers, stance.yaw(), stance.time(), stance.walk(), FERRY_SIZE, false);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        pose.translate(0, 0.03F * Mth.sin(stance.time() * 1.8F), 0);
        float deck = 1.45F * FERRY_SIZE;
        UnitModels.box(pose, buffers, Blocks.CRIMSON_PLANKS.defaultBlockState(), 0, deck, 0, 1.7F, 0.14F, 2.1F);
        UnitModels.box(pose, buffers, Blocks.BARREL.defaultBlockState(), 0.5F, deck + 0.32F, -0.7F, 0.5F, 0.5F, 0.5F);
        BlockState cloth = BoardWorld.wool(stance.player()).defaultBlockState();
        UnitModels.box(pose, buffers, cloth, 0, 1.2F * FERRY_SIZE, 0, 1.03F * FERRY_SIZE, 0.35F * FERRY_SIZE, 0.6F * FERRY_SIZE);
        UnitModels.box(pose, buffers, Blocks.STRIPPED_CRIMSON_STEM.defaultBlockState(), -0.7F, deck + 0.85F, -0.95F, 0.09F, 1.7F, 0.09F);
        UnitModels.box(pose, buffers, cloth, -0.32F, deck + 1.45F, -0.95F, 0.7F, 0.45F, 0.06F);
        pose.pushPose();
        pose.translate(0, deck + 0.07F, 0.6F);
        pose.scale(0.72F, 0.72F, 0.72F);
        UnitModels.villager(pose, buffers, faction, "fisherman", 0, stance.time(), 0);
        pose.popPose();
        pose.translate(-0.15F, deck + 0.07F, -0.5F);
        cargo.run();
        pose.popPose();
    }

    /** Una cria de strider que corretea sobre la lava. */
    static void cub(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        float hop = stance.walk() * 0.25F * Math.abs(Mth.sin(stance.time() * 8));
        pose.pushPose();
        pose.translate(0, hop, 0);
        PiglinModels.strider(pose, buffers, stance.yaw(), stance.time() * 1.4F, stance.walk(), CUB_SIZE, false);
        PiglinModels.saddlecloth(pose, buffers, stance, CUB_SIZE);
        pose.popPose();
    }

    static void blazes(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        BeastModels.pack(pose, stance, 1.05F, (one, i) -> {
            blaze.getAllParts().forEach(ModelPart::resetPose);
            blaze.getChild("head").yRot = 0.2F * Mth.sin(one.time() * 0.8F);
            float ticks = one.time() * 20;
            // Las varas giran mas deprisa cuando va a disparar.
            ring(0, 9, -2, ticks * -0.1F * (1 + 2 * one.strike()), ticks * 0.25F);
            ring(4, 7, 2, ticks * 0.03F, ticks * 0.25F);
            ring(8, 5, 11, ticks * -0.05F, ticks * 0.5F);
            pose.pushPose();
            pose.translate(0, 0.15F + 0.12F * Mth.sin(one.time() * 2), 0);
            UnitModels.beginModel(pose, one.yaw(), 0.9F);
            UnitModels.layer(pose, buffers, blaze, "blaze");
            pose.popPose();
            pose.popPose();
        });
    }

    /** Coloca cuatro varas de un blaze en corro. */
    private static void ring(int first, float radius, float height, float turns, float beat) {
        for (int i = 0; i < 4; i++) {
            ModelPart rod = blaze.getChild("part" + (first + i));
            float angle = turns * Mth.PI + i * Mth.HALF_PI;
            rod.x = Mth.cos(angle) * radius;
            rod.y = height + Mth.cos(beat + i * 0.5F);
            rod.z = Mth.sin(angle) * radius;
        }
    }

    /** Un cubo de magma pequeno que salta fuera de la lava. @param t avance del salto, de 0 a 1 */
    static void hopper(PoseStack pose, MultiBufferSource buffers, float yaw, float t) {
        magmaCube.getAllParts().forEach(ModelPart::resetPose);
        for (int cube = 0; cube < 8; cube++) {
            magmaCube.getChild("cube" + cube).y = -(4 - cube) * Mth.sin(t * Mth.PI) * 0.9F;
        }
        UnitModels.beginModel(pose, yaw, 0.7F);
        UnitModels.layer(pose, buffers, magmaCube, "slime/magmacube");
        pose.popPose();
    }

    static void magmaCubes(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        BeastModels.pack(pose, stance, 1.1F, (one, i) -> {
            magmaCube.getAllParts().forEach(ModelPart::resetPose);
            float beat = Math.max(0, Mth.sin(one.time() * (one.walk() > 0 ? 9 : 2.5F)));
            float leap = beat * (0.12F + 0.5F * one.walk()) + 0.9F * one.swing();
            for (int cube = 0; cube < 8; cube++) {
                magmaCube.getChild("cube" + cube).y = -(4 - cube) * Math.min(1, leap) * 1.7F;
            }
            float size = i == 1 ? 2.6F : 1.7F;
            pose.pushPose();
            pose.translate(0, leap, 0);
            UnitModels.beginModel(pose, one.yaw(), size);
            UnitModels.layer(pose, buffers, magmaCube, "slime/magmacube");
            pose.popPose();
            pose.popPose();
        });
    }
}
