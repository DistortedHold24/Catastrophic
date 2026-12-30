package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.Draw;
import com.catastrophic.procedure.Procedure;
import com.catastrophic.procedure.SawProcedure;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** A limb from the end with a saw going down through it. */
final class SawGame extends Workspace<SawProcedure> {
    private static final float CX = SawProcedure.CX;
    private static final float CY = SawProcedure.CY;
    private static final float R = 70;

    SawGame(SawProcedure procedure, Setting setting) {
        super(procedure, setting);
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        Props.scene(g, "saw");
        Props.shadow(g, CX + 4, CY + 10, 84, 80, 0.7F);
        // Blood runs down the cloth from as far as the cut goes.
        float cut = Mth.clamp((p.blade - CY + SawProcedure.LIMB) / (2 * SawProcedure.LIMB), 0, 1);
        if (cut > 0) Draw.disc(g, CX - 6, CY + 66, 30 + cut * 60, 8 + cut * 18, Draw.alpha(0x5A0A10, 0.9F), Draw.alpha(0x5A0A10, 0.25F));
        Props.sprite(g, "limb_section", CX, CY);
        // Below the blade the light has not reached the cut yet.
        float from = Mth.clamp(p.blade, CY - SawProcedure.LIMB, CY + SawProcedure.LIMB);
        Props.piece(g, "limb_section", CX, CY, 0, 1, 0, from - CY + R, 2 * R, R - from + CY, 0x78101618);
        kerf(g);
        strap(g);
        boolean inside = p.blade > CY - SawProcedure.LIMB;
        float shake = p.jammed > 0 && !calm() ? Mth.sin(time * 70) * p.jammed : 0;
        float x = CX + Mth.clamp((p.handX - CX) * 0.75F, -58, 58) + shake;
        float bend = p.holding ? p.pressure * 0.012F : 0;
        Props.sprite(g, "saw", x + 3, p.blade + 6, bend, 1, 0x50000000);
        Props.sprite(g, "saw", x, p.blade, bend, 1, p.jammed > 0 ? 0xFFFFC0B0 : Props.WHITE);
        if (inside) {
            // Wet teeth.
            float half = SawProcedure.chord(p.blade);
            Draw.gradient(g, CX - half - 6, p.blade - 4, 2 * half + 12, 4, 0x009A1820, 0xA09A1820);
        }
        drawSpecks(g, seconds);
    }

    /** The gap behind the blade. */
    private void kerf(GuiGraphics g) {
        Draw.Pixels pixels = Draw.pixels(g);
        for (float y = CY - SawProcedure.LIMB; y < p.blade; y += 0.5F) {
            float half = SawProcedure.chord(y);
            float fresh = Mth.clamp(1 - (p.blade - y) / 26, 0, 1);
            pixels.add(CX - half, y, 2 * half, 0.5F, Draw.alpha(0x3A060A, 0.12F + 0.5F * fresh));
        }
        pixels.end();
    }

    /** The strap that keeps the limb on the table. */
    private void strap(GuiGraphics g) {
        for (int side = -1; side <= 1; side += 2) {
            Draw.gradientAcross(g, side < 0 ? 0 : CX + 66, CY + 42, CX - 66, 11, side < 0 ? 0xFF3B2A20 : 0xFF6B4B36, side < 0 ? 0xFF6B4B36 : 0xFF3B2A20);
            Draw.rect(g, side < 0 ? 0 : CX + 66, CY + 43.5F, CX - 66, 0.5F, 0x80D8B088);
            Draw.rect(g, side < 0 ? 0 : CX + 66, CY + 51, CX - 66, 0.5F, 0x80D8B088);
            Props.sprite(g, "buckle", CX + side * 88, CY + 47.5F);
        }
    }

    @Override
    protected void tool(GuiGraphics g) {
        // How hard the medic leans on it.
        if (p.holding) Draw.line(g, p.handX, p.blade, p.handX, Math.max(p.blade, p.handY), 1, Draw.alpha(p.pressure > SawProcedure.HARD && p.inBone() ? Cmi.RED : Cmi.TEXT, 0.6F));
    }

    @Override
    protected boolean target() {
        return p.cutting;
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        float r = 21, cx = x + r, cy = y + 22;
        float cut = Mth.clamp((p.blade - CY) / SawProcedure.LIMB, -1, 1);
        Draw.disc(g, cx, cy, r, 0xFF7A3234);
        Draw.disc(g, cx, cy, r * SawProcedure.BONE / SawProcedure.LIMB, 0xFFD9D0B6);
        Draw.Pixels pixels = Draw.pixels(g);
        for (float at = -1; at < cut; at += 0.5F / r) pixels.add(cx - r * Mth.sqrt(1 - at * at), cy + at * r, 2 * r * Mth.sqrt(1 - at * at), 0.5F, 0xC0141C1F);
        pixels.add(cx - r - 1, cy + cut * r, 2 * r + 2, 1, p.jammed > 0 ? Cmi.RED : Cmi.TEXT);
        pixels.end();
        float left = x + 47;
        Draw.digits(g, Math.round((cut + 1) * 50) + "%", x + w + 1, y, 1, Cmi.TEXT);
        Draw.captionRight(g, text("force").getString(), x + w, y + 14, Cmi.DIM);
        Cmi.meter(g, left, y + 22, w - 47, 3, p.pressure, p.pressure > SawProcedure.HARD ? Cmi.RED : Cmi.GREEN);
        Draw.captionRight(g, text("edge").getString(), x + w, y + 30, Cmi.DIM);
        Cmi.meter(g, left, y + 38, w - 47, 3, 1 - p.harm, Cmi.grade(1 - p.harm));
    }

    @Override
    protected String[][] keys() {
        return new String[][] {{"hold", "saw"}, {"mouse", "lean"}};
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case CUT -> {
                boolean bone = p.inBone();
                sound(bone ? ModSounds.SAW_STROKE : ModSounds.SQUELCH, 1, 0.3F + p.pressure * 0.4F, 0.33F);
                if (random.nextInt(3) == 0) spray(event.x(), event.y(), bone ? 0xFFE6DCC2 : 0xFFA3202A, 1, 45);
                jolt(p.pressure * (bone ? 1.6F : 0.7F));
            }
            case JAMMED -> {
                sound(ModSounds.BONE_CRACK, 0.8F, 0.6F, 0);
                jolt(5);
                hurt(9);
            }
            case TORN -> {
                sound(ModSounds.SQUELCH, 0.8F, 0.5F, 0);
                spray(event.x(), event.y(), 0xFFA3202A, 10, 60);
                hurt(7);
            }
            default -> {}
        }
    }
}
