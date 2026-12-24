package io.github.kikomola.civicraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import io.github.kikomola.civicraft.client.UnitModels.Stance;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.world.BoardWorld;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;

/** Las monturas: dos unidades que ya van siempre juntas. Se dibujan con las piezas de cada una. */
final class MountModels {
    private MountModels() {
    }

    /** Miliciano en camello. */
    static void duneLancer(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance) {
        UnitModels.camel(pose, buffers, stance.yaw(), stance.time(), stance.walk());
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        UnitModels.box(pose, buffers, BoardWorld.wool(stance.player()).defaultBlockState(), 0, 1.62F, -0.05F, 1.02F, 0.5F, 0.7F);
        pose.popPose();
        mounted(pose, stance, UnitModels.CAMEL_BACK + 0.15F, 0, 1, up -> UnitModels.soldier(pose, buffers, faction, up));
    }

    /** Golem de nieve a lomos de un oso polar: el oso no se alza, para no perderle la punteria. */
    static void bearGunner(PoseStack pose, MultiBufferSource buffers, Stance stance) {
        Stance steady = new Stance(stance.yaw(), stance.time(), stance.walk(), 0, stance.hurt(), stance.player(), stance.emerge(), null);
        BeastModels.polarBear(pose, buffers, steady, still -> mounted(pose, stance.facing(0), BeastModels.BEAR_BACK, -0.05F, 0.85F,
                up -> UnitModels.golem(pose, buffers, 0, up.time(), 0, up.swing())));
    }

    /** Miliciano en un caballo con barda. */
    static void cavalry(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance) {
        BeastModels.horse(pose, buffers, stance, "horse/horse_white", true);
        mounted(pose, stance, BeastModels.HORSE_BACK, -0.05F, 0.85F, up -> UnitModels.soldier(pose, buffers, faction, up));
    }

    /** Miliciano con un guacamayo al hombro. */
    static void falconer(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance) {
        UnitModels.soldier(pose, buffers, faction, stance);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        pose.translate(-0.45F, 1.42F + 0.03F * Math.abs(Mth.sin(stance.time() * 6)) * stance.walk(), 0);
        FlyerModels.perched(pose, buffers, 15, stance.time(), 1.25F);
        pose.popPose();
    }

    /** Miliciano entre dos lobos. */
    static void tracker(PoseStack pose, MultiBufferSource buffers, Faction faction, Stance stance) {
        BeastModels.pack(pose, stance, 0.9F, (one, i) -> {
            if (i == 1) {
                UnitModels.soldier(pose, buffers, faction, one);
            } else {
                BeastModels.wolf(pose, buffers, one, i);
            }
        });
    }

    private interface Rider {
        void draw(Stance stance);
    }

    /** Coloca a quien va encima, que sigue el paso de su montura. */
    private static void mounted(PoseStack pose, Stance stance, float height, float z, float size, Rider rider) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(stance.yaw()));
        pose.translate(0, height + Math.abs(Mth.sin(stance.time() * 6)) * 0.06F * stance.walk(), z);
        pose.scale(size, size, size);
        rider.draw(new Stance(0, stance.time(), 0, stance.strike(), stance.hurt(), stance.player(), -1, null));
        pose.popPose();
    }
}
