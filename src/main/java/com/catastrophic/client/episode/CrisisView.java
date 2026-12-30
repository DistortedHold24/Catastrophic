package com.catastrophic.client.episode;

import com.catastrophic.client.Draw;
import com.catastrophic.client.minigame.Props;
import com.catastrophic.crisis.Air;
import com.catastrophic.crisis.Blood;
import com.catastrophic.crisis.Crisis;
import com.catastrophic.crisis.Mind;
import com.catastrophic.crisis.Muscle;
import com.catastrophic.health.Response;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** The picture of a Crisis: a small stage that shows the inside of the body, or the whole view. It only looks and never changes anything. */
public abstract class CrisisView<C extends Crisis> {
    protected static final int W = Crisis.W;
    protected static final int H = Crisis.H;
    protected static final int INK = 0xFF0A0D0E;
    protected static final int PALE = 0xFFE6E3D8;

    /** Where the player looks, for the crises that put something into the world. */
    public record View(float yaw, float pitch, int width, int height, float unit) {
        float x(float at) {
            return width / 2F + Mth.degreesDifference(yaw, at) * unit;
        }

        float y(float at) {
            return height / 2F + (at - pitch) * unit;
        }
    }

    protected final C c;
    /** For flicker only. The crisis has its own, which the server has to follow. */
    protected final RandomSource random = RandomSource.create();

    protected CrisisView(C crisis) {
        c = crisis;
    }

    public static CrisisView<?> create(Response response, Crisis crisis) {
        return switch (response) {
            case BREATHE, GASP -> new AirView.BreatheView((Air.Breathe) crisis);
            case COUGH -> new AirView.CoughView((Air.Cough) crisis);
            case HOLD -> new AirView.HoldView((Air.Hold) crisis);
            case SWALLOW -> new AirView.SwallowView((Air.Swallow) crisis);
            case PRESS -> new BloodView.PressView((Blood.Press) crisis);
            case PINCH -> new BloodView.PinchView((Blood.Pinch) crisis);
            case RISE -> new BloodView.RiseView((Blood.Rise) crisis);
            case CATCH -> new BloodView.CatchView((Blood.Catch) crisis);
            case BEAT -> new BloodView.EmberView((Blood.Ember) crisis);
            case STRETCH -> new MuscleView.StretchView((Muscle.Stretch) crisis);
            case RUB -> new MuscleView.RubView((Muscle.Rub) crisis);
            case BALANCE -> new MuscleView.BalanceView((Muscle.Balance) crisis);
            case STILL, LOPSIDED -> new MuscleView.StillView((Muscle.Still) crisis);
            case EAT -> new MuscleView.HungerView((Muscle.Hunger) crisis);
            case FOCUS -> new MindView.FocusView((Mind.Focus) crisis);
            case TRUTH -> new MindView.TruthView((Mind.Truth) crisis);
            case DARK -> new MindView.DarkView((Mind.Dark) crisis);
            case MIRROR -> new MindView.MirrorView((Mind.Mirror) crisis);
        };
    }

    /** Draws the stage, W by H, in whole pixels. */
    protected abstract void stage(GuiGraphics g, float time);

    /** Draws over the whole view, in units of the interface. */
    public void view(GuiGraphics g, float time, View view) {}

    /** Puts things into the world that only this player sees. */
    public void world(PoseStack pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {}

    public final void draw(GuiGraphics g, float partialTick) {
        stage(g, c.age - 1 + partialTick);
        Draw.Pixels p = Draw.pixels(g);
        for (float[] bit : c.bits) p.add(bit[0] + bit[2] * partialTick, bit[1] + bit[3] * partialTick, bit[7], bit[7], Float.floatToRawIntBits(bit[5]));
        p.end();
    }

    protected static int mood(float quality) {
        return quality > 0.35F ? Draw.GOOD : quality > -0.1F ? Draw.WARN : Draw.BAD;
    }

    protected static void scene(GuiGraphics g, String name) {
        Props.sprite(g, "inner_" + name, 0, 0);
    }

    protected static void sprite(GuiGraphics g, String name, float x, float y) {
        Props.sprite(g, "inner_" + name, x, y);
    }

    /** 0 up, then clockwise. */
    static void arrow(Draw.Pixels p, int cx, int cy, int direction, int color) {
        for (int i = -4; i <= 4; i++) {
            int half = i <= 0 ? i + 4 : 1; // The head, then the shaft.
            int along = direction == 0 || direction == 3 ? i : -i;
            if (direction % 2 == 0) p.add(cx - half, cy + along, half * 2 + 1, 1, color);
            else p.add(cx + along, cy - half, 1, half * 2 + 1, color);
        }
    }
}
