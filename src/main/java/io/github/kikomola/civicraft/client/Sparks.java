package io.github.kikomola.civicraft.client;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleDescription;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Las particulas del {@link Playground}. Las de Minecraft necesitan un mundo en el que moverse, asi que aqui se imitan las que usa
 * {@link BattleEffects}: los mismos dibujos, tamanos y movimientos, sin mas choque que el suelo.
 */
final class Sparks {
    private static final long TICK = 50;
    /** Tras una pausa muy larga no hace falta recuperar todo lo que no se ha visto. */
    private static final int MOST_TICKS = 40;
    private static final RandomSource RANDOM = RandomSource.create();
    private static final List<Spark> ALL = new ArrayList<>();
    /** Los dibujos de cada tipo, en el orden en el que se suceden. */
    private static final Map<ParticleType<?>, List<TextureAtlasSprite>> SPRITES = new HashMap<>();
    private static long lastTick;

    private Sparks() {
    }

    private enum Motion {
        FREE, STILL,
        /** Se aleja y vuelve al sitio del que salio. */
        RETURN,
        /** Cada vez mas deprisa. */
        ESCAPE,
        /** Cae hacia el sitio que le han dicho. */
        SETTLE
    }

    private enum Size {
        CONSTANT, SHRINK, SHRINK_LATE, SWELL
    }

    private static final class Spark {
        Vec3 at;
        Vec3 before;
        Vec3 start;
        Vec3 speed;
        Motion motion = Motion.FREE;
        Size shape = Size.CONSTANT;
        double friction = 0.98;
        double gravity;
        boolean solid;
        float size = 0.1F * (RANDOM.nextFloat() * 0.5F + 0.5F) * 2;
        float red = 1;
        float green = 1;
        float blue = 1;
        float alpha = 1;
        /** Se apaga en la segunda mitad de su vida. */
        boolean fades;
        /** Se vuelve rojiza segun pasa el tiempo. */
        boolean cools;
        /** Va soltando humo. */
        boolean smokes;
        int life = (int) (4 / (RANDOM.nextFloat() * 0.9F + 0.1F));
        int age;
        List<TextureAtlasSprite> sprites;
        /** Si pasa por todos sus dibujos en vez de quedarse con uno. */
        boolean animated;
        /** Trozo de una textura mas grande: donde empieza, en cuartos, o -1 si se ve entera. */
        float cropU = -1;
        float cropV;

        void grey(float least, float most) {
            red = green = blue = Mth.lerp(RANDOM.nextFloat(), least, most);
        }

        void color(double r, double g, double b) {
            red = (float) r;
            green = (float) g;
            blue = (float) b;
        }

        /** Lo que duran la mayoria: casi todas poco y alguna mucho. */
        void live(double ticks, double shortest) {
            life = Math.max(1, (int) (ticks / (RANDOM.nextDouble() * 0.8 + shortest)));
        }

        float sizeAt(float partial) {
            float t = Math.min(1, (age + partial) / life);
            return size * switch (shape) {
                case CONSTANT -> 1;
                case SHRINK -> 1 - t * t;
                case SHRINK_LATE -> 1 - t / 1.5F;
                case SWELL -> Math.min(1, t * 32);
            };
        }

        TextureAtlasSprite sprite() {
            return sprites.get(animated ? Math.min(sprites.size() - 1, age * (sprites.size() - 1) / life) : 0);
        }
    }

    static void clear() {
        ALL.clear();
        SPRITES.clear();
        lastTick = 0;
    }

    /** Un vaiven al azar mas el impulso que le den, como el de casi todas las particulas de Minecraft. */
    private static Vec3 jitter(Vec3 push) {
        Vec3 v = push.add((RANDOM.nextDouble() * 2 - 1) * 0.4, (RANDOM.nextDouble() * 2 - 1) * 0.4, (RANDOM.nextDouble() * 2 - 1) * 0.4);
        return v.normalize().scale((RANDOM.nextDouble() + RANDOM.nextDouble() + 1) * 0.06).add(0, 0.1, 0);
    }

    static void add(ParticleOptions options, Vec3 at, Vec3 speed, float scale) {
        ParticleType<?> type = options.getType();
        Spark spark = new Spark();
        spark.at = spark.before = spark.start = at;
        spark.speed = speed;
        if (options instanceof BlockParticleOption block) {
            crumb(spark, Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(block.getState()));
            spark.speed = jitter(speed);
            spark.color(0.6, 0.6, 0.6);
        } else if (type == ParticleTypes.ITEM_SNOWBALL || type == ParticleTypes.ITEM_SLIME) {
            crumb(spark, icon(type == ParticleTypes.ITEM_SNOWBALL ? Items.SNOWBALL : Items.SLIME_BALL));
            spark.speed = jitter(Vec3.ZERO);
        } else {
            spark.sprites = SPRITES.computeIfAbsent(type, Sparks::sprites);
            shape(spark, options, type);
            if (!spark.animated && spark.sprites.size() > 1) {
                spark.sprites = List.of(spark.sprites.get(RANDOM.nextInt(spark.sprites.size())));
            }
        }
        spark.size *= scale;
        ALL.add(spark);
    }

    /** Un cuarto cualquiera de la textura de un bloque o de un objeto, que cae y se queda en el suelo. */
    private static void crumb(Spark spark, TextureAtlasSprite sprite) {
        spark.sprites = List.of(sprite);
        spark.cropU = RANDOM.nextFloat() * 3;
        spark.cropV = RANDOM.nextFloat() * 3;
        spark.gravity = 1;
        spark.solid = true;
        spark.size /= 2;
    }

    /** Los mismos numeros que las clases de Minecraft de cada particula. */
    private static void shape(Spark spark, ParticleOptions options, ParticleType<?> type) {
        Vec3 speed = spark.speed;
        if (type == ParticleTypes.CRIT || type == ParticleTypes.ENCHANTED_HIT) {
            spark.speed = jitter(Vec3.ZERO).scale(0.1).add(speed.scale(0.4));
            spark.friction = 0.7;
            spark.gravity = 0.5;
            spark.grey(0.6F, 0.9F);
            if (type == ParticleTypes.ENCHANTED_HIT) {
                spark.red *= 0.3F;
                spark.green *= 0.8F;
            }
            spark.cools = true;
            spark.size *= 0.75F;
            spark.live(6, 0.6);
            spark.shape = Size.SWELL;
        } else if (type == ParticleTypes.FLAME) {
            spark.speed = jitter(speed).scale(0.01).add(speed);
            spark.friction = 0.96;
            spark.live(8, 0.2);
            spark.life += 4;
            spark.shape = Size.SHRINK_LATE;
        } else if (type == ParticleTypes.SMOKE || type == ParticleTypes.LARGE_SMOKE) {
            float bulk = type == ParticleTypes.SMOKE ? 1 : 2.5F;
            spark.speed = jitter(Vec3.ZERO).scale(0.1).add(speed);
            spark.friction = 0.96;
            spark.gravity = -0.1;
            spark.solid = true;
            spark.grey(0, 0.3F);
            spark.size *= 0.75F * bulk;
            spark.live(8 * bulk, 0.2);
            spark.shape = Size.SWELL;
            spark.animated = true;
        } else if (type == ParticleTypes.POOF || type == ParticleTypes.SPIT) {
            spark.friction = 0.9;
            spark.gravity = type == ParticleTypes.POOF ? -0.1 : 0.5;
            spark.solid = true;
            spark.grey(0.7F, 1);
            spark.size = 0.1F * (RANDOM.nextFloat() * RANDOM.nextFloat() * 6 + 1);
            spark.live(16, 0.2);
            spark.life += 2;
            spark.animated = true;
        } else if (type == ParticleTypes.CLOUD) {
            spark.speed = jitter(Vec3.ZERO).scale(0.1).add(speed);
            spark.friction = 0.96;
            spark.grey(0.7F, 1);
            spark.size *= 1.875F;
            spark.live(20, 0.3);
            spark.shape = Size.SWELL;
            spark.animated = true;
        } else if (type == ParticleTypes.EXPLOSION || type == ParticleTypes.SONIC_BOOM) {
            boolean boom = type == ParticleTypes.SONIC_BOOM;
            spark.motion = Motion.STILL;
            spark.grey(0.4F, 1);
            spark.size = boom ? 1.5F : 2 * (1 - (float) speed.x * 0.5F);
            spark.life = boom ? 16 : 6 + RANDOM.nextInt(4);
            spark.animated = true;
        } else if (type == ParticleTypes.GUST) {
            spark.motion = Motion.STILL;
            spark.size = 1;
            spark.life = 12 + RANDOM.nextInt(4);
            spark.animated = true;
        } else if (type == ParticleTypes.END_ROD) {
            spark.friction = 0.91;
            spark.gravity = 0.0125;
            spark.size *= 0.75F;
            spark.life = 60 + RANDOM.nextInt(12);
            spark.fades = true;
            spark.animated = true;
        } else if (type == ParticleTypes.ENCHANT) {
            spark.motion = Motion.SETTLE;
            spark.size = 0.1F * (RANDOM.nextFloat() * 0.5F + 0.2F);
            spark.grey(0.4F, 1);
            spark.red *= 0.9F;
            spark.green *= 0.9F;
            spark.life = 30 + RANDOM.nextInt(10);
        } else if (type == ParticleTypes.HAPPY_VILLAGER || type == ParticleTypes.DOLPHIN) {
            spark.speed = jitter(speed).scale(0.02);
            spark.friction = 0.99;
            spark.size *= RANDOM.nextFloat() * 0.6F + 0.5F;
            spark.live(20, 0.2);
            if (type == ParticleTypes.DOLPHIN) {
                spark.color(0.3, 0.5, 1);
                spark.alpha = 1 - RANDOM.nextFloat() * 0.7F;
                spark.life = Math.max(1, spark.life / 2);
            }
        } else if (type == ParticleTypes.PORTAL || type == ParticleTypes.REVERSE_PORTAL) {
            boolean reverse = type == ParticleTypes.REVERSE_PORTAL;
            spark.motion = reverse ? Motion.ESCAPE : Motion.RETURN;
            spark.shape = reverse ? Size.SHRINK_LATE : Size.SWELL;
            spark.size = 0.1F * (RANDOM.nextFloat() * 0.2F + 0.5F) * (reverse ? 1.5F : 1);
            spark.grey(0.4F, 1);
            spark.red *= 0.9F;
            spark.green *= 0.3F;
            spark.life = reverse ? 60 : 40 + RANDOM.nextInt(10);
        } else if (type == ParticleTypes.DRAGON_BREATH) {
            spark.friction = 0.96;
            spark.color(Mth.lerp(RANDOM.nextFloat(), 0.72, 0.87), 0, Mth.lerp(RANDOM.nextFloat(), 0.82, 0.98));
            spark.size *= 0.75F;
            spark.live(20, 0.2);
            spark.shape = Size.SWELL;
            spark.animated = true;
        } else if (type == ParticleTypes.LAVA) {
            spark.speed = jitter(Vec3.ZERO).multiply(0.8, 0, 0.8).add(0, RANDOM.nextFloat() * 0.4 + 0.05, 0);
            spark.friction = 0.999;
            spark.gravity = 0.75;
            spark.solid = true;
            spark.size *= RANDOM.nextFloat() * 2 + 0.2F;
            spark.live(16, 0.2);
            spark.shape = Size.SHRINK;
            spark.smokes = true;
        } else if (type == ParticleTypes.BUBBLE_POP) {
            spark.friction = 1;
            spark.gravity = 0.2;
            spark.life = 4;
            spark.animated = true;
        } else if (options instanceof ColorParticleOption tint) {
            Vec3 drift = jitter(new Vec3(0.5 - RANDOM.nextDouble(), speed.y, 0.5 - RANDOM.nextDouble()));
            spark.speed = new Vec3(drift.x, drift.y * 0.2, drift.z);
            spark.friction = 0.96;
            spark.gravity = -0.1;
            spark.color(tint.getRed(), tint.getGreen(), tint.getBlue());
            spark.alpha = tint.getAlpha();
            spark.size *= 0.75F;
            spark.live(8, 0.2);
            spark.animated = true;
        }
    }

    private static void tick(ClientGame game) {
        List<Vec3> smoke = new ArrayList<>();
        ALL.removeIf(spark -> {
            spark.before = spark.at;
            if (spark.age++ >= spark.life) {
                return true;
            }
            double t = (double) spark.age / spark.life;
            switch (spark.motion) {
                case STILL -> {
                }
                case RETURN -> spark.at = spark.start.add(spark.speed.scale(1 + t - 2 * t * t)).add(0, 1 - t, 0);
                case ESCAPE -> spark.at = spark.at.add(spark.speed.scale(t));
                case SETTLE -> spark.at = spark.start.add(spark.speed.scale(1 - t)).add(0, -1.2 * Math.pow(t, 4), 0);
                case FREE -> {
                    spark.speed = spark.speed.add(0, -0.04 * spark.gravity, 0);
                    spark.at = spark.at.add(spark.speed);
                    double floor = spark.solid ? game.heightAt(spark.at.x, spark.at.z) + 0.05 : Double.NEGATIVE_INFINITY;
                    boolean landed = spark.at.y <= floor;
                    if (landed) {
                        spark.at = new Vec3(spark.at.x, floor, spark.at.z);
                    }
                    double drag = spark.friction * (landed ? 0.7 : 1);
                    spark.speed = spark.speed.multiply(drag, landed ? 0 : spark.friction, drag);
                }
            }
            if (spark.cools) {
                spark.green *= 0.96F;
                spark.blue *= 0.9F;
            }
            if (spark.fades && t > 0.5) {
                spark.alpha = (float) (1.5 - t);
            }
            if (spark.smokes && RANDOM.nextDouble() > t) {
                smoke.add(spark.at);
            }
            return false;
        });
        smoke.forEach(at -> add(ParticleTypes.SMOKE, at, Vec3.ZERO, 1));
    }

    /** Mueve lo que toque segun el {@link Clock} y lo dibuja todo. */
    static void draw(ClientGame game, Vec3 eye) {
        long now = Clock.now();
        lastTick = Math.max(lastTick, now / TICK - MOST_TICKS);
        while (lastTick < now / TICK) {
            lastTick++;
            tick(game);
        }
        if (ALL.isEmpty()) {
            return;
        }
        float partial = (float) (now % TICK) / TICK;
        Minecraft.getInstance().gameRenderer.lightTexture().turnOnLightLayer();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getParticleShader);
        sheet(TextureAtlas.LOCATION_BLOCKS, eye, game.camera().rotation(), partial);
        sheet(TextureAtlas.LOCATION_PARTICLES, eye, game.camera().rotation(), partial);
        RenderSystem.disableBlend();
        Minecraft.getInstance().gameRenderer.lightTexture().turnOffLightLayer();
    }

    private static void sheet(ResourceLocation atlas, Vec3 eye, Quaternionf facing, float partial) {
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        for (Spark spark : ALL) {
            TextureAtlasSprite sprite = spark.sprite();
            if (!sprite.atlasLocation().equals(atlas)) {
                continue;
            }
            boolean whole = spark.cropU < 0;
            float u0 = whole ? sprite.getU0() : sprite.getU(spark.cropU / 4);
            float u1 = whole ? sprite.getU1() : sprite.getU((spark.cropU + 1) / 4);
            float v0 = whole ? sprite.getV0() : sprite.getV(spark.cropV / 4);
            float v1 = whole ? sprite.getV1() : sprite.getV((spark.cropV + 1) / 4);
            Vec3 at = spark.before.lerp(spark.at, partial).subtract(eye);
            float size = spark.sizeAt(partial);
            corner(out, spark, at, facing, size, 1, -1, u1, v1);
            corner(out, spark, at, facing, size, 1, 1, u1, v0);
            corner(out, spark, at, facing, size, -1, 1, u0, v0);
            corner(out, spark, at, facing, size, -1, -1, u0, v1);
        }
        MeshData mesh = out.build();
        if (mesh != null) {
            RenderSystem.setShaderTexture(0, atlas);
            BufferUploader.drawWithShader(mesh);
        }
    }

    private static void corner(BufferBuilder out, Spark spark, Vec3 at, Quaternionf facing, float size, float x, float y, float u, float v) {
        Vector3f corner = new Vector3f(x, y, 0).rotate(facing).mul(size).add((float) at.x, (float) at.y, (float) at.z);
        out.addVertex(corner.x, corner.y, corner.z).setUv(u, v).setColor(spark.red, spark.green, spark.blue, spark.alpha).setLight(LightTexture.FULL_BRIGHT);
    }

    // --- Dibujos ---

    private static TextureAtlasSprite icon(Item item) {
        return Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(item).getParticleIcon(ModelData.EMPTY);
    }

    /** Los que diga el paquete de recursos, igual que en una partida. */
    private static List<TextureAtlasSprite> sprites(ParticleType<?> type) {
        ResourceLocation id = BuiltInRegistries.PARTICLE_TYPE.getKey(type);
        TextureAtlas atlas = (TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
        try (Reader in = Minecraft.getInstance().getResourceManager().openAsReader(id.withPath(path -> "particles/" + path + ".json"))) {
            return ParticleDescription.fromJson(GsonHelper.parse(in)).getTextures().stream().map(atlas::getSprite).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
