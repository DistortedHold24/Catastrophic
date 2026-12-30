package com.catastrophic.crisis;

import com.catastrophic.ModSounds;
import net.minecraft.util.Mth;

/** Everything that has to go in or out through the throat. */
public final class Air {
    private Air() {}

    /** A breath runs towards you as a line. Hold to breathe in, let go to breathe out, and stay on it. The walls come closer when you lose it. */
    public static final class Breathe extends Crisis {
        public static final int HERE = 44;
        public final boolean swollen;
        /** The breath from HERE to the right edge, one value per pixel. */
        public final float[] ahead = new float[W + 1];
        public float phase;
        public int hitch;
        public float air;
        public float speed;
        public float quality;
        public boolean in;

        Breathe(boolean swollen) {
            this.swollen = swollen;
        }

        @Override
        protected void begin(Moves moves) {
            for (int i = 0; i < ahead.length; i++) ahead[i] = next();
        }

        /** In faster than out, now and then with a catch in it. */
        public float next() {
            if (hitch > 0) hitch--;
            else {
                phase = (phase + (0.0105F + (1 - grip) * 0.008F) * (phase < 0.45F ? 1.15F : 0.9F)) % 1;
                if (random.nextInt(70) == 0) hitch = 5 + random.nextInt(9);
            }
            return phase < 0.45F ? 0.5F - 0.5F * Mth.cos(phase / 0.45F * Mth.PI) : 0.5F + 0.5F * Mth.cos((phase - 0.45F) / 0.55F * Mth.PI);
        }

        public float room() {
            return (swollen ? 0.12F : 0.14F) + grip * 0.09F;
        }

        @Override
        protected float play(Moves moves, Vitals s) {
            System.arraycopy(ahead, 1, ahead, 0, ahead.length - 1);
            ahead[ahead.length - 1] = next();
            speed = Mth.clamp(speed + (moves.held() ? 0.0075F : -0.0062F), -0.045F, 0.05F);
            air += speed;
            if (air < 0 || air > 1) speed = 0;
            air = Mth.clamp(air, 0, 1);
            float off = Math.abs(air - ahead[HERE]);
            quality = off < room() ? 1 : off < room() * 1.8F ? 0 : -0.7F;
            boolean rising = ahead[HERE + 1] > ahead[HERE];
            if (rising != in && age > 4) sound(swollen && rising ? ModSounds.LUNG_STRAIN.get() : rising ? ModSounds.BREATH_IN.get() : ModSounds.BREATH_OUT.get(), 0.95F, 0.35F);
            in = rising;
            return quality;
        }
    }

    /** Something sits in the airway. Hold to gather air behind it, let go when the ring in front of it opens. */
    public static final class Cough extends Crisis {
        public static final int CYCLE = 52;
        public float air;
        public float at = 70;
        public float kick;
        public float turn;
        public float clock;

        public float open() {
            return Mth.clamp(Mth.sin(clock / CYCLE * Mth.TWO_PI) * 1.3F + 0.35F, 0, 1);
        }

        @Override
        protected float play(Moves moves, Vitals s) {
            clock += 0.85F + 0.3F * Mth.sin(age * 0.031F) + (1 - grip) * 0.35F;
            if (moves.held()) {
                if (air == 0) sound(ModSounds.LUNG_STRAIN.get(), 1, 0.4F);
                air = Math.min(1.25F, air + 0.036F);
                if (air >= 1.25F) { // Held for too long, it bursts out by itself.
                    air = 0;
                    echo(-0.6F, 16);
                    sound(ModSounds.CHOKE.get(), 0.9F, 0.7F);
                }
            } else if (moves.released() && air > 0.1F) {
                boolean through = open() > 0.55F;
                float force = Math.min(1, air);
                kick = through ? 7 * force : 1.5F;
                echo(through ? 0.35F + 0.65F * force : -0.6F, through ? 30 : 16);
                sound(through ? ModSounds.COUGH.get() : ModSounds.CHOKE.get(), through ? 1 : 1.15F, 0.8F);
                for (int i = 0; i < 26 * force; i++) bit(at - 8, 24 + spread(8), 1.2F + random.nextFloat() * 3, spread(0.5F), 10 + random.nextInt(14), 0xB0DCE8EA, 0, 1);
                if (through) for (int i = 0; i < 6; i++) bit(at + 7, 24 + spread(5), 1 + random.nextFloat() * 2, spread(0.7F), 26, 0xFFB57B45, 0.05F, 1 + random.nextInt(2));
                air = 0;
            } else {
                air = Math.max(0, air - 0.05F);
            }
            float rest = 30 + 84 * grip;
            at += kick + (rest - at) * 0.12F;
            kick *= 0.6F;
            turn += kick * 0.12F;
            return echoOr(-0.15F);
        }
    }

    /**
     * Under water with an empty chest. The lungs cave in and jerk, and each jerk wants to open the mouth: hold it shut then.
     * In between the jaw needs a rest, or it gives way by itself.
     */
    public static final class Hold extends Crisis {
        /** Runs up to 1: the chest caves in, then jerks from JERK on. */
        public static final float JERK = 0.55F;
        public float clock;
        public float pace = 1;
        public float jaw = 1;
        public boolean shut;
        public float water;
        public float quality;
        public float jolt;

        public boolean jerking() {
            return clock > JERK;
        }

        @Override
        protected float play(Moves moves, Vitals s) {
            boolean before = jerking();
            clock += 0.019F * pace * (1.35F - 0.45F * grip);
            if (clock >= 1) {
                clock = 0;
                pace = 0.75F + random.nextFloat() * 0.7F;
            }
            if (jerking() && !before) sound(ModSounds.LUNG_STRAIN.get(), 1.2F, 0.6F);
            // Tired out, the jaw has to recover before it closes again.
            shut = moves.held() && jaw > (shut ? 0 : 0.2F);
            jaw = Mth.clamp(jaw + (shut ? -0.019F : 0.035F), 0, 1);
            boolean leaks = jerking() && !shut;
            if (leaks) {
                for (int i = 0; i < 2; i++) bit(47 + random.nextInt(4), 27 + spread(2), 0.5F + random.nextFloat() * 1.2F, -0.4F - random.nextFloat() * 0.8F, 34, 0xFFCDE8F0, -0.012F, 1 + random.nextInt(3));
                if (age % 9 == 0) sound(ModSounds.CHOKE.get(), 1.1F, 0.5F);
            }
            water += (s.lungWater() / 100 - water) * 0.2F;
            jolt = jerking() && !shut ? spread(0.8F) : 0;
            quality = jerking() ? shut ? 1 : -1 : shut ? 0.1F : 0.5F;
            return quality;
        }

        @Override
        public float nod() {
            return jolt;
        }
    }

    /** It comes up in waves. Swallow each one as it reaches the ring, and only then. */
    public static final class Swallow extends Crisis {
        public static final int RING = 104;
        public final float[] waves = {-20, -70, -130};
        public final float[] speeds = {0.9F, 1.1F, 1.3F};
        public int gulp;
        public float sway;

        @Override
        protected float play(Moves moves, Vitals s) {
            if (gulp > 0) gulp--;
            sway = Mth.sin(age * 0.045F) * (1 - grip);
            int caught = -1;
            for (int i = 0; i < waves.length; i++) {
                // They hesitate and then leap.
                waves[i] += speeds[i] * (0.6F + 0.9F * Math.max(0, Mth.sin(age * 0.09F + i * 2))) * (1.25F - 0.4F * grip);
                if (Math.abs(waves[i] - RING) < 9) caught = i;
                if (waves[i] > W - 6) {
                    echo(-1, 18);
                    sound(ModSounds.GAG.get(), 1, 0.7F);
                    for (int k = 0; k < 24; k++) bit(W - 14 + spread(6), 26 + spread(7), spread(1.4F), -random.nextFloat() * 1.6F, 26, 0xFFA7A046, 0.12F, 1 + random.nextInt(2));
                    send(i);
                }
            }
            if (moves.taps() > 0 && gulp == 0) {
                gulp = 9;
                if (caught >= 0) {
                    echo(1, 30);
                    sound(ModSounds.SWALLOW.get(), 1, 0.7F);
                    for (int k = 0; k < 14; k++) bit(waves[caught], 26 + spread(6), -1 - random.nextFloat() * 1.5F, spread(0.6F), 22, 0xFF8F8A3C, 0.02F, 1);
                    send(caught);
                } else {
                    echo(-0.6F, 14);
                    sound(ModSounds.STOMACH.get(), 1.2F, 0.6F);
                }
            }
            if (age % 70 == 10) sound(ModSounds.STOMACH.get(), 0.9F, 0.45F);
            return echoOr(-0.05F);
        }

        public void send(int i) {
            float last = 0;
            for (float wave : waves) last = Math.min(last, wave);
            waves[i] = Math.min(-12, last - 34 - random.nextInt(46));
            speeds[i] = 0.75F + random.nextFloat() * 0.8F;
        }

        @Override
        public float lean(float partialTick) {
            return sway * 7;
        }
    }
}
