package com.catastrophic.crisis;

import com.catastrophic.ModSounds;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Crises that happen in the head only. That does not make them easier. */
public final class Mind {
    private Mind() {}

    /** A light wanders through the world. Keep looking at it. It gets restless when you do. */
    public static final class Focus extends Crisis {
        public float yaw;
        public float pitch;
        public float dart;
        public float quality;
        public final float[][] trail = new float[10][2];

        @Override
        protected void begin(Moves moves) {
            yaw = moves.yaw();
            pitch = moves.pitch();
            for (float[] each : trail) {
                each[0] = yaw;
                each[1] = pitch;
            }
        }

        @Override
        protected float play(Moves moves, Vitals s) {
            if (random.nextInt(55) == 0) {
                dart = random.nextBoolean() ? 7 : -7;
                sound(ModSounds.STATIC_BURST.get(), 1.3F, 0.3F);
            }
            dart *= 0.86F;
            yaw += 1.5F * Mth.sin(age * 0.037F) + 1.2F * Mth.sin(age * 0.083F + 1) + dart;
            pitch = Mth.clamp(pitch + 0.9F * Mth.cos(age * 0.051F), -45, 40);
            if (age % 2 == 0) {
                System.arraycopy(trail, 0, trail, 1, trail.length - 1);
                trail[0] = new float[] {yaw, pitch};
            }
            if (age % 60 == 1) sound(ModSounds.AURA.get(), 1.1F, 0.4F);
            float off = Mth.sqrt(Mth.square(Mth.degreesDifference(moves.yaw(), yaw)) + Mth.square(moves.pitch() - pitch));
            return quality = off < 6 ? 1 : off < 13 ? 0.2F : -0.6F;
        }

        @Override
        public boolean hasStage() {
            return false;
        }
    }

    /** Lanterns stand around on the ground. One flares with the heartbeat and is there. The others go out when they are stared at. */
    public static final class Truth extends Crisis {
        public static final int COUNT = 5;
        public final Vec3[] places = new Vec3[COUNT];
        /** How bright each one burns, 0 to 1, now and a tick ago. */
        public final float[] glow = new float[COUNT];
        public final float[] glowed = new float[COUNT];
        public final int[] stared = new int[COUNT];
        public int real;
        public int stay = 150;
        public float beat;
        private Vec3 eye;

        @Override
        protected void begin(Moves moves) {
            eye = moves.eye();
            scatter(moves.yaw());
            real = random.nextInt(COUNT);
        }

        public void scatter(float yaw) {
            for (int i = 0; i < COUNT; i++) place(i, yaw + (i - 2) * 34);
        }

        /** Somewhere on the ground in this direction, where it can be seen. */
        public void place(int i, float yaw) {
            // Its own numbers, so that a tile that differs between client and server moves this one lantern and nothing after it.
            RandomSource random = RandomSource.create(this.random.nextLong());
            stared[i] = 0;
            glow[i] = glowed[i] = 0;
            places[i] = null;
            for (int tries = 0; tries < 14 && places[i] == null; tries++) {
                float to = (yaw + (random.nextFloat() * 2 - 1) * (8 + tries * 2)) * Mth.DEG_TO_RAD;
                float far = 8 - tries * 0.45F + random.nextFloat() * 2 - 1;
                Vec3 at = ground(player.level(), eye.x - Mth.sin(to) * far, eye.y - 1.62, eye.z + Mth.cos(to) * far);
                if (at != null && player.level().clip(new ClipContext(eye, at.add(0, 0.3, 0), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) places[i] = at;
            }
        }

        /** The floor at a place near this height, with room to stand on it. */
        @Nullable
        public static Vec3 ground(Level level, double x, double y, double z) {
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int up = 2; up >= -5; up--) {
                at.set(Mth.floor(x), Mth.floor(y) + up, Mth.floor(z));
                if (!level.isLoaded(at)) return null;
                var shape = level.getBlockState(at).getCollisionShape(level, at);
                if (shape.isEmpty()) continue;
                double top = at.getY() + shape.max(Direction.Axis.Y);
                return level.noCollision(new AABB(x - 0.3, top + 0.02, z - 0.3, x + 0.3, top + 1.8, z + 0.3)) ? new Vec3(x, top, z) : null;
            }
            return null;
        }

        @Override
        protected float play(Moves moves, Vitals s) {
            eye = moves.eye();
            Vec3 look = Vec3.directionFromRotation(moves.pitch(), moves.yaw());
            beat += Math.max(45, s.heartRate()) / 1200;
            boolean struck = beat >= 1;
            if (struck) {
                beat -= 1;
                sound(ModSounds.HEARTBEAT.get(), 1, 0.7F);
            }
            // It goes out, and burns somewhere else. So it does when there was no room for it.
            if (--stay <= 0 || places[real] == null && age % 10 == 0) {
                stay = 110 + random.nextInt(80);
                scatter(moves.yaw() + spread(12));
                real = (real + 1 + random.nextInt(COUNT - 1)) % COUNT;
                sound(ModSounds.LIGHT_FLICKER.get(), 1, 0.4F);
            }
            float quality = -0.2F;
            for (int i = 0; i < COUNT; i++) {
                glowed[i] = glow[i];
                if (places[i] == null) continue;
                // The real one flares with the heartbeat, the others in a time of their own.
                float flare = i == real ? Math.max(0, 1 - beat * 2.5F) : Math.max(0, Mth.sin(age * (0.21F + i * 0.05F) + i * 2));
                glow[i] += ((0.25F + 0.75F * flare) * (1 - stared[i] / 26F) - glow[i]) * 0.6F;
                if (i == real ? struck : flare > 0.97F && glowed[i] < glow[i]) senses.flare(places[i].add(0, 0.25, 0));
                Vec3 way = places[i].add(0, 0.25, 0).subtract(eye);
                if (way.normalize().dot(look) < 0.991) {
                    stared[i] = 0;
                    continue;
                }
                quality = i == real ? 1 : -0.8F;
                if (i != real && ++stared[i] > 22) { // It was never there. It is now, somewhere else.
                    sound(random.nextBoolean() ? ModSounds.WHISPER.get() : ModSounds.MURMUR.get(), 1, 0.8F);
                    senses.dissolve(places[i]);
                    place(i, moves.yaw() + (random.nextBoolean() ? 40 : -40));
                }
            }
            if (random.nextInt(60) == 0) sound(ModSounds.MURMUR.get(), 0.8F + random.nextFloat() * 0.4F, 0.4F);
            return quality;
        }

        @Override
        public boolean hasStage() {
            return false;
        }

        @Override
        public float lean(float partialTick) {
            return Mth.sin((age + partialTick) * 0.03F) * (1 - grip) * 9;
        }
    }

    /** Light breaks through in shards. The glow at the edge comes first: shut your eyes in time, and open them again. */
    public static final class Dark extends Crisis {
        public static final int WARN = 16;
        public static final int FLASH = 11;
        public int next = 50;
        public int shut;
        public float lid;
        public boolean burnt;

        @Override
        protected float play(Moves moves, Vitals s) {
            lid = Mth.clamp(lid + (moves.held() ? 0.34F : -0.25F), 0, 1);
            shut = lid > 0.7F ? shut + 1 : 0;
            next--;
            if (next == WARN) sound(ModSounds.SWELL.get(), 1.5F, 0.4F);
            if (next == 0) {
                burnt = false;
                sound(ModSounds.TINNITUS.get(), 1.4F, 0.5F);
            }
            if (next <= 0 && next > -FLASH && lid < 0.7F && !burnt) {
                burnt = true;
                echo(-1, 28);
                sound(ModSounds.FLASH_IN.get(), 1.7F, 0.6F);
            }
            if (next == -FLASH) {
                if (!burnt) echo(1, 40);
                next = WARN + 14 + random.nextInt(50 - Math.round((1 - grip) * 26));
            }
            // Hiding does not help: behind closed lids the pressure grows.
            return echoOr(shut > 26 ? -0.7F : lid < 0.5F ? 0.25F : 0);
        }

        @Override
        public float lids() {
            return lid;
        }

        @Override
        public boolean hasStage() {
            return false;
        }
    }

    /** What the hand that is there does, the other one does the other way round. Show it what to do. */
    public static final class Mirror extends Crisis {
        public int wanted;
        public int left = 70;
        public int time = 70;
        public int flash;
        public boolean right;

        @Override
        protected void begin(Moves moves) {
            wanted = random.nextInt(4);
        }

        @Override
        protected float play(Moves moves, Vitals s) {
            if (flash > 0) flash--;
            if (flash == 0 && --left <= 0) judge(false);
            return echoOr(-0.1F);
        }

        @Override
        protected void arrow(int direction) {
            if (flash > 0) return;
            judge(direction == (wanted % 2 == 0 ? wanted : 4 - wanted));
        }

        public void judge(boolean good) {
            right = good;
            flash = good ? 7 : 14;
            echo(good ? 1 : -0.9F, good ? 34 : 24);
            sound(good ? ModSounds.GRIP.get() : ModSounds.NERVE_ZAP.get(), good ? 1.1F : 0.9F, 0.6F);
            if (!good) for (int i = 0; i < 26; i++) bit(100 + spread(14), 24 + spread(16), spread(1.8F), spread(1.8F), 14, random.nextBoolean() ? 0xFFE8D0FF : 0xFFFF7A6A, 0, 1);
            wanted = random.nextInt(4);
            time = Math.round(34 + 30 * grip);
            left = time;
        }
    }
}
