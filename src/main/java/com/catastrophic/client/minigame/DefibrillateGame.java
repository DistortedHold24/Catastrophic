package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.client.Waves;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.procedure.DefibrillateProcedure;
import com.catastrophic.procedure.Procedure;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** First the chest and the pads, then the front of an old machine: screen, capacitor, dial and two buttons. After the shock the chest again. */
final class DefibrillateGame extends Workspace<DefibrillateProcedure> {
    private static final float DIAL_X = DefibrillateProcedure.DIAL_X;
    private static final float DIAL_Y = DefibrillateProcedure.DIAL_Y;
    private static final float BUTTON_Y = DefibrillateProcedure.BUTTON_Y;

    DefibrillateGame(DefibrillateProcedure procedure, Setting setting) {
        super(procedure, setting);
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        if (!p.connected) {
            PadsView.draw(g, p, p.pads, time, 178, H + 4, true);
            Props.sprite(g, "paddle", 200, 138, 0.3F, 1, 0xFFB0B0B0);
            drawSpecks(g, seconds);
            return;
        }
        if (p.shocked >= 0) {
            shock(g);
            drawSpecks(g, seconds);
            return;
        }
        HealthState s = p.patient;
        Props.scene(g, "defibrillate");
        boolean alarm = s.fibrillation > 0 || s.arrested;
        waves.draw(g, Waves.Channel.HEART, 16, 22, 148, 38, alarm ? Cmi.AMBER : 0xFF7FCB9A, Waves.SAMPLES, p.gain);
        if (p.sync && s.fibrillation <= 0 && !s.arrested && p.beat > 0.38F && p.beat < 0.5F) Draw.rect(g, 86, 15, 5, 3, Cmi.TEXT); // It has seen a beat.
        if (p.pacing && p.running > 0) spikes(g);
        Draw.rect(g, 16, 61, 148, 1, 0xFF1F3230);
        waves.draw(g, Waves.Channel.PULSE, 16, 64, 148, 26, Cmi.BLUE);
        Draw.caption(g, "II  x" + (p.gain < 1 ? "0.5" : Integer.toString((int) p.gain)), 17, 13, 0x907FCB9A);
        if (p.sync) Draw.caption(g, "SYNC", 58, 13, p.waiting && time % 0.4F < 0.2F ? Cmi.TEXT : Cmi.AMBER);
        if (p.pacing) Draw.caption(g, "PACE " + p.rate + "/min", 98, 13, p.captured() ? Cmi.GREEN : Cmi.AMBER);
        Draw.caption(g, "PLETH", 17, 64, 0x9078AEBB);
        Draw.rect(g, 168, 13, 1, 77, 0xFF24393A);
        // A confused medic reads the estimate worse than it is.
        float error = 12 + (100 - HealthCapability.get(Minecraft.getInstance().player).brain.integrity) * 0.6F;
        value(g, 15, "HR", s.heartRate, alarm ? Cmi.AMBER : 0xFF7FCB9A);
        value(g, 31, "SYS", s.systolic, 0xFFB9A0C8);
        value(g, 47, "SpO2", s.oxygen, Cmi.BLUE);
        value(g, 63, p.pacing ? "RATE" : "EST", p.pacing ? p.rate : p.estimate(error), Cmi.DIM);
        value(g, 79, "OHM", p.ohms(), Cmi.TEXT);

        capacitor(g);
        float angle = (-135 + 270 * (p.power - 10) / 190) * Mth.DEG_TO_RAD;
        Draw.Pixels marks = Draw.pixels(g);
        for (int i = 0; i <= 18; i++) { // Lamps around the dial. Lines at these angles would be nothing but steps.
            float a = (-135 + 270F * i / 18) * Mth.DEG_TO_RAD;
            int size = i % 3 == 0 ? 3 : 2;
            marks.add(Math.round(DIAL_X + Mth.sin(a) * 26.5F - size / 2F), Math.round(DIAL_Y - Mth.cos(a) * 26.5F - size / 2F), size, size, a <= angle + 0.01F ? Cmi.AMBER : 0xFF46565A);
        }
        marks.end();
        Props.sprite(g, "knob", DIAL_X, DIAL_Y, angle, 1, Props.WHITE);
        String power = Integer.toString(Math.round(p.power));
        Draw.digits(g, power, 96 + Minecraft.getInstance().font.width(power) - 1, 124, 2, Cmi.AMBER);
        Draw.captionCentered(g, net.minecraft.network.chat.Component.literal(p.pacing ? "mA" : "J").getVisualOrderText(), 96.5F, 141, 0xFFA8843F);

        button(g, DefibrillateProcedure.CHARGE_X, p.pacing ? "rate" : "charge", p.charging || p.ready, Cmi.GREEN);
        boolean blink = p.ready && (calm() || Mth.sin(time * 9) > -0.3F);
        button(g, DefibrillateProcedure.SHOCK_X, p.pacing ? p.running > 0 ? "stop" : "start" : "shock", blink || p.pacing && p.running > 0, Cmi.AMBER);
        for (DefibrillateProcedure.Key key : DefibrillateProcedure.Key.values()) small(g, key);
        if (p.charging && !calm()) { // Sparks jump across the capacitor while it fills.
            float at = 15 + p.charge / 200 * 213;
            float[] xs = new float[6], ys = new float[6];
            for (int i = 0; i < 6; i++) {
                xs[i] = at + i * 4 - 4;
                ys[i] = 103 + (random.nextFloat() - 0.5F) * 9;
            }
            Draw.polyline(g, xs, ys, 6, 1, 0xFFE8FBFF, 0xFF6FC4F0);
        }
        if (p.ready) { // The whole front glows with it.
            float glow = calm() ? 0.5F : 0.5F + 0.5F * Mth.sin(time * 9);
            Draw.chamferEdge(g, 5, 4, W - 10, 108, 3, 1, Draw.alpha(0xFFB04A, 0.35F + glow * 0.6F));
            Draw.chamferEdge(g, 6, 5, W - 12, 106, 3, 1, Draw.alpha(0xFFB04A, glow * 0.4F));
        }
        drawSpecks(g, seconds);
    }

    private static void value(GuiGraphics g, float y, String name, float value, int color) {
        Draw.caption(g, name, 173, y, Draw.mix(color, 0xFF0C1414, 0.4F));
        Draw.digits(g, Integer.toString(Math.round(value)), W - 17, y, 1, color);
    }

    private void capacitor(GuiGraphics g) {
        Draw.Pixels pixels = Draw.pixels(g);
        int cells = 40;
        float w = 213F / cells;
        for (int i = 0; i < cells; i++) {
            float joules = (i + 0.5F) * 200 / cells;
            boolean lit = joules < p.charge;
            boolean wanted = joules < p.power;
            pixels.add(15 + i * w, 100, w - 1, 6, lit ? p.ready ? Cmi.AMBER : Draw.mix(Cmi.GREEN, Cmi.AMBER, i / 40F) : wanted ? 0xFF2F3B36 : 0xFF161D1E);
            if (lit) pixels.add(15 + i * w, 100, w - 1, 1, 0x70FFFFFF);
        }
        pixels.add(15 + p.power / 200 * 213 - 1, 99, 1, 8, 0xFFE6E3D8);
        pixels.end();
    }

    /** The mark that each pulse of the pacemaker leaves on the trace. */
    private void spikes(GuiGraphics g) {
        float since = p.running * p.rate / 60 % 1;
        if (since < 0.2F) Draw.rect(g, 16, 22, 148, 1, Draw.alpha(0xE6E3D8, 0.5F));
        Draw.rect(g, 152, 26, 9, 9, since < 0.2F ? Cmi.TEXT : 0xFF24393A);
        Draw.rect(g, 152, 38, 9, 9, p.captured() && since > 0.15F && since < 0.4F ? Cmi.GREEN : 0xFF24393A);
    }

    private void small(GuiGraphics g, DefibrillateProcedure.Key key) {
        float x = DefibrillateProcedure.KEYS_X + key.ordinal() * DefibrillateProcedure.KEY_W;
        boolean on = switch (key) {
            case MODE -> p.pacing;
            case SYNC -> p.sync;
            case GAIN -> p.gain != 1;
            case DISARM -> false;
        };
        boolean over = p.keyAtHand() == key.ordinal();
        float y = DefibrillateProcedure.KEYS_Y, w = DefibrillateProcedure.KEY_W - 2, h = DefibrillateProcedure.KEY_H;
        int face = over ? 0xFF64757B : 0xFF4B5A60, sink = over && p.holding ? 1 : 0;
        Draw.Pixels pixels = Draw.pixels(g);
        pixels.add(x, y, w, h, 0xFF0C1012);
        pixels.add(x + 1, y + 1 + sink, w - 2, h - 2 - sink, Draw.mix(face, 0xFF000000, 0.45F));
        pixels.add(x + 1, y + 1 + sink, w - 2, h - 4, face);
        pixels.add(x + 1, y + 1 + sink, w - 2, 1, 0x50FFFFFF);
        // A strip of light above the name, so that the name can stand in the middle.
        pixels.add(x + 8, y + 5 + sink, w - 16, 3, 0xFF151C1F);
        if (on) pixels.add(x + 9, y + 6 + sink, w - 18, 1, Cmi.AMBER);
        pixels.end();
        Draw.captionCentered(g, text("key." + (key == DefibrillateProcedure.Key.MODE ? "mode" : key.name().toLowerCase(java.util.Locale.ROOT))).getVisualOrderText(), x + (w + 1) / 2, y + 12 + sink, on ? 0xFFF2D9A4 : Cmi.TEXT);
    }

    private void button(GuiGraphics g, float x, String key, boolean lit, int color) {
        boolean over = over(x);
        Props.consoleButton(g, x, BUTTON_Y, DefibrillateProcedure.BUTTON_W, DefibrillateProcedure.BUTTON_H, text("key." + key), over, over && p.holding, lit, color);
    }

    private boolean over(float x) {
        return p.handX >= x && p.handX < x + DefibrillateProcedure.BUTTON_W && p.handY >= BUTTON_Y && p.handY < BUTTON_Y + DefibrillateProcedure.BUTTON_H;
    }

    /** Seen on the patient: the body arches, the current runs from pad to pad, smoke rises. */
    private void shock(GuiGraphics g) {
        float left = Math.max(0, 1 - p.shocked * 1.6F);
        int lift = calm() ? 0 : Math.round(Math.max(0, Mth.sin(Math.min(1, p.shocked * 4) * Mth.PI)) * 7);
        g.pose().pushPose();
        g.pose().translate(0, -lift, 0);
        PadsView.draw(g, p, p.pads, time, 178, H + 8, false);
        PadsView.current(g, p.pads, left, random);
        Draw.Pixels pixels = Draw.pixels(g);
        for (int i = 0; i < 2; i++) for (int k = 0; k < 7; k++) {
            float rise = p.shocked * 50 + k * 5;
            pixels.add(p.pads.x[i] - 9 + (k * 7) % 19 + Mth.sin(rise * 0.2F + k) * 3, p.pads.y[i] - 14 - rise, 3, 3, Draw.alpha(0x9AA4A8, Math.max(0, 0.6F - p.shocked * 0.8F)));
        }
        pixels.end();
        g.pose().popPose();
        if (p.shocked < 0.12F) Draw.rect(g, 0, 0, W, H, Draw.alpha(0xF4FAFF, calm() ? 0.2F : 1 - p.shocked * 8));
    }

    private boolean atDial() {
        return Math.abs(p.handX - DIAL_X) < 28 && Math.abs(p.handY - DIAL_Y) < 28;
    }

    @Override
    protected boolean target() {
        if (!p.connected) return PadsView.target(p, p.pads);
        return atDial() || p.keyAtHand() >= 0 || p.pacing && over(DefibrillateProcedure.SHOCK_X) || over(DefibrillateProcedure.CHARGE_X) || p.ready && over(DefibrillateProcedure.SHOCK_X);
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        if (!p.connected) {
            int on = (p.pads.stuck[0] ? 1 : 0) + (p.pads.stuck[1] ? 1 : 0);
            readout(g, on + "/2", text("pads"), x, y, w, on == 2 ? Cmi.GREEN : Cmi.TEXT);
            for (int i = 0; i < 2; i++) {
                Draw.rect(g, x + i * (w / 2 + 1), y + 14, w / 2 - 1, 7, 0xFF10181B);
                Draw.rect(g, x + i * (w / 2 + 1) + 1, y + 15, w / 2 - 3, 5, p.pads.stuck[i] ? Cmi.GREEN : p.pads.sealed[i] ? 0xFF33454B : Cmi.AMBER);
            }
            return;
        }
        if (p.pacing) {
            readout(g, Math.round(p.power) + " mA", text("current"), x, y, w, p.captured() ? Cmi.GREEN : Cmi.TEXT);
            Cmi.meter(g, x, y + 12, w, 5, p.power / 200, Cmi.AMBER);
            return;
        }
        readout(g, Math.round(p.charge) + " J", text("progress"), x, y, w, p.ready ? Cmi.AMBER : Cmi.TEXT);
        float cx = x + w / 2, cy = y + 36;
        Draw.arc(g, cx, cy, 20, 4, -1.4F, 1.4F, 0xFF2A383D);
        float set = -1.4F + 2.8F * p.power / 200, now = -1.4F + 2.8F * p.charge / 200;
        if (p.charge > 1) Draw.arc(g, cx, cy, 20, 4, -1.4F, now, p.ready ? Cmi.AMBER : Cmi.GREEN);
        Draw.line(g, cx + Mth.sin(set) * 16.5F, cy - Mth.cos(set) * 16.5F, cx + Mth.sin(set) * 23.5F, cy - Mth.cos(set) * 23.5F, 1, Cmi.TEXT);
        Draw.captionCentered(g, text(p.shocked >= 0 ? "state.fired" : p.ready ? "state.ready" : p.charging ? "state.charging" : "state.idle").getVisualOrderText(), cx, cy - 3, p.ready ? Cmi.AMBER : Cmi.DIM);
    }

    @Override
    protected String[][] keys() {
        if (!p.connected) return new String[][] {{"lmb", "peel"}, {"drag", "place"}, {"space", "connect"}};
        if (p.pacing) return new String[][] {{"scroll", "milliamps"}, {"lmb", p.running > 0 ? "stop" : "start"}};
        return new String[][] {{"scroll", "energy"}, {"lmb", p.ready ? "shock" : "charge"}};
    }

    @Override
    protected void event(Procedure.Event event) {
        if (!p.connected && PadsView.event(event)) return;
        switch (event.cue()) {
            case CLICK -> sound(ModSounds.DIAL, 0.9F + p.power / 500, 0.6F, 0.02F);
            case MODE -> click(0.8F);
            case WRONG -> ClientEvents.playUi(ModSounds.MONITOR_OFF.get(), 1, 0.6F);
            case SURGE -> ClientEvents.playUi(ModSounds.PACER.get(), 1, 0.35F + p.power / 500);
            case CHARGING -> ClientEvents.playUi(ModSounds.DEFIB_CHARGE.get(), 1, 0.55F);
            case READY -> ClientEvents.playUi(p.ready ? ModSounds.DEFIB_READY.get() : ModSounds.MONITOR_ON.get(), 1, 0.5F);
            case BEAT -> {
                if (p.connected) ClientEvents.playUi(ModSounds.MONITOR_BEEP.get(), 0.9F, 0.18F);
            }
            case SHOCK -> {
                ClientEvents.playUi(ModSounds.DEFIB_SHOCK.get(), 1, 1);
                for (int i = 0; i < 2; i++) {
                    spray(p.pads.x[i], p.pads.y[i], 0xFFFFFFFF, 12, 120);
                    spray(p.pads.x[i], p.pads.y[i], 0xFF6FC4F0, 18, 80);
                }
                jolt(10);
            }
            default -> {}
        }
    }
}
