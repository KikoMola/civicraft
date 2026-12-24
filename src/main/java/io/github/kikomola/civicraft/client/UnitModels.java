package io.github.kikomola.civicraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.UnitType;
import io.github.kikomola.civicraft.world.BoardWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.animation.definitions.WardenAnimation;
import net.minecraft.client.model.WardenModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/**
 * Dibuja aldeanos y mobs con los modelos y texturas de Minecraft, sin crear entidades. Asi sirven
 * igual en los menus (donde no hay mundo cargado) que repetidos en cada vuelta del tablero.
 */
public final class UnitModels {
    private static final int LIGHT = LightTexture.FULL_BRIGHT;
    private static final ItemStack SWORD = new ItemStack(Items.IRON_SWORD);
    private static final ItemStack PICKAXE = new ItemStack(Items.IRON_PICKAXE);
    private static final ItemStack SNOWBALL = new ItemStack(Items.SNOWBALL);

    private static final ItemStack FIREBALL = new ItemStack(Items.FIRE_CHARGE);
    /** Lo que duran las animaciones originales del warden. La de salir de la tierra va el doble de rapida. */
    static final long SONIC_BOOM_MILLIS = 3000;
    static final long EMERGE_MILLIS = 3340;
    private static final float GHAST_SIZE = 1.8F;
    private static final Vector3f KEYFRAME = new Vector3f();

    /** Capa que se superpone a lo que se esta dibujando: el rojo de los golpes. */
    private static int overlay = OverlayTexture.NO_OVERLAY;

    private static ModelPart villager;
    private static ModelPart camel;
    private static ModelPart snowGolem;
    private static ModelPart ironGolem;
    private static ModelPart ghast;
    private static ModelPart pig;
    private static ModelPart cod;
    private static WardenModel<Warden> warden;

    private UnitModels() {
    }

    /** Se llama en cada recarga de recursos. */
    static void bake(EntityModelSet models) {
        villager = models.bakeLayer(ModelLayers.VILLAGER);
        camel = models.bakeLayer(ModelLayers.CAMEL);
        snowGolem = models.bakeLayer(ModelLayers.SNOW_GOLEM);
        ironGolem = models.bakeLayer(ModelLayers.IRON_GOLEM);
        ghast = models.bakeLayer(ModelLayers.GHAST);
        pig = models.bakeLayer(ModelLayers.PIG);
        cod = models.bakeLayer(ModelLayers.COD);
        warden = new WardenModel<>(models.bakeLayer(ModelLayers.WARDEN));
        camel.getChild("body").getChild("head").getChild("reins").visible = false;
    }

    /**
     * Postura de una unidad.
     *
     * @param time   segundos, para la animacion de reposo
     * @param walk   intensidad del paso, de 0 (quieta) a 1
     * @param strike avance del gesto de ataque, de 0 (ninguno) a 1
     * @param hurt   si acaba de recibir un golpe: se tine de rojo
     * @param player jugador al que pertenece
     * @param emerge milisegundos que lleva saliendo de la tierra, o -1
     */
    public record Stance(float yaw, float time, float walk, float strike, boolean hurt, int player, long emerge) {
        public static Stance idle(float yaw, float time, int player) {
            return new Stance(yaw, time, 0, 0, false, player, -1);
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
            case BUILDER -> armed(pose, buffers, faction, "mason", PICKAXE, yaw, time, walk, 0);
            case CAMEL_SCOUT -> camelRider(pose, buffers, faction, yaw, time, walk);
            case SNOW_GOLEM -> golem(pose, buffers, yaw, time, walk, stance.swing());
            case MILITIA -> armed(pose, buffers, faction, "weaponsmith", SWORD, yaw, time, walk, stance.swing());
            case IRON_GOLEM -> ironGolem(pose, buffers, yaw, time, walk, stance.swing());
            case WARDEN -> warden(pose, buffers, stance);
            case GHAST -> ghastRider(pose, buffers, faction, stance);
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

    /** Aldeano con un oficio y su herramienta en la mano. */
    private static void armed(PoseStack pose, MultiBufferSource buffers, Faction faction, String profession, ItemStack tool,
            float yaw, float time, float walk, float swing) {
        villager(pose, buffers, faction, profession, yaw, time, walk);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(0.12F, 1.15F, 0.5F);
        pose.mulPose(Axis.XP.rotationDegrees(80 * swing)); // cae hacia delante
        pose.scale(0.95F, 0.95F, 0.95F);
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().renderStatic(tool, ItemDisplayContext.FIXED, LIGHT, OverlayTexture.NO_OVERLAY, pose, buffers,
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

    private static void warden(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        ModelPart root = warden.root();
        root.getAllParts().forEach(ModelPart::resetPose);
        float time = stance.time;
        ModelPart body = root.getChild("bone").getChild("body");
        ModelPart head = body.getChild("head");
        if (stance.emerge >= 0) {
            KeyframeAnimations.animate(warden, WardenAnimation.WARDEN_EMERGE, stance.emerge * 2, 1, KEYFRAME);
        } else if (stance.strike > 0) {
            KeyframeAnimations.animate(warden, WardenAnimation.WARDEN_SONIC_BOOM, (long) (stance.strike * SONIC_BOOM_MILLIS), 1, KEYFRAME);
        } else {
            head.xRot = 0.06F * Mth.cos(time * 2);
            head.zRot = 0.06F * Mth.sin(time * 2);
            body.zRot = 0.025F * Mth.sin(time * 2);
            body.xRot = 0.025F * Mth.cos(time * 2);
            swingLegs(root.getChild("bone").getChild("right_leg"), root.getChild("bone").getChild("left_leg"), time * 0.6F, stance.walk);
            swingLegs(body.getChild("left_arm"), body.getChild("right_arm"), time * 0.6F, stance.walk);
        }
        float flick = 0.4F * Mth.sin(time * 3);
        head.getChild("left_tendril").xRot = flick;
        head.getChild("right_tendril").xRot = -flick;
        beginModel(pose, stance.yaw, 0.85F);
        layer(pose, buffers, root, "warden/warden");
        layer(pose, buffers, root, "warden/warden_bioluminescent_layer");
        // El corazon late: cada vez mas rapido mientras carga el estampido.
        float beat = Math.max(0, Mth.sin(time * (stance.strike > 0 ? 20 : 5)));
        ResourceLocation heart = ResourceLocation.withDefaultNamespace("textures/entity/warden/warden_heart.png");
        root.render(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(heart)), LIGHT, overlay,
                FastColor.ARGB32.color((int) (255 * beat), 0xFFFFFF));
        pose.popPose();
    }

    /** Ghast con arnes del color del jugador y un aldeano encima. Flota con los tentaculos cerca del suelo. */
    private static void ghastRider(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance) {
        ghast.getAllParts().forEach(ModelPart::resetPose);
        for (int i = 0; i < 9; i++) {
            ghast.getChild("tentacle" + i).xRot = 0.2F * Mth.sin(stance.time * 6 * (0.5F + stance.walk) + i) + 0.4F * stance.walk;
        }
        pose.pushPose();
        pose.translate(0, 1.6F + 0.12F * Mth.sin(stance.time * 1.5F), 0);
        beginModel(pose, stance.yaw, GHAST_SIZE);
        boolean charging = stance.strike > 0.2F && stance.strike < 0.8F;
        layer(pose, buffers, ghast, charging ? "ghast/ghast_shooting" : "ghast/ghast");
        pose.popPose();

        // El cuerpo es un cubo de un bloque con el centro a 0,4 del origen del modelo.
        pose.translate(0, 0.4F * GHAST_SIZE, 0);
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw));
        BlockState cloth = BoardWorld.wool(stance.player).defaultBlockState();
        box(pose, buffers, cloth, 0, 0, 0, GHAST_SIZE * 1.04F, GHAST_SIZE * 1.04F, GHAST_SIZE * 0.22F);
        box(pose, buffers, cloth, 0, GHAST_SIZE / 2, 0, GHAST_SIZE * 0.7F, 0.12F, GHAST_SIZE * 0.7F);
        pose.translate(0, GHAST_SIZE / 2 - 0.2F, 0);
        pose.scale(0.8F, 0.8F, 0.8F);
        villager(pose, buffers, faction, null, 0, stance.time, 0);
        pose.popPose();
    }

    /** Bloque estirado, centrado en un punto. */
    private static void box(PoseStack pose, MultiBufferSource buffers, BlockState state, float x, float y, float z,
            float width, float height, float depth) {
        pose.pushPose();
        pose.translate(x - width / 2, y - height / 2, z - depth / 2);
        pose.scale(width, height, depth);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, LIGHT, overlay);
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

    static void pig(PoseStack pose, MultiBufferSource buffers, float yaw, float time, float walk) {
        pig.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = pig.getChild("head");
        head.yRot = Mth.sin(time * 0.9F) * 0.3F * (1 - walk);
        head.xRot = (1 - walk) * Math.max(0, Mth.sin(time * 0.6F)) * 0.6F; // hoza cuando se para
        swingLegs(pig.getChild("right_hind_leg"), pig.getChild("left_hind_leg"), time, walk);
        swingLegs(pig.getChild("left_front_leg"), pig.getChild("right_front_leg"), time, walk);
        beginModel(pose, yaw, 1);
        layer(pose, buffers, pig, "pig/pig");
        pose.popPose();
    }

    /** @param pitch grados que apunta hacia arriba */
    static void fish(PoseStack pose, MultiBufferSource buffers, float yaw, float pitch, float time) {
        cod.getAllParts().forEach(ModelPart::resetPose);
        cod.getChild("tail_fin").yRot = -0.6F * Mth.sin(time * 14);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-pitch));
        beginModel(pose, 0, 1);
        layer(pose, buffers, cod, "fish/cod");
        pose.popPose();
    }

    /** Lo que lanza una unidad a distancia, centrado en el origen y de cara a +Z. */
    static void projectile(PoseStack pose, MultiBufferSource buffers, UnitType type) {
        pose.scale(8, 8, 8);
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().renderStatic(type == UnitType.GHAST ? FIREBALL : SNOWBALL, ItemDisplayContext.GROUND, LIGHT, OverlayTexture.NO_OVERLAY, pose,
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
