package com.catastrophic.client;

import com.catastrophic.Config;
import com.catastrophic.ModSounds;
import com.catastrophic.crisis.Mind;
import com.catastrophic.health.Episode;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Lobe;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;

/**
 * What is not there. Creatures and sounds that only this client knows about, made from the same pieces as real ones, so
 * that nothing gives them away until they are touched. They never hurt anyone and the server never hears of them.
 */
public final class Phantoms {
    /** Entity numbers no server hands out. */
    private static int nextId = -7_000_000;
    private static final int MOST = 3;

    private enum Habit { APPROACH, STAND, HISS }

    private static final class Phantom {
        final LivingEntity body;
        final Habit habit;
        int age;
        int near;

        Phantom(LivingEntity body, Habit habit) {
            this.body = body;
            this.habit = habit;
        }
    }

    private static final List<Phantom> phantoms = new ArrayList<>();
    private static int quiet = 200;

    private Phantoms() {}

    /** How far the mind has come loose, 0 to 1. */
    static float strength(HealthState s) {
        if (!Config.HALLUCINATIONS.get() || s.unconscious) return 0;
        float mind = Math.max(s.brain.delirium / 90, Math.max(s.aftermath(Episode.DELIRIUM), s.episode == Episode.DELIRIUM ? 0.8F : 0));
        float worn = Math.max((s.stress - 60) / 90, Math.max((10 - s.energy) / 14, (s.daysAwake() - 4) / 5));
        float hurt = Math.max((s.brain.lobe(Lobe.TEMPORAL) - 12) / 130, Math.max((80 - s.brain.integrity) / 160, (s.brain.cte - 30) / 140));
        return Mth.clamp(Math.max(mind, Math.max(worn, hurt)), 0, 1);
    }

    /** For the showcase: something appears now. */
    public static void appear(LocalPlayer player) {
        appear(player.clientLevel, player, player.getRandom(), 1);
    }

    static void clear() {
        for (Phantom phantom : phantoms) phantom.body.discard();
        phantoms.clear();
        quiet = 200;
    }

    static void tick(LocalPlayer player, HealthState s) {
        ClientLevel level = player.clientLevel;
        float strength = strength(s);
        phantoms.removeIf(phantom -> {
            if (phantom.body.level() == level && !phantom.body.isRemoved() && strength > 0 && live(level, player, phantom)) return false;
            phantom.body.discard();
            return true;
        });
        if (strength <= 0.04F || Minecraft.getInstance().screen != null || --quiet > 0) return;
        RandomSource random = player.getRandom();
        // From one a minute in a tired mind to one every five seconds in a broken one.
        quiet = Math.round(Mth.lerp(strength, 1300, 110) * (0.5F + random.nextFloat()));
        int kind = random.nextInt(100);
        if (kind < 34 && strength > 0.15F && phantoms.size() < MOST) appear(level, player, random, strength);
        else if (kind < 42 && strength > 0.3F) sting(level, player, random);
        else hear(level, player, random, strength);
    }

    /** A pain that has no cause. */
    private static void sting(ClientLevel level, LocalPlayer player, RandomSource random) {
        player.animateHurt(random.nextFloat() * 360);
        level.playLocalSound(player.getX(), player.getY(), player.getZ(), random.nextBoolean() ? SoundEvents.PLAYER_HURT : SoundEvents.ARROW_HIT_PLAYER, SoundSource.PLAYERS, 1, 1, false);
    }

    private static void hear(ClientLevel level, LocalPlayer player, RandomSource random, float strength) {
        // Behind, where nobody can check.
        float yaw = (player.getYRot() + 180 + (random.nextFloat() - 0.5F) * 150) * Mth.DEG_TO_RAD;
        double far = 2.5 + random.nextFloat() * 7;
        Vec3 at = player.position().add(-Mth.sin(yaw) * far, 0.5, Mth.cos(yaw) * far);
        SoundEvent[] world = {SoundEvents.CREEPER_PRIMED, SoundEvents.ZOMBIE_AMBIENT, SoundEvents.SKELETON_AMBIENT, SoundEvents.SPIDER_AMBIENT, SoundEvents.CHEST_OPEN,
                SoundEvents.WOODEN_DOOR_OPEN, SoundEvents.WOODEN_DOOR_CLOSE, SoundEvents.STONE_BREAK, SoundEvents.STONE_PLACE, SoundEvents.ARROW_SHOOT,
                SoundEvents.GENERIC_EAT, SoundEvents.TNT_PRIMED, SoundEvents.ENDERMAN_STARE, SoundEvents.ITEM_BREAK, SoundEvents.LADDER_STEP, SoundEvents.GRAVEL_FALL};
        SoundEvent[] own = {ModSounds.MURMUR.get(), ModSounds.FOOTFALL.get(), ModSounds.KNOCK.get(), ModSounds.NAME_CALLED.get(), ModSounds.WHISPER.get(),
                ModSounds.BREATH_BEHIND.get(), ModSounds.HUM.get(), ModSounds.SCREAM.get()};
        boolean ordinary = random.nextFloat() < 0.6F;
        SoundEvent sound = ordinary ? world[random.nextInt(world.length)] : own[random.nextInt(strength > 0.4F ? own.length : own.length - 1)];
        level.playLocalSound(at.x, at.y, at.z, sound, ordinary ? SoundSource.HOSTILE : SoundSource.AMBIENT, sound == ModSounds.SCREAM.get() ? 0.4F : 0.9F, 0.94F + random.nextFloat() * 0.12F, false);
    }

    private static void appear(ClientLevel level, LocalPlayer player, RandomSource random, float strength) {
        int kind = random.nextInt(strength > 0.35F ? 6 : 4);
        EntityType<? extends LivingEntity> type = switch (kind) {
            case 0, 1 -> EntityType.ZOMBIE;
            case 2 -> EntityType.SKELETON;
            case 3 -> EntityType.SPIDER;
            case 4 -> EntityType.CREEPER;
            default -> EntityType.ENDERMAN;
        };
        boolean creeper = type == EntityType.CREEPER;
        // At the edge of the view, or behind for the one that hisses.
        float aside = creeper ? 180 + (random.nextFloat() - 0.5F) * 90 : (random.nextBoolean() ? 1 : -1) * (38 + random.nextFloat() * 40);
        float yaw = (player.getYRot() + aside) * Mth.DEG_TO_RAD;
        double far = creeper ? 3 + random.nextFloat() * 2 : 9 + random.nextFloat() * 10;
        Vec3 at = Mind.Truth.ground(level, player.getX() - Mth.sin(yaw) * far, player.getY(), player.getZ() + Mth.cos(yaw) * far);
        LivingEntity body = at == null ? null : type.create(level);
        if (body == null) return;
        body.setId(--nextId);
        body.moveTo(at.x, at.y, at.z, player.getYRot() + aside + 180, 0);
        body.yHeadRot = body.yBodyRot = body.getYRot();
        level.putNonPlayerEntity(nextId, body);
        phantoms.add(new Phantom(body, creeper ? Habit.HISS : kind == 5 || random.nextInt(3) == 0 ? Habit.STAND : Habit.APPROACH));
        if (creeper) {
            ((Creeper) body).setSwellDir(1);
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.CREEPER_PRIMED, SoundSource.HOSTILE, 1, 0.5F, false);
        }
    }

    /** One tick of not being there. @return false once it is gone */
    private static boolean live(ClientLevel level, LocalPlayer player, Phantom phantom) {
        LivingEntity body = phantom.body;
        phantom.age++;
        Vec3 way = player.position().subtract(body.position());
        double distance = way.horizontalDistance();
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        Vec3 eye = body.getEyePosition().subtract(player.getEyePosition()).normalize();
        boolean watched = player.getViewVector(1).dot(eye) > 0.96;
        switch (phantom.habit) {
            case HISS -> {
                if (phantom.age < 28) return true;
                // It goes off. Nothing happens.
                level.playLocalSound(body.getX(), body.getY(), body.getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.4F, 0.9F, false);
                Perception.daze();
                return false;
            }
            case STAND -> {
                body.lerpHeadTo(yaw, 3);
                phantom.near = watched ? phantom.near + 1 : 0;
                // Looking at it for a moment is enough. Then there was never anything.
                if (phantom.near > 16) level.playLocalSound(body.getX(), body.getEyeY(), body.getZ(), ModSounds.STATIC_BURST.get(), SoundSource.AMBIENT, 0.5F, 0.8F, false);
                return phantom.near <= 16 && phantom.age < 500 && distance > 4;
            }
            default -> {
                if (distance < 1.9) {
                    player.animateHurt(0);
                    level.playLocalSound(player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1, 1, false);
                    return false;
                }
                Vec3 step = new Vec3(way.x, 0, way.z).normalize().scale(0.115);
                Vec3 next = Mind.Truth.ground(level, body.getX() + step.x, body.getY(), body.getZ() + step.z);
                if (next == null || next.y - body.getY() > 1.3) return phantom.age < 200 && ++phantom.near < 40;
                body.lerpTo(next.x, next.y, next.z, yaw, 0, 2, false);
                body.lerpHeadTo(yaw, 2);
                if (phantom.age % 90 == 20 && body instanceof net.minecraft.world.entity.Mob mob) mob.playAmbientSound();
                return phantom.age < 500 && distance < 32;
            }
        }
    }

    /** @return whether this was only imagined; then it is gone now */
    static boolean touch(Entity entity) {
        for (Phantom phantom : phantoms) {
            if (phantom.body != entity) continue;
            Vfx.dissolve(phantom.body);
            entity.level().playLocalSound(entity.getX(), entity.getY(), entity.getZ(), ModSounds.STATIC_BURST.get(), SoundSource.AMBIENT, 0.9F, 0.8F, false);
            entity.discard();
            return true;
        }
        return false;
    }
}
