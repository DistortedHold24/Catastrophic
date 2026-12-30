package com.catastrophic.client.minigame;

import com.catastrophic.ClientConfig;
import com.catastrophic.ModSounds;
import com.catastrophic.client.BodyRenderer;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.client.HealthScreen;
import com.catastrophic.client.Waves;
import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.LimbState;
import com.catastrophic.health.Minigame;
import com.catastrophic.health.Steadiness;
import com.catastrophic.health.Treatment;
import com.catastrophic.item.MonitorSlot;
import com.catastrophic.network.Network;
import com.catastrophic.procedure.Procedure;
import com.catastrophic.server.Sessions;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The frame around every minigame: header, patient, workspace, procedure, controls, without a word on how it went. It plays
 * the procedure in fixed steps, shows it through a Workspace, and sends the mouse movements to the server, which plays
 * the same procedure and decides alone what came of it.
 */
public final class MinigameScreen extends Screen {
    private static final int WIDTH = 420;
    private static final int HEIGHT = 234;
    private static final int GAP = 4;
    private static final int SIDE = 80;
    private static final int TOP = 21;
    private static final int WORK_X = GAP + SIDE + GAP;
    private static final int RIGHT_X = WORK_X + Procedure.W + GAP;
    private static final int FOOT_Y = TOP + Procedure.H + 4;
    /** Steps per message, about twelve messages a second. */
    private static final int BATCH = 5;
    /** Seconds to wait for the server's word before giving up on it. */
    private static final float PATIENCE = 4;
    /** Seconds the last picture stays, so that a shock can fade, before the medic looks up at the patient again. */
    private static final float LINGER = 0.9F;

    private enum Phase { WAITING, PLAYING, LEAVING, JUDGING, OVER }

    /** The one minigame that is open, also while its settings cover it. */
    @Nullable
    private static MinigameScreen current;

    private final HealthScreen panel;
    private final Player patient;
    private final Treatment treatment;
    private final BodyPart part;
    private final Waves waves = new Waves();
    private final BodyRenderer body = new BodyRenderer();
    private final List<Procedure.Input> unsent = new ArrayList<>();

    private Phase phase = Phase.WAITING;
    private float inPhase;
    private int session;
    private Procedure procedure;
    private Workspace<?> workspace;
    private int vitals;
    private int nextVitals = -1;
    private CompoundTag nextPatient;
    private float owed;
    private long lastFrame = Util.getMillis();
    /** True while the settings are open on top. */
    private boolean covered;

    private boolean main;
    private boolean second;
    private boolean confirm;
    /** Clicks shorter than a step would get lost without these. */
    private boolean mainTapped;
    private boolean secondTapped;
    private boolean confirmTapped;
    private double wheel;
    /** Where the mouse was at the last step, in units of the workspace. */
    private float pointerX;
    private float pointerY;
    private boolean placed;
    private boolean touched;

    /** For the showcase: how the server judged the last minigame, or below 0 while it has not. */
    public static float judged = -1;

    private float scale = 1;
    private float left;
    private float top;

    public MinigameScreen(HealthScreen panel, Treatment treatment, BodyPart part) {
        super(treatment.label());
        this.panel = panel;
        this.patient = panel.patient();
        this.treatment = treatment;
        this.part = part;
        current = this;
        judged = -1;
        Network.openProcedure(patient, part, treatment);
    }

    // --- Messages from the server ---

    public static void open(int session, int patientId, BodyPart part, Treatment treatment, long seed, float ease, float supply, CompoundTag patientTag) {
        MinigameScreen screen = current;
        if (screen == null || screen.phase != Phase.WAITING || screen.patient.getId() != patientId || screen.part != part || screen.treatment != treatment) {
            Network.leaveProcedure(session); // The medic changed their mind in the meantime.
            return;
        }
        screen.session = session;
        screen.procedure = Procedure.create(treatment, part, seed, state(patientTag), ease);
        screen.procedure.supply = supply;
        screen.workspace = Workspace.create(screen.procedure, new Workspace.Setting(screen.patient, screen.waves));
        screen.enter(Phase.PLAYING);
    }

    public static void vitals(int session, int number, CompoundTag patientTag) {
        if (current == null || current.session != session) return;
        current.nextVitals = number;
        current.nextPatient = patientTag;
    }

    /** @param lines what the medic found out about the patient, for the panel */
    public static void ended(int session, Sessions.End end, float quality, List<Component> lines) {
        MinigameScreen screen = current;
        if (screen == null || screen.session != session || screen.phase == Phase.OVER) return;
        judged = end == Sessions.End.DONE ? quality : 0;
        if (end == Sessions.End.DONE) screen.panel.tell(lines);
        else if (end != Sessions.End.ABANDONED) screen.panel.tell(List.of(cmi("end." + end.name().toLowerCase(Locale.ROOT))));
        screen.enter(Phase.OVER);
        if (end == Sessions.End.ABANDONED) screen.inPhase = LINGER;
    }

    private static HealthState state(CompoundTag tag) {
        HealthState state = new HealthState();
        state.load(tag);
        return state;
    }

    private void enter(Phase next) {
        phase = next;
        inPhase = 0;
    }

    // --- Playing ---

    private HealthState medic() {
        return HealthCapability.get(minecraft.player);
    }

    private void play(float seconds, float mouseX, float mouseY) {
        owed = Math.min(owed + seconds, 0.1F);
        int steps = (int) (owed / Procedure.STEP);
        if (!placed) {
            placed = true;
            pointerX = mouseX;
            pointerY = mouseY;
        }
        // The mouse reports once per frame. Spread over the steps of the frame, its speed stays true at any frame rate.
        float perStepX = (mouseX - pointerX) / Math.max(1, steps), perStepY = (mouseY - pointerY) / Math.max(1, steps);
        while (owed >= Procedure.STEP && phase == Phase.PLAYING) {
            owed -= Procedure.STEP;
            if (unsent.isEmpty() && nextPatient != null) {
                procedure.patient = state(nextPatient);
                vitals = nextVitals;
                nextPatient = null;
            }
            pointerX += perStepX;
            pointerY += perStepY;
            Procedure.Input input = Procedure.Input.of(pointerX, pointerY, main || mainTapped, second || secondTapped, confirm || confirmTapped, (int) wheel);
            wheel -= (int) wheel;
            mainTapped = secondTapped = confirmTapped = false;
            procedure.step(input);
            unsent.add(input);
            for (Procedure.Event event : procedure.events) workspace.event(event);
            procedure.events.clear();
            waves.follow(procedure.beat);
            if (unsent.size() >= BATCH || procedure.done()) send();
            if (procedure.done()) enter(Phase.JUDGING);
        }
    }

    private void send() {
        if (unsent.isEmpty()) return;
        Network.sendInputs(session, vitals, List.copyOf(unsent));
        unsent.clear();
    }

    /** Walks away from the patient. What that means for them is up to the server. */
    private void leave() {
        if (phase == Phase.PLAYING || phase == Phase.LEAVING) {
            send();
            Network.leaveProcedure(session);
            enter(Phase.JUDGING);
        } else {
            minecraft.setScreen(panel);
        }
    }

    // --- Screen ---

    @Override
    protected void init() {
        scale = Draw.fit(WIDTH + 6, HEIGHT + 4, 2); // A steady hand needs a large picture.
        left = (width - WIDTH * scale) / 2;
        top = (height - HEIGHT * scale) / 2;
        covered = false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        if (phase == Phase.PLAYING && procedure.committed()) enter(Phase.LEAVING);
        else if (phase == Phase.LEAVING) enter(Phase.PLAYING);
        else if (phase == Phase.PLAYING) {
            Network.leaveProcedure(session);
            minecraft.setScreen(panel);
        } else {
            minecraft.setScreen(panel);
        }
    }

    @Override
    public void removed() {
        if (covered) return;
        if (phase != Phase.OVER && session != 0) Network.leaveProcedure(session);
        if (current == this) current = null;
    }

    @Override
    public void tick() {
        if (medic().unconscious || !patient.isAlive()) minecraft.setScreen(null);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        long now = Util.getMillis();
        float seconds = Math.min(0.1F, (now - lastFrame) / 1000F);
        lastFrame = now;
        inPhase += seconds;
        float mx = (mouseX - left) / scale;
        float my = (mouseY - top) / scale;
        waves.advance(HealthCapability.get(patient));
        if (phase == Phase.PLAYING) play(seconds, mx - WORK_X, my - TOP);
        if (phase == Phase.JUDGING && inPhase > PATIENCE || phase == Phase.OVER && inPhase > LINGER) minecraft.setScreen(panel);

        Draw.push(g, left, top, scale);
        Draw.rect(g, -2, -2, WIDTH + 4, HEIGHT + 4, 0xFF070A0B);
        Draw.gradient(g, 0, 0, WIDTH, HEIGHT, 0xFF151C1F, 0xFF0F1416);
        header(g, mx, my);
        patientPanel(g);
        workspace(g, seconds);
        procedurePanel(g);
        footer(g);
        if (phase == Phase.LEAVING) leaving(g, mx, my);
        Draw.pop(g);
    }

    private static boolean inside(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static Component cmi(String key, Object... arguments) {
        return Component.translatable("cmi.catastrophic." + key, arguments);
    }

    // --- Header ---

    private static final float GEAR_X = WIDTH - 18;

    private void header(GuiGraphics g, float mx, float my) {
        Draw.gradient(g, 0, 0, WIDTH, 17, 0xFF223034, 0xFF1A2529);
        Draw.rect(g, 0, 17, WIDTH, 0.5F, 0xFF3D545B);
        Draw.rect(g, 0, 0, 3, 17, Cmi.GREEN);
        Draw.text(g, title, 9, 5, Cmi.TEXT);
        float x = 9 + font.width(title) + 6;
        Draw.rect(g, x, 4, 0.5F, 10, 0xFF46606A);
        Draw.caption(g, part.label(), x + 6, 9 - Draw.captionHeight() / 2 + 0.5F, Cmi.DIM);

        boolean over = inside(mx, my, GEAR_X, 2, 14, 13);
        gear(g, GEAR_X + 7, 8.5F, over ? 0xFFFFFFFF : Cmi.DIM);
        float right = GEAR_X - 8;
        if (procedure != null) {
            int time = (int) procedure.time;
            String clock = String.format(Locale.ROOT, "%02d:%02d", time / 60, time % 60);
            Draw.text(g, clock, right - font.width(clock), 5, Cmi.TEXT);
            right -= font.width(clock) + 8;
        }
    }

    private static void gear(GuiGraphics g, float x, float y, int color) {
        for (int i = 0; i < 8; i++) {
            float a = i * Mth.TWO_PI / 8;
            Draw.line(g, x + Mth.sin(a) * 2.5F, y - Mth.cos(a) * 2.5F, x + Mth.sin(a) * 4.6F, y - Mth.cos(a) * 4.6F, 1.6F, color);
        }
        Draw.arc(g, x, y, 2.6F, 1.6F, 0, Mth.TWO_PI, color);
    }

    // --- Left: who is being treated, and in what state the medic is ---

    private void patientPanel(GuiGraphics g) {
        float x = GAP, w = SIDE, inner = x + 5, iw = w - 10;
        Cmi.panel(g, x, TOP, w, Procedure.H);
        HealthState s = HealthCapability.get(patient);
        boolean monitored = MonitorSlot.equipped(minecraft.player);
        float y = Cmi.heading(g, cmi("patient"), inner, TOP + 5, iw);
        Cmi.clipped(g, patient.getGameProfile().getName(), inner, y, iw, Cmi.TEXT);

        Draw.gradient(g, x + 1, TOP + 24, w - 2, 72, 0x00000000, 0x50000000);
        Draw.disc(g, x + w / 2, TOP + 93, 18, 3, 0x70000000, 0);
        body.place(x + w / 2, TOP + 60, 1.86F, 18, 6).draw(g, patient, s, BodyRenderer.Layer.SKIN, waves.inhaled(), waves.phase());
        body.highlight(g, part, 0.8F, Draw.alpha(Cmi.GREEN, ClientConfig.reducedEffects() ? 0.9F : 0.65F + 0.35F * Mth.sin(Util.getMillis() * 0.004F)));

        y = Cmi.heading(g, part.label(), inner, TOP + 100, iw);
        LimbState limb = s.limb(part);
        String[] signs = signs(s, limb);
        for (int i = 0; i < Math.min(2, signs.length); i++) {
            Draw.caption(g, cmi("sign." + signs[i]), inner, y, i == 0 && !signs[i].equals("calm") ? Cmi.AMBER : Cmi.DIM);
            y += Draw.captionHeight() + 2;
        }

        y = Cmi.heading(g, cmi("vitals"), inner, TOP + 129, iw);
        if (monitored) {
            boolean alarm = s.arrested || s.fibrillation > 0;
            waves.draw(g, Waves.Channel.HEART, inner, y - 1, 32, 12, alarm ? Cmi.AMBER : Cmi.GREEN);
            Draw.digits(g, Integer.toString(Math.round(s.heartRate)), inner + iw, y + 1, 1, alarm || s.heartRate > 130 || s.heartRate < 45 ? Cmi.AMBER : Cmi.TEXT);
            y += 13;
            float half = iw / 2;
            Cmi.row(g, cmi("pressure"), Integer.toString(Math.round(s.systolic)), inner, y, half - 3, s.systolic < 80 ? Cmi.RED : Cmi.TEXT);
            Cmi.row(g, cmi("oxygen"), Integer.toString(Math.round(s.oxygen)), inner + half + 1, y, half - 1, s.oxygen < 85 ? Cmi.RED : Cmi.TEXT);
        } else {
            // Without a monitor there is only what anyone can see.
            String breath = s.respiration < 3 ? "none" : s.respiration < 9 ? "slow" : s.respiration > 22 ? "fast" : "even";
            String skin = s.oxygen < 80 ? "blue" : s.blood < 3.8F ? "pale" : s.temperature > 38.5F ? "flushed" : "rosy";
            y = Cmi.row(g, cmi("breath"), cmi("breath." + breath).getString(), inner, y, iw, breath.equals("even") ? Cmi.TEXT : Cmi.AMBER);
            Cmi.row(g, cmi("skin"), cmi("skin." + skin).getString(), inner, y, iw, skin.equals("rosy") ? Cmi.TEXT : Cmi.AMBER);
        }

        y = Cmi.heading(g, cmi("medic"), inner, TOP + 163, iw);
        boolean rightHanded = minecraft.player.getMainArm() == HumanoidArm.RIGHT, own = patient == minecraft.player;
        Steadiness.Trouble trouble = Steadiness.worst(medic(), rightHanded, own, part);
        float fit = (Steadiness.of(medic(), rightHanded, own, part) - 0.55F) / 0.45F;
        Cmi.meter(g, inner, y, iw, 3, fit, Cmi.grade(fit));
        boolean steady = trouble.amount() < 0.08F;
        Draw.caption(g, cmi("medic." + (steady ? "steady" : trouble.name())), inner, y + 5.5F, steady ? Cmi.DIM : Cmi.AMBER);
    }

    /** What anyone would notice about the part, worst first. */
    private static String[] signs(HealthState s, LimbState limb) {
        BodyPart part = limb == s.limb(BodyPart.THORAX) ? BodyPart.THORAX : null;
        List<String> signs = new ArrayList<>();
        if (limb.severed) signs.add("missing");
        if (limb.bleed > 0.25F) signs.add("bleeding_hard");
        else if (limb.bleed > 0.01F) signs.add("bleeding");
        if (part != null && s.arrested) signs.add("still");
        if (limb.dislocation > 0) signs.add("crooked");
        if (limb.fracture > 0) signs.add("swollen");
        if (limb.necrosis > 20) signs.add("black");
        if (limb.infection > 20) signs.add("hot");
        if (limb.burn > 10) signs.add("burnt");
        if (limb.skin < 70) signs.add("torn");
        if (limb.muscle < 70 && signs.size() < 2) signs.add("bruised");
        if (limb.splint) signs.add("splinted");
        if (limb.dressing > 0) signs.add("dressed");
        if (signs.isEmpty()) signs.add("calm");
        return signs.toArray(String[]::new);
    }

    // --- Middle ---

    private void workspace(GuiGraphics g, float seconds) {
        Draw.rect(g, WORK_X - 1, TOP - 1, Procedure.W + 2, Procedure.H + 2, 0xFF05080A);
        if (workspace == null) {
            waiting(g);
            return;
        }
        float jolt = workspace.settle(seconds);
        long now = Util.getMillis();
        boolean running = phase == Phase.PLAYING;
        workspace.time += seconds;
        Draw.pixelated(g, WORK_X, TOP, Procedure.W, Procedure.H, () -> {
            g.pose().translate(Math.round(Math.sin(now * 0.09) * jolt), Math.round(Math.cos(now * 0.11) * jolt), 0);
            workspace.draw(g, phase == Phase.LEAVING ? 0 : seconds);
            if (running) workspace.tool(g);
            if (running && workspace.target()) brackets(g, Math.round(procedure.handX), Math.round(procedure.handY));
        });
        intro(g);
        Draw.chamferEdge(g, WORK_X - 1, TOP - 1, Procedure.W + 2, Procedure.H + 2, 1, 1, 0xFF3D545B);
    }

    /** Four corners around the cursor: there is something to do here. */
    private static void brackets(GuiGraphics g, int x, int y) {
        Draw.Pixels p = Draw.pixels(g);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                p.add(x + sx * 9 - (sx > 0 ? 2 : 0), y + sy * 9, 3, 1, Cmi.GREEN);
                p.add(x + sx * 9, y + sy * 9 - (sy > 0 ? 2 : 0), 1, 3, Cmi.GREEN);
            }
        }
        p.end();
    }

    private void waiting(GuiGraphics g) {
        float cx = WORK_X + Procedure.W / 2F, cy = TOP + Procedure.H / 2F;
        Draw.rect(g, WORK_X, TOP, Procedure.W, Procedure.H, 0xFF10171A);
        for (int i = 0; i < 12; i++) {
            float a = i * Mth.TWO_PI / 12;
            float lit = 1 - (inPhase * 12 - i + 1200) % 12 / 12;
            Draw.disc(g, cx + Mth.sin(a) * 10, cy - Mth.cos(a) * 10, 1, Draw.alpha(Cmi.TEXT, 0.15F + 0.7F * lit));
        }
        Draw.captionCentered(g, cmi("waiting").getVisualOrderText(), cx, cy + 18, Cmi.DIM);
    }

    /** Instructions: at the start until the medic begins, or all the time if they want them. */
    private void intro(GuiGraphics g) {
        boolean always = ClientConfig.PERSISTENT_INSTRUCTIONS.get();
        float shown = always ? 1 : touched ? 0 : Mth.clamp(6 - inPhase, 0, 1);
        if (shown <= 0.02F || phase != Phase.PLAYING) return;
        Component help = Procedure.text(treatment.minigame, "help");
        var wrapped = font.split(help, (int) ((Procedure.W - 24) / (Draw.captionHeight() / 8)));
        float h = wrapped.size() * (Draw.captionHeight() + 1.5F) + 5;
        // Out of the way of the cursor.
        float y = always && procedure.handY < h + 14 ? TOP + Procedure.H - h - 3 : TOP + 3;
        Draw.rect(g, WORK_X + 3, y, Procedure.W - 6, h, Draw.alpha(0x0E1416, 0.86F * shown));
        Draw.rect(g, WORK_X + 3, y, 1.5F, h, Draw.alpha(Cmi.BLUE, shown));
        Draw.captionBlock(g, help, WORK_X + 10, y + 3, Procedure.W - 24, Draw.alpha(Cmi.TEXT, Math.max(0.03F, shown)));
    }

    // --- Right: what is being done ---

    private void procedurePanel(GuiGraphics g) {
        float x = RIGHT_X, inner = x + 5, iw = SIDE - 10;
        Cmi.panel(g, x, TOP, SIDE, Procedure.H);
        float y = Cmi.heading(g, cmi("objective"), inner, TOP + 5, iw);
        if (procedure == null) return;
        Draw.captionBlock(g, procedure.objectiveLabel(), inner, y, iw, Cmi.TEXT);

        y = Cmi.heading(g, cmi("progress"), inner, TOP + 40, iw);
        workspace.progress(g, inner, y, iw);

        y = Cmi.heading(g, cmi("stages"), inner, TOP + 101, iw);
        stages(g, procedure.marks(), inner, y, iw, 5);

        Draw.rect(g, x + 1, TOP + Procedure.H - 27, SIDE - 2, 26, 0x38000000);
        ItemStack stack = Network.find(minecraft.player.getInventory(), treatment);
        float textX = inner;
        if (!stack.isEmpty()) {
            g.renderItem(stack, (int) inner - 1, TOP + Procedure.H - 22);
            textX += 18;
        }
        Draw.captionBlock(g, Procedure.text(treatment.minigame, "about"), textX, TOP + Procedure.H - 24, inner + iw - textX, Cmi.DIM);
    }

    /** Stages with what each was worth. A long list shows the part around the current one. */
    private void stages(GuiGraphics g, float[] values, float x, float y, float w, int rows) {
        int now = 0;
        while (now < values.length && values[now] >= 0) now++;
        int from = Mth.clamp(now - rows / 2, 0, Math.max(0, values.length - rows));
        float line = Draw.captionHeight() + 3.5F;
        for (int i = from; i < Math.min(values.length, from + rows); i++, y += line) {
            boolean done = values[i] >= 0, active = i == now;
            if (active) Draw.rect(g, x - 3, y - 1.5F, w + 6, line - 0.5F, 0xFF26373C);
            if (active) Draw.rect(g, x - 3, y - 1.5F, 1, line - 0.5F, Cmi.GREEN);
            if (done) Cmi.tick(g, x, y, Cmi.grade(values[i]));
            else Draw.rect(g, x + 1.5F, y + Draw.captionHeight() / 2 - 1, 1.5F, 1.5F, active ? Cmi.GREEN : Cmi.FAINT);
            Draw.caption(g, procedure.stageLabel(i), x + 7, y, done ? Cmi.DIM : active ? Cmi.TEXT : Cmi.FAINT);
        }
    }

    private void footer(GuiGraphics g) {
        Draw.rect(g, 0, FOOT_Y - 1, WIDTH, 0.5F, 0xFF2A3B41);
        if (workspace == null) return;
        float x = WORK_X;
        float y = FOOT_Y + 4;
        for (String[] key : workspace.keys()) {
            x = Cmi.key(g, Component.translatable("input.catastrophic." + key[0]), Procedure.text(treatment.minigame, "key." + key[1]), x, y);
        }
        Component leave = cmi("leave");
        Component escape = Component.translatable("input.catastrophic.esc");
        Cmi.key(g, escape, leave, WIDTH - GAP - 14 - Draw.captionWidth(escape.getVisualOrderText()) - Draw.captionWidth(leave.getVisualOrderText()), y);
        Draw.caption(g, "CMI", GAP + 5, y + 1.25F, 0xFF3F5257);
    }

    // --- On top ---

    private static final float ASK_W = 170, ASK_H = 62;
    private static final float ASK_X = WORK_X + (Procedure.W - ASK_W) / 2, ASK_Y = TOP + (Procedure.H - ASK_H) / 2;

    private void leaving(GuiGraphics g, float mx, float my) {
        Draw.rect(g, WORK_X, TOP, Procedure.W, Procedure.H, 0xB0090D0F);
        Cmi.panel(g, ASK_X, ASK_Y, ASK_W, ASK_H);
        Draw.rect(g, ASK_X, ASK_Y + 1, 2, ASK_H - 2, Cmi.AMBER);
        Draw.text(g, cmi("leave.title"), ASK_X + 10, ASK_Y + 8, Cmi.TEXT);
        Draw.captionBlock(g, cmi("leave.text"), ASK_X + 10, ASK_Y + 21, ASK_W - 20, Cmi.DIM);
        for (int i = 0; i < 2; i++) {
            float x = ASK_X + 10 + i * 77;
            Cmi.button(g, x, ASK_Y + ASK_H - 20, 73, 13, cmi(i == 0 ? "leave.stay" : "leave.go"), inside(mx, my, x, ASK_Y + ASK_H - 20, 73, 13), i == 0 ? Cmi.GREEN : Cmi.RED);
        }
    }

    // --- Input ---

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        float mx = (float) (mouseX - left) / scale;
        float my = (float) (mouseY - top) / scale;
        if (phase == Phase.LEAVING) {
            for (int i = 0; i < 2; i++) {
                if (!inside(mx, my, ASK_X + 10 + i * 77, ASK_Y + ASK_H - 20, 73, 13)) continue;
                if (i == 0) enter(Phase.PLAYING);
                else leave();
            }
            return true;
        }
        if (inside(mx, my, GEAR_X, 2, 14, 13)) {
            covered = true;
            release();
            minecraft.setScreen(new SettingsScreen(this));
            return true;
        }
        if (!inside(mx, my, WORK_X, TOP, Procedure.W, Procedure.H)) return true;
        touched = true;
        if (button == 0) main = mainTapped = true;
        if (button == 1) second = secondTapped = true;
        return true;
    }

    /** Lets go of everything, for when the releases will go elsewhere. */
    private void release() {
        main = second = confirm = false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) main = false;
        if (button == 1) second = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        touched = true;
        if (phase == Phase.PLAYING) wheel = Mth.clamp(wheel + delta, -8, 8);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == InputConstants.KEY_SPACE || key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            if (phase == Phase.LEAVING) enter(Phase.PLAYING);
            else if (phase == Phase.PLAYING && !confirm) confirm = confirmTapped = true;
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scanCode, int modifiers) {
        if (key == InputConstants.KEY_SPACE || key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) confirm = false;
        return super.keyReleased(key, scanCode, modifiers);
    }

    /** For the showcase: where a place in the workspace is in the window, in scaled pixels. */
    public float[] onScreen(float x, float y) {
        return new float[] {left + (WORK_X + x) * scale, top + (TOP + y) * scale};
    }

    /** For the showcase: the procedure being played, or null while the server has not answered. */
    @Nullable
    public static Procedure playing() {
        return Minecraft.getInstance().screen instanceof MinigameScreen screen && screen.phase == Phase.PLAYING ? screen.procedure : null;
    }
}
