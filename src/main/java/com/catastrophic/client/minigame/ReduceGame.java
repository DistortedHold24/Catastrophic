package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.Draw;
import com.catastrophic.health.Treatment;
import com.catastrophic.procedure.Procedure;
import com.catastrophic.procedure.ReduceProcedure;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** A live X-ray: the socket, and the bone that left it. */
final class ReduceGame extends Workspace<ReduceProcedure> {
    private static final float CX = ReduceProcedure.CX;
    private static final float CY = ReduceProcedure.CY;
    private float flash;
    private float seenX;
    private float seenY;
    /** Where the bone has been, a point per hit. */
    private final float[][] path = new float[24][];

    ReduceGame(ReduceProcedure procedure, Setting setting) {
        super(procedure, setting);
        seenX = p.boneX;
        seenY = p.boneY;
        path[0] = new float[] {p.boneX, p.boneY};
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        flash = Math.max(0, flash - seconds * 3);
        float follow = Math.min(1, seconds * 26);
        seenX += (p.boneX - seenX) * follow;
        seenY += (p.boneY - seenY) * follow;
        Props.scene(g, "reduce");
        float x = CX + seenX, y = CY + seenY;
        // Flesh is a shadow on the film.
        Draw.disc(g, CX, CY - 40, 62, 74, 0x1C9CC8E0, 0x0A9CC8E0);
        Draw.disc(g, x + 6, y + 58, 56, 78, 0x1C9CC8E0, 0x0A9CC8E0);
        Draw.disc(g, (CX + x) / 2, (CY + y) / 2, 58, 46, 0x18B4DCF0, 0x00B4DCF0);
        Props.sprite(g, "xray_socket", CX, CY, 0, 1, 0xE8FFFFFF);
        Props.sprite(g, "xray_bone", x, y, Mth.clamp(seenX * -0.006F, -0.4F, 0.4F), 1, 0xF0FFFFFF);

        if (!p.done()) {
            // Where the head belongs, and how far it is from there.
            for (int i = 0; i < 12; i++) Draw.arc(g, CX, CY, 14, 0.8F, i * Mth.TWO_PI / 12, i * Mth.TWO_PI / 12 + 0.26F, 0x907FB898);
            float off = p.off();
            for (float at = 16; at < off - 15; at += 5) {
                Draw.disc(g, CX + seenX * at / off, CY + seenY * at / off, 0.7F, 0x80E6E3D8);
            }
            if (p.rest <= 0) Props.target(g, x, y, 15, time, target());
        }
        if (flash > 0) {
            if (!calm()) Draw.disc(g, p.hitX, p.hitY, 26 * (1.4F - flash), 26 * (1.4F - flash), Draw.alpha(0xE8F6FF, flash * 0.5F), 0x00E8F6FF);
            Draw.arc(g, p.hitX, p.hitY, 30 * (1.3F - flash), 1, 0, Mth.TWO_PI, Draw.alpha(0xE8F6FF, flash));
        }
        drawSpecks(g, seconds);
        scan(g);
    }

    /** Lines and dust of an old tube. */
    private void scan(GuiGraphics g) {
        Draw.caption(g, p.part.label().getString().toUpperCase(java.util.Locale.ROOT), 26, 174, 0x9078AEBB);
        Draw.captionRight(g, "AP 60kV", W - 14, 174, 0x9078AEBB);
        if (calm()) return;
        float y = 14 + time * 38 % 168;
        Draw.gradient(g, 10, y - 12, W - 20, 12, 0x00A8DCEE, 0x14A8DCEE);
    }

    @Override
    protected void tool(GuiGraphics g) {
        if (p.treatment == Treatment.JOINT_WRENCH) Props.sprite(g, "wrench", p.handX, p.handY);
    }

    @Override
    protected boolean target() {
        float dx = p.handX - CX - p.boneX, dy = p.handY - CY - p.boneY;
        return dx * dx + dy * dy < 18 * 18;
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        readout(g, Math.round(p.alignment() * 100) + "%", text("progress"), x, y, w, Cmi.grade(p.alignment()));
        // A plot of the path of the bone.
        float cx = x + 16, cy = y + 29;
        Draw.rect(g, cx - 16, cy - 15, 32, 30, 0xFF10181B);
        Draw.rect(g, cx - 16, cy - 0.25F, 32, 0.5F, 0xFF2F4248);
        Draw.rect(g, cx - 0.25F, cy - 15, 0.5F, 30, 0xFF2F4248);
        Draw.arc(g, cx, cy, 2.6F, 0.7F, 0, Mth.TWO_PI, Cmi.GREEN);
        float px = 0, py = 0;
        for (int i = 0; i < path.length && path[i] != null; i++) {
            float nx = cx + path[i][0] * 0.22F, ny = cy + path[i][1] * 0.22F;
            if (i > 0) Draw.line(g, px, py, nx, ny, 0.6F, 0xFF5C7F88);
            px = nx;
            py = ny;
        }
        Draw.disc(g, cx + seenX * 0.22F, cy + seenY * 0.22F, 1.4F, Cmi.AMBER);
        Draw.caption(g, text("blows"), x + 38, y + 16, Cmi.DIM);
        Draw.text(g, Integer.toString(p.hits), x + 38, y + 23, p.hits > 4 ? Cmi.AMBER : Cmi.TEXT);
        Cmi.meter(g, x + 38, y + 39, w - 38, 3, p.speed() / 700, p.speed() > ReduceProcedure.FAST ? Cmi.GREEN : Cmi.FAINT);
    }

    @Override
    protected String[][] keys() {
        return new String[][] {{"hold", "swing"}};
    }

    @Override
    protected void event(Procedure.Event event) {
        if (event.cue() == Procedure.Cue.KNOCKED) {
            flash = 1;
            if (p.hits < path.length) path[p.hits] = new float[] {p.boneX, p.boneY};
            sound(ModSounds.FLESH_HIT, 1, 0.7F, 0);
            spray(event.x(), event.y(), 0xFFD6ECF4, 6, 60);
            jolt(3);
            hurt(6);
        } else if (event.cue() == Procedure.Cue.SEATED) {
            sound(ModSounds.JOINT_POP, 1, 0.8F, 0);
            jolt(5);
        }
    }
}
