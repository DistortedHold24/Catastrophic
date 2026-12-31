package com.catastrophic.client;

import com.catastrophic.ClientConfig;
import com.catastrophic.ModSounds;
import com.catastrophic.client.minigame.MinigameScreen;
import com.catastrophic.health.BodyPart;
import com.catastrophic.health.Climate;
import com.catastrophic.health.Condition;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Illness;
import com.catastrophic.health.LimbState;
import com.catastrophic.health.Lobe;
import com.catastrophic.health.Minigame;
import com.catastrophic.health.Nutrient;
import com.catastrophic.health.Organ;
import com.catastrophic.health.Treatment;
import com.catastrophic.item.Improvised;
import com.catastrophic.item.MedicalItem;
import com.catastrophic.item.ModItems;
import com.catastrophic.item.MonitorSlot;
import com.catastrophic.network.Network;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The health panel: a patient monitor on the left, the body in the middle, the chosen part and the medical items on the
 * right. Everything below the top level works in panel coordinates, which are scaled to fit the window. Without a vital
 * monitor on the medic's wrist it is first aid only: hands, eyes and what is in the bag, but no numbers.
 */
public final class HealthScreen extends Screen {
    public static final int WIDTH = 420;
    public static final int HEIGHT = 234;
    private static final int TOP = 22;

    private static final int LEFT_X = 8;
    private static final int LEFT_W = 132;
    private static final int BODY_X = 146;
    private static final int BODY_W = 130;
    private static final int BODY_TOP = 36;
    private static final int BODY_BOTTOM = 192;
    private static final int EXAMINE_W = 46;
    private static final int EXAMINE_X = BODY_X + BODY_W - EXAMINE_W - 3;
    private static final int EXAMINE_Y = BODY_BOTTOM - 15;
    private static final int FULL_X = BODY_X + 3;
    private static final int FULL_W = BODY_W - EXAMINE_W - 9;
    private static final int RIGHT_X = 284;
    private static final int RIGHT_W = 128;
    private static final int SLOT = 18;
    private static final int TRAY_COLUMNS = 7;
    private static final int TRAY_ROWS = 4;
    private static final int TRAY_Y = HEIGHT - 8 - TRAY_ROWS * SLOT;
    private static final int CHART_Y = 184;

    /** Kept while the game runs, so the panel opens the way it was left. */
    private static BodyRenderer.Layer layer = BodyRenderer.Layer.SKIN;
    /** What the monitor on the left shows. */
    public enum Page { VITALS, LABS, RECORD }

    private static Page page = Page.VITALS;
    /** A series of History, or one past the last for drugs. */
    private static int chart;

    private final Player patient;
    private final Waves waves = new Waves();
    private final BodyRenderer body = new BodyRenderer();
    private final BodyRenderer closeUp = new BodyRenderer();
    private float yaw = 22;
    private boolean turning;
    /** The wound under the medic's hand. */
    @Nullable
    private BodyPart pressing;
    private BodyPart selected = BodyPart.THORAX;
    /** The item in the medic's hand: picked up from the tray, dropped on a part. */
    @Nullable
    private Treatment held;
    private int shelfRow;
    private Component message = Component.empty();
    private long messageUntil;
    /** What the medic just found out, on the glass over the body for a while. */
    private List<Component> found = List.of();
    private long foundAt;
    private float scale = 1;
    private float left;
    private float top;

    public HealthScreen(Player patient) {
        super(Component.translatable("screen.catastrophic.health"));
        this.patient = patient;
    }

    public Player patient() {
        return patient;
    }

    /** Shows what a treatment brought to light. */
    public void tell(List<Component> lines) {
        found = lines;
        foundAt = System.currentTimeMillis();
    }

    /** Opens the monitor on a certain page. */
    public void show(Page shown) {
        page = shown;
    }

    /** Opens the panel on a certain part and layer. */
    public void show(BodyPart part, BodyRenderer.Layer shown) {
        selected = part;
        layer = shown;
    }

    @Override
    protected void init() {
        scale = Draw.fit(WIDTH + 6, HEIGHT + 4);
        left = (width - WIDTH * scale) / 2;
        top = (height - HEIGHT * scale) / 2;
    }

    /** While somebody reads or treats, nothing else may cover the screen. */
    @Override
    public void added() {
        Network.lookAtPanel(true);
    }

    @Override
    public void removed() {
        Network.lookAtPanel(false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (!patient.isAlive() || HealthCapability.get(minecraft.player).unconscious || patient.distanceToSqr(minecraft.player) > 25) onClose();
        if (!monitored()) layer = BodyRenderer.Layer.SKIN;
        if (page() == Page.RECORD && patient.tickCount % 15 == 0) RecordPage.refresh();
        if (monitored()) { // The machine is heard as long as it is looked at.
            HealthState s = state();
            if (s.arrested ? patient.tickCount % 40 == 0 : s.heartRate > 0 && patient.tickCount % Math.max(5, Math.round(1200 / s.heartRate)) == 0) {
                ClientEvents.playUi(s.arrested ? ModSounds.FLATLINE.get() : ModSounds.MONITOR_BEEP.get(), s.arrested ? 1 : 0.7F + s.oxygen / 250, s.arrested ? 0.25F : 0.1F);
            }
        }
        if (pressing != null && patient.tickCount % 8 == 0) Network.sendPressure(patient, pressing);
    }

    private HealthState state() {
        return HealthCapability.get(patient);
    }

    private boolean own() {
        return patient == minecraft.player;
    }

    private boolean monitored() {
        return MonitorSlot.equipped(minecraft.player);
    }

    /** Severe memory loss takes away the words for what is wrong. */
    private boolean forgotten() {
        return HealthCapability.get(minecraft.player).brain.memoryLoss() > 65;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        HealthState state = state();
        waves.advance(state);
        float mx = (mouseX - left) / scale;
        float my = (mouseY - top) / scale;
        float time = patient.tickCount + partialTick;
        List<Component> tooltip = new ArrayList<>();

        Draw.push(g, left, top, scale);
        Draw.plate(g, 0, 0, WIDTH, HEIGHT);
        header(g, state, mx, my, time, tooltip);
        if (monitored()) {
            pages(g, mx, my);
            switch (page()) {
                case VITALS -> {
                    monitor(g, state);
                    gauges(g, state);
                    chart(g, state, mx, my);
                }
                case LABS -> labs(g, state);
                case RECORD -> RecordPage.draw(g, LEFT_X, PAGE_Y, LEFT_W, HEIGHT - 8 - PAGE_Y, left, top, scale);
            }
        } else {
            noSignal(g, time);
        }
        body(g, state, mx, my, time, tooltip);
        found(g);
        status(g, state, time);
        actions(g, state, mx, my);
        details(g, state, mx, my);
        ItemStack hovered = tray(g, mx, my);
        Draw.pop(g);

        if (held != null) {
            ItemStack stack = carried().get(held);
            if (stack == null) held = null;
            else {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.renderItem(stack, mouseX - 8, mouseY - 8);
                g.pose().popPose();
            }
        } else if (!hovered.isEmpty()) {
            Treatment meant = trayAt(mx, my);
            if (Improvised.standsIn(hovered, meant)) {
                float quality = Improvised.quality(minecraft.player, hovered, meant);
                g.renderTooltip(font, List.of(meant.label(), Component.translatable("screen.catastrophic.improvised", hovered.getHoverName()).withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.catastrophic.quality", Math.round(quality * 100)).withStyle(quality >= 0.75F ? ChatFormatting.GREEN : quality >= 0.45F ? ChatFormatting.YELLOW : ChatFormatting.RED)
                ).stream().map(Component::getVisualOrderText).toList(), mouseX, mouseY);
            } else g.renderTooltip(font, hovered, mouseX, mouseY);
        } else if (!tooltip.isEmpty()) {
            g.renderTooltip(font, tooltip.stream().flatMap(line -> font.split(line, 180).stream()).toList(), mouseX, mouseY);
        }
    }

    // --- Header: name and conditions ---

    private void header(GuiGraphics g, HealthState s, float mx, float my, float time, List<Component> tooltip) {
        Draw.frame(g, Draw.Frame.HEADER, 3, 2, WIDTH - 6, 16);
        Draw.rect(g, 6, 5, 2, 9, Draw.BLOOD);
        Draw.text(g, own() ? title : patient.getDisplayName(), 12, 5.5F, Draw.TEXT);
        List<Condition> active = new ArrayList<>();
        if (!monitored()) return;
        for (Condition condition : Condition.ALL) if (condition.severity(s) > 0) active.add(condition);
        active.sort((a, b) -> b.severity(s) - a.severity(s));
        float step = Math.min(Draw.BADGE + 2, (float) (WIDTH - 8 - BODY_X - Draw.BADGE) / Math.max(1, active.size() - 1));
        for (int i = 0; i < active.size(); i++) {
            Condition condition = active.get(i);
            float x = BODY_X + i * step;
            Draw.badge(g, condition, condition.severity(s), x, 3, time);
            if (!inside(mx, my, x, 3, step, Draw.BADGE)) continue;
            tooltip.clear();
            tooltip.add(forgotten() ? Component.translatable("tooltip.catastrophic.forgotten") : condition.label(condition.severity(s)));
            if (!forgotten()) tooltip.add(condition.description().copy().withStyle(ChatFormatting.GRAY));
        }
    }

    // --- Left: monitor ---

    private float around;
    private int feltAt = -1;

    /** Nothing on the wrist, nothing on the screen. */
    private void noSignal(GuiGraphics g, float time) {
        int h = HEIGHT - 8 - TOP;
        Draw.glass(g, LEFT_X, TOP, LEFT_W, h);
        Draw.Pixels p = Draw.pixels(g);
        RandomSource random = RandomSource.create((long) (time / 3));
        for (int i = 0; i < 90; i++) p.add(LEFT_X + 3 + random.nextInt(LEFT_W - 6), TOP + 3 + random.nextInt(h - 6), 1 + random.nextInt(3), 1, 0x18A8D8CC);
        p.add(LEFT_X + 3, TOP + 3 + time * 0.7F % (h - 12), LEFT_W - 6, 4, 0x0CA8D8CC);
        p.end();
        g.renderItem(new ItemStack(ModItems.VITAL_MONITOR.get()), LEFT_X + LEFT_W / 2 - 8, TOP + h / 2 - 30);
        Draw.captionCentered(g, Component.translatable("screen.catastrophic.no_monitor").getVisualOrderText(), LEFT_X + LEFT_W / 2F, TOP + h / 2F - 6, Draw.DIM);
        float y = TOP + h / 2F + 6;
        Draw.captionBlock(g, Component.translatable("screen.catastrophic.no_monitor.hint"), LEFT_X + 12, y, LEFT_W - 24, 0xFF56625F);
    }

    private static final int PAGE_Y = TOP + 14;

    /** The record of somebody else is theirs alone. */
    private Page page() {
        return page == Page.RECORD && !own() ? Page.VITALS : page;
    }

    private int pageCount() {
        return own() ? 3 : 2;
    }

    private void pages(GuiGraphics g, float mx, float my) {
        float w = (float) LEFT_W / pageCount();
        for (int i = 0; i < pageCount(); i++) {
            Page each = Page.values()[i];
            float x = LEFT_X + i * w;
            boolean active = each == page(), over = inside(mx, my, x, TOP, w, 12);
            Draw.frame(g, active ? Draw.Frame.BUTTON_LIT : Draw.Frame.BUTTON, x, TOP, w, 12);
            if (active) Draw.rect(g, x + 4, TOP + 9, w - 8, 1, Draw.ECG);
            Draw.captionCentered(g, Component.translatable("page.catastrophic." + each.name().toLowerCase(Locale.ROOT)).getVisualOrderText(),
                    x + w / 2, TOP + 5.5F - Draw.captionHeight() / 2, active || over ? Draw.TEXT : Draw.DIM);
        }
    }

    private float labY;

    /** Everything that takes the machine a moment longer. */
    private void labs(GuiGraphics g, HealthState s) {
        Draw.glass(g, LEFT_X, PAGE_Y, LEFT_W, HEIGHT - 8 - PAGE_Y);
        labY = PAGE_Y + 4;
        group(g, "circulation");
        float mean = s.meanPressure(), index = s.heartRate / Math.max(20, s.systolic), loss = s.totalBleedRate();
        lab(g, "mean", number(mean) + " mmHg", mean / 140, mean < 93 ? Draw.grade(mean, 75, 45) : Draw.grade(mean, 105, 135));
        lab(g, "index", String.format(Locale.ROOT, "%.2f", index), index / 2, Draw.grade(index, 0.75F, 1.4F));
        lab(g, "clotting", percent(s.clotting() * 100), s.clotting() / 2, s.clotting() < 1 ? Draw.grade(s.clotting(), 0.9F, 0.4F) : Draw.grade(s.clotting(), 1.3F, 2.1F));
        lab(g, "loss", String.format(Locale.ROOT, "%.2f L/min", loss), loss, Draw.grade(loss, 0, 0.3F));
        lab(g, "supply", percent(s.brainPerfusion() * 100), s.brainPerfusion(), Draw.grade(s.brainPerfusion(), 0.95F, 0.4F));
        group(g, "breathing");
        float air = Climate.air(patient), gas = s.exhaledGas();
        lab(g, "lungs", percent(s.lungCapacity() * 100), s.lungCapacity(), Draw.grade(s.lungCapacity(), 0.95F, 0.4F));
        lab(g, "airway", s.tube > 0 ? "tube" : percent(100 - s.airway), s.tube > 0 ? 1 : 1 - s.airway / 100, s.tube > 0 ? Draw.PULSE : Draw.grade(s.airway, 0, 60));
        lab(g, "gas", number(gas) + " mmHg", gas / 90, gas < 38 ? Draw.grade(gas, 34, 16) : Draw.grade(gas, 44, 70));
        lab(g, "air", percent(air * 100), air, Draw.grade(air, 0.95F, 0.6F));
        group(g, "warmth");
        if (feltAt != patient.tickCount) around = Climate.ambient(patient); // It looks at two hundred blocks, too many for every frame.
        feltAt = patient.tickCount;
        lab(g, "core", degrees(s.temperature), (s.temperature - 24) / 19, s.temperature < 37 ? Draw.grade(s.temperature, 36, 31) : Draw.grade(s.temperature, 37.8F, 41));
        lab(g, "around", degrees(around), (around + 20) / 70, around < 22 ? Draw.grade(around, 15, -10) : Draw.grade(around, 30, 45));
        lab(g, "wet", percent(s.wet), s.wet / 100, Draw.grade(s.wet, 5, 90));
        group(g, "strength");
        lab(g, "hydration", percent(s.hydration), s.hydration / 100, Draw.grade(s.hydration, 70, 20));
        for (Nutrient each : Nutrient.ALL) lab(g, each.name().toLowerCase(Locale.ROOT), percent(s.nutrient(each)), s.nutrient(each) / 100, Draw.grade(s.nutrient(each), 45, 5));
        lab(g, "energy", percent(s.vigor()), s.vigor() / 100, Draw.grade(s.vigor(), 80, 20));
        lab(g, "awake", String.format(Locale.ROOT, "%.1f d", s.daysAwake()), s.daysAwake() / 9, Draw.grade(s.daysAwake(), 1.2F, 5));
        lab(g, "stress", percent(s.stress), s.stress / 100, Draw.grade(s.stress, 10, 80));
        lab(g, "sepsis", percent(s.sepsis), s.sepsis / 100, Draw.grade(s.sepsis, 0, 50));
    }

    private static String degrees(float value) {
        return ClientConfig.degrees(value);
    }

    private void group(GuiGraphics g, String key) {
        labY += 1.5F;
        Draw.caption(g, Component.translatable("lab.catastrophic.group." + key), LEFT_X + 5, labY, 0xFF5F8C84);
        labY += Draw.captionHeight() + 2.5F;
    }

    private void lab(GuiGraphics g, String key, String value, float fraction, int color) {
        float text = labY + 3.5F - Draw.captionHeight() / 2;
        Draw.caption(g, Component.translatable("lab.catastrophic." + key), LEFT_X + 8, text, Draw.DIM);
        Draw.bar(g, LEFT_X + 56, labY + 2, 32, 3, fraction, color);
        Draw.captionRight(g, value, LEFT_X + LEFT_W - 5, text, color);
        labY += 6.9F;
    }

    private void monitor(GuiGraphics g, HealthState s) {
        boolean alarm = s.arrested || s.fibrillation > 0;
        Draw.glass(g, LEFT_X, PAGE_Y, LEFT_W, 71);
        channel(g, Waves.Channel.HEART, PAGE_Y + 1, 27, "HR", number(s.heartRate), alarm ? Draw.BAD : Draw.ECG);
        channel(g, Waves.Channel.PULSE, PAGE_Y + 29, 20, "SpO2", number(s.oxygen), s.oxygen < 88 ? Draw.BAD : Draw.PULSE);
        channel(g, Waves.Channel.BREATH, PAGE_Y + 50, 20, "RR", number(s.respiration), s.respiration < 8 ? Draw.BAD : Draw.BREATH);
        for (int y : new int[] {PAGE_Y + 28, PAGE_Y + 49}) Draw.rect(g, LEFT_X + 3, y, LEFT_W - 6, 1, 0xFF1C2B29);

        readout(g, LEFT_X, "BP", number(s.systolic) + "/" + number(s.diastolic()),
                s.systolic < 120 ? Draw.grade(s.systolic, 105, 60) : Draw.grade(s.systolic, 135, 180));
        readout(g, LEFT_X + LEFT_W / 2 + 1, "TEMP", degrees(s.temperature),
                s.temperature < 37 ? Draw.grade(s.temperature, 36, 31) : Draw.grade(s.temperature, 37.8F, 41));
    }

    private void channel(GuiGraphics g, Waves.Channel channel, float y, float h, String label, String value, int color) {
        waves.draw(g, channel, LEFT_X + 3, y + 1, 96, h - 2, color);
        Draw.captionRight(g, label, LEFT_X + LEFT_W - 4, y + 2, Draw.alpha(color, 0.7F));
        Draw.digits(g, value, LEFT_X + LEFT_W - 4, y + h - 11, 1, color);
    }

    private static void readout(GuiGraphics g, float x, String label, String value, int color) {
        Draw.glass(g, x, TOP + 87, LEFT_W / 2F - 1, 14);
        Draw.caption(g, label, x + 4, TOP + 87 + 7 - Draw.captionHeight() / 2, Draw.DIM);
        Draw.digits(g, value, x + LEFT_W / 2F - 5, TOP + 90.5F, 1, color);
    }

    private static String number(float value) {
        return Integer.toString(Math.round(value));
    }

    private static void gauges(GuiGraphics g, HealthState s) {
        float loss = s.totalBleedRate();
        String blood = String.format(Locale.ROOT, loss > 0.005F ? "%.2f L  -%.2f/min" : "%.2f L", s.blood, loss);
        float y = TOP + 105;
        y = gauge(g, y, "blood", blood, (s.blood - 1.5F) / 3.5F, Draw.grade(s.blood, 4.6F, 2.8F));
        y = gauge(g, y, "consciousness", percent(s.consciousness), s.consciousness / 100, Draw.grade(s.consciousness, 95, 30));
        y = gauge(g, y, "brain", percent(s.brain.integrity), s.brain.integrity / 100, Draw.grade(s.brain.integrity, 100, 30));
        y = gauge(g, y, "pain", percent(s.pain), s.pain / 100, Draw.grade(s.pain, 5, 75));
        y = gauge(g, y, "shock", percent(s.shock), s.shock / 100, Draw.grade(s.shock, 5, 75));
        y = gauge(g, y, "toxins", percent(s.toxins), s.toxins / 100, Draw.grade(s.toxins, 5, 75));
        gauge(g, y, "immunity", percent(s.immunity), s.immunity / 100, Draw.grade(s.immunity, 80, 20));
    }

    private static String percent(float value) {
        return Math.round(value) + "%";
    }

    private static float gauge(GuiGraphics g, float y, String key, String value, float fraction, int color) {
        return row(g, LEFT_X, LEFT_W, 38, y, Component.translatable("vital.catastrophic." + key), value, fraction, color);
    }

    /** Label, bar and value on one line. */
    private static float row(GuiGraphics g, float x, float w, float labelWidth, float y, Component label, String value, float fraction, int color) {
        float text = y + 3.5F - Draw.captionHeight() / 2;
        Draw.caption(g, label, x, text, Draw.DIM);
        float valueWidth = Math.max(18, Draw.captionWidth(value) + 3);
        Draw.bar(g, x + labelWidth, y + 2, w - labelWidth - valueWidth, 3, fraction, color);
        Draw.captionRight(g, value, x + w, text, color);
        return y + 7.6F;
    }

    // --- Left: chart ---

    private static final int[] SERIES_COLORS = {Draw.ECG, 0xFFC79BE0, Draw.PULSE, 0xFFE0646A, Draw.BREATH};
    private static final String[] SERIES_NAMES = {"HR", "BP", "SpO2", "VOL", "TEMP", "Rx"};

    private int chart() {
        return own() ? chart : SERIES_COLORS.length; // Only your own past is on record.
    }

    private static float tabX(int index) {
        return LEFT_X + index * (LEFT_W / 6F);
    }

    private void chart(GuiGraphics g, HealthState s, float mx, float my) {
        int shown = chart();
        Draw.glass(g, LEFT_X, CHART_Y + 9, LEFT_W, HEIGHT - 8 - CHART_Y - 9);
        for (int i = own() ? 0 : SERIES_COLORS.length; i < SERIES_NAMES.length; i++) {
            boolean over = inside(mx, my, tabX(i), CHART_Y, LEFT_W / 6F, 9);
            int color = i < SERIES_COLORS.length ? SERIES_COLORS[i] : Draw.TEXT;
            if (i == shown) Draw.rect(g, tabX(i) + 1, CHART_Y + 7.5F, LEFT_W / 6F - 2, 1, color);
            Draw.captionCentered(g, Component.literal(SERIES_NAMES[i]).getVisualOrderText(), tabX(i) + LEFT_W / 12F, CHART_Y + 1, i == shown || over ? color : Draw.DIM);
        }
        float y = CHART_Y + 11;
        float h = HEIGHT - 12 - y;
        if (shown < SERIES_COLORS.length) {
            int cursor = inside(mx, my, LEFT_X + 3, y, LEFT_W - 6, h) ? (int) (mx - LEFT_X - 3) : -1;
            float[] point = History.draw(g, History.Series.values()[shown], LEFT_X + 3, y, LEFT_W - 6, h, SERIES_COLORS[shown], cursor);
            if (point == null) {
                Draw.caption(g, "5 min", LEFT_X + 5, y + 1, 0xFF4F5B59);
                return;
            }
            // Running the mouse along the chart reads it out.
            String value = History.Series.values()[shown] == History.Series.TEMPERATURE ? degrees(point[0]) : String.format(Locale.ROOT, point[0] < 50 ? "%.1f" : "%.0f", point[0]);
            String when = String.format(Locale.ROOT, "-%d:%02d", (int) point[1] / 60, (int) point[1] % 60);
            float w = Math.max(Draw.captionWidth(value), Draw.captionWidth(when)) + 6;
            float x = cursor > LEFT_W / 2 ? LEFT_X + 4 + cursor - w - 3 : LEFT_X + 7 + cursor;
            Draw.rect(g, x, y + 1, w, Draw.captionHeight() * 2 + 5, 0xE0101617);
            Draw.caption(g, value, x + 3, y + 3, SERIES_COLORS[shown]);
            Draw.caption(g, when, x + 3, y + 4 + Draw.captionHeight(), Draw.DIM);
            return;
        }
        // Only what is in the blood, the worst first: how much against how much is too much.
        List<HealthState.Taken> taken = s.taken();
        if (taken.isEmpty()) Draw.captionCentered(g, Component.translatable("screen.catastrophic.no_drugs").getVisualOrderText(), LEFT_X + LEFT_W / 2F, y + h / 2 - 3, 0xFF56625F);
        for (int i = 0; i < Math.min(taken.size(), 6); i++) {
            HealthState.Taken each = taken.get(i);
            float x = LEFT_X + 5 + i % 2 * (LEFT_W / 2F - 2);
            float at = y + i / 2 * (h / 3);
            float level = each.level() / each.drug().limit;
            Draw.captionFitted(g, each.label(), x, at, LEFT_W / 2F - 9, Draw.TEXT);
            Draw.bar(g, x, at + Draw.captionHeight() + 0.6F, LEFT_W / 2F - 9, 2, level, level > 1 ? Draw.BAD : level > 0.7F ? Draw.WARN : Draw.PULSE);
        }
    }

    // --- Middle: body ---

    private void body(GuiGraphics g, HealthState s, float mx, float my, float time, List<Component> tooltip) {
        float cx = BODY_X + BODY_W / 2F;
        float cy = (BODY_TOP + BODY_BOTTOM) / 2F;
        Draw.chamfer(g, BODY_X, TOP, BODY_W, BODY_BOTTOM - TOP, 4, 0xFF141B1D, 0xFF0A0E0F);
        Draw.disc(g, cx, cy - 10, 60, 78, 0x402F5058, 0x002F5058);
        Draw.disc(g, cx, BODY_BOTTOM - 8, 38, 6, 0x90000000, 0);
        for (int i = 1; i <= 2; i++) Draw.ellipseArc(g, cx, BODY_BOTTOM - 8, 24 * i, 3.6F * i, 0.4F, 0, Mth.TWO_PI, 0x40688A8C);
        Draw.chamferEdge(g, BODY_X, TOP, BODY_W, BODY_BOTTOM - TOP, 4, 0.6F, Draw.EDGE);
        layers(g, mx, my);

        // Whoever gets close enough to feel the pulse sees the chest rise.
        body.place(cx, cy + 0.5F, 3.85F, yaw, 8).draw(g, patient, s, layer, waves.inhaled(), waves.phase());
        BodyPart hovered = partAt(mx, my);
        if (held != null) {
            for (BodyPart part : BodyPart.ALL) if (held.usable(s, part)) body.highlight(g, part, 0.5F, Draw.alpha(Draw.GOOD, 0.45F + 0.25F * Mth.sin(time * 0.25F)));
        }
        body.highlight(g, selected, 0.6F, 0xB0DDD8C8);
        if (pressing != null) body.highlight(g, pressing, 1.6F, Draw.mix(Draw.BLOOD, 0xFFFFC9BE, 0.5F + 0.5F * Mth.sin(time * 0.5F)));
        if (hovered != null) body.highlight(g, hovered, 0.8F, held == null || held.usable(s, hovered) ? 0xFFFFFFFF : Draw.BAD);
        callouts(g, s);
        if (monitored()) Draw.button(g, EXAMINE_X, EXAMINE_Y, EXAMINE_W, 12, Treatment.EXAMINE.label(), inside(mx, my, EXAMINE_X, EXAMINE_Y, EXAMINE_W, 12), Draw.PULSE);
        if (monitored() && s.grave()) Draw.button(g, FULL_X, EXAMINE_Y, FULL_W, 12, Treatment.FULL_EXAMINATION.label(), inside(mx, my, FULL_X, EXAMINE_Y, FULL_W, 12), Draw.BAD);

        if (layer != BodyRenderer.Layer.ORGANS || !inside(mx, my, BODY_X, BODY_TOP, BODY_W, BODY_BOTTOM - BODY_TOP)) return;
        Organ organ = body.pickOrgan(mx, my);
        Lobe lobe = body.pickLobe(mx, my);
        if (organ == null && lobe == null) return;
        float health = organ == null ? Math.min(s.brain.integrity, 100 - s.brain.lobe(lobe)) : s.organ(organ);
        tooltip.add((organ == null ? lobe.label() : organ.label()).copy().append(" " + percent(health))
                .withStyle(style -> style.withColor(Draw.grade(health, 95, 25) & 0xFFFFFF)));
        tooltip.add((organ == null ? lobe.description() : organ.description()).copy().withStyle(ChatFormatting.GRAY));
    }

    private void layers(GuiGraphics g, float mx, float my) {
        float w = (BODY_W - 6) / 4F;
        for (BodyRenderer.Layer each : BodyRenderer.Layer.values()) {
            float x = BODY_X + 3 + each.ordinal() * w;
            boolean active = each == layer;
            boolean usable = each == BodyRenderer.Layer.SKIN || monitored();
            boolean over = usable && inside(mx, my, x, TOP + 2, w, 12);
            Draw.frame(g, active ? Draw.Frame.BUTTON_LIT : Draw.Frame.BUTTON, x, TOP + 2, w, 12);
            if (active) Draw.rect(g, x + 4, TOP + 11, w - 8, 1, Draw.BONE);
            Draw.captionCentered(g, Component.translatable("layer.catastrophic." + each.name().toLowerCase(Locale.ROOT)).getVisualOrderText(),
                    x + w / 2, TOP + 7.5F - Draw.captionHeight() / 2, !usable ? 0xFF465154 : active || over ? Draw.TEXT : Draw.DIM);
        }
    }

    /** What cannot be read off the picture, pinned to the part it belongs to. */
    private void callouts(GuiGraphics g, HealthState s) {
        List<BodyPart> order = new ArrayList<>(List.of(BodyPart.ALL));
        order.sort((a, b) -> Float.compare(body.center(a)[1], body.center(b)[1]));
        float middle = BODY_X + BODY_W / 2F;
        Map<BodyPart, List<Condition>> all = new EnumMap<>(BodyPart.class);
        for (BodyPart part : BodyPart.ALL) {
            List<Condition> marks = new ArrayList<>();
            LimbState limb = s.limb(part);
            if (s.bleedRate(part) > 0.005F) marks.add(Condition.BLEEDING);
            if (!monitored()) limb = new LimbState(); // Without the machine only what runs down the skin is plain to see.
            if (limb.fracture > 0) marks.add(Condition.FRACTURE);
            if (limb.dislocation > 0) marks.add(Condition.DISLOCATION);
            if (limb.shrapnel > 0) marks.add(Condition.SHRAPNEL);
            if (limb.infection > 25) marks.add(Condition.INFECTION);
            if (!marks.isEmpty()) all.put(part, marks);
        }
        // Down each side they push each other away from the head, and back up from the buttons below.
        float[] places = new float[BodyPart.ALL.length], next = {BODY_TOP, BODY_TOP};
        for (BodyPart part : order) {
            if (!all.containsKey(part)) continue;
            int side = onRight(part, middle) ? 1 : 0;
            places[part.ordinal()] = Math.max(next[side], body.center(part)[1] - 5);
            next[side] = places[part.ordinal()] + CALLOUT;
        }
        float[] last = {monitored() && s.grave() ? EXAMINE_Y - CALLOUT : BODY_BOTTOM - CALLOUT, monitored() ? EXAMINE_Y - CALLOUT : BODY_BOTTOM - CALLOUT};
        for (int i = order.size() - 1; i >= 0; i--) {
            BodyPart part = order.get(i);
            if (!all.containsKey(part)) continue;
            int side = onRight(part, middle) ? 1 : 0;
            places[part.ordinal()] = Math.min(places[part.ordinal()], last[side]);
            last[side] = places[part.ordinal()] - CALLOUT;
        }
        for (BodyPart part : order) {
            List<Condition> marks = all.get(part);
            if (marks == null) continue;
            float[] center = body.center(part);
            boolean right = onRight(part, middle);
            float y = places[part.ordinal()];
            int perSide = Math.min(marks.size(), 3);
            float w = perSide * 9 + 2;
            float x = right ? BODY_X + BODY_W - 3 - w : BODY_X + 3;
            float edge = right ? x : x + w;
            Draw.polyline(g, new float[] {edge, edge + (right ? -4 : 4), center[0]}, new float[] {y + 5, y + 5, center[1]}, 3, 0.4F, 0xC0DDD8C8, 0x60DDD8C8);
            Draw.disc(g, center[0], center[1], 0.9F, 0xE0DDD8C8);
            Draw.chamfer(g, x, y, w, 10.5F, 2, 0xE01E2628, 0xE0101415);
            for (int i = 0; i < perSide; i++) {
                Condition mark = marks.get(i);
                int color = mark == Condition.BLEEDING ? Draw.BAD : mark == Condition.FRACTURE ? Draw.BONE : mark == Condition.DISLOCATION ? 0xFFD78FA8
                        : mark == Condition.INFECTION ? 0xFFB6C45A : Draw.STEEL;
                g.pose().pushPose();
                g.pose().translate(x + 1.2F + i * 9, y + 0.9F, 0);
                Draw.icon(g, mark, 0, 0, color);
                g.pose().popPose();
            }
        }
    }

    private static final float CALLOUT = 11.5F;

    private boolean onRight(BodyPart part, float middle) {
        return part.isLimb() ? body.center(part)[0] > middle : part != BodyPart.THORAX;
    }

    @Nullable
    private BodyPart partAt(double mx, double my) {
        return inside(mx, my, BODY_X, BODY_TOP, BODY_W, BODY_BOTTOM - BODY_TOP) ? body.pickPart(mx, my) : null;
    }

    /** What anyone kneeling next to the patient would see. It never says what comes next. */
    private void status(GuiGraphics g, HealthState s, float time) {
        Component text;
        int color;
        if (pressing != null) {
            text = Component.translatable("screen.catastrophic.pressing", pressing.label());
            color = Draw.TEXT;
        } else if (System.currentTimeMillis() < messageUntil) {
            text = message;
            color = Draw.WARN;
        } else if (forgotten()) {
            text = Component.translatable("tooltip.catastrophic.forgotten");
            color = Draw.DIM;
        } else {
            String state = s.arrested ? "no_pulse" : s.brain.seizure > 0 ? "convulsing" : s.unconscious ? "unresponsive" : s.episode != null ? "struggling"
                    : s.consciousness < 60 ? "drowsy" : s.brain.concussion > 40 || s.brain.aphasia > 25 || s.brain.amnesia > 40 ? "confused"
                    : s.pain > 55 ? "in_pain" : "alert";
            text = Component.translatable("status.catastrophic." + state);
            boolean grave = s.arrested || s.brain.seizure > 0 || s.unconscious;
            color = grave ? Draw.mix(Draw.BAD, 0xFFFFB0A4, 0.5F + 0.5F * Mth.sin(time * 0.3F)) : state.equals("alert") ? Draw.GOOD : Draw.WARN;
        }
        // A long sentence takes a second line, and the box grows up over the floor the body stands on.
        List<FormattedCharSequence> lines = font.split(text, (int) ((BODY_W - 10) * 8 / Draw.captionHeight()));
        float line = Draw.captionHeight() + 1.5F, h = Math.max(12, lines.size() * line + 5), y = BODY_BOTTOM + 15 - h;
        Draw.chamfer(g, BODY_X, y, BODY_W, h, 2, Draw.mix(0xFF141A1C, color, 0.14F), 0xFF0D1112);
        Draw.chamferEdge(g, BODY_X, y, BODY_W, h, 2, 1, Draw.mix(Draw.EDGE, color, 0.4F));
        float at = y + (h - lines.size() * line + 1.5F) / 2;
        for (FormattedCharSequence each : lines) {
            Draw.captionCentered(g, each, BODY_X + BODY_W / 2F, at, color);
            at += line;
        }
    }

    private void found(GuiGraphics g) {
        // The longer the list, the longer it takes to read.
        float left = 5 + found.size() * 2.5F - (System.currentTimeMillis() - foundAt) / 1000F;
        if (found.isEmpty() || left <= 0) return;
        float shown = Math.min(1, left), line = Draw.captionHeight() + 3;
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (Component each : found) lines.addAll(font.split(each, (int) ((BODY_W - 14) * 8 / Draw.captionHeight())));
        float y = BODY_BOTTOM - 20 - lines.size() * line;
        for (FormattedCharSequence each : lines) {
            Draw.rect(g, BODY_X + 3, y - 1.5F, Draw.captionWidth(each) + 7, line, Draw.alpha(0x0B1011, 0.8F * shown));
            Draw.rect(g, BODY_X + 3, y - 1.5F, 1, line, Draw.alpha(Draw.WARN, shown));
            Draw.caption(g, each, BODY_X + 7, y, Draw.alpha(Draw.TEXT, Math.max(0.05F, shown)));
            y += line;
        }
    }

    /** Takes the place of the state below the body for a moment. */
    public void say(Component what) {
        message = what;
        messageUntil = System.currentTimeMillis() + 3500;
    }

    /** Fingers on a part tell what is wrong with it, monitor or not. */
    private void palpate(HealthState s, BodyPart part) {
        LimbState limb = s.limb(part);
        boolean sure = !own() || s.pain < 45 && s.consciousness > 60; // Everything hurts at once, and the hands are their own patient.
        String feel = !monitored() ? "blind" : limb.severed ? "gone" : !sure ? "unsure" : Math.max(limb.fracture, limb.dislocation) > 0 && Math.max(limb.fracture, limb.dislocation) < 45 ? "joint" : limb.fracture > 0 ? "fracture" : limb.dislocation > 0 ? "dislocation" : limb.shrapnel > 0 ? "shrapnel"
                : limb.necrosis > 20 ? "necrosis" : s.bloodCutOff(part) ? "cold" : limb.infection > 20 ? "infection" : s.bleedRate(part) > 0.01F ? "bleeding"
                : limb.burn > 10 ? "burn" : part == BodyPart.THORAX && s.arrested ? "still" : part == BodyPart.THORAX && s.fibrillation > 0 ? "quiver"
                : part == BodyPart.THORAX && Math.max(s.lungWater, Math.max(s.lungEdema, s.pneumonia)) > 15 ? "rattle" : part == BodyPart.THORAX && s.lungCapacity() < 0.75F ? "breath" : part == BodyPart.ABDOMEN && s.internalBleed > 0.03F ? "hard"
                : limb.muscle < 70 ? "bruise" : "fine";
        say(Component.translatable("palpate.catastrophic." + feel));
        ClientEvents.playUi(limb.pain() > 14 && !s.unconscious ? ModSounds.GASP.get() : ModSounds.CLICK.get(), 1, limb.pain() > 14 ? 0.3F : 0.5F);
    }

    private static List<Treatment> actions(HealthState s, BodyPart part) {
        List<Treatment> actions = new ArrayList<>();
        for (Treatment treatment : Treatment.ALL) if (treatment.byHand() && !treatment.examination() && treatment.usable(s, part)) actions.add(treatment);
        return actions;
    }

    private static float actionWidth(int count) {
        return (BODY_W - (count - 1) * 2F) / count;
    }

    private void actions(GuiGraphics g, HealthState s, float mx, float my) {
        List<Treatment> actions = actions(s, selected);
        if (actions.isEmpty()) {
            Draw.captionCentered(g, Component.translatable("screen.catastrophic.help").getVisualOrderText(), BODY_X + BODY_W / 2F, 211, 0xFF6B7673);
            Draw.captionCentered(g, Component.translatable("screen.catastrophic.help.press").getVisualOrderText(), BODY_X + BODY_W / 2F, 218, 0xFF6B7673);
            return;
        }
        float w = actionWidth(actions.size());
        for (int i = 0; i < actions.size(); i++) {
            float x = BODY_X + i * (w + 2);
            Draw.button(g, x, 210, w, 14, actions.get(i).label(), inside(mx, my, x, 210, w, 14), Draw.GOOD);
        }
    }

    // --- Right: the chosen part ---

    private void details(GuiGraphics g, HealthState s, float mx, float my) {
        BodyPart hovered = partAt(mx, my);
        BodyPart part = hovered == null ? selected : hovered;
        LimbState limb = s.limb(part);
        float x = RIGHT_X;
        Draw.chamfer(g, x, TOP, 42, 52, 3, 0xFF141B1D, 0xFF0A0E0F);
        Draw.chamferEdge(g, x, TOP, 42, 52, 3, 0.6F, Draw.EDGE);
        closeUp.place(x + 21, TOP + 26, BodyRenderer.fit(part, 40, 44), yaw, 8).drawPart(g, patient, s, part, layer == BodyRenderer.Layer.ORGANS ? BodyRenderer.Layer.BONES : layer);

        float tx = x + 47;
        float w = RIGHT_W - 47;
        Draw.text(g, part.label(), tx, TOP, Draw.TEXT);
        float y = TOP + 12;
        if (limb.severed) {
            y = Draw.captionBlock(g, note(limb.prosthesis ? "prosthesis" : "missing", limb.prosthesis ? Draw.STEEL : Draw.BAD), tx, y, w, Draw.TEXT);
        } else if (monitored()) {
            y = tissue(g, tx, w, y, "skin", limb.skin, Draw.grade(limb.skin, 100, 20));
            y = tissue(g, tx, w, y, "muscle", limb.muscle, Draw.grade(limb.muscle, 100, 20));
            if (limb.burn > 0) y = tissue(g, tx, w, y, "burn", limb.burn, 0xFFE8803C);
            if (limb.infection > 0) y = tissue(g, tx, w, y, "infection", limb.infection, 0xFFB6C45A);
            if (limb.necrosis > 0) tissue(g, tx, w, y, "necrosis", limb.necrosis, 0xFF9A7FA0);
        }

        y = TOP + 57;
        for (Component line : notes(s, part, limb)) y = Draw.captionBlock(g, line, x, y, RIGHT_W, Draw.TEXT);
        if (!monitored()) return;
        List<Organ> organs = new ArrayList<>();
        for (Organ organ : Organ.ALL) if (organ.cavity == part) organs.add(organ);
        y = TRAY_Y - 5 - 7.6F * (part == BodyPart.HEAD ? 4 : organs.size());
        for (Organ organ : organs) y = row(g, x, RIGHT_W, 40, y, organ.label(), percent(s.organ(organ)), s.organ(organ) / 100, Draw.grade(s.organ(organ), 95, 25));
        if (part == BodyPart.HEAD) {
            float pressure = s.intracranialPressure();
            y = row(g, x, RIGHT_W, 40, y, Condition.CONCUSSION.label(), percent(s.brain.concussion), s.brain.concussion / 100, Draw.grade(s.brain.concussion, 0, 70));
            y = row(g, x, RIGHT_W, 40, y, Component.translatable("vital.catastrophic.skull"), percent(pressure), pressure / 100, Draw.grade(pressure, 10, 60));
            y = row(g, x, RIGHT_W, 40, y, Component.translatable("vital.catastrophic.memory"), percent(100 - s.brain.memoryLoss()), 1 - s.brain.memoryLoss() / 100, Draw.grade(s.brain.memoryLoss(), 0, 65));
            row(g, x, RIGHT_W, 40, y, Condition.CTE.label(), percent(s.brain.cte), s.brain.cte / 100, Draw.grade(s.brain.cte, 0, 60));
        }
    }

    private static float tissue(GuiGraphics g, float x, float w, float y, String key, float value, int color) {
        return row(g, x, w, 34, y, Component.translatable("limb.catastrophic." + key), number(value), value / 100, color);
    }

    private List<Component> notes(HealthState s, BodyPart part, LimbState limb) {
        List<Component> notes = new ArrayList<>();
        if (limb.bleed > 0) notes.add(monitored() ? note("bleed", Draw.BAD, String.format(Locale.ROOT, "%.2f", s.bleedRate(part))) : note("bleeding", Draw.BAD));
        if (!monitored()) {
            if (limb.splint) notes.add(note("splint", Draw.BONE));
            if (limb.dressing > 0) notes.add(note("dressed", Draw.GOOD));
            if (limb.tourniquet) notes.add(note("strap", Draw.WARN));
            return notes;
        }
        if (limb.fracture > 0) notes.add(note(limb.splint ? "fracture.splinted" : "fracture", Draw.BONE));
        if (limb.dislocation > 0) notes.add(note("dislocation", 0xD78FA8));
        if (limb.shrapnel > 0) notes.add(note("shrapnel", Draw.STEEL, limb.shrapnel));
        if (limb.necrosis > LimbState.NECROSIS_LIMIT) notes.add(note("dead", 0xC79BC9));
        if (limb.dressing > 0) notes.add(note("dressing", Draw.GOOD, Math.round(limb.dressing * 100)));
        if (limb.antiseptic > 0) notes.add(note("antiseptic", Draw.GOOD));
        if (limb.tourniquet) notes.add(note("tourniquet", Draw.WARN, Math.round(limb.ischemia / 60)));
        if (part == BodyPart.THORAX && s.pneumothorax > 5) notes.add(note("air", Draw.PULSE, Math.round(s.pneumothorax)));
        if (part == BodyPart.THORAX && s.hemothorax > 5) notes.add(note("fluid", Draw.BAD, Math.round(s.hemothorax)));
        if (part == BodyPart.THORAX && s.lungWater > 3) notes.add(note("water", 0x7FC4DC, Math.round(s.lungWater)));
        if (part == BodyPart.THORAX && s.lungEdema > 10) notes.add(note("edema", 0xE0A8B0, Math.round(s.lungEdema)));
        if (limb.infection > 0 && limb.identified) notes.add(note("strain", 0xB6C45A, limb.strain.label()));
        if (part == BodyPart.THORAX) {
            boolean unknown = false;
            for (Illness each : Illness.ALL) {
                if (s.named(each)) notes.add(note("illness", 0xB6C45A, each.label(), Math.round(s.illness(each))));
                else unknown |= each.felt(s) > 0.03F;
            }
            if (unknown) notes.add(note("unknown", 0xB6C45A));
        }
        if (part == BodyPart.THORAX && s.warmth > 0) notes.add(note("blanket", Draw.BREATH));
        return notes;
    }

    private static Component note(String key, int color, Object... arguments) {
        return Component.translatable("limb.catastrophic." + key, arguments).withStyle(style -> style.withColor(color & 0xFFFFFF));
    }

    // --- Right: items ---

    /** One stack per treatment the medic carries. */
    private Map<Treatment, ItemStack> carried() {
        Map<Treatment, ItemStack> carried = new EnumMap<>(Treatment.class);
        var inventory = minecraft.player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).getItem() instanceof MedicalItem item) carried.computeIfAbsent(item.treatment, each -> Network.find(inventory, each));
        }
        // Then what could stand in for the rest, as long as the chosen part has a use for it.
        for (Treatment treatment : Treatment.ALL) {
            if (treatment.byHand() || carried.containsKey(treatment) || !Improvised.sensible(state(), selected, treatment)) continue;
            ItemStack found = Improvised.find(minecraft.player, treatment);
            if (!found.isEmpty()) carried.put(treatment, found);
        }
        return carried;
    }

    /** The tray shows four rows. The wheel moves it when the bag holds more, and what helps the chosen part lies on top. */
    private List<Map.Entry<Treatment, ItemStack>> shelf() {
        List<Map.Entry<Treatment, ItemStack>> all = new ArrayList<>(carried().entrySet());
        all.sort((a, b) -> Boolean.compare(b.getKey().usable(state(), selected), a.getKey().usable(state(), selected)));
        ItemStack hand = minecraft.player.getMainHandItem();
        all.sort((a, b) -> Boolean.compare(b.getValue() == hand, a.getValue() == hand)); // What somebody holds they mean to use.
        int rows = Mth.positiveCeilDiv(all.size(), TRAY_COLUMNS);
        shelfRow = Mth.clamp(shelfRow, 0, Math.max(0, rows - TRAY_ROWS));
        return all.subList(shelfRow * TRAY_COLUMNS, Math.min(all.size(), (shelfRow + TRAY_ROWS) * TRAY_COLUMNS));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (monitored() && page() == Page.RECORD && inside((mouseX - left) / scale, (mouseY - top) / scale, LEFT_X, PAGE_Y, LEFT_W, HEIGHT - PAGE_Y)) {
            RecordPage.scroll((float) -delta * 16);
            return true;
        }
        if (!inside((mouseX - left) / scale, (mouseY - top) / scale, RIGHT_X, TRAY_Y, RIGHT_W, TRAY_ROWS * SLOT)) return super.mouseScrolled(mouseX, mouseY, delta);
        shelfRow -= (int) Math.signum(delta);
        return true;
    }

    private static int slotX(int index) {
        return RIGHT_X + 1 + index % TRAY_COLUMNS * SLOT;
    }

    private static int slotY(int index) {
        return TRAY_Y + index / TRAY_COLUMNS * SLOT;
    }

    @Nullable
    private Treatment trayAt(double mx, double my) {
        int index = 0;
        for (Map.Entry<Treatment, ItemStack> each : shelf()) {
            if (inside(mx, my, slotX(index), slotY(index), SLOT, SLOT)) return each.getKey();
            index++;
        }
        return null;
    }

    private ItemStack tray(GuiGraphics g, float mx, float my) {
        Treatment hovered = trayAt(mx, my);
        List<Map.Entry<Treatment, ItemStack>> entries = shelf();
        for (int i = 0; i < TRAY_COLUMNS * TRAY_ROWS; i++) {
            Draw.well(g, slotX(i), slotY(i), SLOT, SLOT);
            if (i >= entries.size()) continue;
            boolean useful = entries.get(i).getKey().usable(state(), selected);
            if (entries.get(i).getKey() == hovered) Draw.rect(g, slotX(i) + 1, slotY(i) + 1, SLOT - 2, SLOT - 2, 0xFF33464A);
            if (useful) Draw.rect(g, slotX(i) + 3, slotY(i) + SLOT - 2, SLOT - 6, 1, Draw.GOOD);
        }
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).getKey() == held) continue;
            g.renderItem(entries.get(i).getValue(), slotX(i) + 1, slotY(i) + 1);
            g.renderItemDecorations(font, entries.get(i).getValue(), slotX(i) + 1, slotY(i) + 1);
        }
        return hovered == null ? ItemStack.EMPTY : carried().get(hovered);
    }

    // --- Input ---

    private static boolean inside(double mx, double my, double x, double y, double w, double h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double mx = (mouseX - left) / scale;
        double my = (mouseY - top) / scale;
        if (button == 0 && held == null && monitored() && inside(mx, my, EXAMINE_X, EXAMINE_Y, EXAMINE_W, 12)) {
            use(Treatment.EXAMINE, selected);
            return true;
        }
        if (button == 0 && held == null && monitored() && state().grave() && inside(mx, my, FULL_X, EXAMINE_Y, FULL_W, 12)) {
            use(Treatment.FULL_EXAMINATION, BodyPart.THORAX);
            return true;
        }
        BodyPart part = partAt(mx, my);
        if (button != 0) {
            if (held == null && part != null && state().bleedRate(part) > 0) {
                selected = pressing = part;
                Network.sendPressure(patient, part);
                ClientEvents.playUi(ModSounds.SQUELCH.get(), 0.9F, 0.5F);
            }
            held = null;
            return true;
        }
        if (part != null && held != null) {
            use(held, part);
            return true;
        }
        if (part != null) {
            selected = part;
            palpate(state(), part);
        }
        if (held == null && inside(mx, my, BODY_X, BODY_TOP, BODY_W, BODY_BOTTOM - BODY_TOP)) {
            turning = true;
            return true;
        }
        for (BodyRenderer.Layer each : BodyRenderer.Layer.values()) {
            if (inside(mx, my, BODY_X + 3 + each.ordinal() * (BODY_W - 6) / 4F, TOP + 2, (BODY_W - 6) / 4F, 12) && monitored() && layer != each) {
                layer = each;
                ClientEvents.playUi(ModSounds.CLICK.get(), 1, 0.7F);
            }
        }
        for (int i = 0; monitored() && i < pageCount(); i++) {
            if (!inside(mx, my, LEFT_X + i * (float) LEFT_W / pageCount(), TOP, (float) LEFT_W / pageCount(), 12) || page() == Page.values()[i]) continue;
            page = Page.values()[i];
            if (page == Page.RECORD) RecordPage.refresh();
            ClientEvents.playUi(page == Page.RECORD ? ModSounds.PAGE.get() : ModSounds.CLICK.get(), 1.1F, 0.7F);
        }
        for (int i = 0; monitored() && page() == Page.VITALS && own() && i < SERIES_NAMES.length; i++) {
            if (!inside(mx, my, tabX(i), CHART_Y, LEFT_W / 6F, 9)) continue;
            chart = i;
            ClientEvents.playUi(ModSounds.CLICK.get(), 1.2F, 0.6F);
        }
        held = trayAt(mx, my);
        if (held != null) return true;
        List<Treatment> actions = actions(state(), selected);
        float w = actions.isEmpty() ? 0 : actionWidth(actions.size());
        for (int i = 0; i < actions.size(); i++) {
            if (inside(mx, my, BODY_X + i * (w + 2), 210, w, 14)) {
                use(actions.get(i), selected);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!turning) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        yaw = Mth.wrapDegrees(yaw + (float) (dragX / scale) * 1.4F);
        return true;
    }

    /** Dragging works as well as clicking twice: an item let go of over the tray stays in hand. */
    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        turning = false;
        pressing = null;
        BodyPart part = partAt((mouseX - left) / scale, (mouseY - top) / scale);
        if (button == 0 && held != null && part != null) use(held, part);
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void use(Treatment treatment, BodyPart part) {
        selected = part;
        held = null;
        if (!treatment.usable(state(), part)) {
            say(Component.translatable("screen.catastrophic.useless", treatment.label(), part.label()));
        } else if (!Network.has(minecraft.player, treatment)) {
            say(Component.translatable("screen.catastrophic.no_syringe"));
        } else if (treatment.minigame == Minigame.NONE) {
            Network.requestTreatment(patient, part, treatment);
        } else {
            minecraft.setScreen(new MinigameScreen(this, treatment, part));
        }
    }
}
