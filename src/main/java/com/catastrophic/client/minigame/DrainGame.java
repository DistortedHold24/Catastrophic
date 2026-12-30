package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.health.HealthState;
import com.catastrophic.procedure.DrainProcedure;
import com.catastrophic.procedure.DrainProcedure.Stage;
import com.catastrophic.procedure.Procedure;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** A cut through the chest wall, a drainage unit with three chambers, and the console under them. */
final class DrainGame extends Workspace<DrainProcedure> {
    private static final float TUBE_Y = 64;
    private static final float FROM = 6;
    private static final float TO = 138;
    private static final float CHAMBER_TOP = 31;
    private static final float CHAMBER_H = 82;

    private final List<float[]> bubbles = new ArrayList<>();
    private final boolean blood;
    /** How far the content of the hose has run. */
    private float flow;
    /** How much of the space behind the chest wall is lit, once the tube is through. */
    private float revealed;

    DrainGame(DrainProcedure procedure, Setting setting) {
        super(procedure, setting);
        HealthState s = p.patient;
        blood = s.hemothorax >= s.pneumothorax;
    }

    private static float at(float depth) {
        return FROM + depth * (TO - FROM);
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        revealed += ((p.through() ? 1 : 0) - revealed) * Math.min(1, seconds * 6);
        if (p.stage == Stage.DRAIN) flow += seconds * (6 + 60 * p.suction);
        Props.scene(g, "drain");
        chest(g);
        chambers(g, seconds);
        if (p.stage != Stage.INSERT) toUnit(g);
        console(g);
        drawSpecks(g, seconds);
    }

    private void chest(GuiGraphics g) {
        float wall = at(p.wall);
        if (revealed > 0.01F) {
            Draw.gradientAcross(g, wall, 0, 150 - wall, 128, Draw.alpha(0x2A0A0E, revealed), Draw.alpha(0x12060A, revealed));
            // The lung comes forward when it fills.
            float edge = wall + 26 - 22 * p.inhaled() + p.left * 10;
            Props.piece(g, "lung", edge, 64, 0, 1, 0, 0, Math.max(0, 150 - edge + 4), 128, Draw.alpha(0xFFFFFF, revealed));
            if (blood) {
                float level = 128 - p.left * 50;
                Draw.gradient(g, wall, level, 150 - wall, 128 - level, Draw.alpha(0xA3202A, revealed * 0.6F), Draw.alpha(0x5A0A10, revealed * 0.85F));
                Draw.rect(g, wall, level, 150 - wall, 0.5F, Draw.alpha(0xF08080, revealed * 0.7F));
            }
            Draw.gradientAcross(g, wall - 1, 0, 3, 128, Draw.alpha(0xF0B0A0, revealed), Draw.alpha(0x7A2A2A, revealed));
        }
        // The chest heaves: the only sign of the lung before the tube is through.
        float heave = p.inhaled();
        Draw.gradientAcross(g, 0, 0, 150, 128, Draw.alpha(0x200606, 0.30F * (1 - heave)), Draw.alpha(0x200606, 0.10F * (1 - heave)));
        for (float ry : new float[] {24, 104}) Draw.disc(g, 46, ry, 18, 21, Draw.alpha(0xFFF0E0, heave * 0.10F), 0x00FFF0E0);

        float tip = at(p.depth);
        if (p.depth > 0.01F) {
            Draw.disc(g, 4, TUBE_Y, 9, 11, 0xB08E1620, 0x008E1620);
            Draw.rect(g, 0, TUBE_Y - 6, tip - 4, 13, 0x50200508);
        }
        int inside = inside();
        float sag = p.stage == Stage.INSERT ? 0 : 5;
        Props.hose(g, Props.curve(-12, TUBE_Y, tip * 0.4F, TUBE_Y, tip * 0.8F, TUBE_Y + sag * 0.4F, tip, TUBE_Y + sag), 9, inside, -flow);
        Draw.Pixels pixels = Draw.pixels(g);
        for (int i = 0; i < 5; i++) { // The eyes through which it drinks.
            float x = tip - 6 - i * 8;
            if (x > 0) pixels.add(x, TUBE_Y + (i % 2 == 0 ? -2 : 1) + sag * 0.6F, 3, 2, 0xFF1A1014);
        }
        if (p.stage == Stage.INSERT) {
            // The trocar, a steel point inside the hose until it is through.
            for (int i = 0; i < 9; i++) {
                float half = Math.min(3, (9 - i) * 0.45F);
                pixels.add(tip + i, TUBE_Y - half, 1, half * 2 + 1, 0xFF7E9096);
                pixels.add(tip + i, TUBE_Y - half, 1, 1, 0xFFE4EEF0);
                pixels.add(tip + i, TUBE_Y + half, 1, 1, 0xFF39474C);
            }
        }
        pixels.end();
        if (p.stage == Stage.INSERT && !p.holding) Props.target(g, tip + 2, TUBE_Y, 10, time, target());
    }

    private int inside() {
        return p.stage == Stage.INSERT || p.left >= 1 ? 0xFF56686B : blood ? 0xFF8C1C26 : 0xFF7F9599;
    }

    /** The hose from the skin along the front and up the rack into the cork of the first jar. */
    private void toUnit(GuiGraphics g) {
        Props.hose(g, Props.curve(-4, TUBE_Y, 5, 84, 16, 108, 48, 119, 100, 119, 138, 111, 150, 84, 151, 44, 154, 16, 163, 10, 171, 14, 171, 24), 7, inside(), flow);
        Draw.Pixels pixels = Draw.pixels(g);
        pixels.add(167, 20, 9, 4, 0xFF3A2A18);
        pixels.add(168, 20, 7, 3, 0xFFC79A4A);
        pixels.add(168, 20, 7, 1, 0xFFF0CF86);
        pixels.end();
        if (p.stage == Stage.CLAMP) Props.sprite(g, "clamp", 66, 119);
    }

    private void chambers(GuiGraphics g, float seconds) {
        float bottom = CHAMBER_TOP + CHAMBER_H;
        Draw.Pixels pixels = Draw.pixels(g);
        // What has come out.
        float got = (1 - p.left) * (CHAMBER_H - 6);
        pixels.add(160, bottom - got, 22, got, blood ? 0xFFA3202A : 0xFF6A8E94, blood ? 0xFF56101A : 0xFF34545A);
        if (got > 1) pixels.add(160, bottom - got, 22, 1, blood ? 0xFFE07070 : 0xFFB8DCE0);
        for (int i = 1; i < 10; i++) pixels.add(i % 5 == 0 ? 174 : 178, bottom - i * CHAMBER_H / 10, i % 5 == 0 ? 8 : 4, 1, 0xA0E6E3D8);

        // The water seal.
        float middle = CHAMBER_TOP + CHAMBER_H / 2, reach = CHAMBER_H / 2 - 5;
        boolean running = p.stage == Stage.DRAIN;
        float level = middle - (running ? Mth.clamp(p.column / 0.45F, -1, 1) * reach : 0);
        float band = p.margin() / 0.45F * reach;
        pixels.add(190, middle - band , 18, 2 * band, 0x307FB898);
        pixels.add(190, middle - band, 18, 1, Cmi.GREEN);
        pixels.add(190, middle + band, 18, 1, Cmi.GREEN);
        pixels.add(191, level, 16, bottom - level, 0xD05FA0B4, 0xF0264E5E);
        pixels.add(191, level, 16, 1, 0xFFD4F0F6);

        // The air pocket on its way up, and the gap in which it can leave.
        pixels.add(216, bottom - DrainProcedure.VENT_TO * CHAMBER_H, 18, (DrainProcedure.VENT_TO - DrainProcedure.VENT_FROM) * CHAMBER_H, 0x407FB898);
        pixels.add(216, bottom - DrainProcedure.VENT_TO * CHAMBER_H, 18, 1, Cmi.GREEN);
        pixels.add(216, bottom - DrainProcedure.VENT_FROM * CHAMBER_H, 18, 1, Cmi.GREEN);
        pixels.end();
        if (p.pocket >= 0) {
            float y = bottom - p.pocket * CHAMBER_H;
            boolean now = p.pocket > DrainProcedure.VENT_FROM && p.pocket < DrainProcedure.VENT_TO;
            Draw.disc(g, 225, y, 6, 5, 0x40D8F0F6, now ? 0xFF9CE0B8 : 0xFFB4D8E0);
            Draw.disc(g, 223, y - 2, 1.4F, 0xE0FFFFFF);
        }

        if (running && random.nextFloat() < seconds * 14 * p.suction) bubbles.add(new float[] {193 + random.nextInt(11), bottom - 1, 1 + random.nextInt(2)});
        bubbles.removeIf(bubble -> (bubble[1] -= seconds * 45) < level + 1);
        for (float[] bubble : bubbles) Draw.rect(g, bubble[0], bubble[1], bubble[2], bubble[2], 0xFFD8F0F6);
        for (float[] each : new float[][] {{159, 26}, {189, 22}, {215, 20}}) Draw.rect(g, each[0] + 3, CHAMBER_TOP + 4, 2, CHAMBER_H - 12, 0x38FFFFFF);
        String[] names = {"A", "B", "C"};
        for (int i = 0; i < 3; i++) Draw.captionCentered(g, Component.literal(names[i]).getVisualOrderText(), new float[] {170, 199, 225}[i], 117, 0xFFD9DDD2);
    }

    private void console(GuiGraphics g) {
        float needle = (-135 + 270 * p.suction) * Mth.DEG_TO_RAD;
        for (int i = 0; i <= 18; i++) {
            float a = (-135 + 15F * i) * Mth.DEG_TO_RAD;
            Draw.line(g, DrainProcedure.VALVE_X + Mth.sin(a) * 23, DrainProcedure.VALVE_Y - Mth.cos(a) * 23, DrainProcedure.VALVE_X + Mth.sin(a) * 25.5F, DrainProcedure.VALVE_Y - Mth.cos(a) * 25.5F, 0.8F,
                    a <= needle ? Cmi.AMBER : 0xFF5D6E70);
        }
        Props.sprite(g, "valve", DrainProcedure.VALVE_X, DrainProcedure.VALVE_Y, needle, 0.98F, p.stage == Stage.INSERT ? 0xFF8C8C8C : Props.WHITE);

        // The breath, drawn as it goes.
        Draw.Pixels pixels = Draw.pixels(g);
        for (int i = 0; i < 78; i++) {
            float phase = i / 78F;
            float y = phase < 0.4F ? 0.5F - 0.5F * Mth.cos(phase / 0.4F * Mth.PI) : 0.5F + 0.5F * Mth.cos((phase - 0.4F) / 0.6F * Mth.PI);
            boolean passed = phase <= p.breath;
            pixels.add(79 + i, 163 - Math.round(y * 21), 1, 1.5F, passed ? 0xFFD9C27A : 0xFF3A4038);
        }
        pixels.add(79 + p.breath * 78, 139, 0.5F, 27, 0x60E6E3D8);
        pixels.end();
        Draw.disc(g, 79 + p.breath * 78, 163.5F - p.inhaled() * 21, 1.8F, 0xFFFFF0C0);

        boolean clamp = p.stage == Stage.CLAMP;
        boolean window = p.pocket > DrainProcedure.VENT_FROM && p.pocket < DrainProcedure.VENT_TO;
        Props.consoleButton(g, DrainProcedure.BUTTON_X, DrainProcedure.BUTTON_Y, DrainProcedure.BUTTON_W, DrainProcedure.BUTTON_H, text(clamp ? "key.clamp" : "key.vent"), overButton(), overButton() && p.holding,
                clamp || p.pocket >= 0, clamp ? Cmi.BLUE : window ? Cmi.GREEN : Cmi.AMBER);
    }

    private boolean overButton() {
        return p.handX >= DrainProcedure.BUTTON_X && p.handX < DrainProcedure.BUTTON_X + DrainProcedure.BUTTON_W && p.handY >= DrainProcedure.BUTTON_Y && p.handY < DrainProcedure.BUTTON_Y + DrainProcedure.BUTTON_H;
    }

    private boolean atValve() {
        return Math.abs(p.handX - DrainProcedure.VALVE_X) < 24 && Math.abs(p.handY - DrainProcedure.VALVE_Y) < 24;
    }

    @Override
    protected boolean target() {
        return p.stage == Stage.INSERT ? p.handX < 150 && p.handY < 128 : atValve() || overButton();
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        if (p.stage == Stage.INSERT) {
            Draw.caption(g, text("breath"), x, y, Cmi.DIM);
            Draw.captionRight(g, text(p.inhaling() ? "breath.in" : "breath.out").getString(), x + w, y, p.inhaling() ? Cmi.AMBER : Cmi.GREEN);
            Draw.rect(g, x, y + 10, w, 14, 0xFF10181B);
            Draw.rect(g, x + 1, y + 11, (w - 2) * p.inhaled(), 12, p.inhaling() ? 0xFF8A6D3C : 0xFF4C7A64);
            Cmi.row(g, text("tube"), Math.round(p.depth * 9) + " cm", x, y + 30, w, Cmi.TEXT);
        } else {
            readout(g, Math.round((1 - p.left) * 100) + "%", text("progress"), x, y, w, Cmi.TEXT);
            Cmi.meter(g, x, y + 12, w, 5, 1 - p.left, blood ? 0xFFA8383C : Cmi.BLUE);
            boolean level = Math.abs(p.column) < p.margin();
            Cmi.row(g, text("seal"), text(level ? "seal.level" : p.column > 0 ? "seal.high" : "seal.low").getString(), x, y + 24, w, level ? Cmi.GREEN : Cmi.AMBER);
        }
        Draw.caption(g, text("tissue"), x, y + 38, Cmi.DIM);
        Cmi.meter(g, x + 28, y + 39.5F, w - 28, 3, 1 - p.harm, Cmi.grade(1 - p.harm));
    }

    @Override
    protected String[][] keys() {
        return p.stage == Stage.INSERT ? new String[][] {{"hold", "push"}, {"release", "stop"}}
                : p.stage == Stage.CLAMP ? new String[][] {{"lmb", "clamp"}} : new String[][] {{"drag", "valve"}, {"scroll", "fine"}, {"lmb", "vent"}, {"space", "end"}};
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case PIERCED -> {
                sound(ModSounds.SQUELCH, 1.2F, 0.6F, 0);
                spray(at(p.wall), TUBE_Y, 0xFFA3202A, 14, 60);
                jolt(3);
            }
            case WRONG -> {
                sound(ModSounds.COUGH, 1, 0.4F, 0.6F);
                hurt(8);
                jolt(2);
            }
            case SURGE -> ClientEvents.playUi(ModSounds.DRIP.get(), 0.6F, 0.6F);
            case CAPTURED -> ClientEvents.playUi(ModSounds.BREATH_OUT.get(), 1.4F, 0.4F);
            case CLAMPED, PLACED -> sound(ModSounds.CLAMP, 1, 0.6F, 0);
            case READY -> ClientEvents.playUi(ModSounds.MONITOR_BEEP.get(), 1.1F, 0.4F);
            case CLICK -> click(1);
            default -> {}
        }
    }
}
