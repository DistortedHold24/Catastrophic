package com.catastrophic.crisis;

import com.catastrophic.health.HealthState;
import com.catastrophic.health.Response;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * One way to fight an episode, played while the world goes on. It measures what the player does each tick. The client
 * plays it for the picture and the server plays it again from the same moves to decide how well it went, so everything
 * here comes from the seed, the moves and the vitals alone. The pictures are in client/episode.
 */
public abstract class Crisis {
    public static final int W = 136;
    public static final int H = 48;

    /**
     * What the player did in one tick. Turn and nod are degrees of the view, without what the crisis itself moved.
     *
     * @param arrow 0 up, then clockwise, -1 for none
     * @param eye where the player looks from, only for crises that put something into the world
     */
    public record Moves(boolean held, boolean released, int taps, float turn, float nod, float yaw, float pitch, float speed, int arrow, @Nullable Vec3 eye) {
        public void write(FriendlyByteBuf to) {
            to.writeByte((held ? 1 : 0) | (released ? 2 : 0) | (eye != null ? 4 : 0) | arrow + 1 << 3).writeByte(taps);
            to.writeFloat(turn).writeFloat(nod).writeFloat(yaw).writeFloat(pitch).writeFloat(speed);
            if (eye != null) to.writeDouble(eye.x).writeDouble(eye.y).writeDouble(eye.z);
        }

        public static Moves read(FriendlyByteBuf from) {
            int flags = from.readByte();
            return new Moves((flags & 1) != 0, (flags & 2) != 0, from.readByte(), from.readFloat(), from.readFloat(), from.readFloat(), from.readFloat(),
                    from.readFloat(), Math.min(3, (flags >> 3 & 7) - 1), (flags & 4) != 0 ? new Vec3(from.readDouble(), from.readDouble(), from.readDouble()) : null);
        }

        public boolean finite() {
            return Float.isFinite(turn + nod + yaw + pitch + speed) && Math.abs(pitch) <= 90 && (eye == null || Double.isFinite(eye.x + eye.y + eye.z));
        }

        public Moves from(Vec3 where) {
            return new Moves(held, released, taps, turn, nod, yaw, pitch, speed, arrow, where);
        }

        public Moves withSpeed(float faster) {
            return new Moves(held, released, taps, turn, nod, yaw, pitch, faster, arrow, eye);
        }
    }

    /** What a crisis wants to know about the body. */
    public record Vitals(float grip, float heartRate, float lungWater) {
        public static Vitals of(HealthState s) {
            return new Vitals(s.grip, s.heartRate, s.lungWater);
        }
    }

    /** What is heard and seen of it. Nobody listens on the server. */
    public interface Senses {
        Senses NONE = (sound, pitch, volume) -> {};

        void sound(SoundEvent sound, float pitch, float volume);

        default void flare(Vec3 at) {}

        default void dissolve(Vec3 at) {}
    }

    protected final RandomSource random = RandomSource.create();
    public int age;
    /** What the server last said is left, 0 to 1. */
    public float grip = 0.55F;
    /** Drops, crumbs and sparks: x, y, speed and life. */
    public final List<float[]> bits = new ArrayList<>();
    protected Player player;
    protected Senses senses;
    /** The result of one push, felt for a while. */
    private float echo;
    private int echoTicks;

    /** @param count how many crises the patient has had, so that each one is different */
    public static Crisis create(Response response, Player player, int count, Senses senses) {
        Crisis crisis = switch (response) {
            case BREATHE -> new Air.Breathe(false);
            case GASP -> new Air.Breathe(true);
            case COUGH -> new Air.Cough();
            case HOLD -> new Air.Hold();
            case SWALLOW -> new Air.Swallow();
            case PRESS -> new Blood.Press();
            case PINCH -> new Blood.Pinch();
            case RISE -> new Blood.Rise();
            case CATCH -> new Blood.Catch();
            case BEAT -> new Blood.Ember();
            case STRETCH -> new Muscle.Stretch();
            case RUB -> new Muscle.Rub();
            case BALANCE -> new Muscle.Balance();
            case STILL -> new Muscle.Still(false);
            case LOPSIDED -> new Muscle.Still(true);
            case FOCUS -> new Mind.Focus();
            case TRUTH -> new Mind.Truth();
            case DARK -> new Mind.Dark();
            case MIRROR -> new Mind.Mirror();
            case EAT -> new Muscle.Hunger();
        };
        crisis.random.setSeed(player.getUUID().getLeastSignificantBits() ^ count * 0x9E3779B97F4A7C15L);
        crisis.player = player;
        crisis.senses = senses;
        return crisis;
    }

    public final float tick(Moves moves, Vitals s) {
        if (age == 0) begin(moves);
        age++;
        grip += (s.grip() / 100 - grip) * 0.2F;
        if (echoTicks > 0) echoTicks--;
        bits.removeIf(bit -> {
            bit[0] += bit[2];
            bit[1] += bit[3];
            bit[3] += bit[6];
            return --bit[4] <= 0 || bit[1] > H + 4;
        });
        if (moves.arrow() >= 0) arrow(moves.arrow());
        return Mth.clamp(play(moves, s), -1, 1);
    }

    /** Before the first tick. Random numbers are drawn from here on, not in constructors: only now is the seed known. */
    protected void begin(Moves moves) {}

    /** One tick, from -1 (makes it worse) to 1. */
    protected abstract float play(Moves moves, Vitals s);

    /** Arrow keys: 0 up, then clockwise. */
    protected void arrow(int direction) {}

    public boolean hasStage() {
        return true;
    }

    /** How far the ground tilts, in degrees. */
    public float lean(float partialTick) {
        return 0;
    }

    /** How the crisis turns the head this tick, in degrees. */
    public float turn() {
        return 0;
    }

    public float nod() {
        return 0;
    }

    /** How far the eyes are shut, 0 to 1. */
    public float lids() {
        return 0;
    }

    // --- Parts the crises share ---

    /** What just happened counts for a while. */
    protected void echo(float quality, int ticks) {
        echo = quality;
        echoTicks = ticks;
    }

    public boolean echoing() {
        return echoTicks > 0;
    }

    /** The result of the last push, or this if nothing happened lately. */
    public float echoOr(float otherwise) {
        return echoTicks > 0 ? echo : otherwise;
    }

    protected void sound(SoundEvent sound, float pitch, float volume) {
        senses.sound(sound, pitch, volume);
    }

    protected float spread(float range) {
        return (random.nextFloat() * 2 - 1) * range;
    }

    protected void bit(float x, float y, float dx, float dy, int life, int color, float fall, int size) {
        if (bits.size() < 160) bits.add(new float[] {x, y, dx, dy, life, Float.intBitsToFloat(color), fall, size});
    }
}
