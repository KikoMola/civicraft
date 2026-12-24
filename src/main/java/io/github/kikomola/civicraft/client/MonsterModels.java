package io.github.kikomola.civicraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import io.github.kikomola.civicraft.client.UnitModels.Stance;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Los monstruos de los campamentos. */
final class MonsterModels {
    private static final ItemStack BOW = new ItemStack(Items.BOW);
    private static final ItemStack SWORD = new ItemStack(Items.STONE_SWORD);
    private static final ItemStack TRIDENT = new ItemStack(Items.TRIDENT);
    private static final float SPIDER_SIZE = 1.35F;
    /** Lo que se abren y lo que giran las patas de una arana, de atras adelante. */
    private static final String[] SPIDER_LEGS = {"hind", "middle_hind", "middle_front", "front"};
    private static final float[] SPREAD = {0.785F, 0.581F, 0.581F, 0.785F};
    private static final float[] TURN = {0.785F, 0.393F, -0.393F, -0.785F};

    private static ModelPart zombie;
    private static ModelPart skeleton;
    private static ModelPart witherSkeleton;
    private static ModelPart spider;
    private static ModelPart creeper;
    private static ModelPart drowned;
    private static ModelPart weeds;

    private MonsterModels() {
    }

    static void bake(EntityModelSet models) {
        zombie = models.bakeLayer(ModelLayers.ZOMBIE);
        skeleton = models.bakeLayer(ModelLayers.SKELETON);
        witherSkeleton = models.bakeLayer(ModelLayers.WITHER_SKELETON);
        spider = models.bakeLayer(ModelLayers.SPIDER);
        creeper = models.bakeLayer(ModelLayers.CREEPER);
        drowned = models.bakeLayer(ModelLayers.DROWNED);
        weeds = models.bakeLayer(ModelLayers.DROWNED_OUTER_LAYER);
    }

    static void zombies(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        BeastModels.pack(pose, stance, 0.95F, (one, i) -> {
            poseBiped(zombie, one, 1);
            draw(pose, buffers, zombie, one, "zombie/zombie");
        });
    }

    static void drowned(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        BeastModels.pack(pose, stance, 0.95F, (one, i) -> {
            poseBiped(drowned, one, 1);
            draw(pose, buffers, drowned, one, "zombie/drowned");
            poseBiped(weeds, one, 1);
            draw(pose, buffers, weeds, one, "zombie/drowned_outer_layer");
            if (i == 1) {
                IllagerModels.held(pose, buffers, one, TRIDENT, -0.35F, 1.45F, 0.75F + 0.3F * one.swing(), 90, 45);
            }
        });
    }

    static void skeletons(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        BeastModels.pack(pose, stance, 0.95F, (one, i) -> archer(pose, buffers, one));
    }

    /** Un esqueleto que apunta con su arco. */
    private static void archer(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        poseBiped(skeleton, stance, 1.05F);
        skeleton.getChild("right_arm").yRot = -0.1F;
        skeleton.getChild("left_arm").yRot = 0.5F;
        draw(pose, buffers, skeleton, stance, "skeleton/skeleton");
        float kick = Math.max(0, stance.strike() - 0.7F);
        IllagerModels.held(pose, buffers, stance, BOW, -0.3F, 1.4F, 0.75F - kick, 0, 0);
    }

    /** Tres esqueletos altos y negros con su espada de piedra. */
    static void witherSkeletons(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        BeastModels.pack(pose, stance, 1.05F, (one, i) -> {
            poseBiped(witherSkeleton, one, 0.55F);
            pose.pushPose();
            pose.scale(1.2F, 1.2F, 1.2F);
            draw(pose, buffers, witherSkeleton, one, "skeleton/wither_skeleton");
            IllagerModels.held(pose, buffers, one, SWORD, -0.32F, 1.05F + 0.5F * one.swing(), 0.6F, 90, 45);
            pose.popPose();
        });
    }

    static void spider(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        spider.getAllParts().forEach(ModelPart::resetPose);
        spider.getChild("head").yRot = Mth.sin(stance.time() * 0.8F) * 0.2F * (1 - stance.walk());
        for (int i = 0; i < SPIDER_LEGS.length; i++) {
            float beat = stance.time() * 14 + i * Mth.HALF_PI;
            float lift = Math.abs(Mth.sin(beat / 2)) * 0.4F * stance.walk();
            float step = -Mth.cos(beat) * 0.4F * stance.walk();
            ModelPart right = spider.getChild("right_" + SPIDER_LEGS[i] + "_leg");
            ModelPart left = spider.getChild("left_" + SPIDER_LEGS[i] + "_leg");
            right.zRot = lift - SPREAD[i];
            left.zRot = SPREAD[i] - lift;
            right.yRot = TURN[i] + step;
            left.yRot = -TURN[i] - step;
        }
        pose.pushPose();
        pose.translate(0, 0.7F * stance.swing(), 0); // salta sobre su presa
        UnitModels.beginModel(pose, stance.yaw(), SPIDER_SIZE);
        UnitModels.layer(pose, buffers, spider, "spider/spider");
        pose.popPose();
        pose.popPose();
    }

    static void jockey(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        spider(pose, buffers, new Stance(stance.yaw(), stance.time(), stance.walk(), 0, stance.hurt(), stance.player(), -1, null));
        MountModels.mounted(pose, stance, 0.72F * SPIDER_SIZE, -0.1F, 0.95F, up -> archer(pose, buffers, up));
    }

    /** Dos creepers. Antes de reventar se hinchan y tiemblan. */
    static void creepers(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        for (int i = 0; i < 2; i++) {
            float time = stance.time() + i * 1.7F;
            creeper.getAllParts().forEach(ModelPart::resetPose);
            creeper.getChild("head").yRot = Mth.sin(time * 0.7F) * 0.3F * (1 - stance.walk());
            UnitModels.swingLegs(creeper.getChild("right_front_leg"), creeper.getChild("left_front_leg"), time, stance.walk());
            UnitModels.swingLegs(creeper.getChild("left_hind_leg"), creeper.getChild("right_hind_leg"), time, stance.walk());
            float swell = 1 + 0.35F * stance.strike() * stance.strike() * (1 + 0.1F * Mth.sin(time * 60));
            pose.pushPose();
            pose.translate((1 - 2 * i) * 0.55F, 0, (1 - 2 * i) * 0.3F);
            UnitModels.beginModel(pose, (1 - 2 * i) * 8, swell);
            UnitModels.layer(pose, buffers, creeper, "creeper/creeper");
            pose.popPose();
            pose.popPose();
        }
        pose.popPose();
    }

    /** @param raised cuanto levanta los brazos hacia delante, de 0 a 1 */
    private static void poseBiped(ModelPart model, Stance stance, float raised) {
        model.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = model.getChild("head");
        head.yRot = Mth.sin(stance.time() * 0.7F) * 0.2F * (1 - stance.walk());
        head.xRot = Mth.sin(stance.time() * 1.1F) * 0.05F;
        model.getChild("hat").copyFrom(head);
        float sway = Mth.sin(stance.time() * 1.6F) * 0.06F;
        model.getChild("right_arm").xRot = -Mth.HALF_PI * raised - 0.7F * stance.swing() + sway;
        model.getChild("left_arm").xRot = -Mth.HALF_PI * raised - 0.7F * stance.swing() - sway;
        UnitModels.swingLegs(model.getChild("right_leg"), model.getChild("left_leg"), stance.time(), stance.walk());
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, ModelPart model, Stance stance, String texture) {
        UnitModels.beginModel(pose, stance.yaw(), 0.9375F);
        UnitModels.layer(pose, buffers, model, texture);
        pose.popPose();
    }
}
