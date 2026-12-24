package io.github.kikomola.civicraft.client;

import com.mojang.blaze3d.vertex.PoseStack;

import io.github.kikomola.civicraft.core.Resource;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;

/** El ganado que pasta en el tablero. */
final class LivestockModels {
    private static ModelPart pig;
    private static ModelPart cow;
    private static ModelPart sheep;
    private static ModelPart wool;
    private static ModelPart chicken;

    private LivestockModels() {
    }

    static void bake(EntityModelSet models) {
        pig = models.bakeLayer(ModelLayers.PIG);
        cow = models.bakeLayer(ModelLayers.COW);
        sheep = models.bakeLayer(ModelLayers.SHEEP);
        wool = models.bakeLayer(ModelLayers.SHEEP_FUR);
        chicken = models.bakeLayer(ModelLayers.CHICKEN);
    }

    /** @param resource un recurso de ganado */
    static void animal(PoseStack pose, MultiBufferSource buffers, Resource resource, float yaw, float time, float walk) {
        switch (resource) {
            case PIGS -> {
                if (Guise.isNether()) {
                    PiglinModels.boar(pose, buffers, yaw, time, walk, 0, 0.62F);
                } else {
                    grazer(pose, buffers, pig, "pig/pig", 1, 0, yaw, time, walk);
                }
            }
            case COWS -> grazer(pose, buffers, cow, "cow/cow", 0.9F, 5, yaw, time, walk);
            case SHEEP -> {
                grazer(pose, buffers, sheep, "sheep/sheep", 0.95F, 6, yaw, time, walk);
                grazer(pose, buffers, wool, "sheep/sheep_fur", 0.95F, 6, yaw, time, walk);
            }
            case CHICKENS -> chicken(pose, buffers, yaw, time, walk);
            default -> throw new IllegalArgumentException("No es ganado: " + resource);
        }
    }

    /**
     * Un animal de cuatro patas que agacha la cabeza a comer cuando se para.
     *
     * @param reach pixeles que baja la cabeza para llegar al suelo
     */
    private static void grazer(PoseStack pose, MultiBufferSource buffers, ModelPart model, String texture, float size, float reach,
            float yaw, float time, float walk) {
        model.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = model.getChild("head");
        float bite = (1 - walk) * Mth.clamp(Mth.sin(time * 0.6F) * 2, 0, 1);
        head.yRot = Mth.sin(time * 0.9F) * 0.3F * (1 - walk);
        head.xRot = bite * (0.6F + 0.1F * Mth.sin(time * 8));
        head.y += bite * reach;
        BeastModels.trot(model, time, walk);
        UnitModels.beginModel(pose, yaw, size);
        UnitModels.layer(pose, buffers, model, texture);
        pose.popPose();
    }

    private static void chicken(PoseStack pose, MultiBufferSource buffers, float yaw, float time, float walk) {
        chicken.getAllParts().forEach(ModelPart::resetPose);
        // Picotea a golpes cuando se para.
        float peck = (1 - walk) * Mth.clamp(Mth.sin(time * 1.1F) * 3, 0, 1) * (0.8F + 0.3F * Mth.sin(time * 14));
        for (String part : new String[] {"head", "beak", "red_thing"}) {
            chicken.getChild(part).xRot = peck;
        }
        UnitModels.swingLegs(chicken.getChild("right_leg"), chicken.getChild("left_leg"), time * 1.6F, walk);
        float flutter = 0.12F + 0.12F * Mth.sin(time * 12) * walk;
        chicken.getChild("right_wing").zRot = flutter;
        chicken.getChild("left_wing").zRot = -flutter;
        UnitModels.beginModel(pose, yaw, 1.15F);
        UnitModels.layer(pose, buffers, chicken, "chicken");
        pose.popPose();
    }
}
