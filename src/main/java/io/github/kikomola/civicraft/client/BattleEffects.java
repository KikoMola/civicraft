package io.github.kikomola.civicraft.client;

import io.github.kikomola.civicraft.core.Barbarians;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.UnitType;
import io.github.kikomola.civicraft.world.Style;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Particulas y sonidos de los combates, todos de Minecraft. */
final class BattleEffects {
    private static final float PARTICLE_SCALE = 2.2F;
    private static final RandomSource RANDOM = RandomSource.create();

    private BattleEffects() {
    }

    /** El atacante empieza su gesto. */
    static void aim(ClientGame game, Battle battle) {
        if (battle.isPeaceful()) {
            return;
        }
        if (battle.attacker == null) {
            play(SoundEvents.CROSSBOW_LOADING_END.value(), 0.8F);
            return;
        }
        switch (battle.attacker.type()) {
            case WITCH -> play(SoundEvents.WITCH_CELEBRATE, 1);
            case BREEZE -> play(SoundEvents.BREEZE_INHALE, 1);
            case EVOKER -> play(SoundEvents.EVOKER_PREPARE_ATTACK, 1);
            case WARDEN -> play(SoundEvents.WARDEN_SONIC_CHARGE, 1);
            case GHAST -> play(isDragon(game, battle) ? SoundEvents.ENDER_DRAGON_GROWL : SoundEvents.GHAST_WARN, isDragon(game, battle) ? 1.5F : 1);
            case DRAGON -> play(SoundEvents.ENDER_DRAGON_GROWL, 0.9F);
            case WITHER -> play(SoundEvents.WITHER_AMBIENT, 1);
            case GOAT -> play(SoundEvents.GOAT_PREPARE_RAM, 1);
            case COWS -> play(SoundEvents.COW_AMBIENT, 0.7F);
            case WOLVES, TRACKER -> play(SoundEvents.WOLF_GROWL, 1);
            case CAVALRY -> play(SoundEvents.HORSE_GALLOP, 1);
            case DUNE_LANCER -> play(SoundEvents.CAMEL_DASH, 1);
            case FALCONER -> play(SoundEvents.PARROT_AMBIENT, 1);
            case PATROL, SIEGE_BEAST -> play(SoundEvents.CROSSBOW_LOADING_END.value(), 1);
            case CREEPER -> play(Guise.isEnd() ? SoundEvents.RESPAWN_ANCHOR_CHARGE : SoundEvents.CREEPER_PRIMED, 1);
            case ZOMBIE -> play(Guise.isNether() ? SoundEvents.ZOMBIFIED_PIGLIN_ANGRY : Guise.isEnd() ? SoundEvents.SILVERFISH_AMBIENT : SoundEvents.ZOMBIE_AMBIENT, 1);
            case DROWNED -> play(Guise.isNether() ? SoundEvents.MAGMA_CUBE_JUMP : SoundEvents.DROWNED_AMBIENT, 1);
            case SKELETON -> play(Guise.isNether() ? SoundEvents.BLAZE_AMBIENT : Guise.isEnd() ? SoundEvents.BREEZE_INHALE : SoundEvents.SKELETON_AMBIENT, 1);
            case SPIDER_JOCKEY -> play(SoundEvents.SKELETON_AMBIENT, 1);
            case WITHER_SKELETON -> play(SoundEvents.WITHER_SKELETON_AMBIENT, 1);
            case HOGLIN, BRUTE_RIDER -> play(SoundEvents.HOGLIN_ANGRY, 1);
            case PIGLIN_BRUTE -> play(SoundEvents.PIGLIN_BRUTE_ANGRY, 1);
            case PHANTOM -> play(SoundEvents.PHANTOM_SWOOP, 1);
            case ENDERMAN -> play(SoundEvents.ENDERMAN_SCREAM, 1);
            case ENDERMITES -> play(SoundEvents.ENDERMITE_AMBIENT, 1);
            case SHULKER, PORTER -> play(SoundEvents.SHULKER_OPEN, 1);
            case STRIDER -> play(SoundEvents.STRIDER_AMBIENT, 1);
            case SPIDER -> play(SoundEvents.SPIDER_AMBIENT, 1);
            case VINDICATOR -> play(SoundEvents.VINDICATOR_AMBIENT, 1);
            case RAVAGER -> play(SoundEvents.RAVAGER_ROAR, 1);
            case GUARDIAN -> play(SoundEvents.GUARDIAN_ATTACK, 1.2F);
            case ELDER_GUARDIAN -> play(SoundEvents.GUARDIAN_ATTACK, 0.8F);
            default -> {
            }
        }
    }

    /** Un warden sale de la tierra. */
    static void emerge(ClientGame game, int tile) {
        play(SoundEvents.WARDEN_EMERGE, 1);
        burst(game, tile, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SCULK.defaultBlockState()), 80, 1.5);
    }

    /** Dos unidades se convierten en una. */
    static void union(ClientGame game, int tile) {
        play(SoundEvents.HORSE_SADDLE, 1);
        play(SoundEvents.PLAYER_LEVELUP, 1.4F);
        burst(game, tile, ParticleTypes.HAPPY_VILLAGER, 40, 3);
    }

    /** Una tropa propia arrasa un campamento. */
    static void razed(ClientGame game, int tile) {
        play(SoundEvents.PLAYER_LEVELUP, 0.8F);
        burst(game, tile, ParticleTypes.LARGE_SMOKE, 60, 3);
        burst(game, tile, ParticleTypes.FLAME, 40, 3);
    }

    /** Un clerigo predica en una ciudad. */
    static void sermon(ClientGame game, int tile) {
        play(SoundEvents.BELL_BLOCK, 0.9F);
        play(SoundEvents.BEACON_POWER_SELECT, 1.3F);
        burst(game, tile, ParticleTypes.END_ROD, 50, 3);
        burst(game, tile, ParticleTypes.ENCHANT, 90, 4);
    }

    /** Se abre un portal, con doce ojos puestos. */
    static void opening(ClientGame game, int tile) {
        play(SoundEvents.END_PORTAL_SPAWN, 1.2F);
        burst(game, tile, ParticleTypes.PORTAL, 160, 3.5);
        burst(game, tile, ParticleTypes.END_ROD, 70, 2);
    }

    /** Vuelve quien habia cruzado el portal. */
    static void homecoming(ClientGame game, int tile) {
        play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1);
        burst(game, tile, ParticleTypes.REVERSE_PORTAL, 200, 3.5);
        burst(game, tile, ParticleTypes.FIREWORK, 180, 4);
        burst(game, tile, ParticleTypes.TOTEM_OF_UNDYING, 120, 3.5);
    }

    /** La expedicion cruza el portal. */
    static void departure(ClientGame game, int tile) {
        play(SoundEvents.END_PORTAL_SPAWN, 1);
        burst(game, tile, ParticleTypes.REVERSE_PORTAL, 260, 3.5);
        burst(game, tile, ParticleTypes.END_ROD, 90, 2.5);
        burst(game, tile, ParticleTypes.DRAGON_BREATH, 120, 3);
    }

    /** Se termina una maravilla. */
    static void unveil(ClientGame game, int tile) {
        play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1);
        burst(game, tile, ParticleTypes.FIREWORK, 160, 4);
        burst(game, tile, ParticleTypes.TOTEM_OF_UNDYING, 120, 3.5);
    }

    /** Burbujas de una tropa envenenada. */
    static void sicken(ClientGame game, int tile) {
        burst(game, tile, ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF87A363), 3, 1.2);
    }

    /** Chispas de una tropa que levita. */
    static void lift(ClientGame game, int tile) {
        burst(game, tile, ParticleTypes.END_ROD, 2, 0.6);
    }

    /** Alguien desaparece de una casilla y aparece en otra. */
    static void vanish(ClientGame game, int from, int to) {
        play(SoundEvents.ENDERMAN_TELEPORT, 1);
        burst(game, from, ParticleTypes.REVERSE_PORTAL, 40, 1.6);
        burst(game, to, ParticleTypes.PORTAL, 60, 1.8);
    }

    /** Los endermen bombardean con un dragon. */
    private static boolean isDragon(ClientGame game, Battle battle) {
        return battle.attacker.type() == UnitType.GHAST && game.faction(battle.attacker.owner()) == Faction.ENDERMEN;
    }

    static void impact(ClientGame game, Battle battle) {
        if (battle.attacker == null) {
            play(SoundEvents.ARROW_HIT, 1);
            burst(game, battle.strike.target(), ParticleTypes.CRIT, 50, 2);
            return;
        }
        UnitType type = battle.attacker.type();
        if (battle.isPeaceful() && battle.attacker.owner() == Barbarians.OWNER) {
            burst(game, battle.strike.target(), ParticleTypes.LARGE_SMOKE, 30, 2);
            play(SoundEvents.ZOMBIE_INFECT, 1);
            return;
        }
        if (battle.isShooing()) {
            play(SoundEvents.VILLAGER_NO, 1);
            return;
        }
        if (battle.isPeaceful()) {
            burst(game, battle.strike.target(), ParticleTypes.HAPPY_VILLAGER, 20, 3);
            play(SoundEvents.VILLAGER_YES, 1);
            return;
        }
        play(switch (type) {
            case IRON_GOLEM -> SoundEvents.IRON_GOLEM_ATTACK;
            case SNOW_GOLEM, BEAR_GUNNER -> SoundEvents.SNOW_BREAK;
            case CAT -> SoundEvents.CAT_HISS;
            case GOAT -> SoundEvents.GOAT_RAM_IMPACT;
            case SNIFFER -> SoundEvents.SNIFFER_DROP_SEED;
            case POLAR_BEAR -> SoundEvents.POLAR_BEAR_WARNING;
            case BEES -> SoundEvents.BEE_STING;
            case SKELETON -> Guise.isNether() ? SoundEvents.BLAZE_SHOOT : Guise.isEnd() ? SoundEvents.BREEZE_SHOOT : SoundEvents.ARROW_HIT;
            case WITCH -> SoundEvents.SPLASH_POTION_BREAK;
            case BREEZE -> SoundEvents.BREEZE_WIND_CHARGE_BURST.value();
            case EVOKER -> SoundEvents.EVOKER_FANGS_ATTACK;
            case PHANTOM -> SoundEvents.PHANTOM_BITE;
            case ENDERMITES -> SoundEvents.ENDERMITE_HURT;
            case SHULKER, PORTER -> SoundEvents.SHULKER_BULLET_HIT;
            case PATROL, SIEGE_BEAST, SPIDER_JOCKEY -> SoundEvents.ARROW_HIT;
            case HOGLIN, BRUTE_RIDER -> SoundEvents.HOGLIN_ATTACK;
            case VINDICATOR, PIGLIN_BRUTE -> SoundEvents.PLAYER_ATTACK_CRIT;
            case COWS, RAVAGER -> SoundEvents.RAVAGER_ATTACK;
            case LLAMA -> SoundEvents.LLAMA_SPIT;
            case ARMADILLO -> SoundEvents.ARMADILLO_ROLL;
            case FOX -> SoundEvents.FOX_BITE;
            case WOLVES -> SoundEvents.WOLF_HURT;
            case PANDA -> SoundEvents.PANDA_BITE;
            case PARROT -> SoundEvents.PARROT_IMITATE_RAVAGER;
            case DOLPHIN -> SoundEvents.DOLPHIN_ATTACK;
            case WARDEN -> SoundEvents.WARDEN_SONIC_BOOM;
            case GHAST, CREEPER, DRAGON, WITHER -> SoundEvents.GENERIC_EXPLODE.value();
            case GUARDIAN, ELDER_GUARDIAN -> SoundEvents.TRIDENT_HIT;
            default -> SoundEvents.PLAYER_ATTACK_SWEEP;
        }, 1);
        int target = battle.strike.target();
        switch (type) {
            case SNOW_GOLEM, BEAR_GUNNER -> burst(game, target, ParticleTypes.ITEM_SNOWBALL, 40, 2);
            case WITCH -> {
                burst(game, target, ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF87A363), 60, 2);
                burst(game, target, ParticleTypes.WITCH, 40, 2);
            }
            case BREEZE -> burst(game, target, ParticleTypes.GUST, 8, 2);
            case EVOKER -> {
                burst(game, target, ParticleTypes.CRIT, 40, 2);
                if (battle.second != null) {
                    burst(game, battle.second.tile(), ParticleTypes.CRIT, 40, 2);
                }
            }
            case CREEPER -> {
                burst(game, battle.strike.from(), ParticleTypes.EXPLOSION, 10, 2);
                burst(game, target, ParticleTypes.EXPLOSION, 14, 3);
                burst(game, target, ParticleTypes.LARGE_SMOKE, 40, 3);
            }
            case GHAST -> {
                burst(game, target, ParticleTypes.EXPLOSION, 14, 3);
                burst(game, target, isDragon(game, battle) ? ParticleTypes.DRAGON_BREATH : ParticleTypes.FLAME, 40, 2);
                burst(game, target, ParticleTypes.LARGE_SMOKE, 30, 2.5);
            }
            case DRAGON -> {
                // La rafaga coge la casilla entera.
                play(SoundEvents.ENDER_DRAGON_SHOOT, 0.9F);
                burst(game, target, ParticleTypes.EXPLOSION, 24, 4);
                burst(game, target, ParticleTypes.DRAGON_BREATH, 220, 4);
                burst(game, target, ParticleTypes.LARGE_SMOKE, 50, 4);
            }
            case WITHER -> {
                play(SoundEvents.WITHER_SHOOT, 1);
                burst(game, target, ParticleTypes.EXPLOSION, 12, 2.5);
                burst(game, target, ParticleTypes.SMOKE, 80, 2.5);
                burst(game, target, ParticleTypes.SOUL_FIRE_FLAME, 40, 2);
            }
            case BEES -> {
                burst(game, target, ParticleTypes.CRIT, 25, 2);
                burst(game, target, ParticleTypes.ITEM_SLIME, 45, 2.5);
            }
            case SKELETON -> burst(game, target, Guise.isNether() ? ParticleTypes.FLAME : Guise.isEnd() ? ParticleTypes.GUST : ParticleTypes.CRIT, Guise.isEnd() ? 6 : 40, 2);
            case SHULKER, PORTER -> {
                burst(game, target, ParticleTypes.CRIT, 20, 2);
                burst(game, target, ParticleTypes.END_ROD, 40, 2);
            }
            case ENDERMITES -> {
                burst(game, target, ParticleTypes.CRIT, 25, 2);
                burst(game, target, ParticleTypes.PORTAL, 40, 2);
            }
            case WITHER_SKELETON -> {
                burst(game, target, ParticleTypes.CRIT, 25, 2);
                burst(game, target, ParticleTypes.SMOKE, 50, 2);
            }
            case LLAMA -> burst(game, target, ParticleTypes.SPIT, 30, 1.5);
            case COWS, PANDA, RAVAGER, HOGLIN, BRUTE_RIDER -> {
                burst(game, target, ParticleTypes.CRIT, 50, 2);
                burst(game, target, ParticleTypes.CLOUD, 25, 2);
            }
            case WARDEN -> sonicBoom(game, battle.strike.from(), target);
            case GUARDIAN, ELDER_GUARDIAN -> {
                burst(game, target, ParticleTypes.ENCHANTED_HIT, type == UnitType.GUARDIAN ? 40 : 90, 2.5);
                burst(game, target, Guise.isNether() ? ParticleTypes.LAVA : ParticleTypes.BUBBLE_POP, 40, 2.5);
                if (battle.city != null && type == UnitType.ELDER_GUARDIAN) {
                    play(SoundEvents.ELDER_GUARDIAN_CURSE, 1);
                    burst(game, target, ParticleTypes.DOLPHIN, 60, 6);
                }
            }
            default -> burst(game, target, ParticleTypes.CRIT, 40, 2);
        }
        if (battle.city != null && battle.city.walls() > 0) {
            boolean falls = battle.strike.dealt() >= battle.city.walls();
            BlockState stone = Style.of(game.faction(battle.city.founder())).wall().defaultBlockState();
            // Cascotes a lo largo de toda la muralla y no solo en la plaza.
            burst(game, target, new BlockParticleOption(ParticleTypes.BLOCK, stone), falls ? 500 : 60 + 3 * battle.strike.dealt(), 7);
            play(falls ? SoundEvents.GENERIC_EXPLODE.value() : SoundEvents.STONE_BREAK, 0.7F);
        }
        if (battle.strike.captured()) {
            play(SoundEvents.RAID_HORN.value(), 1);
        }
    }

    /** Nube de humo donde ha caido alguien. */
    static void end(ClientGame game, Battle battle) {
        if (battle.strike.targetFalls() && battle.defender != null && (battle.city == null || battle.strike.captured())) {
            burst(game, battle.strike.target(), ParticleTypes.POOF, 25, 1.5);
        }
        if (battle.second != null && battle.strike.splash() >= battle.second.health()) {
            burst(game, battle.second.tile(), ParticleTypes.POOF, 25, 1.5);
        }
        if (battle.strike.attackerFalls()) {
            burst(game, battle.isSortie() ? battle.strike.target() : battle.strike.from(), ParticleTypes.POOF, 25, 1.5);
        }
    }

    /** El estampido del warden: ondas en linea desde su pecho hasta el objetivo. */
    private static void sonicBoom(ClientGame game, int from, int target) {
        Vec3 start = at(game, from).add(0, 7, 0);
        Vec3 end = at(game, target);
        end = new Vec3(game.board().grid().nearestCopyX(end.x, start.x), end.y + 4, end.z);
        Vec3 path = end.subtract(start);
        for (double done = 3; done <= path.length(); done += 1.5) {
            Vec3 point = start.add(path.scale(done / path.length()));
            spawn(ParticleTypes.SONIC_BOOM, point, Vec3.ZERO);
        }
    }

    /** Reparte particulas alrededor de una casilla, en la copia del tablero que se esta viendo. */
    static void burst(ClientGame game, int tile, ParticleOptions particle, int count, double spread) {
        Vec3 at = at(game, tile);
        for (int i = 0; i < count; i++) {
            Vec3 offset = new Vec3(RANDOM.nextGaussian(), RANDOM.nextGaussian(), RANDOM.nextGaussian()).scale(spread);
            spawn(particle, at.add(offset).add(0, 3, 0),
                    new Vec3(RANDOM.nextGaussian() * 0.2, 0.2 + RANDOM.nextDouble() * 0.3, RANDOM.nextGaussian() * 0.2));
        }
    }

    /** Se crean a mano porque el nivel descarta las lejanas, y mas grandes porque la camara esta muy arriba. */
    private static void spawn(ParticleOptions options, Vec3 at, Vec3 speed) {
        if (Minecraft.getInstance().level == null) {
            Sparks.add(options, at, speed, PARTICLE_SCALE); // en el campo de pruebas no hay mundo en el que ponerlas
            return;
        }
        Particle particle = Minecraft.getInstance().particleEngine.createParticle(options, at.x, at.y, at.z, speed.x, speed.y, speed.z);
        if (particle != null) {
            particle.scale(PARTICLE_SCALE);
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
