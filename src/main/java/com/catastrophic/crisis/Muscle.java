package com.catastrophic.crisis;

import com.catastrophic.ModSounds;
import net.minecraft.util.Mth;

/** Crises of the body as a machine: it cramps, shivers, falls over and starves. */
public final class Muscle {
    private Muscle() {}

    /** The knot pulls, you pull back. Too little and it closes, too much and it tears. It jerks without warning. */
    public static final class Stretch extends Crisis {
        public float pull;
        public float speed;
        public float knot = 0.5F;
        public float wanted = 0.5F;
        public int calm = 40;
        public float quality;

        @Override
        protected float play(Moves moves, Vitals s) {
            if (--calm <= 0) {
                calm = 22 + random.nextInt(44);
                wanted = Mth.clamp(wanted + (random.nextBoolean() ? 1 : -1) * (0.18F + random.nextFloat() * 0.24F), 0.14F, 0.86F);
                sound(ModSounds.GRIP.get(), 0.7F, 0.5F);
            }
            knot += (wanted - knot) * 0.13F;
            speed = Mth.clamp(speed + (moves.held() ? 0.0065F : -0.0062F), -0.05F, 0.05F) * 0.96F;
            pull = Mth.clamp(pull + speed, 0, 1);
            if (pull == 0 || pull == 1) speed = 0;
            float off = pull - knot;
            quality = Math.abs(off) < 0.1F ? 1 : Math.abs(off) < 0.2F ? 0 : -0.7F;
            if (off > 0.2F && age % 9 == 0) sound(ModSounds.SCALPEL.get(), 0.7F, 0.3F);
            if (off > 0.2F && age % 3 == 0) bit(68 + spread(26), 24 + spread(14), spread(0.8F), -0.6F, 16, 0xFFE88A78, 0.08F, 1);
            return quality;
        }
    }

    /** Rub: quick turns of the head, left and right. Each one that is wide enough strikes a spark. */
    public static final class Rub extends Crisis {
        public float warmth = 0.2F;
        public float run;
        public float place;

        @Override
        protected float play(Moves moves, Vitals s) {
            warmth = Math.max(0, warmth - 0.011F - (1 - grip) * 0.004F);
            place = Mth.clamp(place * 0.8F + moves.turn() * 0.9F, -24, 24);
            float turn = moves.turn();
            if (turn != 0 && Math.signum(turn) != Math.signum(run)) {
                if (Math.abs(run) > 5) {
                    warmth = Math.min(1.1F, warmth + 0.085F);
                    sound(ModSounds.SWAB.get(), 0.8F + warmth * 0.4F, 0.5F);
                    for (int i = 0; i < 3 + warmth * 12; i++) bit(68 + place + spread(4), 32, spread(1.3F), -0.4F - random.nextFloat() * 1.3F, 18, random.nextBoolean() ? 0xFFFFC46A : 0xFFE8702E, 0.02F, 1);
                }
                run = 0;
            }
            run += turn;
            if (age % 34 == 0) sound(ModSounds.TEETH.get(), 1, 0.5F * (1.1F - warmth));
            return warmth > 0.55F ? 1 : warmth * 2 - 0.6F;
        }
    }

    /** The world rolls over and drags the head along. Turn against it. */
    public static final class Balance extends Crisis {
        public float tilt = 0.1F;
        public float drift;

        @Override
        protected float play(Moves moves, Vitals s) {
            drift += 0.0026F * Mth.sin(age * 0.05F) + 0.0021F * Mth.sin(age * 0.13F + 1) + tilt * (0.0013F + 0.0009F * (1 - grip)) - moves.turn() * 0.0021F;
            if (random.nextInt(75) == 0) { // The floor drops.
                drift += random.nextBoolean() ? 0.035F : -0.035F;
                sound(ModSounds.BALANCE.get(), 0.9F, 0.7F);
            }
            drift = Mth.clamp(drift * 0.96F, -0.06F, 0.06F);
            tilt = Mth.clamp(tilt + drift, -1, 1);
            if (Math.abs(tilt) == 1) drift = 0;
            if (age % 46 == 1) sound(ModSounds.SPIN.get(), 0.85F + Math.abs(tilt) * 0.4F, 0.25F + 0.4F * Math.abs(tilt));
            return 1 - Math.abs(tilt) * 2.6F;
        }

        @Override
        public float lean(float partialTick) {
            return (tilt + drift * partialTick) * 48;
        }

        @Override
        public float turn() {
            return tilt * 1.5F;
        }

        @Override
        public float nod() {
            return 0.5F * Mth.sin(age * 0.11F) * Math.abs(tilt);
        }
    }

    /** Pain jerks the head away from where it looked. Bring it back, and do not walk. With a stroke, one side pulls all the time. */
    public static final class Still extends Crisis {
        public final boolean lopsided;
        public float yaw;
        public float pitch;
        public float turn;
        public float nod;
        public float off;
        public float squeeze;
        public float quality;

        Still(boolean lopsided) {
            this.lopsided = lopsided;
        }

        @Override
        protected void begin(Moves moves) {
            yaw = moves.yaw();
            pitch = Mth.clamp(moves.pitch(), -40, 40);
        }

        @Override
        protected float play(Moves moves, Vitals s) {
            turn *= 0.72F;
            nod *= 0.72F;
            squeeze *= 0.94F;
            if (random.nextInt(lopsided ? 60 : 36) == 0) {
                float force = 5 + 5 * (1 - grip);
                turn += random.nextBoolean() ? force : -force;
                nod += spread(force * 0.6F);
                squeeze = 1;
                sound(lopsided ? ModSounds.NERVE_ZAP.get() : ModSounds.LUNG_STRAIN.get(), 0.8F, 0.5F);
            }
            if (lopsided) turn += 0.42F * (0.7F + 0.6F * Mth.sin(age * 0.05F)) * (1.4F - grip);
            if (age % 24 == 0) sound(ModSounds.HEARTBEAT.get(), lopsided ? 0.8F : 1.1F, 0.6F);
            float dx = Mth.degreesDifference(moves.yaw(), yaw), dy = moves.pitch() - pitch;
            off = Mth.sqrt(dx * dx + dy * dy);
            quality = off < 4.5F ? 1 : off < 9 ? 0.1F : -0.6F;
            if (moves.speed() > 0.05F) quality = Math.min(quality, -0.5F);
            return quality;
        }

        @Override
        public float turn() {
            return turn;
        }

        @Override
        public float nod() {
            return nod;
        }
    }

    /** Nothing but food helps. */
    public static final class Hunger extends Crisis {
        @Override
        protected float play(Moves moves, Vitals s) {
            if (age % 60 == 5) sound(ModSounds.STOMACH.get(), 1, 0.7F);
            return 0;
        }

        @Override
        public float lean(float partialTick) {
            return Mth.sin((age + partialTick) * 0.04F) * (1 - grip) * 5;
        }
    }
}
