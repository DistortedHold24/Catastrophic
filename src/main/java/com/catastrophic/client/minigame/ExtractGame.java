package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.Draw;
import com.catastrophic.procedure.ExtractProcedure;
import com.catastrophic.procedure.Procedure;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** A cut through skin, fat and muscle with a wound channel in it, lit only by the lamp on the forceps. */
final class ExtractGame extends Workspace<ExtractProcedure> {
    private float sting;

    ExtractGame(ExtractProcedure procedure, Setting setting) {
        super(procedure, setting);
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        sting = Math.max(0, sting - seconds * 4);
        Props.scene(g, "extract");
        Draw.rect(g, 0, 0, W, 13, pallor());
        channel(g);
        fragment(g);
        // Dark beyond the reach of the lamp.
        float lampY = Math.min(p.handY, ExtractProcedure.BOTTOM);
        Draw.spotlight(g, p.handX, lampY, 26, 96, 0xD80A0405);
        if (p.touching) Draw.disc(g, p.handX, p.handY, 20, 20, 0x60E2503F, 0x00E2503F);
        drawSpecks(g, seconds);
        if (!p.entered) Props.target(g, p.center(ExtractProcedure.ENTRY), ExtractProcedure.ENTRY - 8, 8, time, target());
        else if (!p.gripping) Props.target(g, p.fragmentX, p.fragmentY, 9, time, target());
        else Props.target(g, p.center(ExtractProcedure.ENTRY), 16, 10, time, false);
    }

    private void channel(GuiGraphics g) {
        Draw.Pixels pixels = Draw.pixels(g);
        for (float y = 12; y < ExtractProcedure.BOTTOM + 8; y += 0.5F) {
            float x = p.center(Math.max(y, ExtractProcedure.ENTRY));
            float room = p.room(y);
            if (y < ExtractProcedure.ENTRY) room += (ExtractProcedure.ENTRY - y) * 0.7F; // It opens towards the skin.
            if (y > ExtractProcedure.BOTTOM) room *= Mth.sqrt(Math.max(0, 1 - Mth.square((y - ExtractProcedure.BOTTOM) / 8)));
            float rough = Mth.sin(y * 0.9F) * 0.7F + Mth.sin(y * 2.3F + 1) * 0.5F;
            float from = Math.round((x - room + rough) * 2) / 2F, to = Math.round((x + room - Mth.sin(y * 1.1F + 2) * 0.8F) * 2) / 2F;
            pixels.add(from - 4, y, 4, 0.5F, 0x70300408);
            pixels.add(to, y, 4, 0.5F, 0x70300408);
            pixels.add(from - 1.5F, y, 1.5F, 0.5F, 0xFFD4554E);
            pixels.add(to, y, 1.5F, 0.5F, 0xFFE8776A);
            float deep = Mth.clamp((y - 12) / (ExtractProcedure.BOTTOM - 12), 0, 1);
            int inside = Draw.mix(0xFF4A1014, 0xFF1C0508, deep);
            pixels.add(from, y, to - from, 0.5F, inside);
            pixels.add(from, y, 2.5F, 0.5F, 0x60000000);
            pixels.add(to - 1.5F, y, 1.5F, 0.5F, 0x40C04040);
        }
        pixels.end();
        // Blood stands at the bottom and moves with the pulse.
        float level = ExtractProcedure.BOTTOM - 5 - 3 * Mth.sin(p.beat * Mth.TWO_PI);
        Draw.Pixels blood = Draw.pixels(g);
        for (float y = Math.round(level * 2) / 2F; y < ExtractProcedure.BOTTOM + 7; y += 0.5F) {
            float room = p.room(y) - 1.5F;
            if (y > ExtractProcedure.BOTTOM) room *= Mth.sqrt(Math.max(0, 1 - Mth.square((y - ExtractProcedure.BOTTOM) / 8)));
            blood.add(p.center(y) - room, y, 2 * room, 0.5F, y < level + 0.7F ? 0xD0D0434A : 0xB08C141E);
        }
        blood.end();
    }

    private void fragment(GuiGraphics g) {
        float turn = p.gripping ? 0F : 0.4F;
        Draw.disc(g, p.fragmentX + 1, p.fragmentY + 2, 8, 6, 0x90000000, 0);
        Props.sprite(g, "shard", p.fragmentX, p.fragmentY, turn, 1, Props.WHITE);
        if (calm()) return;
        float glint = Math.max(0, Mth.sin(time * 2.4F) - 0.8F) * 5;
        Draw.line(g, p.fragmentX - 3 - glint * 2, p.fragmentY - 1, p.fragmentX - 3 + glint * 2, p.fragmentY - 1, 0.7F, Draw.alpha(0xFFFFFF, glint));
        Draw.line(g, p.fragmentX - 3, p.fragmentY - 1 - glint * 3, p.fragmentX - 3, p.fragmentY - 1 + glint * 3, 0.7F, Draw.alpha(0xFFFFFF, glint));
    }

    @Override
    protected void tool(GuiGraphics g) {
        float shake = p.touching && !calm() ? random.nextFloat() * 0.04F : 0;
        Props.sprite(g, p.gripping || p.holding ? "forceps_closed" : "forceps_open", p.handX, p.handY, shake, 1, p.touching ? 0xFFFFB4A8 : Props.WHITE);
    }

    @Override
    protected boolean target() {
        float x = p.entered ? p.fragmentX : p.center(ExtractProcedure.ENTRY), y = p.entered ? p.fragmentY : ExtractProcedure.ENTRY - 8;
        return !p.gripping && Math.abs(p.handX - x) + Math.abs(p.handY - y) < 11;
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        float h = 44;
        Draw.rect(g, x, y, 13, h, 0xFF10181B);
        Draw.gradient(g, x + 4, y, 5, h, 0xFF6E2A2C, 0xFF2C0C10);
        float bottom = ExtractProcedure.BOTTOM - ExtractProcedure.ENTRY;
        float at = y + h * Mth.clamp((p.fragmentY - ExtractProcedure.ENTRY) / bottom, 0, 1);
        Draw.rect(g, x + 4, at - 1.5F, 5, 3, 0xFFC4D0D3);
        float tip = y + h * p.depth();
        Draw.rect(g, x, tip - 0.5F, 13, 1, p.touching ? Cmi.RED : Cmi.GREEN);
        Draw.digits(g, Math.round(p.depth() * 58) + "", x + w - 11, y, 1, Cmi.TEXT);
        Draw.captionRight(g, "mm", x + w, y + 7 - Draw.captionHeight(), Cmi.DIM);
        Draw.caption(g, text("progress"), x + 18, y + 11, Cmi.DIM);
        Draw.caption(g, text("wall"), x + 18, y + 25, Cmi.DIM);
        Cmi.meter(g, x + 18, y + 34, w - 18, 3, 1 - p.harm, Cmi.grade(1 - p.harm));
    }

    @Override
    protected String[][] keys() {
        return p.gripping ? new String[][] {{"hold", "carry"}} : p.entered ? new String[][] {{"hold", "grip"}} : new String[][] {{"mouse", "enter"}};
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case WRONG -> {
                sound(ModSounds.SQUELCH, 1, 0.45F, 0.3F);
                if (sting <= 0) {
                    sting = 1;
                    hurt(5);
                }
                spray(event.x(), event.y(), 0xFFA3202A, 1, 40);
                jolt(1.5F);
            }
            case GRIPPED -> sound(ModSounds.CLAMP, 1.3F, 0.4F, 0);
            case DROPPED -> sound(ModSounds.CLAMP, 0.7F, 0.4F, 0);
            default -> {}
        }
    }
}
