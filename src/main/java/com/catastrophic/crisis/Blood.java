package com.catastrophic.crisis;

import com.catastrophic.ModSounds;
import net.minecraft.util.Mth;

/** Everything about blood and the thing that moves it. */
public final class Blood {
    private static final int FRESH = 0xFFC4202A;
    private static final int DARK = 0xFF7C1018;

    private Blood() {}

    /** The hole wanders and the cloth slides. The mouse moves the cloth, holding presses it down. */
    public static final class Press extends Crisis {
        public float hole = 68;
        public float cloth = 40;
        public float down;
        public float slick;
        public float quality;
        public float beat;

        @Override
        protected float play(Moves moves, Vitals s) {
            hole = 68 + 44 * Mth.sin(age * 0.017F) + 9 * Mth.sin(age * 0.071F + 2);
            slick = Mth.clamp(slick + (moves.held() ? 0.006F : -0.06F), 0, 1); // The longer it is pressed, the more it slides. Lift it for a moment.
            cloth = Mth.clamp(cloth + moves.turn() * 1.3F + slick * 1.5F * Mth.sin(age * 0.13F), 12, W - 12);
            if (moves.held() && down == 0) sound(ModSounds.GRIP.get(), 1, 0.6F);
            down = Mth.clamp(down + (moves.held() ? 0.25F : -0.3F), 0, 1);
            float off = Math.abs(cloth - hole);
            quality = down < 0.5F ? -0.5F : off < 9 ? 1 : off < 17 ? 0 : -0.7F;
            float rate = Math.max(50, s.heartRate()) / 1200;
            if (beat + rate >= 1) {
                boolean covered = quality == 1;
                sound(covered ? ModSounds.HEARTBEAT.get() : ModSounds.BLOOD_SPURT.get(), 1, covered ? 0.4F : 0.6F);
                for (int i = 0; i < (covered ? 4 : 22); i++) {
                    float aside = covered ? (random.nextBoolean() ? 16 : -16) : spread(2);
                    bit(hole + aside, 27, spread(covered ? 0.5F : 0.9F), covered ? 0 : -1.6F - random.nextFloat() * 2.2F, 40, random.nextBoolean() ? FRESH : DARK, 0.13F, 1 + random.nextInt(2));
                }
            }
            beat = (beat + rate) % 1;
            if (slick > 0.8F && age % 12 == 0) sound(ModSounds.SLIP.get(), 1, 0.35F);
            return quality;
        }
    }

    /** Head forward, but not too far, and a cloth under the nose that has to be changed when it is full. */
    public static final class Pinch extends Crisis {
        public float wanted = 32;
        public float pitch;
        public float soaked;
        public float quality;

        @Override
        protected float play(Moves moves, Vitals s) {
            wanted = 34 + 14 * Mth.sin(age * 0.021F);
            pitch = moves.pitch();
            boolean lies = Math.abs(pitch - wanted) < 11;
            soaked = Mth.clamp(soaked + (moves.held() ? 0.0105F : -0.07F), 0, 1);
            quality = !moves.held() ? -0.35F : soaked >= 1 ? -0.6F : lies ? 1 : 0.05F;
            if (moves.held() && soaked == 1 && age % 20 == 0) sound(ModSounds.SQUELCH.get(), 1.2F, 0.4F);
            if ((!moves.held() || soaked >= 1) && age % 5 == 0) bit(67 + spread(1.5F) + pitch * 0.1F, 29 + pitch * 0.12F, spread(0.15F), 0.2F, 40, FRESH, 0.12F, 2);
            if (!moves.held() && age % 14 == 0) sound(ModSounds.DRIP.get(), 1, 0.5F);
            if (moves.taps() > 0) sound(ModSounds.PAPER.get(), 1, 0.4F);
            return quality;
        }
    }

    /** The blood is in the legs. Each push sends it up, and one on the beat sends it much further. */
    public static final class Rise extends Crisis {
        public static final int BEAT = 17;
        public float up = 0.5F;
        public float shove;

        @Override
        protected float play(Moves moves, Vitals s) {
            up = Math.max(0, up - 0.013F - (1 - grip) * 0.004F);
            if (moves.taps() > 0) {
                int phase = age % BEAT;
                boolean on = Math.min(phase, BEAT - phase) <= 3;
                up = Math.min(1.05F, up + (on ? 0.29F : 0.05F));
                shove = on ? 1 : 0.4F;
                sound(on ? ModSounds.COMPRESSION.get() : ModSounds.SLIP.get(), on ? 1.1F : 0.8F, on ? 0.6F : 0.3F);
                if (on) for (int i = 0; i < 16; i++) bit(12 + random.nextInt(30), 24 + spread(8), 1.5F + random.nextFloat() * 2.4F, spread(0.3F), 20, FRESH, 0, 1);
            }
            shove *= 0.8F;
            if (age % BEAT == 0) sound(ModSounds.HEARTBEAT.get(), 0.9F, 0.45F);
            return up > 0.55F ? 1 : up * 1.8F - 0.75F;
        }

        @Override
        public float lids() {
            return Mth.clamp(0.72F - up * 0.75F, 0, 0.8F);
        }

        @Override
        public float lean(float partialTick) {
            return Mth.sin((age + partialTick) * 0.05F) * (1 - up) * 6;
        }
    }

    /** The heart stumbles. Catch every beat that is one, and leave alone the ones that are not. */
    public static final class Catch extends Crisis {
        public static final int LINE = 48;
        /** Position and whether it is real. */
        public final float[][] beats = new float[6][2];
        public float squeeze;
        public int flash;

        @Override
        protected void begin(Moves moves) {
            float x = W;
            for (float[] beat : beats) {
                x += gap();
                beat[0] = x;
                beat[1] = 1;
            }
        }

        public float gap() {
            return 24 + random.nextInt(30);
        }

        @Override
        protected float play(Moves moves, Vitals s) {
            float speed = 1.35F + (1 - grip) * 0.75F;
            squeeze *= 0.82F;
            if (flash > 0) flash--;
            float[] near = null;
            for (float[] beat : beats) {
                beat[0] -= speed;
                if (beat[1] >= 0 && Math.abs(beat[0] - LINE) < 7 && (near == null || Math.abs(beat[0] - LINE) < Math.abs(near[0] - LINE))) near = beat;
                if (beat[1] == 1 && beat[0] < LINE - 7) {
                    beat[1] = -2; // Missed.
                    echo(-0.7F, 14);
                    sound(ModSounds.SLIP.get(), 0.7F, 0.4F);
                }
                if (beat[0] < -12) {
                    float last = 0;
                    for (float[] other : beats) last = Math.max(last, other[0]);
                    beat[0] = Math.max(W, last) + gap();
                    beat[1] = random.nextFloat() < 0.28F ? 0 : 1;
                }
            }
            if (moves.taps() > 0) {
                boolean good = near != null && near[1] == 1;
                squeeze = 1;
                flash = 6;
                echo(good ? 1 : -1, good ? 30 : 20);
                sound(good ? ModSounds.HEARTBEAT.get() : ModSounds.HEART_STOP.get(), good ? 1.05F : 1.5F, good ? 0.9F : 0.5F);
                if (near != null) near[1] = good ? -1 : -2;
            }
            return echoOr(-0.1F);
        }
    }

    /** All that is left is an ember in the dark. It glows for a moment with each breath of air: blow on it then. */
    public static final class Ember extends Crisis {
        public float phase;
        public float glow = 0.4F;
        public boolean hit;

        @Override
        protected float play(Moves moves, Vitals s) {
            float rate = 1F / (24 + (1 - grip) * 10);
            phase += rate;
            glow *= 0.975F;
            if (phase >= 1) {
                phase -= 1;
                sound(ModSounds.HEARTBEAT.get(), 0.75F, 0.35F);
                hit = false;
            }
            if (moves.taps() > 0) {
                float off = Math.min(phase, 1 - phase) / rate;
                boolean on = off <= 4 && !hit;
                hit = true;
                echo(on ? 1 : -0.7F, 28);
                if (on) glow = Math.min(1.2F, glow + 0.35F);
                sound(on ? ModSounds.HEARTBEAT.get() : ModSounds.SLIP.get(), on ? 1 : 0.6F, on ? 0.9F : 0.4F);
                if (on) for (int i = 0; i < 18; i++) bit(68 + spread(8), 30 + spread(4), spread(0.6F), -0.3F - random.nextFloat() * 0.9F, 34, random.nextBoolean() ? 0xFFFFC070 : 0xFFE0602C, -0.004F, 1);
            }
            return echoOr(-0.1F);
        }
    }
}
