package io.github.kikomola.civicraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.UnitType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * Dibuja aldeanos y mobs con los modelos y texturas de Minecraft, sin crear entidades. Asi sirven
 * igual en los menus (donde no hay mundo cargado) que repetidos en cada vuelta del tablero.
 */
public final class UnitModels {
    private static final int LIGHT = LightTexture.FULL_BRIGHT;
    private static final ItemStack SWORD = new ItemStack(Items.IRON_SWORD);
    private static final ItemStack SNOWBALL = new ItemStack(Items.SNOWBALL);

    /** Capa que se superpone a lo que se esta dibujando: el rojo de los golpes. */
    private static int overlay = OverlayTexture.NO_OVERLAY;

    private static ModelPart villager;
    private static ModelPart camel;
    private static ModelPart snowGolem;
    private static ModelPart ironGolem;

    private UnitModels() {
    }

    /** Se llama en cada recarga de recursos. */
    static void bake(EntityModelSet models) {
        villager = models.bakeLayer(ModelLayers.VILLAGER);
        camel = models.bakeLayer(ModelLayers.CAMEL);
        snowGolem = models.bakeLayer(ModelLayers.SNOW_GOLEM);
        ironGolem = models.bakeLayer(ModelLayers.IRON_GOLEM);
        camel.getChild("body").getChild("head").getChild("reins").visible = false;
    }

    /**
     * Postura de una unidad.
     *
     * @param time   segundos, para la animacion de reposo
     * @param walk   intensidad del paso, de 0 (quieta) a 1
     * @param strike avance del gesto de ataque, de 0 (ninguno) a 1
     * @param hurt   si acaba de recibir un golpe: se tine de rojo
     */
    public record Stance(float yaw, float time, float walk, float strike, boolean hurt) {
        public static Stance idle(float yaw, float time) {
            return new Stance(yaw, time, 0, 0, false);
        }

        /** El gesto como golpe: sube hasta 1 a mitad y vuelve a 0. */
        private float swing() {
            return Mth.sin(strike * Mth.PI);
        }
    }

    /** Dibuja una unidad con los pies en el origen, Y hacia arriba y mirando hacia +Z. */
    public static void unit(PoseStack pose, MultiBufferSource buffers, UnitType type, Faction faction, Stance stance) {
        float yaw = stance.yaw;
        float time = stance.time;
        float walk = stance.walk;
        overlay = OverlayTexture.pack(0, stance.hurt);
        switch (type) {
            case SETTLER -> villager(pose, buffers, faction, null, yaw, time, walk);
            case CAMEL_SCOUT -> camelRider(pose, buffers, faction, yaw, time, walk);
            case SNOW_GOLEM -> golem(pose, buffers, yaw, time, walk, stance.swing());
            case MILITIA -> militia(pose, buffers, faction, yaw, time, walk, stance.swing());
            case IRON_GOLEM -> ironGolem(pose, buffers, yaw, time, walk, stance.swing());
        }
        overlay = OverlayTexture.NO_OVERLAY;
    }

    /** El lider de la faccion: aldeano con oficio e insignia de maestro. */
    public static void leader(PoseStack pose, MultiBufferSource buffers, Faction faction, float yaw, float time) {
        villager(pose, buffers, faction, switch (faction) {
            case SIROCCO -> "cartographer";
            case BLIZZARD -> "weaponsmith";
        }, yaw, time, 0);
    }

    private static String villagerType(Faction faction) {
        return switch (faction) {
            case SIROCCO -> "desert";
            case BLIZZARD -> "snow";
        };
    }

    private static void villager(PoseStack pose, MultiBufferSource buffers, Faction faction, String profession,
            float yaw, float time, float walk) {
        villager.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = villager.getChild("head");
        head.yRot = Mth.sin(time * 0.7F) * 0.18F * (1 - walk);
        head.xRot = Mth.sin(time * 1.1F) * 0.04F;
        swingLegs(villager.getChild("right_leg"), villager.getChild("left_leg"), time, walk);

        beginModel(pose, yaw, 0.9375F);
        layer(pose, buffers, villager, "villager/villager");
        layer(pose, buffers, villager, "villager/type/" + villagerType(faction));
        if (profession != null) {
            layer(pose, buffers, villager, "villager/profession/" + profession);
            layer(pose, buffers, villager, "villager/profession_level/diamond");
        }
        pose.popPose();
    }

    private static void camelRider(PoseStack pose, MultiBufferSource buffers, Faction faction, float yaw, float time,
            float walk) {
        camel.getAllParts().forEach(ModelPart::resetPose);
        ModelPart body = camel.getChild("body");
        body.getChild("head").yRot = Mth.sin(time * 0.5F) * 0.12F;
        body.getChild("tail").zRot = Mth.sin(time * 2) * 0.12F;
        // Los camellos andan a paso de ambladura: las dos patas de un lado a la vez.
        swingLegs(camel.getChild("right_front_leg"), camel.getChild("left_front_leg"), time, walk);
        swingLegs(camel.getChild("right_hind_leg"), camel.getChild("left_hind_leg"), time, walk);
        beginModel(pose, yaw, 1);
        layer(pose, buffers, camel, "camel/camel");
        pose.popPose();

        pose.pushPose();
        pose.translate(0, 1.55F + Math.abs(Mth.sin(time * 6)) * 0.06F * walk, 0);
        villager(pose, buffers, faction, null, yaw, time, 0);
        pose.popPose();
    }

    /** Aldeano con oficio de armero y una espada en la mano. */
    private static void militia(PoseStack pose, MultiBufferSource buffers, Faction faction, float yaw, float time,
            float walk, float swing) {
        villager(pose, buffers, faction, "weaponsmith", yaw, time, walk);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(0.12F, 1.15F, 0.5F);
        pose.mulPose(Axis.XP.rotationDegrees(80 * swing)); // la espada cae hacia delante
        pose.scale(0.95F, 0.95F, 0.95F);
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().renderStatic(SWORD, ItemDisplayContext.FIXED, LIGHT, OverlayTexture.NO_OVERLAY, pose, buffers,
                mc.level, 0);
        pose.popPose();
    }

    private static void ironGolem(PoseStack pose, MultiBufferSource buffers, float yaw, float time, float walk,
            float swing) {
        ironGolem.getAllParts().forEach(ModelPart::resetPose);
        ironGolem.getChild("head").yRot = Mth.sin(time * 0.6F) * 0.2F * (1 - walk);
        swingLegs(ironGolem.getChild("right_leg"), ironGolem.getChild("left_leg"), time * 0.7F, walk);
        swingLegs(ironGolem.getChild("left_arm"), ironGolem.getChild("right_arm"), time * 0.7F, walk);
        // Su golpe de siempre: los dos brazos arriba.
        ironGolem.getChild("right_arm").xRot -= 2 * swing;
        ironGolem.getChild("left_arm").xRot -= 2 * swing;
        beginModel(pose, yaw, 0.85F);
        layer(pose, buffers, ironGolem, "iron_golem/iron_golem");
        pose.popPose();
    }

    private static void golem(PoseStack pose, MultiBufferSource buffers, float yaw, float time, float walk,
            float swing) {
        snowGolem.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = snowGolem.getChild("head");
        head.yRot = Mth.sin(time * 0.8F) * 0.25F * (1 - walk);
        head.xRot = -0.5F * swing;
        snowGolem.getChild("left_arm").zRot += Mth.sin(time * 3) * 0.08F;
        snowGolem.getChild("right_arm").zRot -= Mth.sin(time * 3) * 0.08F;

        pose.pushPose();
        pose.translate(0, Math.abs(Mth.sin(time * 8)) * 0.15F * walk, 0);
        beginModel(pose, yaw, 1);
        layer(pose, buffers, snowGolem, "snow_golem");
        head.translateAndRotate(pose);
        pose.translate(0, -0.34375F, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(0.625F, -0.625F, -0.625F);
        pose.translate(-0.5F, -0.5F, -0.5F);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.CARVED_PUMPKIN.defaultBlockState(), pose,
                buffers, LIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        pose.popPose();
    }

    /** Lo que lanza una unidad a distancia, centrado en el origen y de cara a +Z. */
    static void projectile(PoseStack pose, MultiBufferSource buffers, UnitType type) {
        pose.scale(8, 8, 8);
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().renderStatic(SNOWBALL, ItemDisplayContext.GROUND, LIGHT, OverlayTexture.NO_OVERLAY, pose,
                buffers, mc.level, 0);
    }

    private static void swingLegs(ModelPart right, ModelPart left, float time, float walk) {
        float swing = Mth.sin(time * 9) * 0.6F * walk;
        right.xRot = swing;
        left.xRot = -swing;
    }

    /** Pasa de espacio de mundo a espacio de modelo de entidad (Y invertida, 16 unidades por bloque). */
    private static void beginModel(PoseStack pose, float yaw, float scale) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 + yaw));
        pose.scale(-scale, -scale, scale);
        pose.translate(0, -1.501F, 0);
    }

    private static void layer(PoseStack pose, MultiBufferSource buffers, ModelPart model, String texture) {
        ResourceLocation location = ResourceLocation.withDefaultNamespace("textures/entity/" + texture + ".png");
        model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(location)), LIGHT, overlay);
    }
}
