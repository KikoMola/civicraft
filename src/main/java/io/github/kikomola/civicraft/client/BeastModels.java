package io.github.kikomola.civicraft.client;

import java.util.function.BiConsumer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import io.github.kikomola.civicraft.client.UnitModels.Stance;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.world.BoardWorld;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.animation.definitions.SnifferAnimation;
import net.minecraft.client.model.SnifferModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/** Los animales que forman en las tropas de cada faccion. Llevan el color de su jugador en el collar o en la manta. */
final class BeastModels {
    private static final float CAT_SIZE = 1.3F;
    private static final String[] CATS = {"calico", "red", "siamese"};
    private static final float GOAT_SIZE = 1.3F;
    private static final float BEAR_SIZE = 1.15F;
    private static final float SNIFFER_SIZE = 0.85F;
    private static final Vector3f KEYFRAME = new Vector3f();

    private static ModelPart cat;
    private static ModelPart catCollar;
    private static ModelPart goat;
    private static ModelPart polarBear;
    private static SnifferModel<Sniffer> sniffer;

    private BeastModels() {
    }

    static void bake(EntityModelSet models) {
        cat = models.bakeLayer(ModelLayers.CAT);
        catCollar = models.bakeLayer(ModelLayers.CAT_COLLAR);
        goat = models.bakeLayer(ModelLayers.GOAT);
        polarBear = models.bakeLayer(ModelLayers.POLAR_BEAR);
        sniffer = new SnifferModel<>(models.bakeLayer(ModelLayers.SNIFFER));
    }

    static void cats(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        pack(pose, stance, 0.75F, (one, i) -> cat(pose, buffers, one, CATS[i]));
    }

    /** Tres animales pequenos en cuna, cada uno a su aire. @param gap lo separados que van */
    private static void pack(PoseStack pose, Stance stance, float gap, BiConsumer<Stance, Integer> animal) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        for (int i = 0; i < 3; i++) {
            pose.pushPose();
            pose.translate((i - 1) * gap, 0, i == 1 ? gap * 0.6F : -gap * 0.4F);
            animal.accept(stance.facing((1 - i) * 14 * (1 - stance.walk())).later(i * 2.3F), i);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void cat(PoseStack pose, MultiBufferSource buffers, Stance stance, String coat) {
        UnitModels.beginModel(pose, stance.yaw(), CAT_SIZE);
        poseCat(cat, stance);
        UnitModels.layer(pose, buffers, cat, "cat/" + coat);
        poseCat(catCollar, stance);
        UnitModels.tinted(pose, buffers, catCollar, "cat/cat_collar", stance.player());
        pose.popPose();
    }

    private static void poseCat(ModelPart model, Stance stance) {
        model.getAllParts().forEach(ModelPart::resetPose);
        idleHead(model.getChild("head"), stance);
        trot(model, stance);
        float time = stance.time();
        ModelPart tip = model.getChild("tail2");
        tip.xRot = 1.728F + 0.2F * Mth.sin(time * (stance.walk() > 0 ? 9 : 1.7F));
        tip.zRot = 0.25F * Mth.sin(time * 1.3F) * (1 - stance.walk());
        // Zarpazo: las dos patas delanteras al frente.
        float swing = stance.swing();
        model.getChild("left_front_leg").xRot -= 1.4F * swing;
        model.getChild("right_front_leg").xRot -= 1.4F * swing;
    }

    static void goat(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        goat.getAllParts().forEach(ModelPart::resetPose);
        idleHead(goat.getChild("head"), stance);
        trot(goat, stance);
        goat.getChild("head").xRot += 0.9F * stance.swing(); // embiste con la cabeza gacha
        UnitModels.beginModel(pose, stance.yaw(), GOAT_SIZE);
        UnitModels.layer(pose, buffers, goat, "goat/goat");
        pose.popPose();
        blanket(pose, buffers, stance, 1.18F * GOAT_SIZE, 0.03F * GOAT_SIZE, 0.76F * GOAT_SIZE, 0.45F * GOAT_SIZE);
    }

    static void polarBear(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance) {
        polarBear.getAllParts().forEach(ModelPart::resetPose);
        idleHead(polarBear.getChild("head"), stance);
        trot(polarBear, stance);
        float swing = stance.swing();
        polarBear.getChild("left_front_leg").xRot -= 1.2F * swing;
        polarBear.getChild("right_front_leg").xRot -= 1.6F * swing;
        pose.pushPose();
        // Se alza sobre las patas de atras para golpear.
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        pose.translate(0, 0, -0.6F);
        pose.mulPose(Axis.XP.rotationDegrees(-28 * swing));
        pose.translate(0, 0, 0.6F);
        Stance still = stance.facing(0);
        UnitModels.beginModel(pose, 0, BEAR_SIZE);
        UnitModels.layer(pose, buffers, polarBear, "bear/polarbear");
        pose.popPose();
        blanket(pose, buffers, still, 1.38F * BEAR_SIZE, -0.05F, 0.98F * BEAR_SIZE, 0.6F * BEAR_SIZE);
        rider(pose, buffers, faction, still, 1.33F * BEAR_SIZE, -0.05F, 0.8F);
        pose.popPose();
    }

    static void sniffer(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance) {
        ModelPart root = sniffer.root();
        root.getAllParts().forEach(ModelPart::resetPose);
        long millis = (long) (stance.time() * 1000);
        if (stance.walk() > 0) {
            KeyframeAnimations.animate(sniffer, SnifferAnimation.SNIFFER_WALK, millis * 2, 1, KEYFRAME);
        } else if (stance.strike() == 0) {
            KeyframeAnimations.animate(sniffer, SnifferAnimation.SNIFFER_SNIFFSNIFF, millis, 1, KEYFRAME); // husmea
        }
        ModelPart head = root.getChild("bone").getChild("body").getChild("head");
        head.xRot += -0.8F * stance.swing() + (stance.walk() > 0 ? 0 : 0.08F * Mth.sin(stance.time()));
        UnitModels.beginModel(pose, stance.yaw(), SNIFFER_SIZE);
        UnitModels.layer(pose, buffers, root, "sniffer/sniffer");
        pose.popPose();
        blanket(pose, buffers, stance, 1.93F * SNIFFER_SIZE, -0.05F, 1.66F * SNIFFER_SIZE, 0.75F * SNIFFER_SIZE);
        rider(pose, buffers, faction, stance, 1.86F * SNIFFER_SIZE, -0.05F, 0.8F);
    }

    private static void idleHead(ModelPart head, Stance stance) {
        head.yRot += Mth.sin(stance.time() * 0.8F) * 0.25F * (1 - stance.walk());
        head.xRot += Mth.sin(stance.time() * 1.3F) * 0.05F;
    }

    /** Las cuatro patas de un animal, en diagonal. */
    private static void trot(ModelPart model, Stance stance) {
        UnitModels.swingLegs(model.getChild("right_hind_leg"), model.getChild("left_hind_leg"), stance.time(), stance.walk());
        UnitModels.swingLegs(model.getChild("left_front_leg"), model.getChild("right_front_leg"), stance.time(), stance.walk());
    }

    /** Manta del color del jugador echada sobre el lomo. @param top altura del lomo */
    private static void blanket(PoseStack pose, MultiBufferSource buffers, Stance stance, float top, float z, float width, float length) {
        BlockState cloth = BoardWorld.wool(stance.player()).defaultBlockState();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        float drop = top * 0.3F;
        UnitModels.box(pose, buffers, cloth, 0, top - drop / 2 + 0.03F, z, width, drop, length);
        pose.popPose();
    }

    /** Un aldeano montado. */
    private static void rider(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance, float height, float z, float size) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        pose.translate(0, height + Math.abs(Mth.sin(stance.time() * 6)) * 0.06F * stance.walk(), z);
        pose.scale(size, size, size);
        UnitModels.villager(pose, buffers, faction, null, 0, stance.time(), 0);
        pose.popPose();
    }
}
