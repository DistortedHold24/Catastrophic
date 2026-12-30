package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.procedure.Procedure;
import com.catastrophic.procedure.TrepanProcedure;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Bare skull between retractors, a burr, and three gauges nobody explains. */
final class TrepanGame extends Workspace<TrepanProcedure> {
    private static final float CX = 122;
    private static final float CY = 70;
    /** Dust of each layer. */
    private static final int[] DUST = {0xFFB9685C, 0xFFF0E9D6, 0xFFB4453C, 0xFFE8D9B0, 0xFFD8C4C0, 0xFFD88C94};

    private final float[][] dust = new float[170][];
    private int nextDust;
    private float soundTimer;
    private float torque;
    /** Colours of dust and strength of torque over the last seconds. */
    private final int[] seenDust = new int[35];
    private final float[] seenTorque = new float[35];
    private float untilSample;

    TrepanGame(TrepanProcedure procedure, Setting setting) {
        super(procedure, setting);
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        float work = p.work(), hardness = p.hardness();
        soundTimer -= seconds;
        if (p.pressure > 0.05F && soundTimer <= 0 && seconds > 0) {
            soundTimer = 0.24F; // The pitch is a clue, so it does not vary by chance here.
            ClientEvents.playUi(ModSounds.DRILL.get(), 0.6F + p.speed * 0.7F + (1 - hardness) * 0.35F, 0.25F + p.pressure * 0.2F);
        }
        jolt(work * hardness * 1.2F);
        float felt = p.pressure * hardness / 1.15F + (random.nextFloat() - 0.5F) * 0.04F * p.pressure;
        torque += (felt - torque) * Math.min(1, seconds * 18);
        if ((untilSample -= seconds) <= 0) {
            untilSample = 0.3F;
            System.arraycopy(seenDust, 1, seenDust, 0, seenDust.length - 1);
            System.arraycopy(seenTorque, 1, seenTorque, 0, seenTorque.length - 1);
            seenDust[seenDust.length - 1] = work > 0.03F ? DUST[p.layer()] : 0;
            seenTorque[seenTorque.length - 1] = torque;
        }

        Props.scene(g, "trepan");
        dust(g, work, seconds);
        burr(g, work, hardness);
        drawSpecks(g, seconds);
        if (p.second) {
            Draw.disc(g, CX, CY, 55, 55, 0x70B4DCEA, 0x2888B4C8);
            for (int i = 0; i < 4; i++) {
                float r = (time * 40 + i * 14) % 55;
                Draw.arc(g, CX, CY, r, 0.8F, 0, Mth.TWO_PI, Draw.alpha(0xFFFFFF, 0.35F * (1 - r / 55)));
            }
        }
        if (p.heat > 0.6F) {
            Draw.disc(g, CX, CY, 36, 36, Draw.alpha(0xD8502F, (p.heat - 0.6F) * 0.9F), 0x00D8502F);
            if (random.nextFloat() < seconds * 20 * p.heat && !calm()) spray(CX + random.nextInt(20) - 10, CY - 12, 0x80D8D8D0, 1, 20);
        }
        Props.needle(g, 48, 163, 19, torque, 0xFF8E1F1A);
        Props.needle(g, 122, 163, 19, p.speed, 0xFF22282A);
        Props.needle(g, 196, 163, 19, p.heat / 1.2F, 0xFF22282A);
    }

    private void dust(GuiGraphics g, float work, float seconds) {
        if (work > 0.03F && seconds > 0) {
            for (int i = 0; i < 2; i++) {
                float a = random.nextFloat() * Mth.TWO_PI;
                float r = 23 + random.nextFloat() * random.nextFloat() * 30;
                dust[nextDust++ % dust.length] = new float[] {CX + Mth.cos(a) * r, CY + Mth.sin(a) * r, p.layer(), 1 + random.nextInt(3) * 0.5F};
            }
            if (random.nextFloat() < seconds * 30) spray(CX + Mth.cos(p.bit) * 20, CY + Mth.sin(p.bit) * 20, DUST[p.layer()], 1, 60);
        }
        Draw.Pixels pixels = Draw.pixels(g);
        for (int i = 0; i < dust.length; i++) {
            if (dust[i] == null) continue;
            if (p.second && random.nextFloat() < seconds * 6) {
                dust[i] = null;
                continue;
            }
            float x = Math.round(dust[i][0] * 2) / 2F, y = Math.round(dust[i][1] * 2) / 2F, size = dust[i][3];
            pixels.add(x + 0.5F, y + 0.5F, size, size, 0x60000000);
            pixels.add(x, y, size, size, DUST[(int) dust[i][2]]);
        }
        pixels.end();
    }

    private void burr(GuiGraphics g, float work, float hardness) {
        float shake = p.pressure * hardness * (calm() ? 0.3F : 1);
        float x = CX + Mth.sin(p.bit) * shake * 1.5F, y = CY + Mth.cos(p.bit * 1.3F) * shake;
        Draw.disc(g, CX, CY, 24, 24, 0xFF1A0808, 0xFF6B4A3C);
        Draw.arc(g, CX, CY, 24, 1, 0, Mth.TWO_PI, 0xFFF0E6CC);
        Props.sprite(g, "burr", x, y, p.bit, 1, Props.WHITE);
        if (work > 0.05F && !calm()) {
            for (int i = 0; i < 3; i++) Draw.arc(g, x, y, 11 + i * 4, 2.5F, p.bit + i, p.bit + i + 1.5F, Draw.alpha(0xE8F0F0, 0.10F + 0.14F * p.speed));
        }
    }

    @Override
    protected boolean target() {
        return p.pressure > 0;
    }

    /** What has been seen and felt so far. Reading it is up to the medic. */
    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        Draw.caption(g, text("progress"), x, y, Cmi.DIM);
        Draw.rect(g, x, y + 9, w, 20, 0xFF10181B);
        Draw.Pixels pixels = Draw.pixels(g);
        float step = w / seenDust.length;
        for (int i = 0; i < seenDust.length; i++) {
            float h = 19 * Mth.clamp(seenTorque[i], 0, 1);
            pixels.add(x + i * step, y + 29 - h, step, h, 0xFF6E8A90, 0xFF33474D);
            if (seenDust[i] != 0) pixels.add(x + i * step, y + 30, step, 4, seenDust[i]);
        }
        pixels.end();
        Draw.caption(g, text("bone"), x, y + 38, Cmi.DIM);
        Cmi.meter(g, x + 28, y + 39.5F, w - 28, 3, 1 - p.harm, Cmi.grade(1 - p.harm));
    }

    @Override
    protected String[][] keys() {
        return new String[][] {{"hold", "press"}, {"rmb", "rinse"}, {"scroll", "speed"}, {"space", "lift"}};
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case CLICK -> click(0.8F + p.speed * 0.5F);
            case SEATED -> sound(ModSounds.BONE_CRACK, 1.4F, 0.5F, 0);
            case TORN, BURST -> {
                sound(event.cue() == Procedure.Cue.BURST ? ModSounds.SQUELCH : ModSounds.BONE_CRACK, 0.8F, 0.7F, 0);
                spray(CX, CY, 0xFFA3202A, 18, 70);
                jolt(6);
                hurt(6);
            }
            default -> {}
        }
    }
}
