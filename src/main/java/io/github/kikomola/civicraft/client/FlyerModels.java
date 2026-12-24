package io.github.kikomola.civicraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import io.github.kikomola.civicraft.client.UnitModels.Stance;
import io.github.kikomola.civicraft.world.BoardWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

/** Las tropas pequenas que vuelan. Van muy ampliadas: a su tamano no se verian desde la camara del tablero. */
final class FlyerModels {
    private static final float BEE_SIZE = 1.35F;
    private static final float PARROT_SIZE = 2.6F;
    private static final float ALLAY_SIZE = 2;
    private static final ItemStack REMEDY = new ItemStack(Items.GOLDEN_APPLE);

    private static ModelPart bee;
    private static ModelPart parrot;
    private static ModelPart allay;

    private FlyerModels() {
    }

    static void bake(EntityModelSet models) {
        bee = models.bakeLayer(ModelLayers.BEE);
        parrot = models.bakeLayer(ModelLayers.PARROT);
        allay = models.bakeLayer(ModelLayers.ALLAY);
    }

    static void bees(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        BeastModels.pack(pose, stance, 0.8F, (one, i) -> bee(pose, buffers, one, 0.75F + 0.35F * i));
    }

    private static void bee(PoseStack pose, MultiBufferSource buffers, Stance stance, float height) {
        float time = stance.time();
        bee.getAllParts().forEach(ModelPart::resetPose);
        ModelPart bone = bee.getChild("bone");
        ModelPart right = bone.getChild("right_wing");
        ModelPart left = bone.getChild("left_wing");
        float sway = Mth.cos(time * 3.6F);
        right.yRot = 0;
        left.yRot = 0;
        right.zRot = Mth.cos(time * 42) * Mth.PI * 0.15F;
        left.zRot = -right.zRot;
        bone.xRot = 0.1F + sway * 0.08F + 0.2F * stance.walk();
        bone.getChild("front_legs").xRot = -sway * 0.3F + 0.4F;
        bone.getChild("middle_legs").xRot = 0.6F;
        bone.getChild("back_legs").xRot = -sway * 0.15F + 0.8F;

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        pose.translate(0, height + 0.07F * Mth.sin(time * 2.7F), 0.4F * stance.swing());
        // Pica con el aguijon por delante.
        pose.mulPose(Axis.XP.rotationDegrees(-75 * stance.swing()));
        UnitModels.beginModel(pose, 0, BEE_SIZE);
        UnitModels.layer(pose, buffers, bee, stance.strike() > 0 ? "bee/bee_angry" : "bee/bee");
        pose.popPose();
        sash(pose, buffers, stance, 0.34F * BEE_SIZE, -0.12F * BEE_SIZE, 0.46F * BEE_SIZE, 0.46F * BEE_SIZE, 0.12F * BEE_SIZE);
        pose.popPose();
    }

    /** Guacamayo con la bolsa de los mensajes al pecho. */
    static void parrot(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        float time = stance.time();
        float flap = 1 + Mth.sin(time * (stance.walk() > 0 ? 16 : 11));
        parrot.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = parrot.getChild("head");
        head.yRot = 0.5F * Mth.sin(time * 0.9F) * (1 - stance.walk());
        head.getChild("feather").xRot = -0.2214F;
        parrot.getChild("body").xRot = 0.4937F;
        parrot.getChild("tail").xRot = 1.015F;
        ModelPart left = parrot.getChild("left_wing");
        ModelPart right = parrot.getChild("right_wing");
        left.xRot = -0.6981F;
        left.yRot = -Mth.PI;
        left.zRot = -0.0873F - flap;
        right.xRot = -0.6981F;
        right.yRot = -Mth.PI;
        right.zRot = 0.0873F + flap;
        parrot.getChild("left_leg").xRot = 0.67F;
        parrot.getChild("right_leg").xRot = 0.67F;

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        pose.translate(0, 0.75F + 0.1F * Mth.sin(time * 2.2F), 0.5F * stance.swing());
        pose.mulPose(Axis.XP.rotationDegrees(25 * stance.walk() + 40 * stance.swing()));
        UnitModels.beginModel(pose, 0, PARROT_SIZE);
        UnitModels.layer(pose, buffers, parrot, "parrot/parrot_red_blue");
        pose.popPose();
        sash(pose, buffers, stance, 0.31F * PARROT_SIZE, 0.22F * PARROT_SIZE, 0.15F * PARROT_SIZE, 0.12F * PARROT_SIZE, 0.1F * PARROT_SIZE);
        pose.popPose();
    }

    /** Guacamayo posado. */
    static void perched(PoseStack pose, MultiBufferSource buffers, float yaw, float time, float size) {
        parrot.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = parrot.getChild("head");
        head.yRot = 0.7F * Mth.sin(time * 1.1F);
        head.getChild("feather").xRot = -0.2214F;
        parrot.getChild("body").xRot = 0.4937F;
        parrot.getChild("tail").xRot = 1.015F;
        for (String wing : new String[] {"left_wing", "right_wing"}) {
            parrot.getChild(wing).xRot = -0.6981F;
            parrot.getChild(wing).yRot = -Mth.PI;
        }
        UnitModels.beginModel(pose, yaw, size);
        UnitModels.layer(pose, buffers, parrot, "parrot/parrot_red_blue");
        pose.popPose();
    }

    static void allay(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        float time = stance.time();
        float flap = Mth.cos(time * 7) * Mth.PI * 0.15F;
        allay.getAllParts().forEach(ModelPart::resetPose);
        ModelPart root = allay.getChild("root");
        root.getChild("head").yRot = 0.3F * Mth.sin(time * 0.8F) * (1 - stance.walk());
        ModelPart body = root.getChild("body");
        body.xRot = 0.5F * stance.walk();
        body.getChild("right_wing").xRot = 0.4363F * (1 - stance.walk());
        body.getChild("right_wing").yRot = -Mth.PI / 4 + flap;
        body.getChild("left_wing").xRot = 0.4363F * (1 - stance.walk());
        body.getChild("left_wing").yRot = Mth.PI / 4 - flap;
        // Lleva el remedio por delante, con las dos manos.
        body.getChild("right_arm").xRot = -1.05F;
        body.getChild("right_arm").yRot = 0.28F;
        body.getChild("left_arm").xRot = -1.05F;
        body.getChild("left_arm").yRot = -0.28F;

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        pose.translate(0, 0.7F + 0.1F * Mth.sin(time * 2), 0);
        UnitModels.beginModel(pose, 0, ALLAY_SIZE);
        UnitModels.layer(pose, buffers, allay, "allay/allay");
        pose.popPose();
        // Panuelo al cuello.
        sash(pose, buffers, stance, 0.255F * ALLAY_SIZE, 0, 0.25F * ALLAY_SIZE, 0.05F * ALLAY_SIZE, 0.19F * ALLAY_SIZE);
        pose.translate(0, 0.13F * ALLAY_SIZE, 0.26F * ALLAY_SIZE);
        pose.scale(0.7F, 0.7F, 0.7F);
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().renderStatic(REMEDY, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose,
                buffers, mc.level, 0);
        pose.popPose();
    }

    /** Tela del color del jugador. */
    private static void sash(PoseStack pose, MultiBufferSource buffers, Stance stance, float y, float z, float width, float height,
            float depth) {
        BlockState cloth = BoardWorld.wool(stance.player()).defaultBlockState();
        UnitModels.box(pose, buffers, cloth, 0, y, z, width, height, depth);
    }
}
