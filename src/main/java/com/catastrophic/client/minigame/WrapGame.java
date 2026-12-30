package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.BodyRenderer;
import com.catastrophic.client.Draw;
import com.catastrophic.health.Treatment;
import com.catastrophic.procedure.Procedure;
import com.catastrophic.procedure.WrapProcedure;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** The patient's own limb in the middle, and the dressing growing around it turn by turn. */
final class WrapGame extends Workspace<WrapProcedure> {
    private static final float CX = WrapProcedure.CX;
    private static final float CY = WrapProcedure.CY;
    /** Angle between two pieces of cloth. */
    private static final float PIECE = 0.06F;

    private final BodyRenderer renderer = new BodyRenderer();
    private final int light;
    private final int dark;
    /** How badly each piece of cloth lies: it keeps the haste it was laid in. */
    private final float[] haste = new float[(int) (4 * Mth.TWO_PI / PIECE)];
    private int laid;

    WrapGame(WrapProcedure procedure, Setting setting) {
        super(procedure, setting);
        light = switch (p.treatment) {
            case TOURNIQUET -> 0xFF4C5557;
            case BURN_GEL -> 0xFFA9D6DA;
            case HEMOSTATIC_POWDER -> 0xFFE8DCC8;
            case ICE_PACK -> 0xFFB4DCE6;
            case BRUISE_KIT -> 0xFFB9A98C;
            case RIPPED_DRESSING -> 0xFFC9BA9A;
            default -> 0xFFECE8DC;
        };
        dark = Draw.mix(light, 0xFF241F1C, p.treatment == Treatment.BURN_GEL ? 0.35F : 0.5F);
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        for (int now = Math.min(haste.length - 1, (int) (p.wrapped / PIECE)); laid <= now; laid++) haste[laid] = Mth.clamp((p.pace - 0.9F) * 1.4F, 0, 1);
        laid = Math.min(laid, (int) (p.wrapped / PIECE) + 1);
        Props.scene(g, "wrap");
        // A padded ring to rest the limb on.
        Props.shadow(g, CX + 3, CY + 6, 98, 96, 0.55F);
        Draw.disc(g, CX, CY, WrapProcedure.OUTER, WrapProcedure.OUTER, 0xFF1F3437, 0xFF2B4649);
        Draw.arc(g, CX, CY, WrapProcedure.OUTER, 1.5F, 0, Mth.TWO_PI, 0xFF4C6E70);
        Draw.arc(g, CX, CY, WrapProcedure.OUTER - 2, 0.6F, 0, Mth.TWO_PI, 0xFF152326);
        for (int i = 0; i < 60; i++) {
            float a = i * Mth.TWO_PI / 60;
            float inner = WrapProcedure.OUTER - (i % 5 == 0 ? 8 : 5);
            Draw.line(g, CX + Mth.cos(a) * inner, CY + Mth.sin(a) * inner, CX + Mth.cos(a) * (WrapProcedure.OUTER - 3.5F), CY + Mth.sin(a) * (WrapProcedure.OUTER - 3.5F), 0.5F, 0x806C8E90);
        }
        Draw.disc(g, CX, CY, WrapProcedure.INNER - 1, WrapProcedure.INNER - 1, 0xFF31484B, 0xFF16252A);
        drawPart(g, renderer, p.part, CX, CY, 48, 58, Mth.sin(time * 0.5F) * 12);
        track(g);
        cloth(g);
        if (!p.done()) {
            tail(g);
            guide(g);
        }
        drawSpecks(g, seconds);
    }

    /** The way the hand has to go. */
    private void track(GuiGraphics g) {
        boolean off = p.holding && !p.onTrack();
        int color = off ? Cmi.RED : Cmi.DIM;
        for (int i = 0; i < 40; i++) {
            float a = i * Mth.TWO_PI / 40 + (calm() ? 0 : time * 0.25F);
            Draw.arc(g, CX, CY, WrapProcedure.TRACK, off ? 1.4F : 0.8F, a, a + 0.07F, Draw.alpha(color, off ? 0.9F : 0.45F));
        }
    }

    /** The dressing, piece after piece, each turn over the one before. */
    private void cloth(GuiGraphics g) {
        int pieces = (int) (p.wrapped / PIECE);
        for (int turn = 0; turn <= pieces * PIECE / Mth.TWO_PI; turn++) {
            int from = (int) (turn * Mth.TWO_PI / PIECE);
            int count = Math.min(pieces, (int) ((turn + 1) * Mth.TWO_PI / PIECE)) - from + 1;
            if (count < 2) continue;
            float[][] edge = new float[6][count]; // x and y of the inner edge, the crease and the outer edge
            for (int i = 0; i < count; i++) {
                float at = (from + i) * PIECE;
                float a = p.start + at;
                float inner = inner(from + i);
                float outer = inner + 19 + loose(from + i) * Mth.sin(at * 11 + 1) * 5;
                float[] radii = {inner, Mth.lerp(0.4F, inner, outer), outer};
                for (int k = 0; k < 3; k++) {
                    edge[k * 2][i] = CX + Mth.cos(a) * radii[k];
                    edge[k * 2 + 1][i] = CY + Mth.sin(a) * radii[k];
                }
            }
            int clear = p.treatment == Treatment.BURN_GEL ? 0xC0 : 0xFF;
            int bright = light & 0xFFFFFF | clear << 24, deep = dark & 0xFFFFFF | clear << 24;
            Draw.polyline(g, Props.shifted(edge[4], 1.2F), Props.shifted(edge[5], 2), count, 3, 0x50000000, 0x50000000);
            Draw.ribbon(g, edge[0], edge[1], edge[2], edge[3], count, deep, bright);
            Draw.ribbon(g, edge[2], edge[3], edge[4], edge[5], count, bright, Draw.mix(bright, deep, 0.35F));
            Draw.polyline(g, edge[4], edge[5], count, 0.6F, deep, deep);
            Draw.polyline(g, edge[0], edge[1], count, 0.6F, deep, deep);
            weave(g, from, count);
        }
    }

    private float loose(int piece) {
        return haste[Math.min(piece, haste.length - 1)];
    }

    /** Where a piece of cloth begins, from the middle. Each turn lies on the one before, and hurried cloth in folds. */
    private float inner(int piece) {
        float at = piece * PIECE;
        return 41 + 6 * at / Mth.TWO_PI + loose(piece) * Mth.sin(at * 13) * 4;
    }

    private void weave(GuiGraphics g, int from, int count) {
        boolean strap = p.treatment == Treatment.TOURNIQUET;
        int step = strap ? 5 : 2;
        int color = Draw.alpha(dark, strap ? 0.8F : 0.4F);
        for (int i = from % step == 0 ? 0 : step - from % step; i < count; i += step) {
            float at = (from + i) * PIECE;
            float a = p.start + at, inner = inner(from + i);
            Draw.line(g, CX + Mth.cos(a) * (inner + 1), CY + Mth.sin(a) * (inner + 1), CX + Mth.cos(a + 0.05F) * (inner + 18), CY + Mth.sin(a + 0.05F) * (inner + 18), 0.5F, color);
        }
    }

    /**
     * The cloth between the limb and the roll. It bends around the limb with the roll and is never longer than the few
     * pieces that have come off it, so it cannot stretch.
     */
    private void tail(GuiGraphics g) {
        if (!p.gripped || p.wrapped <= 0.02F) return;
        float from = 50.5F + 6 * p.wrapped / Mth.TWO_PI, hand = Mth.clamp(Mth.sqrt((p.handX - CX) * (p.handX - CX) + (p.handY - CY) * (p.handY - CY)), from - 8, from + 22);
        int count = Math.max(2, Mth.ceil(Math.abs(p.lead) / PIECE) + 1);
        float[][] edge = new float[4][count];
        for (int i = 0; i < count; i++) {
            float t = i / (count - 1F), a = p.end() + p.lead * t;
            float middle = Mth.lerp(t * t, from, hand), half = Mth.lerp(t, 9.5F, 6);
            for (int k = 0; k < 2; k++) {
                edge[k * 2][i] = CX + Mth.cos(a) * (middle + (k == 0 ? -half : half));
                edge[k * 2 + 1][i] = CY + Mth.sin(a) * (middle + (k == 0 ? -half : half));
            }
        }
        int taut = p.pace > 1 ? Draw.mix(light, Cmi.RED, Math.min(0.55F, p.pace - 1)) : light;
        Draw.ribbon(g, Props.shifted(edge[0], 1), Props.shifted(edge[1], 2), Props.shifted(edge[2], 1), Props.shifted(edge[3], 2), count, 0x40000000, 0x40000000);
        Draw.ribbon(g, edge[0], edge[1], edge[2], edge[3], count, Draw.mix(taut, dark, 0.45F), taut);
        for (int k = 0; k < 2; k++) Draw.polyline(g, edge[k * 2], edge[k * 2 + 1], count, 1, dark, dark);
    }

    private void guide(GuiGraphics g) {
        boolean begun = p.wrapped > 0.02F;
        float a = begun ? p.end() + (p.gripped ? Math.max(0, p.lead) : 0) : (float) Mth.atan2(p.handY - CY, p.handX - CX);
        if (begun && !p.gripped) {
            // The loose end waits to be picked up.
            float r = 50 + 6 * p.wrapped / Mth.TWO_PI, x = CX + Mth.cos(a + 0.1F) * r, y = CY + Mth.sin(a + 0.1F) * r;
            Props.sprite(g, "roll", x, y, a, 1, Draw.mix(light, 0xFFFFFFFF, 0.5F));
            Draw.pixelRing(g, x, y, 12 + (calm() ? 0 : Mth.sin(time * 5) * 1.5F), p.atEnd() ? Cmi.GREEN : Cmi.AMBER);
        }
        for (int i = 1; i <= 3; i++) {
            float at = a + 0.16F * i + 0.1F;
            float x = CX + Mth.cos(at) * WrapProcedure.TRACK, y = CY + Mth.sin(at) * WrapProcedure.TRACK;
            float dx = -Mth.sin(at), dy = Mth.cos(at);
            float glow = calm() ? 0.7F : 0.35F + 0.5F * Math.max(0, Mth.sin(time * 5 - i));
            int color = Draw.alpha(p.pace > 1 ? Cmi.RED : Cmi.GREEN, glow);
            Draw.line(g, x - dx * 2 - dy * 3, y - dy * 2 + dx * 3, x + dx * 2, y + dy * 2, 1.2F, color);
            Draw.line(g, x - dx * 2 + dy * 3, y - dy * 2 - dx * 3, x + dx * 2, y + dy * 2, 1.2F, color);
        }
    }

    @Override
    protected void tool(GuiGraphics g) {
        if (p.treatment == Treatment.BURN_GEL || p.treatment == Treatment.TOURNIQUET || p.wrapped > 0.02F && !p.gripped) return;
        Props.shadow(g, p.handX + 3, p.handY + 5, 12, 11, 0.4F);
        Props.sprite(g, "roll", p.handX, p.handY, p.wrapped * 3, 1, Draw.mix(light, 0xFFFFFFFF, 0.5F));
    }

    @Override
    protected boolean target() {
        return p.gripped || p.atEnd();
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        float cx = x + 17, cy = y + 18;
        for (int i = 0; i < p.turns; i++) {
            float r = 15 - i * 4.5F;
            Draw.arc(g, cx, cy, r, 3, 0, Mth.TWO_PI, 0xFF2A383D);
            float share = Mth.clamp(p.wrapped / Mth.TWO_PI - i, 0, 1);
            if (share > 0.01F) Draw.arc(g, cx, cy, r, 3, 0, share * Mth.TWO_PI, share >= 1 ? Cmi.GREEN : Cmi.BLUE);
        }
        Draw.digits(g, Math.round(p.coverage() * 100) + "%", x + w, y + 9, 1, Cmi.TEXT);
        Draw.captionRight(g, text("progress").getString(), x + w, y + 20, Cmi.DIM);
        // The pointer belongs into the green part. Left of it the cloth waits, right of it it is thrown on.
        Draw.caption(g, text("pace"), x, y + 37, Cmi.DIM);
        float px = x + 24, pw = w - 24;
        Draw.rect(g, px, y + 38.5F, pw, 3, 0xFF2A383D);
        Draw.rect(g, px + pw * 0.25F, y + 38.5F, pw * 0.35F, 3, 0xFF3F6B55);
        Draw.rect(g, px + pw * 0.6F, y + 38.5F, pw * 0.4F, 3, 0xFF6B3A34);
        Draw.rect(g, px + pw * Math.min(0.98F, p.pace * 0.6F) - 0.5F, y + 37, 1.5F, 6, p.pace > 1 ? Cmi.RED : Cmi.TEXT);
    }

    @Override
    protected String[][] keys() {
        return new String[][] {{"hold", "wrap"}};
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case PULLED -> sound(ModSounds.WRAP, 0.8F + 0.3F * Math.min(1.5F, p.pace), 0.35F, 0.34F);
            case GRIPPED -> click(1.1F);
            case SLIPPED -> sound(ModSounds.WRAP_SLIP, 0.85F, 0.6F, 0);
            case TORN -> {
                sound(ModSounds.WRAP_SLIP, 1.05F, 0.5F, 0.45F);
                spray(event.x(), event.y(), light, 1, 30);
            }
            case PLACED -> click(0.8F);
            default -> {}
        }
    }
}
