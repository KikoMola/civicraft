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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Los piglins, sus bestias y sus primos zombificados. */
final class PiglinModels {
    private static final ItemStack AXE = new ItemStack(Items.GOLDEN_AXE);
    private static final ItemStack SWORD = new ItemStack(Items.GOLDEN_SWORD);
    private static final float STRIDER_SIZE = 1.05F;
    static final float STRIDER_BACK = 1.6F;
    private static final float HOGLIN_SIZE = 1.05F;
    private static final float HOGLIN_BACK = 1.5F * HOGLIN_SIZE;

    private static ModelPart piglin;
    private static ModelPart hoglin;
    private static ModelPart strider;
    private static ModelPart saddle;

    private PiglinModels() {
    }

    static void bake(EntityModelSet models) {
        piglin = models.bakeLayer(ModelLayers.PIGLIN);
        hoglin = models.bakeLayer(ModelLayers.HOGLIN);
        strider = models.bakeLayer(ModelLayers.STRIDER);
        saddle = models.bakeLayer(ModelLayers.STRIDER_SADDLE);
    }

    /** Alguien del pueblo. @param profession oficio de aldeano al que equivale, o {@code null} */
    static void figure(PoseStack pose, MultiBufferSource buffers, String profession, float yaw, float time, float walk) {
        boolean chief = "leader".equals(profession);
        // Con las manos por delante, como si sopesara un lingote.
        piglin(pose, buffers, chief ? "piglin_brute" : "piglin", yaw, time, walk, 0.8F, 0);
        if (chief) {
            // Una corona de oro
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            UnitModels.box(pose, buffers, Blocks.GOLD_BLOCK.defaultBlockState(), 0, 1.9F, 0, 0.62F, 0.12F, 0.52F);
            pose.popPose();
        }
    }

    /** Lo que lleva en la mano un piglin de los de {@link #figure}. */
    static void tool(PoseStack pose, MultiBufferSource buffers, ItemStack item, float yaw, float swing) {
        IllagerModels.held(pose, buffers, Stance.idle(yaw, 0, 0, null), item, -0.32F, 1.05F, 0.62F, 90 * swing, 0);
    }

    /** @param raised cuanto levanta los brazos, en radianes @param swing avance del golpe, de 0 a 1 */
    private static void piglin(PoseStack pose, MultiBufferSource buffers, String skin, float yaw, float time, float walk, float raised, float swing) {
        piglin.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = piglin.getChild("head");
        head.yRot = Mth.sin(time * 0.7F) * 0.2F * (1 - walk);
        head.xRot = Mth.sin(time * 1.1F) * 0.05F;
        head.getChild("left_ear").zRot = -Mth.PI / 6 - Mth.cos(time * 2.4F) * (0.08F + 0.3F * walk);
        head.getChild("right_ear").zRot = Mth.PI / 6 + Mth.cos(time * 2) * (0.08F + 0.3F * walk);
        ModelPart right = piglin.getChild("right_arm");
        ModelPart left = piglin.getChild("left_arm");
        right.xRot = -raised - 1.2F * swing;
        left.xRot = -raised * 0.8F - 0.5F * swing;
        right.yRot = -0.25F;
        left.yRot = 0.35F;
        UnitModels.swingLegs(piglin.getChild("right_leg"), piglin.getChild("left_leg"), time, walk);
        piglin.getChild("right_pants").copyFrom(piglin.getChild("right_leg"));
        piglin.getChild("left_pants").copyFrom(piglin.getChild("left_leg"));
        piglin.getChild("right_sleeve").copyFrom(right);
        piglin.getChild("left_sleeve").copyFrom(left);
        UnitModels.beginModel(pose, yaw, 0.9375F);
        UnitModels.layer(pose, buffers, piglin, "piglin/" + skin);
        pose.popPose();
    }

    static void brute(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        float swing = stance.swing();
        piglin(pose, buffers, "piglin_brute", stance.yaw(), stance.time(), stance.walk(), 1.1F, swing);
        IllagerModels.held(pose, buffers, stance, AXE, -0.32F, 1.35F + 0.45F * swing, 0.72F - 0.15F * swing, 90, 45 + 40 * swing);
        BlockState cloth = BoardWorld.wool(stance.player()).defaultBlockState();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        UnitModels.box(pose, buffers, cloth, 0, 0.82F, 0, 0.56F, 0.14F, 0.32F); // faja
        pose.popPose();
    }

    static void hoglin(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        boar(pose, buffers, stance.yaw(), stance.time(), stance.walk(), stance.swing(), HOGLIN_SIZE);
        BlockState cloth = BoardWorld.wool(stance.player()).defaultBlockState();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        UnitModels.box(pose, buffers, cloth, 0, 1.3F * HOGLIN_SIZE, -0.25F, 1.05F * HOGLIN_SIZE, 0.45F * HOGLIN_SIZE, 0.65F * HOGLIN_SIZE);
        pose.popPose();
    }

    /** @param swing cuanto levanta la cabeza para embestir con los colmillos, de 0 a 1 */
    static void boar(PoseStack pose, MultiBufferSource buffers, float yaw, float time, float walk, float swing, float size) {
        hoglin.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = hoglin.getChild("head");
        head.xRot = Mth.lerp(swing, 0.8727F, -Mth.PI / 9) + 0.05F * Mth.sin(time * 1.2F);
        head.yRot = 0.2F * Mth.sin(time * 0.7F) * (1 - walk);
        head.getChild("right_ear").zRot -= 0.12F * Mth.sin(time * 1.9F);
        head.getChild("left_ear").zRot += 0.12F * Mth.sin(time * 1.9F);
        BeastModels.trot(hoglin, time, walk);
        UnitModels.beginModel(pose, yaw, size);
        UnitModels.layer(pose, buffers, hoglin, "hoglin/hoglin");
        pose.popPose();
    }

    static void bruteRider(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        hoglin(pose, buffers, stance);
        MountModels.mounted(pose, stance, HOGLIN_BACK - 0.45F, -0.2F, 0.95F, up -> brute(pose, buffers, up));
    }

    static void striderRider(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        strider(pose, buffers, stance.yaw(), stance.time(), stance.walk(), STRIDER_SIZE, true);
        saddlecloth(pose, buffers, stance, STRIDER_SIZE);
        MountModels.mounted(pose, stance, STRIDER_BACK * STRIDER_SIZE - 0.62F, 0, 0.9F, up -> figure(pose, buffers, null, 0, up.time(), 0));
    }

    static void saddlecloth(PoseStack pose, MultiBufferSource buffers, Stance stance, float size) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        UnitModels.box(pose, buffers, BoardWorld.wool(stance.player()).defaultBlockState(), 0, 1.38F * size, 0, 1.08F * size, 0.5F * size, 0.55F * size);
        pose.popPose();
    }

    /** Un strider, que tirita fuera de la lava. */
    static void strider(PoseStack pose, MultiBufferSource buffers, float yaw, float time, float walk, float size, boolean saddled) {
        for (ModelPart model : new ModelPart[] {strider, saddle}) {
            if (model == saddle && !saddled) {
                continue;
            }
            model.getAllParts().forEach(ModelPart::resetPose);
            float beat = time * 6;
            ModelPart body = model.getChild("body");
            body.zRot = 0.08F * Mth.sin(beat) * walk;
            body.y = 2 - Mth.cos(beat) * walk;
            UnitModels.swingLegs(model.getChild("right_leg"), model.getChild("left_leg"), time, walk);
            String[] bristles = {"bottom", "middle", "top"};
            for (int i = 0; i < bristles.length; i++) {
                float flap = 0.1F * Mth.sin(time * (3 + i)) + 0.3F * Mth.cos(beat) * walk;
                body.getChild("right_" + bristles[i] + "_bristle").zRot += flap;
                body.getChild("left_" + bristles[i] + "_bristle").zRot += flap;
            }
            UnitModels.beginModel(pose, yaw, size);
            UnitModels.layer(pose, buffers, model, model == saddle ? "strider/strider_saddle" : "strider/strider");
            pose.popPose();
        }
    }

    /** Tres piglins zombificados. */
    static void zombified(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        BeastModels.pack(pose, stance, 0.95F, (one, i) -> {
            piglin(pose, buffers, "zombified_piglin", one.yaw(), one.time(), one.walk(), 1.4F, one.swing());
            IllagerModels.held(pose, buffers, one, SWORD, -0.33F, 1.42F + 0.4F * one.swing(), 0.75F, 90, 45);
        });
    }
}
