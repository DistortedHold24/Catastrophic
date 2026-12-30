package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.health.HealthState;
import com.catastrophic.procedure.Pads;
import com.catastrophic.procedure.Procedure;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** A bare chest, a tray and two electrodes on their wires. The manual and the automatic defibrillator share it. */
final class PadsView {
    private static final int[] WIRES = {0xFFC75F52, 0xFFE6E3D8};

    private PadsView() {}

    /** @param plugX where the wires come from */
    static void draw(GuiGraphics g, Procedure p, Pads pads, float time, float plugX, float plugY, boolean open) {
        Props.scene(g, "chest");
        HealthState s = p.patient;
        if (s.respiration > 2 && !s.arrested) { // It breathes, if it does.
            float breath = 0.5F + 0.5F * Mth.sin(time * s.respiration / 60 * Mth.TWO_PI);
            Draw.rect(g, 38, 88 - Math.round(breath * 2), 80, 1, Draw.alpha(0x5A2A20, 0.25F + breath * 0.3F));
        }
        for (int i = 0; i < 2; i++) {
            float x = pads.x[i], y = pads.y[i];
            float bow = 14 + Mth.sin(time * 1.3F + i) * (pads.held == i ? 3 : 0);
            Props.wire(g, Props.curve(plugX + i * 6, plugY, (plugX + x) / 2, Math.max(plugY, y) + bow, x, y + 4), WIRES[i]);
        }
        for (int i = 0; i < 2; i++) {
            float x = pads.x[i], y = pads.y[i];
            boolean held = pads.held == i;
            if (held || !pads.stuck[i]) Props.sprite(g, "electrode", x + (held ? 4 : 1), y + (held ? 6 : 2), 0, 1, 0x50000000);
            Props.sprite(g, pads.sealed[i] ? "electrode_sealed" : "electrode", x, held ? y - 2 : y);
            if (pads.stuck[i]) { // Pressed on: the skin folds along its edge.
                Draw.rect(g, x - 11, y + Pads.HEIGHT, 22, 1, 0x603A1810);
                Draw.rect(g, x + Pads.WIDTH, y - 13, 1, 26, 0x483A1810);
            } else if (open && !held) {
                Props.target(g, x, y, 17, time, over(p, pads, i));
            }
        }
    }

    private static boolean over(Procedure p, Pads pads, int i) {
        return Math.abs(p.handX - pads.x[i]) < Pads.WIDTH && Math.abs(p.handY - pads.y[i]) < Pads.HEIGHT;
    }

    static boolean target(Procedure p, Pads pads) {
        return pads.held < 0 && (over(p, pads, 0) || over(p, pads, 1));
    }

    /** Sounds of the electrodes. @return whether this was one of them */
    static boolean event(Procedure.Event event) {
        switch (event.cue()) {
            case PEEL -> ClientEvents.playUi(ModSounds.PAD_PEEL.get(), 1, 0.6F);
            case GRIPPED -> ClientEvents.playUi(ModSounds.CLICK.get(), 0.8F, 0.4F);
            case PLACED -> ClientEvents.playUi(ModSounds.PAD_STICK.get(), 1, 0.7F);
            case DROPPED -> ClientEvents.playUi(ModSounds.TRAY.get(), 1.1F, 0.5F);
            default -> {
                return false;
            }
        }
        return true;
    }

    /** The current from one pad to the other, in hard pixels. @param strength 1 right after the shock, 0 when it is over */
    static void current(GuiGraphics g, Pads pads, float strength, RandomSource random) {
        if (strength <= 0) return;
        for (int bolt = 0; bolt < 3; bolt++) {
            int count = 13;
            float[] xs = new float[count], ys = new float[count];
            for (int i = 0; i < count; i++) {
                float t = i / (count - 1F), loose = (i == 0 || i == count - 1 ? 0 : 1) * 26 * strength;
                xs[i] = Mth.lerp(t, pads.x[0], pads.x[1]) + (random.nextFloat() - 0.5F) * loose;
                ys[i] = Mth.lerp(t, pads.y[0], pads.y[1]) + (random.nextFloat() - 0.5F) * loose;
            }
            if (bolt == 0) Draw.polyline(g, xs, ys, count, 5, Draw.alpha(0x5FB4E8, 0.45F * strength), Draw.alpha(0x5FB4E8, 0.45F * strength));
            Draw.polyline(g, xs, ys, count, bolt == 0 ? 2 : 1, bolt == 0 ? 0xFFF4FCFF : 0xFFA8DCF6, bolt == 0 ? 0xFFF4FCFF : 0xFFA8DCF6);
        }
        for (int i = 0; i < 2; i++) {
            float r = 16 + (1 - strength) * 14;
            Draw.arc(g, pads.x[i], pads.y[i], r, 1, 0, Mth.TWO_PI, Draw.alpha(0xBFE8FF, strength));
            Draw.arc(g, pads.x[i], pads.y[i], r + 4, 1, 0, Mth.TWO_PI, Draw.alpha(0x5FB4E8, strength * 0.6F));
        }
    }
}
