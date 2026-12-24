package io.github.kikomola.civicraft.client;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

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
import net.minecraft.core.registries.BuiltInRegistries;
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
    static final float BEAR_BACK = 1.33F * BEAR_SIZE;
    private static final float SNIFFER_SIZE = 0.85F;
    private static final float HORSE_SIZE = 1.05F;
    static final float HORSE_BACK = 1.33F * HORSE_SIZE;
    private static final float COW_SIZE = 0.8F;
    private static final float LLAMA_SIZE = 1.1F;
    private static final float ARMADILLO_SIZE = 2;
    private static final float FOX_SIZE = 1.7F;
    private static final float WOLF_SIZE = 1.15F;
    private static final String[] WOLVES = {"wolf_chestnut", "wolf_woods", "wolf_black"};
    private static final float PANDA_SIZE = 1.15F;
    private static final Vector3f KEYFRAME = new Vector3f();

    private static ModelPart cat;
    private static ModelPart catCollar;
    private static ModelPart goat;
    private static ModelPart polarBear;
    private static SnifferModel<Sniffer> sniffer;
    private static ModelPart horse;
    private static ModelPart cow;
    private static ModelPart llama;
    private static ModelPart llamaRug;
    private static ModelPart armadillo;
    private static ModelPart fox;
    private static ModelPart wolf;
    private static ModelPart panda;

    private BeastModels() {
    }

    static void bake(EntityModelSet models) {
        cat = models.bakeLayer(ModelLayers.CAT);
        catCollar = models.bakeLayer(ModelLayers.CAT_COLLAR);
        goat = models.bakeLayer(ModelLayers.GOAT);
        polarBear = models.bakeLayer(ModelLayers.POLAR_BEAR);
        sniffer = new SnifferModel<>(models.bakeLayer(ModelLayers.SNIFFER));
        horse = models.bakeLayer(ModelLayers.HORSE);
        for (String leg : new String[] {"left_hind_baby_leg", "right_hind_baby_leg", "left_front_baby_leg", "right_front_baby_leg"}) {
            horse.getChild(leg).visible = false;
        }
        for (String rein : new String[] {"left_saddle_line", "right_saddle_line"}) {
            horse.getChild("head_parts").getChild(rein).visible = false;
        }
        cow = models.bakeLayer(ModelLayers.COW);
        llama = models.bakeLayer(ModelLayers.LLAMA);
        llamaRug = models.bakeLayer(ModelLayers.LLAMA_DECOR);
        armadillo = models.bakeLayer(ModelLayers.ARMADILLO);
        fox = models.bakeLayer(ModelLayers.FOX);
        wolf = models.bakeLayer(ModelLayers.WOLF);
        panda = models.bakeLayer(ModelLayers.PANDA);
    }

    static void cats(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        pack(pose, stance, 0.75F, (one, i) -> cat(pose, buffers, one, CATS[i]));
    }

    /** Tres animales pequenos en cuna, cada uno a su aire. @param gap lo separados que van */
    static void pack(PoseStack pose, Stance stance, float gap, BiConsumer<Stance, Integer> animal) {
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
        polarBear(pose, buffers, stance, still -> rider(pose, buffers, faction, still, BEAR_BACK, -0.05F, 0.8F));
    }

    /** @param rider dibuja a quien va encima, con la postura del oso mirando al frente */
    static void polarBear(PoseStack pose, MultiBufferSource buffers, Stance stance, Consumer<Stance> rider) {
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
        rider.accept(still);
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

    static void horseRider(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance) {
        horse(pose, buffers, stance, "horse/horse_brown", false);
        rider(pose, buffers, faction, stance, HORSE_BACK, -0.05F, 0.8F);
    }

    /** @param armored si lleva barda de hierro */
    static void horse(PoseStack pose, MultiBufferSource buffers, Stance stance, String coat, boolean armored) {
        horse.getAllParts().forEach(ModelPart::resetPose);
        float time = stance.time();
        ModelPart neck = horse.getChild("head_parts");
        neck.xRot += 0.06F * Mth.sin(time * 1.3F) + 0.3F * stance.walk() + 0.12F * Mth.sin(time * 9) * stance.walk();
        neck.yRot = 0.2F * Mth.sin(time * 0.7F) * (1 - stance.walk());
        horse.getChild("body").getChild("tail").zRot = 0.15F * Mth.sin(time * 1.9F);
        trot(horse, time, stance.walk());
        UnitModels.beginModel(pose, stance.yaw(), HORSE_SIZE);
        UnitModels.layer(pose, buffers, horse, coat);
        if (armored) {
            pose.scale(1.03F, 1.03F, 1.03F);
            UnitModels.layer(pose, buffers, horse, "horse/armor/horse_armor_iron");
        }
        pose.popPose();
        blanket(pose, buffers, stance, 1.31F * HORSE_SIZE, -0.05F, 0.7F * HORSE_SIZE, 0.75F * HORSE_SIZE);
    }

    /** Tres vacas que van a lo suyo hasta que se arrancan. */
    static void cows(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        pack(pose, stance, 1.05F, (one, i) -> {
            cow.getAllParts().forEach(ModelPart::resetPose);
            idleHead(cow.getChild("head"), one);
            cow.getChild("head").xRot += 0.35F * one.walk() + 0.7F * one.swing();
            cow.getChild("head").y += 2 * one.walk();
            trot(cow, one.time() * (1 + 0.5F * one.walk()), one.walk());
            pose.pushPose();
            pose.translate(0, Math.abs(Mth.sin(one.time() * 9)) * 0.08F * one.walk(), 0.35F * one.swing());
            UnitModels.beginModel(pose, one.yaw(), COW_SIZE);
            UnitModels.layer(pose, buffers, cow, "cow/cow");
            pose.popPose();
            blanket(pose, buffers, one, 1.38F * COW_SIZE, 0, 0.8F * COW_SIZE, 0.5F * COW_SIZE);
            pose.popPose();
        });
    }

    /** Llama de carga, con su alfombra del color del jugador. */
    static void llama(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        UnitModels.beginModel(pose, stance.yaw(), LLAMA_SIZE);
        poseLlama(llama, stance);
        UnitModels.layer(pose, buffers, llama, "llama/creamy");
        poseLlama(llamaRug, stance);
        String dye = BuiltInRegistries.BLOCK.getKey(BoardWorld.wool(stance.player())).getPath().replace("_wool", "");
        UnitModels.layer(pose, buffers, llamaRug, "llama/decor/" + dye);
        pose.popPose();
    }

    private static void poseLlama(ModelPart model, Stance stance) {
        model.getAllParts().forEach(ModelPart::resetPose);
        trot(model, stance);
        ModelPart head = model.getChild("head");
        idleHead(head, stance);
        // Echa la cabeza atras y suelta el escupitajo.
        float strike = stance.strike();
        head.xRot += strike < 0.6F ? -0.5F * strike / 0.6F : -0.5F + 0.8F * (strike - 0.6F) / 0.4F;
    }

    /** Se hace una bola en cuanto le pegan. */
    static void armadillo(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        armadillo.getAllParts().forEach(ModelPart::resetPose);
        boolean rolled = stance.hurt();
        ModelPart body = armadillo.getChild("body");
        for (String part : new String[] {"body", "left_hind_leg", "right_hind_leg", "left_front_leg", "right_front_leg"}) {
            armadillo.getChild(part).visible = !rolled;
        }
        armadillo.getChild("cube").visible = rolled;
        idleHead(body.getChild("head"), stance);
        body.getChild("tail").zRot = 0.25F * Mth.sin(stance.time() * 1.7F);
        trot(armadillo, stance.time() * 1.5F, stance.walk());
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        pose.translate(0, 0, 0.5F * stance.swing());
        UnitModels.beginModel(pose, 0, ARMADILLO_SIZE);
        UnitModels.layer(pose, buffers, armadillo, "armadillo");
        pose.popPose();
        if (!rolled) {
            // Cincha alrededor del caparazon.
            BlockState cloth = BoardWorld.wool(stance.player()).defaultBlockState();
            UnitModels.box(pose, buffers, cloth, 0, 0.36F * ARMADILLO_SIZE, -0.02F, 0.57F * ARMADILLO_SIZE, 0.57F * ARMADILLO_SIZE,
                    0.14F * ARMADILLO_SIZE);
        }
        pose.popPose();
    }

    static void fox(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        fox.getAllParts().forEach(ModelPart::resetPose);
        idleHead(fox.getChild("head"), stance);
        trot(fox, stance.time() * 1.3F, stance.walk());
        fox.getChild("body").getChild("tail").zRot += 0.2F * Mth.sin(stance.time() * 1.6F);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        // Salta como cuando caza en la nieve.
        pose.translate(0, 0.6F * stance.swing(), 0.5F * stance.swing());
        pose.mulPose(Axis.XP.rotationDegrees(30 * stance.swing()));
        UnitModels.beginModel(pose, 0, FOX_SIZE);
        UnitModels.layer(pose, buffers, fox, "fox/fox");
        pose.popPose();
        BlockState cloth = BoardWorld.wool(stance.player()).defaultBlockState(); // panuelo al cuello
        UnitModels.box(pose, buffers, cloth, 0, 0.44F * FOX_SIZE, 0.14F * FOX_SIZE, 0.45F * FOX_SIZE, 0.45F * FOX_SIZE, 0.12F * FOX_SIZE);
        pose.popPose();
    }

    static void wolves(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        pack(pose, stance, 0.75F, (one, i) -> wolf(pose, buffers, one, i));
    }

    /** @param coat cual de los tres pelajes */
    static void wolf(PoseStack pose, MultiBufferSource buffers, Stance stance, int coat) {
        wolf.getAllParts().forEach(ModelPart::resetPose);
        idleHead(wolf.getChild("head"), stance);
        wolf.getChild("head").xRot -= 0.5F * stance.swing();
        trot(wolf, stance.time() * 1.3F, stance.walk());
        boolean angry = stance.strike() > 0;
        wolf.getChild("tail").xRot = angry ? 1.54F : 0.9F;
        wolf.getChild("tail").yRot = angry ? 0 : 0.4F * Mth.sin(stance.time() * 8) * Math.max(0, Mth.sin(stance.time() * 0.9F));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        pose.translate(0, 0.25F * stance.swing(), 0.4F * stance.swing());
        UnitModels.beginModel(pose, 0, WOLF_SIZE);
        UnitModels.layer(pose, buffers, wolf, "wolf/" + WOLVES[coat] + (angry ? "_angry" : "_tame"));
        UnitModels.tinted(pose, buffers, wolf, "wolf/wolf_collar", stance.player());
        pose.popPose();
        pose.popPose();
    }

    static void panda(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        panda.getAllParts().forEach(ModelPart::resetPose);
        idleHead(panda.getChild("head"), stance);
        trot(panda, stance.time() * 0.7F, stance.walk());
        float swing = stance.swing();
        panda.getChild("left_front_leg").xRot -= 1.3F * swing;
        panda.getChild("right_front_leg").xRot -= 1.7F * swing;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        pose.translate(0, 0, -0.6F);
        pose.mulPose(Axis.XP.rotationDegrees(-32 * swing));
        pose.translate(0, 0, 0.6F);
        UnitModels.beginModel(pose, 0, PANDA_SIZE);
        UnitModels.layer(pose, buffers, panda, "panda/panda");
        pose.popPose();
        blanket(pose, buffers, stance.facing(0), 1.28F * PANDA_SIZE, -0.05F, 1.24F * PANDA_SIZE, 0.45F * PANDA_SIZE);
        pose.popPose();
    }

    private static void idleHead(ModelPart head, Stance stance) {
        head.yRot += Mth.sin(stance.time() * 0.8F) * 0.25F * (1 - stance.walk());
        head.xRot += Mth.sin(stance.time() * 1.3F) * 0.05F;
    }

    /** Las cuatro patas de un animal, en diagonal. */
    static void trot(ModelPart model, float time, float walk) {
        UnitModels.swingLegs(model.getChild("right_hind_leg"), model.getChild("left_hind_leg"), time, walk);
        UnitModels.swingLegs(model.getChild("left_front_leg"), model.getChild("right_front_leg"), time, walk);
    }

    private static void trot(ModelPart model, Stance stance) {
        trot(model, stance.time(), stance.walk());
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
