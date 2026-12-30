package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.Draw;
import com.catastrophic.procedure.Procedure;
import com.catastrophic.procedure.ProsthesisProcedure;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** The coupling of an artificial limb on a workbench, and the limb itself coming together beside it. */
final class ProsthesisGame extends Workspace<ProsthesisProcedure> {
    private static final float CX = ProsthesisProcedure.CX;
    private static final float CY = ProsthesisProcedure.CY;
    private static final float LIMB_X = 208;

    private final float[] angles = new float[3];
    private final float[] turns = new float[3];
    /** 0 in pieces, 1 put together. */
    private float joined;

    ProsthesisGame(ProsthesisProcedure procedure, Setting setting) {
        super(procedure, setting);
        for (int i = 0; i < 3; i++) angles[i] = p.rings[i] * 360F / ProsthesisProcedure.NOTCHES;
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        float follow = Math.min(1, seconds * 18);
        for (int i = 0; i < 3; i++) {
            angles[i] += Mth.wrapDegrees(p.rings[i] * 360F / ProsthesisProcedure.NOTCHES - angles[i]) * follow;
            turns[i] += (p.screws[i] * 60 - turns[i]) * follow;
        }
        joined += ((p.loading ? 1 : 0) - joined) * Math.min(1, seconds * 5);
        Props.scene(g, "prosthesis");
        Props.shadow(g, CX + 3, CY + 5, 74, 74, 0.6F);
        Draw.disc(g, CX, CY, 64, 64, 0xFF10171A, 0xFF1A2427);
        for (int i = 2; i >= 0; i--) {
            boolean active = !p.loading && (p.grabbed == i || p.grabbed < 0 && p.ringAtHand() == i);
            boolean right = p.off(i) == 0;
            Props.sprite(g, "ring_" + i, CX, CY, angles[i] * Mth.DEG_TO_RAD, 1, p.loading ? 0xFF8A9496 : active ? 0xFFFFFFFF : 0xFFDCE2E2);
            if (active) Draw.arc(g, CX, CY, ProsthesisProcedure.RADII[i] + 7, 1, 0, Mth.TWO_PI, p.grabbed == i ? Cmi.AMBER : Cmi.GREEN);
            if (right && !p.loading) Draw.rect(g, CX - 1, CY - ProsthesisProcedure.RADII[i] - 3, 2, 6, Cmi.GREEN);
        }
        if (!p.loading) {
            // The key everything has to line up with.
            Draw.rect(g, CX - 0.5F, CY - 70, 1, 56, 0x607FB898);
            Draw.Pixels pixels = Draw.pixels(g);
            for (int i = 0; i < 5; i++) pixels.add(CX - 4.5F + i, CY - 72 + i, 9 - 2 * i, 1, Cmi.GREEN);
            pixels.end();
            Draw.disc(g, CX, CY, 13, 13, 0xFF2A383D, 0xFF172023);
        } else {
            plate(g);
            screws(g);
        }
        limb(g);
        drawSpecks(g, seconds);
    }

    /** A plate that shows where the weight falls, as long as there is some. */
    private void plate(GuiGraphics g) {
        Draw.disc(g, CX, CY, 52, 52, Draw.alpha(0x0F2022, 0.9F * joined), Draw.alpha(0x16292B, 0.96F * joined));
        for (int i = 1; i <= 4; i++) Draw.arc(g, CX, CY, i * 12, 0.6F, 0, Mth.TWO_PI, Draw.alpha(i == 1 ? Cmi.GREEN : 0x4C6B70, joined));
        Draw.rect(g, CX - 50, CY - 0.25F, 100, 0.5F, 0x604C6B70);
        Draw.rect(g, CX - 0.25F, CY - 50, 0.5F, 100, 0x604C6B70);
        if (!Float.isNaN(p.seenX)) {
            // The last reading stays as a faint mark.
            Draw.arc(g, CX + p.seenX, CY + p.seenY, 4, 0.7F, 0, Mth.TWO_PI, 0x90D2A354);
        }
        if (p.weight <= 0.05F) return;
        float x = CX + p.loadX(), y = CY + p.loadY(), w = p.weight;
        float off = Mth.sqrt(p.loadX() * p.loadX() + p.loadY() * p.loadY());
        int color = Cmi.grade(1.15F - off / 24);
        Draw.disc(g, x, y, 20 * w, 20 * w, Draw.alpha(color, 0.65F * w), Draw.alpha(color, 0));
        Draw.arc(g, x, y, 9 * w, 0.8F, 0, Mth.TWO_PI, Draw.alpha(color, 0.8F * w));
        if (p.loaded()) Draw.disc(g, x, y, 2, 0xFFFFFFFF);
    }

    private void screws(GuiGraphics g) {
        for (int i = 0; i < 3; i++) {
            float x = ProsthesisProcedure.screwX(i), y = ProsthesisProcedure.screwY(i);
            boolean over = p.screwAtHand() == i;
            Draw.disc(g, x, y, 13, 13, 0xFF1C272A, 0xFF0E1517);
            Props.sprite(g, "screw", x, y, turns[i] * Mth.DEG_TO_RAD, 1, p.weight > 0 ? 0xFF7C8688 : Props.WHITE);
            for (int k = -ProsthesisProcedure.MOST_TURNS; k <= ProsthesisProcedure.MOST_TURNS; k++) {
                float a = k * 0.36F;
                boolean lit = k != 0 && Integer.signum(k) == Integer.signum(p.screws[i]) && Math.abs(k) <= Math.abs(p.screws[i]);
                Draw.disc(g, x + Mth.sin(a) * 15.5F, y - Mth.cos(a) * 15.5F, 0.9F, k == 0 ? Cmi.TEXT : lit ? Cmi.AMBER : 0xFF3F5257);
            }
            if (over && p.weight <= 0) {
                Draw.arc(g, x, y, 12.5F, 1, 0, Mth.TWO_PI, Cmi.GREEN);
                boolean left = p.handX < x;
                Draw.caption(g, left ? "-" : "+", x + (left ? -23 : 20), y - Draw.captionHeight() / 2, Cmi.GREEN);
            }
        }
    }

    private void limb(GuiGraphics g) {
        float gap = (1 - joined) * 11, down = p.weight * 3;
        boolean arm = !p.part.isLeg();
        Draw.gradient(g, LIMB_X - 14, 6, 28, 10, 0xFFB98870, 0xFFD6A088);
        Props.sprite(g, "socket", LIMB_X, 50 + down);
        Props.sprite(g, "pylon", LIMB_X, 62 + gap + down);
        if (arm) {
            Props.sprite(g, "grip", LIMB_X, 104 + 2 * gap + down);
        } else {
            Props.sprite(g, "foot", LIMB_X - 6, 106 + 2 * gap + down);
        }
        for (int i = 0; i < 2 && joined < 0.95F; i++) {
            float y = i == 0 ? 60 + gap / 2 : 101 + gap * 1.5F;
            for (int k = -1; k <= 1; k += 2) Draw.line(g, LIMB_X + k * 9, y - gap / 2 - 2, LIMB_X + k * 9, y + gap / 2 + 2, 0.5F, Draw.alpha(Cmi.BLUE, 1 - joined));
        }
        // Weight on the limb.
        float x = 177, h = 90;
        Draw.rect(g, x, 82, 5, h, 0xFF10181B);
        Draw.gradient(g, x + 0.5F, 82 + h * (1 - p.weight), 4, h * p.weight, Cmi.AMBER, 0xFF6E562C);
        if (p.second) for (int i = 0; i < 3; i++) {
            float y = 146 + (time * 14 + i * 8) % 24;
            Draw.line(g, LIMB_X - 6, y, LIMB_X, y + 5, 1, 0xA0D2A354);
            Draw.line(g, LIMB_X, y + 5, LIMB_X + 6, y, 1, 0xA0D2A354);
        }
    }

    @Override
    protected void tool(GuiGraphics g) {
        if (p.loading && p.screwAtHand() >= 0) Props.sprite(g, "wrench", p.handX, p.handY);
    }

    @Override
    protected boolean target() {
        return p.loading ? p.weight <= 0 && p.screwAtHand() >= 0 : p.ringAtHand() >= 0;
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        if (!p.loading) {
            for (int i = 0; i < 3; i++) {
                float at = y + i * 14;
                Draw.caption(g, text("ring", i + 1), x, at, Cmi.DIM);
                Draw.captionRight(g, p.off(i) == 0 ? "0°" : p.off(i) * 15 + "°", x + w, at, p.off(i) == 0 ? Cmi.GREEN : Cmi.TEXT);
                Cmi.meter(g, x, at + 7.5F, w, 2.5F, 1 - p.off(i) / 12F, p.off(i) == 0 ? Cmi.GREEN : Cmi.BLUE);
            }
            return;
        }
        boolean seen = !Float.isNaN(p.seenX);
        float off = seen ? Mth.sqrt(p.seenX * p.seenX + p.seenY * p.seenY) : 0;
        readout(g, seen ? Math.round(off) + " mm" : "-", text("offset"), x, y, w, seen ? Cmi.grade(1.15F - off / 24) : Cmi.FAINT);
        float next = Cmi.row(g, text("weight"), Math.round(p.weight * 100) + "%", x, y + 16, w, p.weight > 0 ? Cmi.AMBER : Cmi.DIM);
        Cmi.row(g, text("tests"), Integer.toString(p.loads), x, next, w, Cmi.TEXT);
    }

    @Override
    protected String[][] keys() {
        return !p.loading ? new String[][] {{"drag", "ring"}, {"scroll", "notch"}}
                : p.loaded() ? new String[][] {{"space", "lock"}, {"release", "unload"}} : new String[][] {{"lmb", "screw"}, {"scroll", "screw"}, {"rmb", "load"}};
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case CLICK -> click(p.loading ? 0.9F : 1.2F);
            case SEATED -> {
                sound(ModSounds.JOINT_POP, 0.8F, 0.7F, 0);
                spray(CX, CY - 60, 0xFFE8D6A0, 10, 60);
            }
            case JAMMED -> sound(ModSounds.CLAMP, 0.5F, 0.5F, 0);
            case PLACED, CLAMPED -> sound(ModSounds.CLAMP, 0.7F, 0.6F, 0);
            default -> {}
        }
    }
}
