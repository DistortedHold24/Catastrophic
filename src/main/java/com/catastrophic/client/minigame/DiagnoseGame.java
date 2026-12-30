package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.procedure.DiagnoseProcedure;
import com.catastrophic.procedure.DiagnoseProcedure.Button;
import com.catastrophic.procedure.DiagnoseProcedure.Stage;
import com.catastrophic.procedure.Procedure;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** A green screen that explains nothing, a keypad, and eight buttons of which three should be left alone. */
final class DiagnoseGame extends Workspace<DiagnoseProcedure> {
    private static final int GLOW = 0xFF7FE0A4;
    private static final int DULL = 0xFF3F7A5C;
    private static final int FAINT = 0xFF1C3A2E;
    private static final int WARN = 0xFFE0A24C;
    private static final int ALARM = 0xFFE05A44;
    private static final int[] COLORS = {0xFF7FB4C4, 0xFF7FB898, 0xFFD8C25A, 0xFFB9C6CA, 0xFF9A8CC4, 0xFFD2A354, 0xFFC98A54, 0xFFC75F52};

    private final float[] heats = new float[52];
    private float lastHeat;
    private float turn;

    DiagnoseGame(DiagnoseProcedure procedure, Setting setting) {
        super(procedure, setting);
        java.util.Arrays.fill(heats, p.heat);
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        Props.scene(g, "diagnose");
        if (time - lastHeat > 0.5F) {
            lastHeat = time;
            System.arraycopy(heats, 1, heats, 0, heats.length - 1);
            heats[heats.length - 1] = p.heat;
        }
        Draw.caption(g, text("screen." + p.stage.name().toLowerCase(Locale.ROOT)), 12, 10, GLOW);
        Draw.captionRight(g, p.stage.ordinal() + 1 + "/4", 168, 10, DULL);
        switch (p.stage) {
            case SPIN -> rotor(g, seconds);
            case LINE -> graph(g);
            case COUNT -> dish(g);
            case GEL -> gel(g);
        }
        if (p.dirty) smudges(g);
        if (p.refused < 0.5F) Draw.rect(g, 7, 7, 166, 128, Draw.alpha(0xE05A44, 0.35F * (1 - p.refused * 2)));
        gauges(g);
        keypad(g);
        for (Button button : Button.values()) button(g, button);
        drawSpecks(g, seconds);
    }

    private void rotor(GuiGraphics g, float seconds) {
        float speed = p.spinning <= 0 ? 0 : Math.min(1, p.spinning) * 26;
        turn = p.spinning <= 0 ? 0 : turn + speed * seconds;
        float cx = DiagnoseProcedure.ROTOR_X, cy = DiagnoseProcedure.ROTOR_Y;
        Draw.pixelRing(g, cx, cy, 44, DULL);
        Draw.pixelRing(g, cx, cy, 41, FAINT);
        Draw.pixelRing(g, cx, cy, 6, DULL);
        for (int side = 0; side < 2; side++) {
            float a = turn + side * Mth.PI, x = cx + Mth.cos(a) * 28, y = cy + Mth.sin(a) * 28;
            Draw.line(g, cx + Mth.cos(a) * 7, cy + Mth.sin(a) * 7, cx + Mth.cos(a) * 18, cy + Mth.sin(a) * 18, 1, DULL);
            Draw.pixelRing(g, x, y, 10, GLOW);
            int count = 0;
            for (boolean loaded : p.loaded) if (loaded) count++;
            if (side == 0) Draw.disc(g, x, y, 6, 0xFFB8483C);
            else for (int i = 0; i < count; i++) Draw.rect(g, x - 5 + i % 3 * 4, y - 3 + i / 3 * 4, 3, 3, GLOW);
        }
        Draw.caption(g, text("sample_mass", grams(p.sampleMass)), 12, 118, GLOW);
        Draw.caption(g, text("tare", grams(p.tare)), 12, 126, DULL);
        for (int i = 0; i < DiagnoseProcedure.TUBES; i++) {
            float x = DiagnoseProcedure.tubeX(i), y = DiagnoseProcedure.tubeY(i);
            boolean over = p.tubeAtHand() == i;
            int color = p.loaded[i] ? FAINT : over ? 0xFFD8FFE6 : GLOW;
            Draw.Pixels pixels = Draw.pixels(g);
            pixels.add(x - 5, y - 12, 10, 2, color);
            pixels.add(x - 4, y - 10, 1, 14, color);
            pixels.add(x + 3, y - 10, 1, 14, color);
            pixels.add(x - 3, y + 4, 6, 1, color);
            if (!p.loaded[i]) pixels.add(x - 3, y + 3 - p.tubes[i], 6, p.tubes[i], DULL);
            pixels.end();
            Draw.captionCentered(g, net.minecraft.network.chat.Component.literal(p.tubes[i] + " g").getVisualOrderText(), x, y + 7, color);
        }
    }

    private static String grams(float mass) {
        return String.format(Locale.ROOT, "%.1f g", mass);
    }

    private void graph(GuiGraphics g) {
        float x = DiagnoseProcedure.GRAPH_X, y = DiagnoseProcedure.GRAPH_Y, w = DiagnoseProcedure.GRAPH_W, h = DiagnoseProcedure.GRAPH_H;
        Draw.Pixels pixels = Draw.pixels(g);
        for (int i = 0; i <= 10; i++) pixels.add(x + w * i / 10, y, 1, h, i == 0 ? DULL : FAINT);
        for (int i = 0; i <= 6; i++) pixels.add(x, y + h - h * i / 6, w, 1, i == 0 ? DULL : FAINT);
        // What was read from the sample, as a dashed line across.
        float at = level(p.absorbance);
        for (int i = 0; i < w; i += 6) pixels.add(x + i, at, 3, 1, WARN);
        pixels.end();
        for (int i = 0; i <= 10; i += 2) Draw.captionCentered(g, net.minecraft.network.chat.Component.literal("" + i).getVisualOrderText(), x + w * i / 10, y + h + 3, DULL);
        for (int i = 0; i <= 6; i += 2) Draw.captionRight(g, String.format(Locale.ROOT, "%.1f", i * 0.2F), x - 3, y + h - h * i / 6 - 3, DULL);
        Draw.line(g, x, level(p.left), x + w, level(p.right), 1, GLOW);
        Draw.rect(g, x - 2, level(p.left) - 2, 5, 5, GLOW);
        Draw.rect(g, x + w - 2, level(p.right) - 2, 5, 5, GLOW);
        for (int i = 0; i < p.standards.length; i++) cross(g, x + w * (1 + i * 2) / DiagnoseProcedure.GRAPH_C, level(p.standards[i]), 0xFFE8F4D0);
        if (p.handX > x && p.handX < x + w && p.handY > y && p.handY < y + h) {
            Draw.rect(g, Math.round(p.handX), y, 1, h, 0x507FE0A4);
            Draw.rect(g, x, Math.round(p.handY), w, 1, 0x507FE0A4);
        }
        Draw.caption(g, "R² " + String.format(Locale.ROOT, "%.3f", p.fit()), x, 126, p.fit() > 0.97F ? GLOW : DULL);
        Draw.captionRight(g, "A = " + String.format(Locale.ROOT, "%.3f", p.absorbance), x + w, 126, WARN);
    }

    private static float level(float absorbance) {
        return Math.round(DiagnoseProcedure.GRAPH_Y + DiagnoseProcedure.GRAPH_H * (1 - absorbance / DiagnoseProcedure.GRAPH_A));
    }

    private static void cross(GuiGraphics g, float x, float y, int color) {
        Draw.Pixels pixels = Draw.pixels(g);
        for (int i = -2; i <= 2; i++) {
            pixels.add(Math.round(x) + i, y + i, 1, 1, color);
            if (i != 0) pixels.add(Math.round(x) + i, y - i, 1, 1, color);
        }
        pixels.end();
    }

    private void dish(GuiGraphics g) {
        float cx = DiagnoseProcedure.DISH_X, cy = DiagnoseProcedure.DISH_Y;
        Draw.disc(g, cx, cy, DiagnoseProcedure.DISH, 0xFF20382A);
        Draw.pixelRing(g, cx, cy, DiagnoseProcedure.DISH, GLOW);
        Draw.pixelRing(g, cx, cy, DiagnoseProcedure.DISH - 3, DULL);
        for (int i = 0; i < p.colonies.length; i += 2) {
            float x = Math.round(p.colonies[i]), y = Math.round(p.colonies[i + 1]);
            if (i / 2 < p.count) {
                Draw.disc(g, x, y, 2.5F + i % 3 * 0.5F, 0xFFB8E8A0);
                Draw.rect(g, x - 1, y - 1, 1, 1, 0xFFF4FFE8);
            } else {
                Draw.pixelRing(g, x, y, 3, 0xFF7FB898);
            }
        }
        Draw.caption(g, text("volume"), 118, 34, DULL);
        Draw.caption(g, "0.1 mL", 118, 43, GLOW);
        Draw.caption(g, text("dilution"), 118, 58, DULL);
        Draw.caption(g, "1:1" + "0".repeat(p.dilution), 118, 67, GLOW);
        Draw.caption(g, text("wanted"), 118, 82, DULL);
        Draw.caption(g, "? E ? /mL", 118, 91, WARN);
    }

    private void gel(GuiGraphics g) {
        lane(g, 14, text("lane.ladder"), 0xFFFFFF, FAINT, 1);
        lane(g, 44, text("lane.sample"), p.bands(-1), 0xFFD8FFE6, p.fixed ? 1 : 0.55F);
        if (p.fixed) lane(g, 74, net.minecraft.network.chat.Component.literal(code(p.shown)), p.bands(p.shown), GLOW, 1);
        float front = DiagnoseProcedure.GEL_Y + p.front * DiagnoseProcedure.RUNG * DiagnoseProcedure.RUNGS;
        if (!p.fixed) {
            float mark = DiagnoseProcedure.GEL_Y + DiagnoseProcedure.FRONT * DiagnoseProcedure.RUNG * DiagnoseProcedure.RUNGS;
            for (int i = 0; i < 90; i += 5) Draw.rect(g, 12 + i, mark, 2, 1, WARN);
            Draw.rect(g, 12, front, 88, 1, 0xFF78AEFF);
            if (p.live) sound(ModSounds.GEL_HUM, 1, 0.45F, 1.4F);
            if (p.live) for (int i = 0; i < 4; i++) Draw.rect(g, 12 + random.nextInt(88), 16 + random.nextInt(110), 2, 1, 0xFFBFE0FF);
            Draw.captionBlock(g, text("front", Math.round(p.front * 100)), DiagnoseProcedure.REFS_X, 30, 62, DULL);
            return;
        }
        if (p.handX > 12 && p.handX < 100 && p.handY > 16 && p.handY < 130) Draw.rect(g, 12, Math.round(p.handY), 88, 1, 0x607FE0A4);
        for (int i = 0; i < DiagnoseProcedure.GERMS; i++) {
            float x = DiagnoseProcedure.REFS_X + i % 3 * DiagnoseProcedure.REF_W, y = DiagnoseProcedure.REFS_Y + i / 3 * DiagnoseProcedure.REF_H;
            boolean over = p.referenceAtHand() == i;
            Draw.rect(g, x, y, DiagnoseProcedure.REF_W - 2, DiagnoseProcedure.REF_H - 2, p.marked[i] ? DULL : over ? 0xFF244A3A : FAINT);
            if (p.shown == i) Draw.rect(g, x, y + DiagnoseProcedure.REF_H - 3, DiagnoseProcedure.REF_W - 2, 1, GLOW);
            Draw.captionCentered(g, net.minecraft.network.chat.Component.literal(code(i)).getVisualOrderText(), x + DiagnoseProcedure.REF_W / 2 - 0.5F, y + 4, p.marked[i] ? 0xFFF4FFE8 : GLOW);
        }
    }

    private static String code(int reference) {
        return "R" + (char) ('A' + reference);
    }

    private void lane(GuiGraphics g, float x, net.minecraft.network.chat.Component name, int bands, int color, float strength) {
        Draw.rect(g, x, DiagnoseProcedure.GEL_Y - 1, 24, DiagnoseProcedure.RUNG * DiagnoseProcedure.RUNGS + 2, 0xFF0C1C16);
        Draw.Pixels pixels = Draw.pixels(g);
        for (int i = 0; i < DiagnoseProcedure.RUNGS; i++) {
            if ((bands & 1 << i) == 0) continue;
            // Before the front has passed, a band has not come down yet.
            float share = p.fixed ? 1 : Math.min(1, p.front / DiagnoseProcedure.FRONT);
            float y = Math.round(DiagnoseProcedure.GEL_Y + (i + 0.3F) * DiagnoseProcedure.RUNG * share);
            pixels.add(x + 2, y, 20, 2, Draw.scaleAlpha(color, strength));
        }
        pixels.end();
        Draw.captionCentered(g, name.getVisualOrderText(), x + 12, 125, DULL);
    }

    /** What the last stage left behind: false points, false colonies, false bands. */
    private void smudges(GuiGraphics g) {
        RandomSource r = RandomSource.create(p.stage.ordinal() * 77L);
        for (int i = 0; i < 26; i++) {
            float x = 14 + r.nextInt(148), y = 20 + r.nextInt(100);
            switch (p.stage) {
                case LINE -> cross(g, x, y, 0xFFE8F4D0);
                case COUNT -> Draw.disc(g, x, y, 3, 0xFFB8E8A0);
                default -> Draw.rect(g, x, y, 20, 2, GLOW);
            }
        }
        for (int i = 0; i < 9; i++) Draw.rect(g, 8, 14 + r.nextInt(116), 164, 1 + r.nextInt(3), 0x30E0A24C);
    }

    private void gauges(GuiGraphics g) {
        boolean blink = time % 0.6F < 0.3F;
        Draw.caption(g, text("heat"), 184, 10, p.heat > 0.8F && blink ? ALARM : Cmi.DIM);
        Draw.Pixels pixels = Draw.pixels(g);
        for (int i = 0; i < heats.length; i++) {
            float value = Mth.clamp(heats[i], 0, 1);
            pixels.add(183 + i, 40 - Math.round(value * 20), 1, 1, value > 0.8F ? ALARM : value < 0.1F ? Cmi.BLUE : WARN);
        }
        for (int i = 0; i < heats.length; i += 3) pixels.add(183 + i, 23, 1, 1, 0xFF7A2E26);
        pixels.end();
        Cmi.meter(g, 184, 45, 34, 4, 1 - p.harm, Cmi.grade(1 - p.harm));
        lamp(g, 224, 45, p.dirty && blink ? WARN : 0xFF3A2C18);
        lamp(g, 230, 45, p.bypass && blink ? ALARM : 0xFF381814);
        String shown = p.entry.isEmpty() ? time % 1 < 0.5F ? "_" : "" : p.entry;
        Draw.captionRight(g, shown, 234, 62.5F - Draw.captionHeight() / 2, ALARM);
    }

    private static void lamp(GuiGraphics g, float x, float y, int color) {
        Draw.rect(g, x, y, 4, 4, color);
    }

    private void keypad(GuiGraphics g) {
        for (int i = 0; i < DiagnoseProcedure.KEYS.length(); i++) {
            float x = DiagnoseProcedure.KEYS_X + i % 4 * DiagnoseProcedure.KEY_W, y = DiagnoseProcedure.KEYS_Y + i / 4 * DiagnoseProcedure.KEY_H;
            boolean over = p.keyAtHand() == i, down = over && p.holding;
            char key = DiagnoseProcedure.KEYS.charAt(i);
            int face = key == '=' ? 0xFF4C7A5C : key == 'C' ? 0xFF8A4238 : i % 4 == 3 ? 0xFF56605E : Character.isDigit(key) ? 0xFFC4C2B0 : 0xFF8F9084;
            // Thirteen wide, because a digit is five: an odd number has a middle.
            y = Math.round(y);
            cap(g, x, y, 13, 14, over ? Draw.mix(face, 0xFFFFFFFF, 0.2F) : face, down);
            Draw.captionCentered(g, net.minecraft.network.chat.Component.literal("" + key).getVisualOrderText(), x + 7, y + 3 + (down ? 1 : 0), i % 4 == 3 ? 0xFFF0EEE0 : 0xFF23282A);
        }
    }

    /** A key that stands out of its well, or lies in it. */
    private static void cap(GuiGraphics g, float x, float y, float w, float h, int color, boolean down) {
        Draw.Pixels pixels = Draw.pixels(g);
        float top = down ? 1 : 0;
        pixels.add(x, y + top, w, h - top, Draw.mix(color, 0xFF000000, 0.5F));
        pixels.add(x, y + top, w, h - 2, color);
        pixels.add(x, y + top, w, 1, Draw.mix(color, 0xFFFFFFFF, 0.35F));
        pixels.end();
    }

    private void button(GuiGraphics g, Button button) {
        int i = button.ordinal();
        float x = DiagnoseProcedure.BUTTONS_X + i % 4 * DiagnoseProcedure.BUTTON_W + 2, y = DiagnoseProcedure.BUTTONS_Y + i / 4 * DiagnoseProcedure.BUTTON_H + 2;
        boolean purge = button == Button.PURGE, over = p.buttonAtHand() == i, down = p.pushing(button) || button == Button.BYPASS && p.bypass;
        float w = 52, h = 17;
        if (purge) {
            x += 3;
            y += 3;
            w -= 5;
            h -= 4;
        }
        int color = over ? Draw.mix(COLORS[i], 0xFFFFFFFF, 0.2F) : COLORS[i];
        cap(g, x, y, w, h, color, down);
        Draw.captionCentered(g, text("button." + button.name().toLowerCase(Locale.ROOT)).getVisualOrderText(), x + w / 2, y + (h - Draw.captionHeight()) / 2 - 0.5F + (down ? 1 : 0), 0xFF1E2224);
        if (purge && !p.guardOpen) {
            Draw.rect(g, x - 1, y - 1, w + 2, h + 2, 0x70E8B0A0);
            for (int k = 0; k < 4; k++) Draw.rect(g, x + 5 + k * 12, y - 1, 2, h + 2, 0xFF8A2A22);
        }
    }

    @Override
    protected boolean target() {
        return p.keyAtHand() >= 0 || p.buttonAtHand() >= 0 || p.tubeAtHand() >= 0 || p.referenceAtHand() >= 0;
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        readout(g, Math.round(4 + p.heat * 40) + "°", text("chamber"), x, y, w, p.heat > 0.8F ? Cmi.RED : p.heat < 0.1F ? Cmi.BLUE : Cmi.TEXT);
        Cmi.meter(g, x, y + 12, w, 5, p.heat, p.heat > 0.8F ? Cmi.RED : Cmi.AMBER);
        Draw.caption(g, text("sample"), x, y + 26, Cmi.DIM);
        Cmi.meter(g, x, y + 36, w, 3, 1 - p.harm, Cmi.grade(1 - p.harm));
    }

    @Override
    protected String[][] keys() {
        return switch (p.stage) {
            case SPIN -> new String[][] {{"lmb", "load"}, {"space", "run"}};
            case LINE -> new String[][] {{"drag", "line"}, {"space", "run"}};
            case COUNT -> new String[][] {{"lmb", "type"}, {"space", "run"}};
            case GEL -> p.fixed ? new String[][] {{"scroll", "browse"}, {"lmb", "mark"}, {"space", "run"}} : new String[][] {{"hold", "volts"}};
        };
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case CLICK -> ClientEvents.playUi(p.keyAtHand() >= 0 ? ModSounds.KEY.get() : ModSounds.DIAL.get(), 1, 0.5F);
            case MODE -> {
                int button = p.buttonAtHand();
                if (button == Button.VENT.ordinal() || button == Button.STERILIZE.ordinal()) ClientEvents.playUi(ModSounds.VENT.get(), 1, 0.5F);
                else click(0.7F);
            }
            case PLACED, PULLED -> ClientEvents.playUi(ModSounds.GLASS.get(), event.cue() == Procedure.Cue.PLACED ? 1.2F : 0.9F, 0.5F);
            case CHARGING -> ClientEvents.playUi(ModSounds.CENTRIFUGE.get(), 1, 0.7F);
            case JAMMED -> {
                jolt(6);
                net.minecraft.client.Minecraft.getInstance().getSoundManager().stop(ModSounds.CENTRIFUGE.getId(), null);
                ClientEvents.playUi(ModSounds.CLAMP.get(), 0.6F, 0.8F);
            }
            case BUBBLE -> ClientEvents.playUi(ModSounds.SWALLOW.get(), 0.8F, 0.4F);
            case SURGE -> ClientEvents.playUi(ModSounds.STATIC_BURST.get(), 1.2F, 0.3F);
            case CAPTURED, READY -> ClientEvents.playUi(ModSounds.CLICK.get(), 1.5F, 0.7F);
            case SEATED -> ClientEvents.playUi(ModSounds.PAPER.get(), 1, 0.8F);
            case WRONG -> ClientEvents.playUi(ModSounds.BUZZER.get(), 1, 0.5F);
            case BURST -> {
                jolt(9);
                spray(90, 70, 0xFFB8483C, 40, 120);
                ClientEvents.playUi(ModSounds.GLASS.get(), 0.6F, 1);
            }
            default -> {}
        }
    }
}
