package io.github.kikomola.civicraft.client;

import io.github.kikomola.civicraft.core.UnitType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Particulas y sonidos de los combates, todos de Minecraft. */
final class BattleEffects {
    private BattleEffects() {
    }

    static void impact(ClientGame game, Battle battle) {
        UnitType type = battle.attacker.type();
        if (battle.strike.captured() && battle.city == null) {
            burst(game, battle.strike.target(), ParticleTypes.HAPPY_VILLAGER, 20, 3);
            play(SoundEvents.VILLAGER_YES, 1);
            return;
        }
        play(switch (type) {
            case IRON_GOLEM -> SoundEvents.IRON_GOLEM_ATTACK;
            case SNOW_GOLEM -> SoundEvents.SNOW_BREAK;
            default -> SoundEvents.PLAYER_ATTACK_SWEEP;
        }, 1);
        burst(game, battle.strike.target(), type == UnitType.SNOW_GOLEM ? ParticleTypes.ITEM_SNOWBALL : ParticleTypes.CRIT, 40, 2);
        if (battle.strike.captured()) {
            play(SoundEvents.RAID_HORN.value(), 1);
        }
    }

    /** Nube de humo donde ha caido alguien. */
    static void end(ClientGame game, Battle battle) {
        if (battle.strike.targetFalls() && battle.defender != null && (battle.city == null || battle.strike.captured())) {
            burst(game, battle.strike.target(), ParticleTypes.POOF, 25, 1.5);
        }
        if (battle.strike.attackerFalls()) {
            burst(game, battle.strike.from(), ParticleTypes.POOF, 25, 1.5);
        }
    }

    /** Reparte particulas alrededor de una casilla, en la copia del tablero que se esta viendo. */
    static void burst(ClientGame game, int tile, ParticleOptions particle, int count, double spread) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Vec3 at = at(game, tile);
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            // Forzadas: la camara esta mas lejos de lo que vanilla considera visible.
            level.addParticle(particle, true, at.x + random.nextGaussian() * spread, at.y + 3 + random.nextGaussian() * spread,
                    at.z + random.nextGaussian() * spread, random.nextGaussian() * 0.2, 0.2 + random.nextDouble() * 0.3,
                    random.nextGaussian() * 0.2);
        }
    }

    static Vec3 at(ClientGame game, int tile) {
        Vec3 center = BoardRenderer.tileCenter(game.board(), tile);
        return new Vec3(game.board().grid().nearestCopyX(center.x, game.camera().x()),
                game.surface().at(center.x, center.z), center.z);
    }

    static void play(SoundEvent sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
    }
}
