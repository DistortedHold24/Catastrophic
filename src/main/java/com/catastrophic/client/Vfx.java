package com.catastrophic.client;

import com.catastrophic.Catastrophic;
import com.catastrophic.ClientConfig;
import com.catastrophic.ModParticles;
import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.LimbState;
import com.catastrophic.network.Network;
import java.awt.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;
import team.lodestar.lodestone.handlers.ScreenshakeHandler;
import team.lodestar.lodestone.systems.easing.Easing;
import team.lodestar.lodestone.systems.particle.SimpleParticleOptions;
import team.lodestar.lodestone.systems.particle.builder.WorldParticleBuilder;
import team.lodestar.lodestone.systems.particle.data.GenericParticleData;
import team.lodestar.lodestone.systems.particle.data.color.ColorParticleData;
import team.lodestar.lodestone.systems.particle.data.spin.SpinParticleData;
import team.lodestar.lodestone.systems.particle.render_types.LodestoneWorldParticleRenderType;
import team.lodestar.lodestone.systems.particle.world.behaviors.components.DirectionalBehaviorComponent;
import team.lodestar.lodestone.systems.particle.world.behaviors.components.SparkBehaviorComponent;
import team.lodestar.lodestone.systems.particle.world.type.LodestoneWorldParticleType;
import team.lodestar.lodestone.systems.screenshake.ScreenshakeInstance;

/** Everything the body does to the world around it: blood, bone, sparks, breath, decay. Built on Lodestone particles. */
public final class Vfx {
    private static final Color FRESH = new Color(176, 18, 26);
    private static final Color DRIED = new Color(72, 8, 12);
    private static final double SIGHT = 32;
    /** Middle of each part on the standing model, in pixels: to the player's left, and up from the soles. Order of BodyPart. */
    private static final float[][] PLACES = {{0, 28}, {0, 20.5F}, {0, 14.5F}, {6, 21}, {6, 15}, {-6, 21}, {-6, 15}, {2, 9.5F}, {2, 5}, {2, 1.5F}, {-2, 9.5F}, {-2, 5}, {-2, 1.5F}};

    private Vfx() {}

    @Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    static final class Providers {
        @SubscribeEvent
        static void register(RegisterParticleProvidersEvent event) {
            for (RegistryObject<LodestoneWorldParticleType> type : java.util.List.of(ModParticles.BLOOD, ModParticles.SPLAT, ModParticles.BONE, ModParticles.ARC,
                    ModParticles.SPARK, ModParticles.PULSE, ModParticles.BREATH, ModParticles.MIASMA, ModParticles.STAR,
                    ModParticles.MOTE, ModParticles.FLAKE)) {
                event.registerSpriteSet(type.get(), LodestoneWorldParticleType.Factory::new);
            }
        }
    }

    /** Where a part of a player is in the world, near enough for a drop of blood. */
    static Vec3 at(Player player, BodyPart part) {
        float[] place = PLACES[part.ordinal()];
        float yaw = player.yBodyRot * Mth.DEG_TO_RAD;
        Vec3 left = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
        Vec3 ahead = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        double unit = 0.9375 / 16;
        if (player.getPose() == Pose.SWIMMING) return player.position().add(left.scale(place[0] * unit)).add(ahead.scale((place[1] - 16) * unit)).add(0, 0.25, 0);
        return player.position().add(left.scale(place[0] * unit)).add(0, place[1] * unit * player.getBbHeight() / 1.8, 0).add(ahead.scale(0.12));
    }

    private static float spread(RandomSource random, float range) {
        return (random.nextFloat() - 0.5F) * 2 * range;
    }

    private static WorldParticleBuilder particle(RegistryObject<LodestoneWorldParticleType> type, Color from, Color to, float alpha, float size, float end, int life) {
        return WorldParticleBuilder.create(type)
                .setRenderType(LodestoneWorldParticleRenderType.TRANSPARENT)
                .setSpritePicker(SimpleParticleOptions.ParticleSpritePicker.RANDOM_SPRITE)
                .setColorData(ColorParticleData.create(from, to).build())
                .setTransparencyData(GenericParticleData.create(alpha, alpha, 0).setEasing(Easing.LINEAR, Easing.QUINTIC_IN).build())
                .setScaleData(GenericParticleData.create(size, end).build())
                .setLifetime(life);
    }

    /** A drop of blood that falls, and leaves a stain where it lands, on the floor or on a wall. */
    private static void drop(ClientLevel level, Vec3 at, Vec3 motion, float size) {
        fluid(level, at, motion, size, FRESH, DRIED, true);
    }

    private static void fluid(ClientLevel level, Vec3 at, Vec3 motion, float size, Color from, Color to, boolean stains) {
        if (spared(level)) return;
        RandomSource random = level.random;
        double[] speed = {motion.x, motion.z};
        particle(ModParticles.BLOOD, from, to, 1, size, size * 0.8F, 60 + random.nextInt(40))
                .setNaturalLighting().setGravityStrength(1).setFrictionStrength(0.975F).setNoClip(false)
                .addTickActor(drop -> {
                    if (drop.getAge() < 2) return;
                    boolean landed = drop.getY() == drop.getYOld();
                    boolean east = Math.abs(speed[0]) > 0.02 && drop.getXMotion() == 0, south = Math.abs(speed[1]) > 0.02 && drop.getZMotion() == 0;
                    if (landed || east || south) {
                        if (stains && random.nextInt(3) > 0) {
                            Vec3 wall = landed ? null : new Vec3(east ? -Math.signum(speed[0]) : 0, 0, east ? 0 : -Math.signum(speed[1]));
                            if (landed) splat(level, drop.getParticlePosition().add(0, 0.1, 0), size * (1.6F + random.nextFloat() * 1.6F));
                            else stain(level, drop.getParticlePosition().add(wall.scale(-0.02)), wall, size * (1.5F + random.nextFloat() * 1.5F));
                        }
                        drop.remove();
                    }
                    speed[0] = drop.getXMotion();
                    speed[1] = drop.getZMotion();
                })
                .setMotion(motion.x, motion.y, motion.z).spawn(level, at.x, at.y, at.z);
    }

    private static void mist(ClientLevel level, Vec3 at, Vec3 motion, Color color, float size) {
        if (spared(level)) return;
        particle(ModParticles.BREATH, color, color.darker(), 0.55F, size * 0.5F, size, 14 + level.random.nextInt(10))
                .setNaturalLighting().setFrictionStrength(0.86F)
                .setSpinData(SpinParticleData.createRandomDirection(level.random, 0.06F, 0).build())
                .setMotion(motion.x, motion.y, motion.z).spawn(level, at.x, at.y, at.z);
    }

    /** With reduced effects, two of three particles are left out. */
    private static boolean spared(ClientLevel level) {
        return ClientConfig.reducedEffects() && level.random.nextInt(3) > 0;
    }

    /** A stain on the ground below. */
    private static void splat(ClientLevel level, Vec3 from, float size) {
        BlockHitResult ground = level.clip(new ClipContext(from, from.add(0, -3, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, null));
        if (ground.getType() == HitResult.Type.MISS || !level.getFluidState(ground.getBlockPos()).isEmpty()) return;
        stain(level, ground.getLocation(), new Vec3(0, 1, 0), size);
    }

    /** Lies flat on a surface that faces the given way, spreads, dries and fades. */
    private static void stain(ClientLevel level, Vec3 at, Vec3 up, float size) {
        // Each stain lies a hair higher than the last, so that overlapping ones do not flicker.
        double lift = 0.012 + level.random.nextInt(40) * 0.0004;
        WorldParticleBuilder.create(ModParticles.SPLAT, new DirectionalBehaviorComponent(up))
                .setRenderType(LodestoneWorldParticleRenderType.TRANSPARENT).setNaturalLighting().disableCull()
                .setColorData(ColorParticleData.create(FRESH, DRIED).build())
                .setTransparencyData(GenericParticleData.create(0.95F, 0.9F, 0).setEasing(Easing.LINEAR, Easing.QUINTIC_IN).build())
                .setScaleData(GenericParticleData.create(size * 0.4F, size, size).setCoefficient(8).setEasing(Easing.QUINTIC_OUT, Easing.LINEAR).build())
                .setSpinData(SpinParticleData.create(0).setSpinOffset(level.random.nextInt(4) * Mth.HALF_PI).build())
                .setLifetime(700 + level.random.nextInt(500)).spawn(level, at.x + up.x * lift, at.y + up.y * lift, at.z + up.z * lift);
    }

    /** A line of light, or of blood, drawn out along its own flight. */
    private static void streak(ClientLevel level, Vec3 at, Vec3 motion, Color from, Color to, boolean glows, float width, float length, int life) {
        if (spared(level)) return;
        var builder = WorldParticleBuilder.create(ModParticles.MOTE, new SparkBehaviorComponent(GenericParticleData.create(length, length * 0.3F).build()))
                .setRenderType(glows ? LodestoneWorldParticleRenderType.ADDITIVE : LodestoneWorldParticleRenderType.TRANSPARENT)
                .setColorData(ColorParticleData.create(from, to).build())
                .setTransparencyData(GenericParticleData.create(1, 0.9F, 0).build())
                .setScaleData(GenericParticleData.create(width, width * 0.5F).build())
                .setGravityStrength(glows ? 0.35F : 1).setFrictionStrength(glows ? 0.9F : 0.97F).setLifetime(life)
                .setMotion(motion.x, motion.y, motion.z);
        if (glows) builder.setFullBrightLighting();
        else builder.setNaturalLighting();
        builder.spawn(level, at.x, at.y, at.z);
    }

    /** Something that was never there falls apart. */
    public static void dissolve(Entity body) {
        dissolve(body.position(), body.getBbWidth(), body.getBbHeight(), 70);
    }

    public static void dissolve(Vec3 foot, float width, float height, int count) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            Vec3 at = foot.add(spread(random, width / 2), random.nextFloat() * height, spread(random, width / 2));
            particle(ModParticles.MOTE, i % 4 == 0 ? new Color(190, 170, 220) : new Color(44, 40, 52), new Color(10, 8, 14), 1, 0.1F, 0.02F, 14 + random.nextInt(26))
                    .setNaturalLighting().setGravityStrength(-0.06F).setFrictionStrength(0.9F)
                    .setMotion(spread(random, 0.05F), random.nextFloat() * 0.05, spread(random, 0.05F)).spawn(level, at.x, at.y, at.z);
        }
    }

    /** A flame leaps up in its glass. */
    public static void flare(Vec3 at) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        for (int i = 0; i < 5; i++) spark(level, at, ModParticles.MOTE, new Color(255, 214, 120), new Color(214, 92, 30), 0.06F, 14, 0.05F);
    }

    private static void spark(ClientLevel level, Vec3 at, RegistryObject<LodestoneWorldParticleType> type, Color from, Color to, float size, int life, float speed) {
        if (spared(level)) return;
        RandomSource random = level.random;
        WorldParticleBuilder.create(type)
                .setRenderType(LodestoneWorldParticleRenderType.ADDITIVE).setFullBrightLighting()
                .setSpritePicker(SimpleParticleOptions.ParticleSpritePicker.RANDOM_SPRITE)
                .setColorData(ColorParticleData.create(from, to).build())
                .setTransparencyData(GenericParticleData.create(1, 0.8F, 0).build())
                .setScaleData(GenericParticleData.create(size, size * 0.6F).build())
                .setSpinData(SpinParticleData.create(0).setSpinOffset(random.nextInt(8) * Mth.HALF_PI / 2).build())
                .setFrictionStrength(0.85F).setLifetime(life)
                .setMotion(spread(random, speed), spread(random, speed), spread(random, speed)).spawn(level, at.x, at.y, at.z);
    }

    private static void ring(ClientLevel level, Vec3 at, Color color, float size) {
        WorldParticleBuilder.create(ModParticles.PULSE)
                .setRenderType(LodestoneWorldParticleRenderType.ADDITIVE).setFullBrightLighting()
                .setColorData(ColorParticleData.create(color, color.darker()).build())
                .setTransparencyData(GenericParticleData.create(0.8F, 0).build())
                .setScaleData(GenericParticleData.create(size * 0.2F, size).setEasing(Easing.QUARTIC_OUT).build())
                .setLifetime(14).spawn(level, at.x, at.y, at.z);
    }

    private static void shake(Vec3 at, float strength, int ticks) {
        Minecraft minecraft = Minecraft.getInstance();
        double distance = minecraft.player.position().distanceTo(at);
        float felt = (float) (strength * (1 - distance / 12)) * ClientEvents.cameraMotion();
        if (felt > 0.05F) ScreenshakeHandler.addScreenshake(new ScreenshakeInstance(ticks).setIntensity(felt, 0).setEasing(Easing.CUBIC_OUT));
    }

    /** Shows a sudden effect the server reported. */
    public static void show(int entityId, Network.Effect effect, BodyPart part) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || !(level.getEntity(entityId) instanceof Player player)) return;
        RandomSource random = level.random;
        boolean own = player == minecraft.player;
        Vec3 at = at(player, part);
        Vec3 look = player.getLookAngle();
        Vec3 mouth = player.getEyePosition().add(look.scale(0.35)).add(0, -0.15, 0);
        switch (effect) {
            case BLOOD -> bleed(level, random, at, 9, 0.13F);
            case SPURT -> {
                bleed(level, random, at, 30, 0.26F);
                Vec3 away = at.subtract(player.position()).multiply(1, 0, 1).normalize();
                for (int i = 0; i < 14; i++) {
                    streak(level, at, away.scale(0.1 + random.nextFloat() * 0.22).add(spread(random, 0.1F), 0.08 + random.nextFloat() * 0.2, spread(random, 0.1F)), FRESH, DRIED, false, 0.035F, 0.16F, 16 + random.nextInt(10));
                }
                for (int i = 0; i < 4; i++) splat(level, at.add(spread(random, 0.9F), 0.2, spread(random, 0.9F)), 0.16F + random.nextFloat() * 0.2F);
                shake(at, 0.35F, 8);
            }
            case BONE -> {
                bleed(level, random, at, 5, 0.09F);
                for (int i = 0; i < 7; i++) {
                    particle(ModParticles.BONE, new Color(238, 228, 200), new Color(170, 150, 120), 1, 0.05F, 0.04F, 50)
                            .setNaturalLighting().setGravityStrength(1).setNoClip(false).setFrictionStrength(0.96F)
                            .setSpinData(SpinParticleData.createRandomDirection(random, 0.4F, 0).build())
                            .setMotion(spread(random, 0.12F), 0.1 + random.nextFloat() * 0.12, spread(random, 0.12F)).spawn(level, at.x, at.y, at.z);
                }
                shake(at, 0.4F, 7);
            }
            case HEAD -> {
                Vec3 head = at(player, BodyPart.HEAD);
                if (own) Perception.daze();
                else for (int i = 0; i < 9; i++) spark(level, head, ModParticles.SPARK, new Color(255, 246, 200), new Color(255, 170, 70), 0.09F, 12, 0.22F);
                shake(head, 0.85F, 16);
            }
            case SHOCK -> {
                for (int i = 0; i < 12; i++) {
                    Vec3 near = at.add(spread(random, 0.3F), spread(random, 0.3F), spread(random, 0.3F));
                    spark(level, near, ModParticles.ARC, new Color(200, 236, 255), new Color(70, 120, 255), 0.22F, 3 + random.nextInt(6), 0.03F);
                }
                for (int i = 0; i < 34; i++) {
                    Vec3 push = new Vec3(spread(random, 1), random.nextFloat() * 0.9 - 0.1, spread(random, 1)).normalize().scale(0.16 + random.nextFloat() * 0.3);
                    streak(level, at, push, new Color(255, 255, 255), new Color(70, 140, 255), true, 0.03F, 0.2F, 8 + random.nextInt(8));
                }
                for (int i = 0; i < 9; i++) mist(level, at, new Vec3(spread(random, 0.05F), 0.02 + random.nextFloat() * 0.04, spread(random, 0.05F)), new Color(196, 206, 214), 0.3F);
                for (int i = 1; i <= 3; i++) ring(level, at, new Color(90, 150, 255), 0.36F * i);
                if (own) Perception.jolt();
                shake(at, 0.8F, 10);
            }
            case VOMIT -> {
                for (int i = 0; i < 26; i++) {
                    Vec3 push = look.scale(0.16 + random.nextFloat() * 0.16).add(spread(random, 0.04F), 0.03 + random.nextFloat() * 0.05, spread(random, 0.04F));
                    particle(ModParticles.BLOOD, new Color(170, 158, 70), new Color(104, 92, 44), 1, 0.07F, 0.05F, 60)
                            .setNaturalLighting().setGravityStrength(1).setNoClip(false).setFrictionStrength(0.97F)
                            .setMotion(push.x, push.y, push.z).spawn(level, mouth.x, mouth.y, mouth.z);
                }
            }
            case COUGH -> {
                for (int i = 0; i < 6; i++) mist(level, mouth, look.scale(0.12 + random.nextFloat() * 0.1).add(spread(random, 0.03F), 0, spread(random, 0.03F)), FRESH, 0.22F);
                for (int i = 0; i < 6; i++) drop(level, mouth, look.scale(0.18).add(spread(random, 0.05F), 0.04, spread(random, 0.05F)), 0.035F);
            }
            case COMPRESSION, HEARTBEAT -> ring(level, at.add(0, 0.15, 0), effect == Network.Effect.HEARTBEAT ? new Color(255, 90, 80) : new Color(200, 215, 220), 0.6F);
            case ARTERY -> {
                Vec3 away = at.subtract(player.position()).multiply(1, 0, 1).normalize();
                for (int i = 0; i < 26; i++) {
                    streak(level, at, away.scale(0.18 + random.nextFloat() * 0.2).add(spread(random, 0.05F), 0.14 + random.nextFloat() * 0.18, spread(random, 0.05F)), FRESH, DRIED, false, 0.045F, 0.2F, 20 + random.nextInt(12));
                }
                bleed(level, random, at, 34, 0.24F);
                shake(at, 0.5F, 10);
            }
            case EYE -> {
                Vec3 head = at(player, BodyPart.HEAD);
                if (own) Perception.daze();
                bleed(level, random, head, 10, 0.1F);
                for (int i = 0; i < 8; i++) fluid(level, head, look.scale(0.08).add(spread(random, 0.06F), 0.05, spread(random, 0.06F)), 0.03F, new Color(214, 230, 232), new Color(150, 170, 176), false);
                shake(head, 0.6F, 14);
            }
            case WATER -> {
                for (int i = 0; i < 22; i++) {
                    fluid(level, mouth, look.scale(0.1 + random.nextFloat() * 0.18).add(spread(random, 0.05F), 0.02 + random.nextFloat() * 0.07, spread(random, 0.05F)), 0.045F, new Color(150, 196, 214), new Color(84, 128, 156), false);
                }
                for (int i = 0; i < 6; i++) mist(level, mouth, look.scale(0.1).add(spread(random, 0.03F), 0.01, spread(random, 0.03F)), new Color(206, 226, 232), 0.2F);
                if (player.isUnderWater()) for (int i = 0; i < 30; i++) level.addParticle(net.minecraft.core.particles.ParticleTypes.BUBBLE, mouth.x + spread(random, 0.2F), mouth.y, mouth.z + spread(random, 0.2F), spread(random, 0.1F), 0.25, spread(random, 0.1F));
            }
            case LAPSE -> {
                if (own) Forgetting.lapse();
                else for (int i = 0; i < 18; i++) spark(level, at(player, BodyPart.HEAD), ModParticles.MOTE, new Color(206, 190, 240), new Color(60, 40, 90), 0.06F, 26, 0.05F);
            }
            case NOD -> {
                if (own) HudOverlay.nod(HealthCapability.get(player));
            }
            case STROKE -> {
                Vec3 head = at(player, BodyPart.HEAD);
                if (!own) for (int i = 0; i < 8; i++) spark(level, head, ModParticles.ARC, new Color(214, 170, 255), new Color(90, 40, 180), 0.14F, 8, 0.05F);
                shake(head, 0.5F, 20);
            }
        }
    }

    private static void bleed(ClientLevel level, RandomSource random, Vec3 at, int drops, float speed) {
        for (int i = 0; i < drops; i++) drop(level, at, new Vec3(spread(random, speed), random.nextFloat() * speed * 1.3, spread(random, speed)), 0.03F + random.nextFloat() * 0.045F);
        for (int i = 0; i < drops / 4; i++) mist(level, at, new Vec3(spread(random, speed), spread(random, speed), spread(random, speed)).scale(0.6), FRESH, 0.3F);
        splat(level, at, 0.12F + random.nextFloat() * 0.1F);
    }

    /** What a body gives off all the time: dripping wounds, breath in the cold, rot. */
    static void tick(ClientLevel level, Player viewer) {
        RandomSource random = level.random;
        for (Player player : level.players()) {
            if (player.isSpectator() || player.isInvisible() || !player.isAlive() || player.distanceToSqr(viewer) > SIGHT * SIGHT) continue;
            HealthState s = HealthCapability.get(player);
            for (BodyPart part : BodyPart.ALL) {
                float rate = s.bleedRate(part);
                if (rate > 0.01F && random.nextFloat() < rate * 0.9F) {
                    Vec3 at = at(player, part);
                    boolean pumping = rate > 0.5F && !s.arrested;
                    // An artery spurts with the pulse.
                    float beat = pumping ? Math.max(0, Mth.sin(player.tickCount * s.heartRate / 1200 * Mth.TWO_PI)) * 0.16F : 0;
                    Vec3 out = at.subtract(player.position()).multiply(1, 0, 1).normalize().scale(beat);
                    drop(level, at, player.getDeltaMovement().multiply(0.5, 0, 0.5).add(out.x + spread(random, 0.02F), beat * 0.7, out.z + spread(random, 0.02F)), 0.035F + random.nextFloat() * 0.03F);
                    if (rate > 0.35F && random.nextInt(9) == 0) streak(level, at, out.scale(1.2).add(0, 0.05 + beat * 0.6, 0), FRESH, DRIED, false, 0.03F, 0.12F, 14);
                    if (random.nextFloat() < 0.12F + rate * 0.2F) splat(level, at.add(out.scale(4)).add(spread(random, 0.15F), 0, spread(random, 0.15F)), 0.07F + Math.min(0.22F, rate * 0.2F) * random.nextFloat());
                }
                LimbState limb = s.limb(part);
                float rot = Math.max(limb.infection - 55, limb.necrosis - 25);
                if (rot > 0 && random.nextFloat() < rot * 0.0009F) {
                    Vec3 at = at(player, part);
                    particle(ModParticles.MIASMA, new Color(150, 168, 62), new Color(72, 70, 30), 0.4F, 0.08F, 0.24F, 50)
                            .setNaturalLighting().setSpinData(SpinParticleData.createRandomDirection(random, 0.03F, 0).build())
                            .setMotion(spread(random, 0.01F), 0.015, spread(random, 0.01F)).spawn(level, at.x, at.y, at.z);
                }
            }
            aura(level, random, player, s, player == viewer && Minecraft.getInstance().options.getCameraType().isFirstPerson());
            if (s.temperature < 35.8F && s.respiration > 2 && player.tickCount % Math.max(16, (int) (1200 / s.respiration)) == 0) {
                Vec3 look = player.getLookAngle();
                Vec3 mouth = player.getEyePosition().add(look.scale(0.3)).add(0, -0.12, 0);
                for (int i = 0; i < 3; i++) mist(level, mouth, look.scale(0.05 + i * 0.015).add(0, 0.01, 0), new Color(226, 236, 242), 0.26F);
            }
        }
    }

    /** What others see of an illness. In the first person most of it would only be in the way. */
    private static void aura(ClientLevel level, RandomSource random, Player player, HealthState s, boolean inside) {
        Vec3 head = at(player, BodyPart.HEAD);
        if (!inside && s.brain.concussion > 40 && player.tickCount % 6 == 0) { // Little stars, round and round.
            float angle = player.tickCount * 0.21F;
            Vec3 at = head.add(Mth.cos(angle) * 0.42, 0.34, Mth.sin(angle) * 0.42);
            spark(level, at, ModParticles.STAR, new Color(255, 236, 140), new Color(230, 150, 50), 0.075F, 16, 0);
        }
        if (!inside && s.brain.seizure > 0 && random.nextInt(3) == 0) spark(level, head.add(spread(random, 0.25F), spread(random, 0.25F), spread(random, 0.25F)), ModParticles.ARC, new Color(226, 196, 255), new Color(100, 50, 200), 0.16F, 4, 0.01F);
        if (s.brain.leak > 20 && random.nextInt(50) == 0) fluid(level, head.add(player.getLookAngle().scale(0.2)), Vec3.ZERO, 0.025F, new Color(210, 224, 226), new Color(170, 190, 196), false);
        if (s.temperature > 39.4F && random.nextFloat() < (s.temperature - 39) * 0.03F) {
            mist(level, at(player, BodyPart.THORAX).add(spread(random, 0.3F), 0.3, spread(random, 0.3F)), new Vec3(0, 0.03, 0), new Color(236, 226, 214), 0.24F);
        }
        if (s.temperature < 33.5F && random.nextFloat() < (34 - s.temperature) * 0.03F) {
            Vec3 at = at(player, BodyPart.ALL[random.nextInt(BodyPart.ALL.length)]).add(spread(random, 0.2F), 0.1, spread(random, 0.2F));
            particle(ModParticles.FLAKE, new Color(232, 244, 250), new Color(160, 200, 224), 0.9F, 0.05F, 0.03F, 40)
                    .setNaturalLighting().setGravityStrength(0.05F).setNoClip(false).setSpinData(SpinParticleData.createRandomDirection(random, 0.05F, 0).build())
                    .setMotion(spread(random, 0.01F), 0, spread(random, 0.01F)).spawn(level, at.x, at.y, at.z);
        }
        if ((s.shock > 45 || s.pain > 70) && !inside && random.nextInt(24) == 0) { // Cold sweat.
            fluid(level, head.add(spread(random, 0.22F), spread(random, 0.2F), spread(random, 0.22F)), Vec3.ZERO, 0.02F, new Color(200, 224, 236), new Color(150, 190, 210), false);
        }
    }
}
