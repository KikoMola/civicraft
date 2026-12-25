package io.github.kikomola.civicraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import io.github.kikomola.civicraft.client.UnitModels.Stance;
import io.github.kikomola.civicraft.world.BoardWorld;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;

/** El wither, que flota sobre su nido. */
final class WitherModel {
    private static final float SIZE = 1.8F;
    private static final String[] HEADS = {"center_head", "right_head", "left_head"};

    private static ModelPart wither;

    private WitherModel() {
    }

    static void bake(EntityModelSet models) {
        wither = models.bakeLayer(ModelLayers.WITHER);
    }

    static void draw(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        wither.getAllParts().forEach(ModelPart::resetPose);
        float sway = Mth.cos(stance.time() * 2);
        ModelPart ribs = wither.getChild("ribcage");
        ModelPart tail = wither.getChild("tail");
        ribs.xRot = (0.065F + 0.05F * sway) * Mth.PI;
        tail.setPos(-2, 6.9F + Mth.cos(ribs.xRot) * 10, -0.5F + Mth.sin(ribs.xRot) * 10);
        tail.xRot = (0.265F + 0.1F * sway) * Mth.PI;
        for (int i = 0; i < HEADS.length; i++) {
            ModelPart head = wither.getChild(HEADS[i]);
            head.yRot = Mth.sin(stance.time() * 0.7F + i * 2.1F) * 0.3F * (1 - stance.swing());
            head.xRot = -0.35F * stance.swing();
        }
        pose.pushPose();
        pose.translate(0, 0.45F + 0.1F * Mth.sin(stance.time() * 1.6F), 0);
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        UnitModels.beginModel(pose, 0, SIZE);
        UnitModels.layer(pose, buffers, wither, "wither/wither");
        pose.popPose();
        // Una esclavina de su pueblo bajo las cabezas: desde arriba es lo unico que asoma.
        UnitModels.box(pose, buffers, BoardWorld.wool(stance.player()).defaultBlockState(), 0, 1.02F * SIZE, 0, 1.05F * SIZE, 0.12F * SIZE, 0.72F * SIZE);
        pose.popPose();
    }
}
