package io.github.kikomola.civicraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.kikomola.civicraft.client.UnitModels.Stance;
import io.github.kikomola.civicraft.world.BoardWorld;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Los endermen, sus companeros y los monstruos del End. */
final class EndModels {
    private static final float ENDERMAN_SIZE = 0.8F;
    private static final float HATCHLING_SIZE = 0.3F;
    private static final float DRAGON_SIZE = 0.52F;

    private static ModelPart enderman;
    private static ModelPart shulker;
    private static ModelPart endermite;
    private static ModelPart silverfish;
    private static ModelPart phantom;
    private static ModelPart breeze;
    private static ModelPart wind;
    private static ModelPart crystal;
    private static ModelPart dragon;

    private EndModels() {
    }

    static void bake(EntityModelSet models) {
        enderman = models.bakeLayer(ModelLayers.ENDERMAN);
        shulker = models.bakeLayer(ModelLayers.SHULKER);
        endermite = models.bakeLayer(ModelLayers.ENDERMITE);
        silverfish = models.bakeLayer(ModelLayers.SILVERFISH);
        phantom = models.bakeLayer(ModelLayers.PHANTOM);
        breeze = models.bakeLayer(ModelLayers.BREEZE);
        breeze.getChild("wind_body").visible = false;
        wind = models.bakeLayer(ModelLayers.BREEZE_WIND);
        wind.getChild("body").visible = false;
        crystal = models.bakeLayer(ModelLayers.END_CRYSTAL);
        dragon = models.bakeLayer(ModelLayers.ENDER_DRAGON);
    }

    // --- Endermen ---

    /** Alguien del pueblo. @param profession oficio de aldeano al que equivale, o {@code null} */
    static void figure(PoseStack pose, MultiBufferSource buffers, String profession, float yaw, float time, float walk) {
        float size = "leader".equals(profession) ? 0.85F : 0.7F;
        boolean carrying = profession == null || size > 0.8F;
        enderman(pose, buffers, yaw, time, walk, carrying, 0, size);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        if (profession == null) {
            // Quien no tiene oficio lleva un trozo de su isla.
            UnitModels.box(pose, buffers, Blocks.END_STONE.defaultBlockState(), 0, 0.98F * size / 0.7F, 0.42F, 0.42F, 0.42F, 0.42F);
        } else if (carrying) {
            UnitModels.box(pose, buffers, Blocks.DRAGON_EGG.defaultBlockState(), 0, 1.2F, 0.52F, 0.5F, 0.5F, 0.5F);
            UnitModels.box(pose, buffers, Blocks.AMETHYST_BLOCK.defaultBlockState(), 0, 2.86F * size, 0, 0.56F * size, 0.12F * size, 0.56F * size);
        }
        pose.popPose();
    }

    /** Lo que lleva en la mano un enderman de los de {@link #figure}. */
    static void tool(PoseStack pose, MultiBufferSource buffers, ItemStack item, float yaw, float swing) {
        IllagerModels.held(pose, buffers, Stance.idle(yaw, 0, 0, null), item, -0.24F, 0.72F + 0.5F * swing, 0.24F + 0.3F * swing, 90 * swing, 0);
    }

    /** @param swing avance del golpe, de 0 a 1: abre la boca y levanta los brazos */
    private static void enderman(PoseStack pose, MultiBufferSource buffers, float yaw, float time, float walk, boolean carrying, float swing, float size) {
        enderman.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = enderman.getChild("head");
        head.yRot = Mth.sin(time * 0.7F) * 0.2F * (1 - walk);
        head.xRot = Mth.sin(time * 1.1F) * 0.05F;
        enderman.getChild("hat").copyFrom(head);
        head.y -= 5 * swing;
        ModelPart right = enderman.getChild("right_arm");
        ModelPart left = enderman.getChild("left_arm");
        UnitModels.swingLegs(enderman.getChild("right_leg"), enderman.getChild("left_leg"), time, walk * 0.6F);
        UnitModels.swingLegs(left, right, time, walk * 0.5F);
        if (carrying) {
            right.xRot = -0.5F;
            left.xRot = -0.5F;
            right.zRot = 0.05F;
            left.zRot = -0.05F;
        }
        right.xRot -= 1.5F * swing;
        left.xRot -= 1.5F * swing;
        UnitModels.beginModel(pose, yaw, size);
        UnitModels.layer(pose, buffers, enderman, "enderman/enderman");
        UnitModels.layer(pose, buffers, enderman, "enderman/enderman_eyes");
        pose.popPose();
    }

    private static void sash(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        // Una banda del color del jugador, a la altura de la cintura.
        UnitModels.box(pose, buffers, BoardWorld.wool(stance.player()).defaultBlockState(), 0, 1.98F * ENDERMAN_SIZE, 0,
                0.56F * ENDERMAN_SIZE, 0.2F * ENDERMAN_SIZE, 0.32F * ENDERMAN_SIZE);
        pose.popPose();
    }

    static void scout(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        enderman(pose, buffers, stance.yaw(), stance.time(), stance.walk(), false, stance.swing(), ENDERMAN_SIZE);
        sash(pose, buffers, stance);
    }

    /** Un enderman con un shulker en brazos. */
    static void porter(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        enderman(pose, buffers, stance.yaw(), stance.time(), stance.walk(), true, 0, ENDERMAN_SIZE);
        sash(pose, buffers, stance);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        pose.translate(0, 0.82F, 0.62F);
        box(pose, buffers, stance.facing(0), 0.62F);
        pose.popPose();
    }

    static void shulker(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        box(pose, buffers, stance, 1.25F);
    }

    /** Un shulker, que asoma la cabeza de vez en cuando y al disparar. Su concha es del color del jugador. */
    private static void box(PoseStack pose, MultiBufferSource buffers, Stance stance, float size) {
        shulker.getAllParts().forEach(ModelPart::resetPose);
        float open = Math.max(0.12F + 0.1F * Mth.sin(stance.time() * 0.9F), stance.swing());
        ModelPart lid = shulker.getChild("lid");
        lid.y = 24 - 10 * open;
        lid.yRot = open * open * 0.6F;
        shulker.getChild("head").yRot = 0.3F * Mth.sin(stance.time() * 0.6F);
        String wool = BuiltInRegistries.BLOCK.getKey(BoardWorld.wool(stance.player())).getPath();
        pose.pushPose();
        pose.translate(0, 0.25F * stance.walk() * Math.abs(Mth.sin(stance.time() * 7)), 0);
        UnitModels.beginModel(pose, stance.yaw(), size);
        UnitModels.layer(pose, buffers, shulker, "shulker/shulker_" + wool.replace("_wool", ""));
        pose.popPose();
        pose.popPose();
    }

    static void endermites(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        BeastModels.pack(pose, stance, 0.95F, (one, i) -> {
            crawl(endermite, 4, 2, 0.1F, one);
            pose.pushPose();
            pose.translate(0, 0.5F * one.swing(), 0);
            UnitModels.beginModel(pose, one.yaw(), 2.1F);
            UnitModels.layer(pose, buffers, endermite, "endermite");
            pose.popPose();
            pose.mulPose(Axis.YP.rotationDegrees(one.yaw()));
            UnitModels.box(pose, buffers, BoardWorld.wool(one.player()).defaultBlockState(), 0, 0.34F, 0, 0.84F, 0.5F, 0.2F);
            pose.popPose();
        });
    }

    /** Un gusano que serpentea. @param middle anillo que no se mueve @param sway cuanto se aparta cada uno de los demas */
    private static void crawl(ModelPart model, int segments, int middle, float sway, Stance stance) {
        model.getAllParts().forEach(ModelPart::resetPose);
        float speed = stance.time() * (6 + 12 * stance.walk());
        for (int i = 0; i < segments; i++) {
            ModelPart part = model.getChild("segment" + i);
            float beat = speed + i * 0.15F * Mth.PI;
            part.yRot = Mth.cos(beat) * Mth.PI * sway * 0.3F * (1 + Math.abs(i - middle));
            part.x = Mth.sin(beat) * Mth.PI * sway * Math.abs(i - middle);
        }
    }

    // --- El dragon ---

    /** Una cria de dragon con su jinete. */
    static void dragonRider(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        pose.pushPose();
        flying(pose, buffers, stance, HATCHLING_SIZE, 1.7F);
        BlockState cloth = BoardWorld.wool(stance.player()).defaultBlockState();
        UnitModels.box(pose, buffers, cloth, 0, 0.3F, -0.35F, 0.5F, 0.35F, 0.5F);
        pose.translate(0, 0.38F, -0.35F);
        pose.scale(0.7F, 0.7F, 0.7F);
        figure(pose, buffers, "rider", 0, stance.time(), 0);
        pose.popPose();
    }

    /** El dragon ya crecido. No lo monta nadie: solo lleva una manta de su pueblo. */
    static void dragon(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        pose.pushPose();
        flying(pose, buffers, stance, DRAGON_SIZE, 1.9F);
        UnitModels.box(pose, buffers, BoardWorld.wool(stance.player()).defaultBlockState(), 0, 0.42F, -0.6F, 0.95F, 0.5F, 0.9F);
        pose.popPose();
    }

    /** Un dragon que bate las alas sin moverse del sitio. Deja la postura a su altura y mirando hacia donde mira. */
    private static void flying(PoseStack pose, MultiBufferSource buffers, Stance stance, float size, float height) {
        dragon.getAllParts().forEach(ModelPart::resetPose);
        float beat = stance.time() * (3 + 3 * stance.walk());
        float lift = (float) Math.pow(Mth.sin(beat - 1) + 1, 2) * 0.05F + 0.1F * Mth.sin(beat - 1);
        pose.translate(0, height - 0.3F * lift, 0);
        UnitModels.beginModel(pose, stance.yaw(), size);
        ModelPart neck = dragon.getChild("neck");
        ModelPart head = dragon.getChild("head");
        dragon.getChild("left_wing").getAllParts().forEach(part -> part.visible = true);
        for (int side = -1; side <= 1; side += 2) {
            String name = side < 0 ? "left" : "right";
            ModelPart wing = dragon.getChild(name + "_wing");
            wing.xRot = 0.125F - Mth.cos(beat) * 0.2F;
            wing.yRot = side * 0.25F;
            wing.zRot = side * (Mth.sin(beat) + 0.125F) * 0.6F;
            wing.getChild(name + "_wing_tip").zRot = -side * (Mth.sin(beat + 2) + 0.5F) * 0.6F;
            leg(dragon.getChild(name + "_front_leg"), name + "_front", 1.3F, -0.5F);
            leg(dragon.getChild(name + "_hind_leg"), name + "_hind", 1, 0.5F);
        }
        head.getChild("jaw").xRot = 0.1F + 0.7F * stance.swing();
        // El cuello y la cola son el mismo anillo repetido.
        neck.visible = true;
        chain(pose, buffers, neck, 5, 20, -12, 0, beat, 0.12F, head);
        chain(pose, buffers, neck, 9, 10, 60, Mth.PI, beat, 0.09F, null);
        neck.visible = false;
        UnitModels.layer(pose, buffers, dragon, "enderdragon/dragon");
        UnitModels.layer(pose, buffers, dragon, "enderdragon/dragon_eyes");
        neck.visible = true;
        pose.popPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
    }

    private static void leg(ModelPart leg, String name, float hip, float knee) {
        leg.xRot = hip;
        leg.getChild(name + "_leg_tip").xRot = knee;
        leg.getChild(name + "_leg_tip").getChild(name + "_foot").xRot = 0.75F;
    }

    /** Dibuja anillos enlazados y deja en la punta otra pieza. @param turn hacia donde crece la cadena */
    private static void chain(PoseStack pose, MultiBufferSource buffers, ModelPart ring, int count, float y, float z, float turn, float beat, float wave,
            ModelPart tip) {
        for (int i = 0; i < count; i++) {
            ring.yRot = turn;
            ring.xRot = Mth.cos(i * 0.45F + beat) * wave * (tip == null ? 1 : 1.2F);
            ring.setPos(0, y, z);
            UnitModels.layer(pose, buffers, ring, "enderdragon/dragon");
            y += Mth.sin(ring.xRot) * 10;
            z -= Mth.cos(ring.yRot) * Mth.cos(ring.xRot) * 10;
        }
        if (tip != null) {
            tip.setPos(0, y, z);
        }
    }

    // --- Monstruos ---

    static void silverfish(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        BeastModels.pack(pose, stance, 1, (one, i) -> {
            crawl(silverfish, 7, 2, 0.2F, one);
            for (int layer = 0; layer < 3; layer++) {
                ModelPart under = silverfish.getChild("segment" + new int[] {2, 4, 1}[layer]);
                silverfish.getChild("layer" + layer).yRot = under.yRot;
                silverfish.getChild("layer" + layer).x = under.x;
            }
            pose.pushPose();
            pose.translate(0, 0.6F * one.swing(), 0);
            UnitModels.beginModel(pose, one.yaw(), 1.9F);
            UnitModels.layer(pose, buffers, silverfish, "silverfish");
            pose.popPose();
            pose.popPose();
        });
    }

    static void phantoms(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        BeastModels.pack(pose, stance, 1.5F, (one, i) -> {
            phantom.getAllParts().forEach(ModelPart::resetPose);
            ModelPart body = phantom.getChild("body");
            float flap = Mth.cos(one.time() * 2.6F * (1 + one.walk())) * 0.28F;
            for (String side : new String[] {"left", "right"}) {
                ModelPart wing = body.getChild(side + "_wing_base");
                wing.zRot = side.equals("left") ? flap : -flap;
                wing.getChild(side + "_wing_tip").zRot = wing.zRot;
            }
            float tail = -(0.09F + Mth.cos(one.time() * 5.2F) * 0.09F);
            body.getChild("tail_base").xRot = tail;
            body.getChild("tail_base").getChild("tail_tip").xRot = tail;
            pose.pushPose();
            // Ataca en picado.
            pose.translate(0, 1.5F + (i == 1 ? 0.7F : 0) + 0.15F * Mth.sin(one.time() * 1.3F) - 1.1F * one.swing(), 0);
            UnitModels.beginModel(pose, one.yaw(), 1.05F);
            UnitModels.layer(pose, buffers, phantom, "phantom");
            UnitModels.layer(pose, buffers, phantom, "phantom_eyes");
            pose.popPose();
            pose.popPose();
        });
    }

    static void breezes(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        BeastModels.pack(pose, stance, 1.15F, (one, i) -> gale(pose, buffers, one, 0.95F));
    }

    /** Uno solo, domado: lleva una banda del color del jugador. */
    static void breeze(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        gale(pose, buffers, stance, 1.2F);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        UnitModels.box(pose, buffers, BoardWorld.wool(stance.player()).defaultBlockState(), 0, 1.25F + 0.4F * stance.swing(), 0, 0.5F, 0.16F, 0.5F);
        pose.popPose();
    }

    private static void gale(PoseStack pose, MultiBufferSource buffers, Stance stance, float size) {
        breeze.getAllParts().forEach(ModelPart::resetPose);
        wind.getAllParts().forEach(ModelPart::resetPose);
        float turn = stance.time() * 6;
        ModelPart bottom = wind.getChild("wind_body").getChild("wind_bottom");
        bottom.x = -0.25F * Mth.cos(turn);
        bottom.z = -0.25F * Mth.sin(turn);
        bottom.getChild("wind_mid").x = 0.4F * Mth.sin(turn);
        bottom.getChild("wind_mid").z = 0.8F * Mth.cos(turn);
        bottom.yRot = turn * 0.4F;
        ModelPart body = breeze.getChild("body");
        body.getChild("rods").yRot = turn * (0.5F + stance.strike());
        body.getChild("head").yRot = 0.2F * Mth.sin(stance.time() * 0.8F);
        body.y = 0.8F * Mth.cos(stance.time() * 2) - 5 * stance.swing();
        UnitModels.beginModel(pose, stance.yaw(), size);
        UnitModels.layer(pose, buffers, breeze, "breeze/breeze");
        UnitModels.layer(pose, buffers, wind, "breeze/breeze_wind");
        pose.popPose();
    }

    /** Dos cristales del End que se hinchan antes de reventar. */
    static void crystals(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        ModelPart glass = crystal.getChild("glass");
        ModelPart cube = crystal.getChild("cube");
        for (int i = 0; i < 2; i++) {
            float time = stance.time() + i * 2.1F;
            float swell = 1.7F * (1 + 0.45F * stance.strike() * stance.strike() * (1 + 0.1F * Mth.sin(time * 60)));
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
            pose.translate((1 - 2 * i) * 0.65F, 1.15F + 0.18F * Mth.sin(time * 2.2F) + 0.35F * i, (1 - 2 * i) * 0.35F);
            pose.scale(swell, swell, swell);
            pose.mulPose(Axis.YP.rotationDegrees(time * 60 * (1 + 4 * stance.strike())));
            pose.mulPose(Axis.XP.rotationDegrees(45));
            pose.mulPose(Axis.ZP.rotationDegrees(35));
            for (ModelPart shell : new ModelPart[] {glass, glass, cube}) {
                UnitModels.layer(pose, buffers, shell, "end_crystal/end_crystal");
                pose.scale(0.875F, 0.875F, 0.875F);
                pose.mulPose(Axis.XP.rotationDegrees(60));
                pose.mulPose(Axis.YP.rotationDegrees(time * 60));
            }
            pose.popPose();
        }
    }
}
