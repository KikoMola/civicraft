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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Los saqueadores: su gente y sus tropas. */
final class IllagerModels {
    private static final ItemStack CROSSBOW = new ItemStack(Items.CROSSBOW);
    private static final ItemStack AXE = new ItemStack(Items.IRON_AXE);
    private static final float RAVAGER_SIZE = 0.95F;
    private static final float RAVAGER_BACK = 2.02F * RAVAGER_SIZE;

    /** Cuanto levanta los brazos a los lados quien se esta dibujando, de 0 a 1. */
    private static float casting;
    private static ModelPart illager;
    private static ModelPart ravager;
    private static ModelPart fangs;

    private IllagerModels() {
    }

    static void bake(EntityModelSet models) {
        illager = models.bakeLayer(ModelLayers.PILLAGER);
        ravager = models.bakeLayer(ModelLayers.RAVAGER);
        fangs = models.bakeLayer(ModelLayers.EVOKER_FANGS);
    }

    /** Alguien del pueblo, con los brazos cruzados. @param profession oficio de aldeano al que equivale, o {@code null} */
    static void figure(PoseStack pose, MultiBufferSource buffers, String profession, float yaw, float time, float walk) {
        String clothes = switch (profession == null ? "" : profession) {
            case "weaponsmith" -> "illusioner";
            case "cleric", "leader" -> "evoker";
            case "mason" -> "vindicator";
            default -> "pillager";
        };
        illager(pose, buffers, clothes, yaw, time, walk, !clothes.equals("pillager"), 0); // los ballesteros no tienen dibujados los brazos cruzados
    }

    /** @param raised cuanto levanta los dos brazos, de 0 a 1, si no los lleva cruzados */
    private static void illager(PoseStack pose, MultiBufferSource buffers, String clothes, float yaw, float time, float walk,
            boolean crossed, float raised) {
        illager.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = illager.getChild("head");
        head.getChild("hat").visible = clothes.equals("illusioner");
        head.yRot = Mth.sin(time * 0.7F) * 0.18F * (1 - walk);
        head.xRot = Mth.sin(time * 1.1F) * 0.04F;
        illager.getChild("arms").visible = crossed;
        ModelPart right = illager.getChild("right_arm");
        ModelPart left = illager.getChild("left_arm");
        right.visible = !crossed;
        left.visible = !crossed;
        right.xRot = -Mth.HALF_PI * raised;
        left.xRot = -Mth.HALF_PI * raised;
        right.yRot = -0.3F * raised;
        left.yRot = 0.55F * raised;
        right.zRot = 2.35F * casting;
        left.zRot = -2.35F * casting;
        UnitModels.swingLegs(illager.getChild("right_leg"), illager.getChild("left_leg"), time, walk);
        UnitModels.beginModel(pose, yaw, 0.9375F);
        UnitModels.layer(pose, buffers, illager, "illager/" + clothes);
        pose.popPose();
    }

    /** Brazos cruzados hasta que empieza a invocar: entonces los levanta. */
    static void evoker(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        casting = stance.strike() > 0 ? Math.min(1, stance.strike() * 5) : 0;
        illager(pose, buffers, "evoker", stance.yaw(), stance.time(), stance.walk(), casting == 0, 0);
        casting = 0;
        scarf(pose, buffers, stance);
    }

    /** Dos mandibulas que salen del suelo y se cierran. @param progress de 0 a 1 */
    static void fangs(PoseStack pose, MultiBufferSource buffers, float yaw, float progress) {
        fangs.getAllParts().forEach(ModelPart::resetPose);
        float gape = 1 - (float) Math.pow(Math.min(1, progress * 2), 3);
        float height = (progress + Mth.sin(progress * 2.7F)) * 7.2F;
        fangs.getChild("upper_jaw").zRot = Mth.PI - gape * 0.35F * Mth.PI;
        fangs.getChild("lower_jaw").zRot = Mth.PI + gape * 0.35F * Mth.PI;
        for (String part : new String[] {"base", "upper_jaw", "lower_jaw"}) {
            fangs.getChild(part).y = 24 - height;
        }
        UnitModels.beginModel(pose, yaw + 90, 1.3F * Math.min(1, (1 - progress) * 8));
        UnitModels.layer(pose, buffers, fangs, "illager/evoker_fangs");
        pose.popPose();
    }

    private static void scarf(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        UnitModels.box(pose, buffers, BoardWorld.wool(stance.player()).defaultBlockState(), 0, 1.36F, 0, 0.54F, 0.16F, 0.42F); // panuelo al cuello
        pose.popPose();
    }

    /** Tres ballesteros. El de delante lleva el estandarte del jugador. */
    static void patrol(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        BeastModels.pack(pose, stance, 0.95F, (one, i) -> {
            crossbowman(pose, buffers, one);
            if (i == 1) {
                banner(pose, buffers, one);
            }
        });
    }

    private static void crossbowman(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        illager(pose, buffers, "pillager", stance.yaw(), stance.time(), stance.walk(), false, 1);
        // La ballesta, apoyada en las dos manos: da un respingo al disparar.
        float kick = Math.max(0, stance.strike() - 0.7F);
        held(pose, buffers, stance, CROSSBOW, -0.12F, 1.36F, 0.72F - kick, 90, 45);
    }

    /** Un palo a la espalda con la tela del jugador. */
    private static void banner(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        BlockState cloth = BoardWorld.wool(stance.player()).defaultBlockState();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        UnitModels.box(pose, buffers, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState(), 0, 2.1F, -0.35F, 0.09F, 1.9F, 0.09F);
        UnitModels.box(pose, buffers, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState(), 0, 3, -0.35F, 0.8F, 0.08F, 0.08F);
        UnitModels.box(pose, buffers, cloth, 0, 2.5F, -0.3F, 0.7F, 0.95F, 0.05F);
        pose.popPose();
    }

    /** Con el hacha en alto, como cuando ve a un aldeano. */
    static void vindicator(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        float swing = stance.swing();
        boolean charging = stance.walk() > 0 || stance.strike() > 0;
        illager(pose, buffers, "vindicator", stance.yaw(), stance.time(), stance.walk(), !charging, 1.1F - 0.5F * swing);
        if (charging) {
            held(pose, buffers, stance, AXE, -0.35F, 1.75F - 0.6F * swing, 0.7F, 90, 45 - 90 * swing);
        } else {
            held(pose, buffers, stance, AXE, 0.1F, 1.12F, 0.45F, 0, 0);
        }
        scarf(pose, buffers, stance);
    }

    static void ravager(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        ravager.getAllParts().forEach(ModelPart::resetPose);
        float time = stance.time();
        float swing = stance.swing();
        ModelPart neck = ravager.getChild("neck");
        neck.xRot += 0.04F * Mth.sin(time * 1.2F) + 0.5F * swing;
        neck.z -= 5 * swing;
        ModelPart head = neck.getChild("head");
        head.yRot = 0.15F * Mth.sin(time * 0.7F) * (1 - stance.walk());
        head.getChild("mouth").xRot = 0.1F + 0.5F * (stance.strike() > 0 ? 1 - swing : Math.max(0, Mth.sin(time * 0.6F) - 0.8F) * 3);
        BeastModels.trot(ravager, time * 0.8F, stance.walk());
        UnitModels.beginModel(pose, stance.yaw(), RAVAGER_SIZE);
        UnitModels.layer(pose, buffers, ravager, "illager/ravager");
        pose.popPose();
        BlockState cloth = BoardWorld.wool(stance.player()).defaultBlockState();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        UnitModels.box(pose, buffers, cloth, 0, 1.72F * RAVAGER_SIZE, -0.55F * RAVAGER_SIZE, 0.95F * RAVAGER_SIZE, 0.5F * RAVAGER_SIZE, 0.7F * RAVAGER_SIZE);
        pose.popPose();
    }

    /** Un devastador con un ballestero encima. */
    static void siegeBeast(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        ravager(pose, buffers, new Stance(stance.yaw(), stance.time(), stance.walk(), 0, stance.hurt(), stance.player(), -1, null));
        MountModels.mounted(pose, stance, RAVAGER_BACK, -0.1F, 0.9F, up -> crossbowman(pose, buffers, up));
    }

    /** Un arma en las manos. */
    static void held(PoseStack pose, MultiBufferSource buffers, Stance stance, ItemStack item, float x, float y, float z,
            float pitch, float roll) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        pose.translate(x, y, z);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.ZP.rotationDegrees(roll));
        pose.scale(0.95F, 0.95F, 0.95F);
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().renderStatic(item, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers,
                mc.level, 0);
        pose.popPose();
    }
}
