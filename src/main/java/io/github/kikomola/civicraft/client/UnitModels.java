package io.github.kikomola.civicraft.client;

import java.util.EnumMap;
import java.util.Map;

import javax.annotation.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.Unit;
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
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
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
    private static final ItemStack GOLDEN_SWORD = new ItemStack(Items.GOLDEN_SWORD);
    private static final ItemStack GOLDEN_PICKAXE = new ItemStack(Items.GOLDEN_PICKAXE);
    private static final ItemStack BOOK = new ItemStack(Items.ENCHANTED_BOOK);
    private static final ItemStack SNOWBALL = new ItemStack(Items.SNOWBALL);
    private static final ItemStack ARROW = new ItemStack(Items.ARROW);
    private static final ItemStack POTION = PotionContents.createItemStack(Items.SPLASH_POTION, Potions.POISON);
    private static final ItemStack WIND_CHARGE = new ItemStack(Items.WIND_CHARGE);
    private static final ItemStack BULLET = new ItemStack(Items.POPPED_CHORUS_FRUIT);
    private static final ItemStack SKULL = new ItemStack(Items.WITHER_SKELETON_SKULL);
    private static final ItemStack FIREBALL = new ItemStack(Items.FIRE_CHARGE);
    /** Hacia donde apunta la flecha en su dibujo. */
    private static final float ARROW_ANGLE = -0.75F * Mth.PI;
    /** Lo que duran las animaciones originales del warden. La de salir de la tierra va el doble de rapida. */
    static final long SONIC_BOOM_MILLIS = 3000;
    static final long EMERGE_MILLIS = 3340;
    private static final float GHAST_SIZE = 1.8F;
    private static final float GUARDIAN_SIZE = 1.25F;
    private static final float ELDER_SIZE = 2;
    private static final float DOLPHIN_SIZE = 2;
    private static final float BOAT_SIZE = 1.5F;
    private static final ResourceLocation BEAM = ResourceLocation.withDefaultNamespace("textures/entity/guardian_beam.png");
    private static final Vector3f KEYFRAME = new Vector3f();

    /** Altura a la que va montado quien va en camello. */
    static final float CAMEL_BACK = 1.55F;
    /** Tamano de cada una de las dos mitades de una manada. */
    private static final float HERD_SIZE = 0.82F;

    /** Capa que se superpone a lo que se esta dibujando: el rojo de los golpes. */
    private static int overlay = OverlayTexture.NO_OVERLAY;

    /** Lo que lleva puesto cada nivel de armadura. */
    private static final BlockState[] PLATES = {null, Blocks.IRON_BLOCK.defaultBlockState(), Blocks.DIAMOND_BLOCK.defaultBlockState(),
            Blocks.NETHERITE_BLOCK.defaultBlockState()};
    /** La armadura de quien se esta dibujando, o {@code null}. */
    @Nullable
    private static BlockState plate;

    private static ModelPart witch;
    private static ModelPart villager;
    private static ModelPart camel;
    private static ModelPart snowGolem;
    private static ModelPart ironGolem;
    private static ModelPart ghast;
    private static ModelPart cod;
    private static ModelPart guardian;
    private static ModelPart dolphin;
    private static ModelPart spit;
    private static final Map<Faction, ModelPart> BOATS = new EnumMap<>(Faction.class);
    private static WardenModel<Warden> warden;

    private UnitModels() {
    }

    /** Se llama en cada recarga de recursos. */
    static void bake(EntityModelSet models) {
        villager = models.bakeLayer(ModelLayers.VILLAGER);
        witch = models.bakeLayer(ModelLayers.WITCH);
        camel = models.bakeLayer(ModelLayers.CAMEL);
        snowGolem = models.bakeLayer(ModelLayers.SNOW_GOLEM);
        ironGolem = models.bakeLayer(ModelLayers.IRON_GOLEM);
        ghast = models.bakeLayer(ModelLayers.GHAST);
        cod = models.bakeLayer(ModelLayers.COD);
        guardian = models.bakeLayer(ModelLayers.GUARDIAN);
        dolphin = models.bakeLayer(ModelLayers.DOLPHIN);
        spit = models.bakeLayer(ModelLayers.LLAMA_SPIT);
        for (Faction faction : Faction.PLAYABLE) {
            ModelPart boat = models.bakeLayer(ModelLayers.createChestBoatModelName(Look.of(faction).boat()));
            boat.getChild("water_patch").visible = false; // solo sirve para tapar el agua de dentro
            BOATS.put(faction, boat);
        }
        BeastModels.bake(models);
        FlyerModels.bake(models);
        IllagerModels.bake(models);
        LivestockModels.bake(models);
        MonsterModels.bake(models);
        NetherModels.bake(models);
        EndModels.bake(models);
        WitherModel.bake(models);
        PiglinModels.bake(models);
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
     * @param cargo  unidad que lleva a bordo, o {@code null}
     */
    public record Stance(float yaw, float time, float walk, float strike, boolean hurt, int player, long emerge,
            @Nullable UnitType cargo) {
        public static Stance idle(float yaw, float time, int player, @Nullable UnitType cargo) {
            return new Stance(yaw, time, 0, 0, false, player, -1, cargo);
        }

        /** La misma postura, pero la de una barca con alguien a bordo. */
        Stance aboard(UnitType passenger) {
            return new Stance(yaw, time, walk, strike, hurt, player, emerge, passenger);
        }

        /** La misma postura mirando a otro lado. */
        Stance facing(float yaw) {
            return new Stance(yaw, time, walk, strike, hurt, player, emerge, cargo);
        }

        /** La misma postura en otro momento de la animacion de reposo. */
        Stance later(float seconds) {
            return new Stance(yaw, time + seconds, walk, strike, hurt, player, emerge, cargo);
        }

        /** El gesto como golpe: sube hasta 1 a mitad y vuelve a 0. */
        float swing() {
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
            case CLERIC -> armed(pose, buffers, faction, "cleric", BOOK, yaw, time, walk, 0);
            case MERCHANT -> merchant(pose, buffers, faction, stance);
            case CAMEL_SCOUT -> camelRider(pose, buffers, faction, yaw, time, walk);
            case SNOW_GOLEM -> golem(pose, buffers, yaw, time, walk, stance.swing());
            case MILITIA -> soldier(pose, buffers, faction, stance);
            case CAT -> BeastModels.cats(pose, buffers, stance);
            case GOAT -> BeastModels.goat(pose, buffers, stance);
            case SNIFFER -> BeastModels.sniffer(pose, buffers, faction, stance);
            case POLAR_BEAR -> BeastModels.polarBear(pose, buffers, faction, stance);
            case IRON_GOLEM -> ironGolem(pose, buffers, yaw, time, walk, stance.swing());
            case WARDEN -> warden(pose, buffers, stance);
            case GHAST -> {
                if (faction == Faction.ENDERMEN) {
                    EndModels.dragonRider(pose, buffers, stance);
                } else {
                    ghastRider(pose, buffers, faction, stance);
                }
            }
            case DRAGON -> EndModels.dragon(pose, buffers, stance);
            case WITHER -> WitherModel.draw(pose, buffers, stance);
            case BOAT -> {
                if (Guise.isNether()) {
                    NetherModels.ferry(pose, buffers, faction, stance, () -> passenger(pose, buffers, faction, stance));
                } else {
                    boat(pose, buffers, faction, stance);
                }
            }
            case GUARDIAN -> guardianRider(pose, buffers, faction, stance, GUARDIAN_SIZE, "guardian");
            case ELDER_GUARDIAN -> guardianRider(pose, buffers, faction, stance, ELDER_SIZE, "guardian_elder");
            case HORSE_RIDER -> BeastModels.horseRider(pose, buffers, faction, stance);
            case BEES -> FlyerModels.bees(pose, buffers, stance);
            case COWS -> BeastModels.cows(pose, buffers, stance);
            case PARROT -> FlyerModels.parrot(pose, buffers, stance);
            case LLAMA -> BeastModels.llama(pose, buffers, stance);
            case ARMADILLO -> BeastModels.armadillo(pose, buffers, stance);
            case FOX -> BeastModels.fox(pose, buffers, stance);
            case WOLVES -> BeastModels.wolves(pose, buffers, stance);
            case PANDA -> BeastModels.panda(pose, buffers, stance);
            case ALLAY -> FlyerModels.allay(pose, buffers, stance);
            case DOLPHIN -> {
                if (Guise.isNether()) {
                    NetherModels.cub(pose, buffers, stance);
                } else {
                    dolphin(pose, buffers, stance);
                }
            }
            case DUNE_LANCER -> MountModels.duneLancer(pose, buffers, faction, stance);
            case BEAR_GUNNER -> MountModels.bearGunner(pose, buffers, stance);
            case CAVALRY -> MountModels.cavalry(pose, buffers, faction, stance);
            case FALCONER -> MountModels.falconer(pose, buffers, faction, stance);
            case TRACKER -> MountModels.tracker(pose, buffers, faction, stance);
            case WITCH -> witch(pose, buffers, stance);
            case BREEZE -> EndModels.breeze(pose, buffers, stance);
            case EVOKER -> IllagerModels.evoker(pose, buffers, stance);
            case PATROL -> IllagerModels.patrol(pose, buffers, stance);
            case VINDICATOR -> IllagerModels.vindicator(pose, buffers, stance);
            case RAVAGER -> IllagerModels.ravager(pose, buffers, stance);
            case SIEGE_BEAST -> IllagerModels.siegeBeast(pose, buffers, stance);
            case ZOMBIE -> {
                if (Guise.isNether()) {
                    PiglinModels.zombified(pose, buffers, stance);
                } else if (Guise.isEnd()) {
                    EndModels.silverfish(pose, buffers, stance);
                } else {
                    MonsterModels.zombies(pose, buffers, stance);
                }
            }
            case SKELETON -> {
                if (Guise.isNether()) {
                    NetherModels.blazes(pose, buffers, stance);
                } else if (Guise.isEnd()) {
                    EndModels.breezes(pose, buffers, stance);
                } else {
                    MonsterModels.skeletons(pose, buffers, stance);
                }
            }
            case SPIDER -> MonsterModels.spider(pose, buffers, stance);
            case CREEPER -> {
                if (Guise.isEnd()) {
                    EndModels.crystals(pose, buffers, stance);
                } else {
                    MonsterModels.creepers(pose, buffers, stance);
                }
            }
            case PHANTOM -> EndModels.phantoms(pose, buffers, stance);
            case ENDERMAN -> EndModels.scout(pose, buffers, stance);
            case ENDERMITES -> EndModels.endermites(pose, buffers, stance);
            case SHULKER -> EndModels.shulker(pose, buffers, stance);
            case PORTER -> EndModels.porter(pose, buffers, stance);
            case DROWNED -> {
                if (Guise.isNether()) {
                    NetherModels.magmaCubes(pose, buffers, stance);
                } else {
                    MonsterModels.drowned(pose, buffers, stance);
                }
            }
            case SPIDER_JOCKEY -> MonsterModels.jockey(pose, buffers, stance);
            case WITHER_SKELETON -> MonsterModels.witherSkeletons(pose, buffers, stance);
            case STRIDER -> PiglinModels.striderRider(pose, buffers, stance);
            case HOGLIN -> PiglinModels.hoglin(pose, buffers, stance);
            case PIGLIN_BRUTE -> PiglinModels.brute(pose, buffers, stance);
            case BRUTE_RIDER -> PiglinModels.bruteRider(pose, buffers, stance);
        }
        overlay = OverlayTexture.NO_OVERLAY;
    }

    /** Una unidad o, si es una manada, dos juntas y algo mas pequenas. */
    static void troop(PoseStack pose, MultiBufferSource buffers, Unit unit, Faction faction, Stance stance) {
        plate = PLATES[unit.armor()];
        troop(pose, buffers, unit.type(), unit.herd(), faction, stance);
        plate = null;
    }

    private static void troop(PoseStack pose, MultiBufferSource buffers, UnitType type, boolean herd, Faction faction, Stance stance) {
        if (!herd) {
            unit(pose, buffers, type, faction, stance);
            return;
        }
        float gap = switch (type) {
            case GHAST, ELDER_GUARDIAN -> 1.4F;
            case SNIFFER, POLAR_BEAR, PANDA, RAVAGER, COWS, WARDEN, ZOMBIE, IRON_GOLEM, GUARDIAN, HOGLIN, ENDERMITES, SHULKER, PHANTOM -> 1;
            default -> 0.75F;
        };
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(stance.yaw));
            pose.translate((1 - 2 * i) * gap, 0, (1 - 2 * i) * 0.6F * gap);
            pose.scale(HERD_SIZE, HERD_SIZE, HERD_SIZE);
            unit(pose, buffers, type, faction, stance.facing(0).later(1.9F * i));
            pose.popPose();
        }
    }

    /** Escala con la que una unidad cabe en un recuadro de 30 por 34 de la interfaz. */
    static float portrait(UnitType type) {
        return switch (type) {
            case CAMEL_SCOUT -> 8.5F;
            case IRON_GOLEM, WARDEN -> 11;
            case GHAST -> 6.5F;
            case DRAGON -> 5.2F;
            case WITHER -> 7.5F;
            case BOAT -> 9;
            case GUARDIAN -> 10;
            case ELDER_GUARDIAN -> 7.5F;
            case CAT -> 10.5F;
            case GOAT -> 13;
            case SNIFFER -> 8.5F;
            case POLAR_BEAR -> 9.5F;
            case HORSE_RIDER -> 10.5F;
            case BEES -> 11.5F;
            case COWS -> 9;
            case PARROT -> 13;
            case LLAMA -> 12;
            case MERCHANT -> 10;
            case ARMADILLO -> 11.5F;
            case WOLVES, FOX -> 10.5F;
            case PANDA -> 11;
            case WITCH -> 12;
            case BREEZE -> 13;
            case ALLAY -> 13;
            case DOLPHIN -> 10;
            case DUNE_LANCER, BEAR_GUNNER -> 8.5F;
            case CAVALRY, TRACKER -> 10;
            case FALCONER -> 13;
            case PATROL, ZOMBIE, SKELETON, DROWNED, WITHER_SKELETON -> 9;
            case STRIDER, BRUTE_RIDER -> 9;
            case HOGLIN -> 11;
            case SPIDER -> 11;
            case ENDERMAN, PORTER -> 11.5F;
            case ENDERMITES -> 13;
            case SHULKER -> 14;
            case PHANTOM -> 8;
            case SPIDER_JOCKEY -> 9.5F;
            case CREEPER -> Guise.isEnd() ? 7.5F : 9;
            case RAVAGER -> 9.5F;
            case SIEGE_BEAST -> 7.5F;
            default -> 14;
        };
    }

    /** El lider de la faccion: aldeano con oficio e insignia de maestro. */
    public static void leader(PoseStack pose, MultiBufferSource buffers, Faction faction, float yaw, float time) {
        leader(pose, buffers, faction, Look.of(faction).leader(), yaw, time);
    }

    /** Alguien de una faccion con otro oficio. Solo los aldeanos se distinguen por el. */
    static void leader(PoseStack pose, MultiBufferSource buffers, Faction faction, String profession, float yaw, float time) {
        villager(pose, buffers, faction, Look.of(faction).people() == Look.People.VILLAGERS ? profession : Look.of(faction).leader(), yaw, time, 0);
    }

    static void villager(PoseStack pose, MultiBufferSource buffers, Faction faction, String profession,
            float yaw, float time, float walk) {
        if (Look.of(faction).people() == Look.People.ILLAGERS) {
            IllagerModels.figure(pose, buffers, profession, yaw, time, walk);
            return;
        }
        if (Look.of(faction).people() == Look.People.PIGLINS) {
            PiglinModels.figure(pose, buffers, profession, yaw, time, walk);
            return;
        }
        if (Look.of(faction).people() == Look.People.ENDERMEN) {
            EndModels.figure(pose, buffers, profession, yaw, time, walk);
            return;
        }
        villager.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = villager.getChild("head");
        head.yRot = Mth.sin(time * 0.7F) * 0.18F * (1 - walk);
        head.xRot = Mth.sin(time * 1.1F) * 0.04F;
        swingLegs(villager.getChild("right_leg"), villager.getChild("left_leg"), time, walk);

        beginModel(pose, yaw, 0.9375F);
        layer(pose, buffers, villager, "villager/villager");
        layer(pose, buffers, villager, "villager/type/" + Look.of(faction).villager());
        if (profession != null) {
            layer(pose, buffers, villager, "villager/profession/" + profession);
            layer(pose, buffers, villager, "villager/profession_level/diamond");
        }
        pose.popPose();
    }

    /** Una bruja con la pocion en la mano: la levanta por encima del sombrero antes de tirarla. */
    private static void witch(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        witch.getAllParts().forEach(ModelPart::resetPose);
        float time = stance.time;
        ModelPart head = witch.getChild("head");
        head.yRot = Mth.sin(time * 0.7F) * 0.18F * (1 - stance.walk);
        head.xRot = Mth.sin(time * 1.1F) * 0.04F - 0.25F * stance.swing();
        head.getChild("nose").zRot = 0.04F * Mth.cos(time * 5);
        swingLegs(witch.getChild("right_leg"), witch.getChild("left_leg"), time, stance.walk);
        beginModel(pose, stance.yaw, 0.9375F);
        layer(pose, buffers, witch, "witch");
        pose.popPose();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw));
        box(pose, buffers, BoardWorld.wool(stance.player).defaultBlockState(), 0, 1.36F, 0, 0.54F, 0.16F, 0.42F); // panuelo al cuello
        pose.popPose();
        if (stance.strike < 0.7F) {
            IllagerModels.held(pose, buffers, stance, POTION, 0.1F, 1.1F + 1.3F * stance.swing(), 0.52F, 0, 0);
        }
    }

    private static void camelRider(PoseStack pose, MultiBufferSource buffers, Faction faction, float yaw, float time,
            float walk) {
        camel(pose, buffers, yaw, time, walk);
        pose.pushPose();
        pose.translate(0, CAMEL_BACK + Math.abs(Mth.sin(time * 6)) * 0.06F * walk, 0);
        villager(pose, buffers, faction, null, yaw, time, 0);
        pose.popPose();
    }

    static void camel(PoseStack pose, MultiBufferSource buffers, float yaw, float time, float walk) {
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
    }

    /** Un miliciano. */
    static void soldier(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance) {
        armed(pose, buffers, faction, "weaponsmith", SWORD, stance.yaw, stance.time, stance.walk, stance.swing());
    }

    /** Aldeano con un oficio y su herramienta en la mano. */
    private static void armed(PoseStack pose, MultiBufferSource buffers, Faction faction, String profession, ItemStack tool,
            float yaw, float time, float walk, float swing) {
        villager(pose, buffers, faction, profession, yaw, time, walk);
        if (Look.of(faction).people() == Look.People.PIGLINS) {
            PiglinModels.tool(pose, buffers, tool == SWORD ? GOLDEN_SWORD : tool == PICKAXE ? GOLDEN_PICKAXE : tool, yaw, swing);
            return;
        }
        if (Look.of(faction).people() == Look.People.ENDERMEN) {
            EndModels.tool(pose, buffers, tool, yaw, swing);
            return;
        }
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

    /** Un aldeano que tira de su llama. Van en fila, para caber los dos en la casilla. */
    private static void merchant(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw));
        pose.translate(0.25F, 0, 0.75F);
        villager(pose, buffers, faction, "cartographer", 0, stance.time, stance.walk);
        pose.translate(-0.45F, 0, -1.35F);
        BeastModels.llama(pose, buffers, stance.facing(0).later(1));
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

    /** Barca con cofre y bandera. El remero va sentado en el cofre y el pasajero, de pie en la proa. */
    private static void boat(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance) {
        ModelPart boat = BOATS.get(faction);
        boat.getAllParts().forEach(ModelPart::resetPose);
        float stroke = stance.time * 7;
        float effort = 0.15F + 0.85F * stance.walk;
        for (String side : new String[] {"left", "right"}) {
            ModelPart paddle = boat.getChild(side + "_paddle");
            paddle.xRot = Mth.lerp((Mth.sin(-stroke) + 1) / 2 * effort, -Mth.PI / 3, -Mth.PI / 12);
            float reach = Mth.lerp((Mth.sin(-stroke + 1) + 1) / 2 * effort, -Mth.PI / 4, Mth.PI / 4);
            paddle.yRot = side.equals("left") ? reach : Mth.PI - reach;
        }
        pose.pushPose();
        pose.translate(0, 0.04F * Mth.sin(stance.time * 1.8F), 0); // la mecen las olas
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(2 * Mth.sin(stance.time * 1.3F)));
        pose.pushPose();
        pose.translate(0, 0.3F * BOAT_SIZE, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(-BOAT_SIZE, -BOAT_SIZE, BOAT_SIZE);
        pose.mulPose(Axis.YP.rotationDegrees(90));
        layer(pose, buffers, boat, "chest_boat/" + Look.of(faction).boat().getName());
        pose.popPose();

        BlockState cloth = BoardWorld.wool(stance.player).defaultBlockState();
        box(pose, buffers, Blocks.STRIPPED_OAK_LOG.defaultBlockState(), 0, 1.55F, -1.35F, 0.1F, 2.5F, 0.1F);
        box(pose, buffers, cloth, 0.42F, 2.5F, -1.35F, 0.75F, 0.5F, 0.06F);

        pose.pushPose();
        pose.translate(0, 0.55F * BOAT_SIZE, -0.5F * BOAT_SIZE);
        pose.scale(0.72F, 0.72F, 0.72F);
        villager(pose, buffers, faction, "fisherman", 0, stance.time, 0);
        pose.popPose();
        pose.translate(0, 0.17F * BOAT_SIZE, 0.4F * BOAT_SIZE);
        passenger(pose, buffers, faction, stance);
        pose.popPose();
    }

    /** A quien lleve a bordo, si lleva a alguien. */
    private static void passenger(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance) {
        if (stance.cargo != null) {
            float size = switch (stance.cargo) {
                case IRON_GOLEM, WARDEN, CAMEL_SCOUT, SNIFFER, POLAR_BEAR, HORSE_RIDER, COWS, PANDA, DUNE_LANCER, BEAR_GUNNER, CAVALRY, TRACKER, RAVAGER, SIEGE_BEAST,
                        STRIDER, HOGLIN, BRUTE_RIDER -> 0.55F;
                default -> 0.72F;
            };
            pose.scale(size, size, size);
            int glow = overlay;
            unit(pose, buffers, stance.cargo, faction, new Stance(0, stance.time + 2, 0, 0, stance.hurt, stance.player, -1, null));
            overlay = glow;
        }
    }

    /** Guardian a medio sumergir, con arnes del color del jugador y un aldeano encima. Al cargar el rayo recoge las puas. */
    private static void guardianRider(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance, float size,
            String texture) {
        guardian.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = guardian.getChild("head");
        float out = 1 + Mth.cos(stance.time * 30) * 0.01F - 0.45F * Math.max(stance.walk, stance.strike > 0 ? 1 : 0);
        for (int i = 0; i < 12; i++) {
            ModelPart spike = head.getChild("spike" + i);
            spike.x *= out;
            spike.y = 16 + (spike.y - 16) * out;
            spike.z *= out;
        }
        float wag = Mth.sin(stance.time * (stance.walk > 0 ? 14 : 3)) * Mth.PI;
        ModelPart tail = head.getChild("tail0");
        tail.yRot = wag * 0.05F;
        tail.getChild("tail1").yRot = wag * 0.1F;
        tail.getChild("tail1").getChild("tail2").yRot = wag * 0.15F;
        // Tiembla cada vez mas mientras carga.
        float shake = stance.strike > 0 && stance.strike < 0.85F ? 0.04F * stance.strike * Mth.sin(stance.time * 60) : 0;
        pose.pushPose();
        pose.translate(shake, -0.3F * size + 0.06F * Mth.sin(stance.time * 1.6F), 0);
        beginModel(pose, stance.yaw, size);
        // En la lava se ha puesto al rojo.
        layer(pose, buffers, guardian, texture, Guise.isNether() ? 0xFFFF8A4A : -1);
        pose.popPose();

        // El cuerpo es un cubo de un bloque apoyado en el origen, con las esquinas metidas.
        pose.translate(0, size / 2, 0);
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw));
        BlockState cloth = BoardWorld.wool(stance.player).defaultBlockState();
        box(pose, buffers, cloth, 0, 0, -size * 0.12F, size * 1.03F, size * 1.03F, size * 0.2F);
        box(pose, buffers, cloth, 0, size / 2, -size * 0.05F, size * 0.6F, 0.12F, size * 0.6F);
        pose.translate(0, size / 2 - 0.1F, -size * 0.05F);
        pose.scale(0.75F, 0.75F, 0.75F);
        villager(pose, buffers, faction, null, 0, stance.time, 0);
        pose.popPose();
    }

    /** Delfin con arnes: asoma el lomo cuando descansa y salta fuera del agua cuando navega. */
    private static void dolphin(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        dolphin.getAllParts().forEach(ModelPart::resetPose);
        float beat = Mth.cos(stance.time * (stance.walk > 0 ? 9 : 3));
        ModelPart tail = dolphin.getChild("body").getChild("tail");
        tail.xRot = -0.15F * beat;
        tail.getChild("tail_fin").xRot = -0.3F * beat;
        float leap = stance.time * 5;
        pose.pushPose();
        pose.translate(0, -0.25F + 0.08F * Mth.sin(stance.time * 1.7F) + stance.walk * 0.9F * Math.max(0, Mth.sin(leap)), 0);
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-35 * stance.walk * Mth.cos(leap) + 25 * stance.swing()));
        beginModel(pose, 0, DOLPHIN_SIZE);
        layer(pose, buffers, dolphin, "dolphin");
        pose.popPose();
        BlockState cloth = BoardWorld.wool(stance.player).defaultBlockState();
        box(pose, buffers, cloth, 0, 0.345F * DOLPHIN_SIZE, 0.12F * DOLPHIN_SIZE, 0.54F * DOLPHIN_SIZE, 0.48F * DOLPHIN_SIZE, 0.16F * DOLPHIN_SIZE);
        pose.popPose();
    }

    /** Altura del ojo de un guardian. */
    static float eye(UnitType type) {
        return 0.2F * (type == UnitType.ELDER_GUARDIAN ? ELDER_SIZE : GUARDIAN_SIZE);
    }

    /**
     * El rayo de un guardian, del origen hacia +Y. Va de morado a amarillo segun se carga.
     *
     * @param charge de 0 a 1
     */
    static void beam(PoseStack pose, MultiBufferSource buffers, UnitType type, float length, float charge, float time) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(BEAM));
        PoseStack.Pose at = pose.last();
        float heat = charge * charge;
        // Mas claro y mas grueso que el original: la camara esta muy arriba.
        int color = FastColor.ARGB32.color(150 + (int) (heat * 105), 70 + (int) (heat * 185), 230 - (int) (heat * 120));
        float radius = (type == UnitType.ELDER_GUARDIAN ? 0.55F : 0.36F) * (0.5F + 0.5F * charge);
        float repeats = length * 0.5F / radius;
        float flow = time * 10 % 1 - 1;
        float spin = time * -1.5F;
        for (int side = 0; side < 2; side++) {
            float x = Mth.cos(spin + side * Mth.HALF_PI) * radius;
            float z = Mth.sin(spin + side * Mth.HALF_PI) * radius;
            beamVertex(out, at, x, length, z, color, 0.4999F, repeats + flow);
            beamVertex(out, at, x, 0, z, color, 0.4999F, flow);
            beamVertex(out, at, -x, 0, -z, color, 0, flow);
            beamVertex(out, at, -x, length, -z, color, 0, repeats + flow);
        }
        // La espiral sola no se lee desde la camara del tablero: dentro lleva luz, primero el nucleo y encima el halo.
        VertexConsumer light = buffers.getBuffer(RenderType.debugQuads());
        float pulse = 0.85F + 0.15F * Mth.sin(time * 30);
        prism(light, at, length, radius * 0.22F * pulse, spin, FastColor.ARGB32.color(235, 255, 230 + (int) (heat * 25),
                255 - (int) (heat * 80)));
        prism(light, at, length, radius * 0.7F * pulse, spin, FastColor.ARGB32.color(50 + (int) (heat * 70), color));
    }

    /** Barra de luz de seccion cuadrada, del origen hacia +Y. */
    private static void prism(VertexConsumer out, PoseStack.Pose at, float length, float radius, float spin, int color) {
        for (int side = 0; side < 4; side++) {
            float x = Mth.cos(spin + side * Mth.HALF_PI) * radius;
            float z = Mth.sin(spin + side * Mth.HALF_PI) * radius;
            out.addVertex(at, x, 0, z).setColor(color);
            out.addVertex(at, x, length, z).setColor(color);
            out.addVertex(at, -z, length, x).setColor(color);
            out.addVertex(at, -z, 0, x).setColor(color);
        }
    }

    private static void beamVertex(VertexConsumer out, PoseStack.Pose at, float x, float y, float z, int color, float u, float v) {
        out.addVertex(at, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT)
                .setNormal(at, 0, 1, 0);
    }

    /** Bloque estirado, centrado en un punto. */
    static void box(PoseStack pose, MultiBufferSource buffers, BlockState state, float x, float y, float z,
            float width, float height, float depth) {
        pose.pushPose();
        pose.translate(x - width / 2, y - height / 2, z - depth / 2);
        pose.scale(width, height, depth);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, LIGHT, overlay);
        pose.popPose();
    }

    static void golem(PoseStack pose, MultiBufferSource buffers, float yaw, float time, float walk,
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

    /** Lo que lanza una unidad a distancia, centrado en el origen y de cara a +Z. @param type {@code null} si es una ciudad @param course angulo de vuelo, en radianes */
    static void projectile(PoseStack pose, MultiBufferSource buffers, @Nullable UnitType type, float course) {
        if (type == UnitType.LLAMA) {
            spit.resetPose();
            beginModel(pose, 0, 2.6F);
            layer(pose, buffers, spit, "llama/spit");
            pose.popPose();
            return;
        }
        ItemStack shot = type == null ? ARROW : switch (type) {
            case WITCH -> POTION;
            case BREEZE -> WIND_CHARGE;
            case GHAST -> FIREBALL;
            case WITHER -> SKULL;
            case SHULKER, PORTER -> BULLET;
            case PATROL, SIEGE_BEAST, SKELETON, SPIDER_JOCKEY -> ARROW;
            default -> SNOWBALL;
        };
        if (shot == ARROW) {
            pose.mulPose(Axis.ZP.rotation(course - ARROW_ANGLE)); // las demas cosas no tienen punta
        }
        pose.scale(8, 8, 8);
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().renderStatic(shot, ItemDisplayContext.GROUND, LIGHT, OverlayTexture.NO_OVERLAY, pose,
                buffers, mc.level, 0);
    }

    static void swingLegs(ModelPart right, ModelPart left, float time, float walk) {
        float swing = Mth.sin(time * 9) * 0.6F * walk;
        right.xRot = swing;
        left.xRot = -swing;
    }

    /** Pasa de espacio de mundo a espacio de modelo de entidad (Y invertida, 16 unidades por bloque). */
    static void beginModel(PoseStack pose, float yaw, float scale) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 + yaw));
        pose.scale(-scale, -scale, scale);
        pose.translate(0, -1.501F, 0);
    }

    static void layer(PoseStack pose, MultiBufferSource buffers, ModelPart model, String texture) {
        layer(pose, buffers, model, texture, -1);
    }

    private static void layer(PoseStack pose, MultiBufferSource buffers, ModelPart model, String texture, int tint) {
        ResourceLocation location = ResourceLocation.withDefaultNamespace("textures/entity/" + texture + ".png");
        model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(location)), LIGHT, overlay, tint);
        if (plate != null && model.hasChild("body")) {
            breastplate(pose, buffers, model, model.getChild("body"));
        }
    }

    /** Una coraza alrededor de la mitad de delante de un cuerpo, sea de quien sea y este de pie o a cuatro patas. */
    private static void breastplate(PoseStack pose, MultiBufferSource buffers, ModelPart model, ModelPart body) {
        pose.pushPose();
        model.translateAndRotate(pose);
        body.visit(pose, (at, path, index, cube) -> {
            if (!path.isEmpty() || index > 0) {
                return;
            }
            float height = cube.maxY - cube.minY;
            float[] size = {cube.maxX - cube.minX + 1.4F, height * 0.42F, cube.maxZ - cube.minZ + 1.4F};
            float[] center = {(cube.minX + cube.maxX) / 2, cube.minY + height * 0.3F, (cube.minZ + cube.maxZ) / 2};
            PoseStack own = new PoseStack();
            own.last().pose().set(at.pose());
            own.last().normal().set(at.normal());
            box(own, buffers, plate, center[0] / 16, center[1] / 16, center[2] / 16, size[0] / 16, size[1] / 16, size[2] / 16);
            if (cube.maxX - cube.minX <= 8 && cube.maxZ - cube.minZ <= 6 && height >= 12) {
                // A quien va de pie, desde arriba solo se le ven los hombros.
                for (int side = -1; side <= 1; side += 2) {
                    box(own, buffers, plate, (center[0] + side * (size[0] / 2 + 1.6F)) / 16, (cube.minY + 0.6F) / 16, center[2] / 16, 5.4F / 16, 3.4F / 16, 6.4F / 16);
                }
            }
        });
        pose.popPose();
    }

    /** Una capa gris tenida del color de un jugador. */
    static void tinted(PoseStack pose, MultiBufferSource buffers, ModelPart model, String texture, int player) {
        layer(pose, buffers, model, texture, 0xFF000000 | GameSetup.playerColor(player));
    }
}
