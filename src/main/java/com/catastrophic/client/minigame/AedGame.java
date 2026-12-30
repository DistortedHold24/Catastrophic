package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.client.Waves;
import com.catastrophic.procedure.AedProcedure;
import com.catastrophic.procedure.AedProcedure.Stage;
import com.catastrophic.procedure.Pads;
import com.catastrophic.procedure.Procedure;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;

/** The chest on the left, the talking box on the right. What it says runs along the lower edge, where it covers nothing. */
final class AedGame extends Workspace<AedProcedure> {
    private static final int UNIT_Y = 78;

    private String said = "";
    private float saidAt = -9;
    private float shock;

    AedGame(AedProcedure procedure, Setting setting) {
        super(procedure, setting);
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        shock = Math.max(0, shock - seconds * 1.6F);
        if (shock > 0.75F && !calm()) g.pose().translate(0, -Math.round((shock - 0.75F) * 16), 0); // The body arches.
        PadsView.draw(g, p, p.pads, time, 178, 84, p.stage == Stage.ATTACH);
        Props.sprite(g, "aed_unit", AedProcedure.UNIT_X, UNIT_Y);
        unit(g);
        if (p.stage == Stage.ANALYZE) scan(g);
        if (!said.isEmpty()) speech(g);
        PadsView.current(g, p.pads, shock, random);
        if (shock > 0.8F) Draw.rect(g, 0, 0, W, H, Draw.alpha(0xF4FAFF, calm() ? 0.2F : (shock - 0.8F) * 4));
        drawSpecks(g, seconds);
    }

    private void unit(GuiGraphics g) {
        float x = AedProcedure.UNIT_X, y = UNIT_Y;
        boolean on = p.stage != Stage.OFF;
        // Screen: the rhythm once it can hear it, before that what to do.
        if (!on) Draw.rect(g, x + 6, y + 6, 78, 44, 0xD0060A0A);
        else if (p.stage != Stage.ATTACH) {
            int color = p.shockable ? Cmi.AMBER : 0xFF8CF0B4;
            waves.draw(g, Waves.Channel.HEART, x + 6, y + 13, 78, 36, color, 180);
            Draw.captionRight(g, p.patient.fibrillation > 0 || p.patient.arrested ? "---" : Integer.toString(Math.round(p.patient.heartRate)), x + 82, y + 8, color);
        } else {
            Props.sprite(g, "aed_guide", x + 25, y + 8);
            Draw.Pixels pixels = Draw.pixels(g);
            boolean blink = calm() || Mth.sin(time * 6) > 0;
            for (int i = 0; i < 2; i++) {
                float px = x + (i == 0 ? 34 : 49), py = y + (i == 0 ? 18 : 32);
                pixels.add(px - 1, py - 1, 9, 11, 0xFF0A1512);
                pixels.add(px, py, 7, 9, p.misplaced ? blink ? Cmi.RED : 0xFF5A2A24 : p.pads.stuck[i] ? 0xFF7FCB9A : blink ? Cmi.AMBER : 0xFF5C4A24);
                pixels.add(px, py, 7, 1, 0x60FFFFFF);
            }
            pixels.end();
            if (p.misplaced) {
                if (blink) Draw.caption(g, text("wrong_place"), x + 8, y + 42, Cmi.RED);
                for (int i = 0; i < 2; i++) if (p.pads.misplaced(i, p.ease) && blink) Draw.arc(g, p.pads.x[i], p.pads.y[i], 21, 2, 0, Mth.TWO_PI, Cmi.RED);
            }
        }
        // The loudspeaker moves while it talks.
        if (time - saidAt < 1.8F) {
            Draw.Pixels pixels = Draw.pixels(g);
            for (int i = 0; i < 9; i++) {
                int h = Math.abs(Math.round(Mth.sin(time * 21 + i * 1.7F) * 2));
                pixels.add(x + 24 + i * 5, y + 56 - h, 2, 1 + h * 2, 0xFF1E4A34);
            }
            pixels.end();
        }
        key(g, AedProcedure.POWER_X, AedProcedure.POWER_Y, 9, on ? 0xFF6FCB8C : 0xFF3F7A58, on);
        Draw.Pixels power = Draw.pixels(g);
        power.add(AedProcedure.POWER_X - 1, AedProcedure.POWER_Y - 5, 2, 5, 0xFFF2F5EE);
        power.add(AedProcedure.POWER_X - 4, AedProcedure.POWER_Y - 2, 1, 5, 0xFFF2F5EE);
        power.add(AedProcedure.POWER_X + 3, AedProcedure.POWER_Y - 2, 1, 5, 0xFFF2F5EE);
        power.add(AedProcedure.POWER_X - 3, AedProcedure.POWER_Y + 3, 6, 1, 0xFFF2F5EE);
        power.end();
        boolean ready = p.stage == Stage.PRESS;
        boolean lit = ready && (calm() || Mth.sin(time * 14) > -0.2F);
        key(g, AedProcedure.SHOCK_X, AedProcedure.SHOCK_Y, 15, lit ? 0xFFFF9A3C : p.stage == Stage.CHARGE ? 0xFF9A6A2C : 0xFF6A4A2A, lit);
        Draw.Pixels bolt = Draw.pixels(g);
        int[][] rows = {{1, -9, 4}, {0, -7, 4}, {-1, -5, 4}, {-3, -3, 4}, {-4, -1, 9}, {0, 1, 4}, {-1, 3, 4}, {-2, 5, 3}, {-3, 7, 2}};
        for (int[] row : rows) bolt.add(AedProcedure.SHOCK_X + row[0], AedProcedure.SHOCK_Y + row[1], row[2], 2, lit ? 0xFFFFFFFF : 0xFFD9C9A8);
        bolt.end();
        if (p.stage == Stage.CHARGE) Draw.arc(g, AedProcedure.SHOCK_X, AedProcedure.SHOCK_Y, 18, 2, 0, Mth.TWO_PI * Math.min(1, p.inStage / 3), Cmi.AMBER);
        if (p.stage == Stage.OFF) Props.target(g, AedProcedure.POWER_X, AedProcedure.POWER_Y, 13, time, target());
        if (ready) Props.target(g, AedProcedure.SHOCK_X, AedProcedure.SHOCK_Y, 20, time * 2, target());
    }

    private static void key(GuiGraphics g, float x, float y, int r, int color, boolean lit) {
        Draw.disc(g, x, y + 1, r + 2, 0xFF1C1A10);
        Draw.disc(g, x, y, r, Draw.mix(color, 0xFF000000, 0.35F));
        Draw.disc(g, x, y - 1, r - 1, lit ? Draw.mix(color, 0xFFFFFFFF, 0.2F) : color);
    }

    /** It listens: a line runs over the chest. */
    private void scan(GuiGraphics g) {
        float y = 26 + (time * 55) % 140;
        Draw.rect(g, 14, y, 128, 1, 0xB07FE0B0);
        Draw.rect(g, 14, y - 3, 128, 3, 0x307FE0B0);
        if (p.touching()) Draw.rect(g, 0, 0, Pads.CHEST, H, 0x30E2503F);
    }

    private void speech(GuiGraphics g) {
        Draw.rect(g, 0, H - 11, W, 11, 0xF00E1614);
        Draw.rect(g, 0, H - 11, W, 1, 0xFF3F5E52);
        // Letter by letter, as fast as it speaks.
        String line = text("say." + said).getString();
        int shown = Math.min(line.length(), (int) ((time - saidAt) * 26));
        // Too long for one line: only the sentence it is at.
        int from = Draw.captionWidth(line) > W - 10 ? Math.max(0, line.lastIndexOf(". ", Math.max(0, shown - 2)) + 1) : 0;
        Draw.caption(g, line.substring(from, shown).trim(), 5, H - 8, 0xFFA8F0C4);
    }

    private void say(String key, Supplier<SoundEvent> voice) {
        said = key;
        saidAt = time;
        ClientEvents.playUi(voice.get(), 1, 1);
    }

    @Override
    protected boolean target() {
        return switch (p.stage) {
            case OFF -> near(AedProcedure.POWER_X, AedProcedure.POWER_Y, 12);
            case ATTACH -> PadsView.target(p, p.pads);
            case PRESS -> near(AedProcedure.SHOCK_X, AedProcedure.SHOCK_Y, 17);
            default -> false;
        };
    }

    private boolean near(float x, float y, float r) {
        return Mth.square(p.handX - x) + Mth.square(p.handY - y) < r * r;
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        int on = (p.pads.stuck[0] ? 1 : 0) + (p.pads.stuck[1] ? 1 : 0);
        readout(g, on + "/2", text("progress"), x, y, w, on == 2 ? Cmi.GREEN : Cmi.TEXT);
        float left = Cmi.row(g, text("contact"), p.contact > 0 ? Math.round(p.contact * 100) + "%" : "-", x, y + 14, w, Cmi.TEXT);
        boolean known = p.stage.ordinal() > Stage.ANALYZE.ordinal();
        left = Cmi.row(g, text("rhythm"), text(!known ? "rhythm.unknown" : p.shockable ? "rhythm.chaotic" : "rhythm.other").getString(), x, left, w, known && p.shockable ? Cmi.AMBER : Cmi.TEXT);
        Cmi.row(g, text("hands"), text(p.touching() ? "hands.on" : "hands.off").getString(), x, left, w, p.touching() && p.stage == Stage.ANALYZE ? Cmi.RED : Cmi.TEXT);
    }

    @Override
    protected String[][] keys() {
        return switch (p.stage) {
            case OFF -> new String[][] {{"lmb", "power"}};
            case ATTACH -> new String[][] {{"lmb", "peel"}, {"drag", "place"}};
            case PRESS -> new String[][] {{"lmb", "shock"}, {"space", "shock"}};
            default -> new String[][] {{"release", "away"}};
        };
    }

    @Override
    protected void event(Procedure.Event event) {
        if (PadsView.event(event)) return;
        switch (event.cue()) {
            case CLICK -> ClientEvents.playUi(ModSounds.MONITOR_ON.get(), 1, 0.6F);
            case CHARGING -> ClientEvents.playUi(ModSounds.DEFIB_CHARGE.get(), 1, 0.45F);
            case READY -> ClientEvents.playUi(ModSounds.DEFIB_READY.get(), 1, 0.4F);
            case SHOCK -> {
                shock = 1;
                ClientEvents.playUi(ModSounds.DEFIB_SHOCK.get(), 1, 1);
                spray(p.pads.x[0], p.pads.y[0], 0xFFD8F2FF, 14, 90);
                spray(p.pads.x[1], p.pads.y[1], 0xFFD8F2FF, 14, 90);
                jolt(9);
                if (p.hitMedic()) ClientEvents.playUi(ModSounds.NERVE_ZAP.get(), 1, 1);
            }
            case SAY_ATTACH -> say("attach", ModSounds.AED_ATTACH);
            case SAY_ANALYZING -> say("analyzing", ModSounds.AED_ANALYZING);
            case SAY_SHOCKABLE -> say("shockable", ModSounds.AED_SHOCKABLE);
            case SAY_NOT_SHOCKABLE -> say("not_shockable", ModSounds.AED_NOT_SHOCKABLE);
            case SAY_CHARGING -> say("charging", ModSounds.AED_CHARGING);
            case SAY_CLEAR -> say("clear", ModSounds.AED_CLEAR);
            case SAY_PRESS -> say("press", ModSounds.AED_PRESS);
            case SAY_DELIVERED -> say("delivered", ModSounds.AED_DELIVERED);
            case SAY_CPR -> say("cpr", ModSounds.AED_CPR);
            case SAY_CHECK -> say("check", ModSounds.AED_CHECK);
            default -> {}
        }
    }
}
