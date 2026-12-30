package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.health.Treatment;
import com.catastrophic.procedure.InjectProcedure;
import com.catastrophic.procedure.InjectProcedure.Stage;
import com.catastrophic.procedure.Procedure;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** The syringe under a vial, then skin under a strap with a vein that shows in the beat, then the plunger from close up. */
final class InjectGame extends Workspace<InjectProcedure> {
    private static final float X = InjectProcedure.BARREL_X;
    private static final float TOP = InjectProcedure.BARREL_TOP;
    private static final float ML = InjectProcedure.BARREL / Treatment.SYRINGE;

    private final int fluid;
    private float knock;
    /** How far what was pressed out has spread along the vein, 0 to 1. */
    private float cloud;
    private boolean unpacked;

    InjectGame(InjectProcedure procedure, Setting setting) {
        super(procedure, setting);
        fluid = color(p.treatment);
    }

    /** The colour of what is in the vial, as on its label. */
    static int color(Treatment treatment) {
        return switch (treatment) {
            case OPIUM -> 0xFFA8702F;
            case MORPHINE -> 0xFFC9BCDC;
            case KETAMINE -> 0xFF78D6B2;
            case LIDOCAINE -> 0xFF96CEE8;
            case DIAZEPAM -> 0xFFEEDA78;
            case HALOPERIDOL -> 0xFFC4B096;
            case EPINEPHRINE -> 0xFFE8D054;
            case ATROPINE -> 0xFF7CB054;
            case AMIODARONE -> 0xFFE88260;
            case NALOXONE -> 0xFF5496DC;
            case STREPTOKINASE -> 0xFFA470D6;
            case PROCOAGULANT -> 0xFFD85038;
            case CEFTRIAXONE -> 0xFFE4E4B4;
            case VANCOMYCIN -> 0xFFE2A0B2;
            default -> 0xFFA0DCE8;
        };
    }

    private boolean up() {
        return p.stage == Stage.DRAW || p.stage == Stage.AIR;
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        if (!unpacked) ClientEvents.playUi(ModSounds.SYRINGE_READY.get(), 1, 0.6F);
        unpacked = true;
        knock = Math.max(0, knock - seconds * 6);
        if (up()) {
            Props.scene(g, "draw_up");
            g.pose().pushPose();
            g.pose().translate(Math.round(Mth.sin(time * 60) * knock * 2), 0, 0);
            barrel(g, TOP, TOP, p.drawn, "up");
            g.pose().popPose();
            // Last, because the needle is inside.
            if (p.stage == Stage.DRAW) Props.sprite(g, "vial", X, 0);
        } else if (p.stage == Stage.PUSH) {
            Props.scene(g, "press_in");
            pushing(g);
        } else {
            Props.scene(g, "inject");
            Draw.rect(g, 24, 24, 196, H - 24, pallor());
            vein(g);
            for (float[] miss : p.misses) {
                Draw.disc(g, miss[0], miss[1], 9, 8, 0x80503070, 0x20503070);
                Draw.disc(g, miss[0], miss[1], 2, 0xFF5A0C12);
                Draw.rect(g, miss[0], miss[1] + 1, 1, 5, 0xFF8E1620);
            }
        }
        drawSpecks(g, seconds);
    }

    /** The needle is in: what leaves the barrel drifts down the vein, and too much of it at once blows the vein up. */
    private void pushing(GuiGraphics g) {
        float left = p.drawn - p.dose, flow = p.holding && p.pushed() > p.dose + 0.02F ? 1 : 0;
        cloud += (flow - cloud) * 0.15F;
        Draw.Pixels q = Draw.pixels(g);
        for (int i = 0; i < 46; i++) {
            float far = (i * 7.3F + time * 46) % 118;
            if (cloud < far / 118) continue;
            q.add(X + far, 166 + Math.round(Mth.sin(i * 2.4F + far * 0.06F) * (1 + far * 0.04F)), 3, 2, Draw.mix(fluid, 0xFF6B1218, far / 118));
        }
        if (p.forced) {
            for (int i = 0; i < 40; i++) {
                float bow = Mth.cos((i - 20) / 40F * Mth.PI) * (5 + (calm() ? 0 : 2 * Mth.sin(time * 40)));
                q.add(X - 40 + i * 2, 161 - bow, 2, bow + 1, 0xFF8E2030);
                q.add(X - 40 + i * 2, 160 - bow, 2, 1, 0xFFB4A8E0);
            }
        }
        q.end();
        barrel(g, InjectProcedure.PUSH_TOP, InjectProcedure.stopperY(left), left, "down");
    }

    /** Glass, fluid, stopper and then the scale, which is burnt into the front. How much it is, only the scale says. */
    private void barrel(GuiGraphics g, float top, float from, float ml, String way) {
        boolean upright = way.equals("up");
        float stopper = upright ? top + ml * ML : from;
        if (p.stage == Stage.DRAW) {
            float left = Mth.clamp((p.supply - p.drawn) / 20F, 0, 1) * 23;
            Props.piece(g, "syringe_fluid", X, 24 - left, 0, 1, 0, 0, 32, left, fluid);
        }
        Props.sprite(g, "syringe_glass", X, top);
        float height = ml * ML;
        Props.piece(g, "syringe_fluid", X, from, 0, 1, 0, 0, 32, height, fluid);
        Draw.Pixels q = Draw.pixels(g);
        if (height > 2) q.add(X - 16, upright ? stopper - 1 : from, 32, 1, Draw.mix(fluid, 0xFFFFFFFF, 0.4F));
        for (InjectProcedure.Bubble bubble : p.bubbles) {
            float y = upright ? p.bubbleY(bubble) : top + InjectProcedure.BARREL - bubble.ml * ML;
            if (y < from + 3 || y > from + height - 1) continue;
            float x = X + bubble.x, s = bubble.flicks > 1 ? 3 : 2;
            q.add(x - s, y - s + 1, s * 2, s * 2 - 2, 0xFFEAF6F8);
            q.add(x - s + 1, y - s, s * 2 - 2, s * 2, 0xFFEAF6F8);
            q.add(x - s + 1, y - s + 1, s * 2 - 2, s * 2 - 2, Draw.mix(fluid, 0xFFFFFFFF, 0.55F));
        }
        q.end();
        Props.sprite(g, "syringe_piston_" + way, X, stopper);
        Props.sprite(g, "syringe_front_" + way, X, top);
        if (p.stage == Stage.AIR) for (InjectProcedure.Bubble bubble : p.bubbles) Props.target(g, X + bubble.x, p.bubbleY(bubble), 5, time, false);
    }

    private void vein(GuiGraphics g) {
        int count = 42;
        float[] xs = new float[count], ys = new float[count];
        for (int i = 0; i < count; i++) {
            ys[i] = 24 + i * 4.2F;
            xs[i] = p.vein(ys[i]);
        }
        float swell = p.swell();
        // Always a hint, clear only while blood pushes through.
        Draw.polyline(g, xs, ys, count, 7, Draw.alpha(0x3E5688, 0.04F + swell * 0.34F), Draw.alpha(0x3E5688, 0.04F + swell * 0.34F));
        Draw.polyline(g, Props.shifted(xs, -2), ys, count, 1, Draw.alpha(0xF4DCCB, swell * 0.5F), Draw.alpha(0xF4DCCB, swell * 0.5F));
    }

    @Override
    protected void tool(GuiGraphics g) {
        if (p.stage != Stage.VEIN) return;
        float x = p.handX, y = p.handY;
        Props.sprite(g, "syringe", x + 4, y + 6, 0, 1, 0x48000000);
        float d = Mth.SQRT_OF_TWO / 2, full = 36 + 32 * p.drawn / Treatment.SYRINGE;
        Draw.line(g, x + d * 35, y - d * 35, x + d * 73, y - d * 73, 11, 0xFF587180);
        Draw.line(g, x + d * 35, y - d * 35, x + d * full, y - d * full, 11, fluid);
        Draw.line(g, x + d * full, y - d * full, x + d * (full + 4), y - d * (full + 4), 11, 0xFF20262A);
        Props.sprite(g, "syringe", x, y);
    }

    @Override
    protected boolean target() {
        if (p.stage == Stage.AIR) {
            for (InjectProcedure.Bubble bubble : p.bubbles) if (Math.abs(p.handX - X - bubble.x) < 6 && Math.abs(p.handY - p.bubbleY(bubble)) < 6) return true;
            return false;
        }
        return p.stage != Stage.VEIN && Math.abs(p.handX - X) < 48;
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        boolean pushing = p.stage == Stage.PUSH;
        // No number anywhere: how much it is stands on the glass.
        Draw.caption(g, text("vial"), x, y, Cmi.DIM);
        Cmi.meter(g, x + 28, y + 1.5F, w - 28, 3, Mth.clamp((p.supply - p.drawn) / 20F, 0, 1), fluid);
        float left = Cmi.row(g, text("air"), Integer.toString(p.bubbles.size()), x, y + 12, w, p.bubbles.isEmpty() ? Cmi.TEXT : Cmi.AMBER);
        Cmi.row(g, text("vessel"), text(p.forced && pushing ? "vessel.strained" : pushing ? "vessel.open" : "vessel.none").getString(), x, left, w, p.forced && pushing ? Cmi.RED : pushing ? Cmi.GREEN : Cmi.FAINT);
    }

    @Override
    protected String[][] keys() {
        return switch (p.stage) {
            case DRAW -> new String[][] {{"hold", "pull"}, {"space", "enough"}};
            case AIR -> new String[][] {{"lmb", "flick"}, {"space", "go"}};
            case VEIN -> new String[][] {{"lmb", "puncture"}};
            case PUSH -> new String[][] {{"hold", "press"}, {"space", "stop"}};
        };
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case CLICK -> sound(ModSounds.PLUNGER, 1, 0.35F, 0.08F);
            case DRAWN -> ClientEvents.playUi(ModSounds.GLASS.get(), 1.2F, 0.5F);
            case KNOCKED -> {
                knock = 1;
                ClientEvents.playUi(ModSounds.FLICK.get(), 1, 0.7F);
            }
            case BUBBLE -> {
                knock = 1;
                ClientEvents.playUi(ModSounds.POP.get(), 1.5F, 0.4F);
            }
            case PIERCED -> {
                ClientEvents.playUi(ModSounds.NEEDLE.get(), 1, 0.7F);
                hurt(3);
            }
            case SLIPPED -> {
                sound(ModSounds.SQUELCH, 1.3F, 0.4F, 0);
                spray(event.x(), event.y(), 0xFFA3202A, 6, 30);
                hurt(8);
            }
            default -> {}
        }
    }
}
