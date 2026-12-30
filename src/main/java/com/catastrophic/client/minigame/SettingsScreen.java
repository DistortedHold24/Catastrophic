package com.catastrophic.client.minigame;

import com.catastrophic.ClientConfig;
import com.catastrophic.Config;
import com.catastrophic.ModSounds;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.mojang.blaze3d.platform.InputConstants;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Settings, from the gear in a minigame or the mod list: what everybody sets for themselves, and the rules of the world,
 * which only its owner can change. They apply at once and are saved.
 */
public final class SettingsScreen extends Screen {
    private static final int WIDTH = 300;
    private static final int ROW = 19;
    private static final int TOP = 26;
    /** Rows of the world's page that fit on the screen, and their height. */
    private static final int SEEN = 13;
    private static final int THIN = 12;
    private static final int TAB_W = 44;
    private static final float CONTROL_W = 84;
    private static final float CONTROL_X = WIDTH - CONTROL_W - 10;

    /** @param value null for the title of a section */
    private record Row(Component name, @Nullable Component about, @Nullable ForgeConfigSpec.ConfigValue<?> value, @Nullable ForgeConfigSpec.ValueSpec spec) {
        Row(String name, ForgeConfigSpec.ConfigValue<?> value) {
            this(text(name), text(name + ".about"), value, null);
        }

        /** The specification does not give away its limits, but it corrects what is beyond them. */
        double limit(boolean most) {
            return ((Number) spec.correct(most ? Integer.MAX_VALUE : Integer.MIN_VALUE)).doubleValue();
        }

        /** Where on the slider a number stands. Wide ranges are finer at the lower end, where the usual values are. */
        float share(double amount) {
            double share = (amount - limit(false)) / (limit(true) - limit(false));
            return (float) (fine() ? Math.cbrt(share) : share);
        }

        double amount(float share) {
            return limit(false) + (limit(true) - limit(false)) * (fine() ? share * share * share : share);
        }

        private boolean fine() {
            return ((Number) spec.getDefault()).doubleValue() - limit(false) < 0.25 * (limit(true) - limit(false));
        }
    }

    private static final Row[] MINE = {
            new Row("effects", ClientConfig.REDUCED_EFFECTS), new Row("camera", ClientConfig.CAMERA_MOTION),
            new Row("volume", ClientConfig.VOLUME), new Row("breathing", ClientConfig.BREATHING), new Row("heartbeat", ClientConfig.HEARTBEAT),
            new Row("fahrenheit", ClientConfig.FAHRENHEIT), new Row("instructions", ClientConfig.PERSISTENT_INSTRUCTIONS)};
    private static final Row[] WORLD = world();
    private static final int HEIGHT = TOP + SEEN * THIN + 40;

    private final Screen behind;
    private boolean world;
    private int first;
    private int chosen;
    private int dragged = -1;
    private float scale = 1;
    private float left;
    private float top;

    public SettingsScreen(Screen behind) {
        super(Component.translatable("cmi.catastrophic.settings"));
        this.behind = behind;
    }

    @Override
    protected void init() {
        scale = Draw.fit(WIDTH + 8, HEIGHT + 8);
        left = (width - WIDTH * scale) / 2;
        top = (height - HEIGHT * scale) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(behind);
    }

    private static Component text(String key) {
        return Component.translatable("cmi.catastrophic.settings." + key);
    }

    /** Everything in the server's file, in its order. */
    private static Row[] world() {
        List<Row> rows = new ArrayList<>();
        collect(rows, Config.SPEC.getValues(), Config.SPEC.getSpec(), "config.catastrophic");
        return rows.toArray(new Row[0]);
    }

    private static void collect(List<Row> rows, UnmodifiableConfig values, UnmodifiableConfig specs, String key) {
        for (var entry : values.valueMap().entrySet()) {
            String name = key + "." + entry.getKey();
            Object spec = specs.valueMap().get(entry.getKey());
            if (entry.getValue() instanceof ForgeConfigSpec.ConfigValue<?> value) {
                // shortcut: the explanation is the English comment of the file, give each its own text once the mod is translated.
                ForgeConfigSpec.ValueSpec rule = (ForgeConfigSpec.ValueSpec) spec;
                rows.add(new Row(Component.translatable(name), Component.literal(rule.getComment().split("\\R")[0]), value, rule));
            } else {
                rows.add(new Row(Component.translatable(name), null, null, null));
                collect(rows, (UnmodifiableConfig) entry.getValue(), (UnmodifiableConfig) spec, name);
            }
        }
    }

    private Row[] rows() {
        return world ? WORLD : MINE;
    }

    /** The world's rules belong to whoever runs it. A dedicated server has its file. */
    private boolean locked() {
        return world && (!minecraft.hasSingleplayerServer() || !Config.SPEC.isLoaded());
    }

    /** What a server can take out of its players' hands. */
    private static boolean taken(Row row) {
        return !ClientConfig.own() && (row.value == ClientConfig.REDUCED_EFFECTS || row.value == ClientConfig.CAMERA_MOTION || row.value == ClientConfig.BREATHING || row.value == ClientConfig.HEARTBEAT);
    }

    private int rowAt(double mx, double my) {
        int row = Mth.floor((my - TOP) / (world ? THIN : ROW)) + first;
        return mx >= 0 && mx < WIDTH && my >= TOP && row < Math.min(rows().length, first + (world ? SEEN : MINE.length)) && rows()[row].value != null ? row : -1;
    }

    private void turn(boolean toWorld) {
        if (world == toWorld) return;
        world = toWorld;
        first = 0;
        chosen = toWorld ? 0 : Math.min(chosen, MINE.length - 1);
        dragged = -1;
        ClientEvents.playUi(ModSounds.CLICK.get(), 1, 0.6F);
    }

    private static float tab(int index) {
        return WIDTH - 10 - TAB_W * (2 - index);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        float mx = (mouseX - left) / scale, my = (mouseY - top) / scale;
        int over = rowAt(mx, my);
        Draw.push(g, left, top, scale);
        Draw.rect(g, 2, 3, WIDTH, HEIGHT, 0x70000000);
        Cmi.panel(g, 0, 0, WIDTH, HEIGHT);
        Draw.gradient(g, 1, 1, WIDTH - 2, 17, 0xFF263639, 0xFF1F2C30);
        Draw.rect(g, 0, 1, 2, 17, Cmi.BLUE);
        Draw.text(g, title, 9, 6, Cmi.TEXT);
        for (int i = 0; i < 2; i++) {
            boolean on = world == (i == 1), under = mx >= tab(i) && mx < tab(i) + TAB_W - 2 && my >= 3 && my < 16;
            Cmi.button(g, tab(i), 3, TAB_W - 2, 13, text(i == 0 ? "mine" : "world"), under || on, on ? Cmi.GREEN : Cmi.DIM);
        }
        if (world) renderWorld(g, over);
        else for (int i = 0; i < MINE.length; i++) {
            float y = TOP + i * ROW;
            if (i == over || i == chosen) Draw.rect(g, 4, y - 1, WIDTH - 8, ROW - 1, i == chosen ? 0xFF243439 : 0xFF1F2D31);
            if (i > 0) Cmi.divider(g, 10, y - 1.5F, WIDTH - 20);
            Draw.caption(g, MINE[i].name, 10, y + 2, Cmi.TEXT);
            Draw.caption(g, taken(MINE[i]) ? text("locked") : MINE[i].about, 10, y + 3 + Draw.captionHeight(), Cmi.FAINT);
            if (!taken(MINE[i])) control(g, MINE[i], y + 4, i == over);
        }
        boolean close = mx >= WIDTH - 80 && mx < WIDTH - 10 && my >= HEIGHT - 19 && my < HEIGHT - 6;
        Cmi.button(g, WIDTH - 80, HEIGHT - 19, 70, 13, text("done"), close, Cmi.GREEN);
        Draw.pop(g);
    }

    private void renderWorld(GuiGraphics g, int over) {
        boolean loaded = Config.SPEC.isLoaded();
        for (int i = first; i < Math.min(WORLD.length, first + SEEN); i++) {
            Row row = WORLD[i];
            float y = TOP + (i - first) * THIN, line = y + (THIN - 1 - Draw.captionHeight()) / 2;
            if (row.value == null) {
                Draw.caption(g, row.name, 6, line, Cmi.BLUE);
                Cmi.divider(g, 6, y + THIN - 1.5F, WIDTH - 18);
                continue;
            }
            if (i == over || i == chosen) Draw.rect(g, 4, y, WIDTH - 14, THIN - 1, i == chosen ? 0xFF243439 : 0xFF1F2D31);
            Draw.caption(g, row.name, 10, line, Cmi.TEXT);
            if (loaded) control(g, row, y + 1, i == over && !locked());
        }
        float track = SEEN * THIN, thumb = track * SEEN / WORLD.length;
        Draw.rect(g, WIDTH - 7, TOP, 2, track, 0xFF1A2529);
        Draw.rect(g, WIDTH - 7, TOP + (track - thumb) * first / (WORLD.length - SEEN), 2, thumb, 0xFF4A6067);
        Row row = WORLD[over >= 0 ? over : chosen];
        float y = TOP + track + 5;
        if (row.about != null) Draw.captionBlock(g, row.about, 10, y, WIDTH - 20, Cmi.DIM);
        if (locked()) Draw.caption(g, text(loaded ? "locked" : "closed"), 10, HEIGHT - 14, Cmi.FAINT);
        else Draw.caption(g, text("usual"), 10, HEIGHT - 14, Cmi.FAINT);
    }

    private static void control(GuiGraphics g, Row row, float y, boolean over) {
        Object value = row.value.get();
        if (value instanceof Boolean on) {
            Draw.Pixels p = Draw.pixels(g);
            float x = CONTROL_X + CONTROL_W - 20;
            p.add(x, y, 20, 9, on ? 0xFF4C7A64 : 0xFF35454B);
            p.add(x + 0.5F, y + 0.5F, 19, 8, on ? 0xFF39604E : 0xFF222E33);
            p.add(on ? x + 11 : x + 1, y + 1, 8, 7, on ? 0xFFDFE9DF : 0xFF8B9A9B);
            p.end();
            Draw.captionRight(g, text(on ? "on" : "off").getString(), x - 5, y + 4.5F - Draw.captionHeight() / 2, on ? Cmi.GREEN : Cmi.DIM);
        } else if (value instanceof Number amount) {
            float bar = CONTROL_W - 26;
            float at = (row.spec == null ? amount.floatValue() : row.share(amount.doubleValue())) * bar;
            Draw.rect(g, CONTROL_X, y + 3.5F, bar, 2, 0xFF33454B);
            Draw.rect(g, CONTROL_X, y + 3.5F, at, 2, Cmi.BLUE);
            Draw.rect(g, CONTROL_X + at - 1.5F, y, 3, 9, over ? 0xFFFFFFFF : Cmi.TEXT);
            Draw.captionRight(g, row.spec == null ? Math.round(amount.floatValue() * 100) + "%" : amount instanceof Integer ? amount.toString() : BigDecimal.valueOf(amount.doubleValue()).stripTrailingZeros().toPlainString(), CONTROL_X + CONTROL_W, y + 4.5F - Draw.captionHeight() / 2, Cmi.TEXT);
        }
    }

    /** Changes a row. @param at where on the control, 0 to 1, or negative for the next value */
    private void change(int index, float at, int direction) {
        Row row = rows()[index];
        if (row.value == null || locked() || taken(row)) return;
        if (row.spec != null && row.value.get() instanceof Number now) {
            double amount = now.doubleValue();
            if (row.value instanceof ForgeConfigSpec.IntValue whole) {
                whole.set((int) Mth.clamp(at >= 0 ? Math.round(row.amount(at)) : amount + direction, row.limit(false), row.limit(true)));
            } else {
                // Two digits are as fine as anybody can feel.
                double next = at >= 0 ? row.amount(at) : amount + direction * Math.pow(10, Math.floor(Math.log10(Math.max(amount, 0.001))) - 1);
                next = new BigDecimal(next).round(new MathContext(2)).doubleValue();
                ((ForgeConfigSpec.DoubleValue) row.value).set(Mth.clamp(next, row.limit(false), row.limit(true)));
            }
            return;
        }
        if (row.value instanceof ForgeConfigSpec.BooleanValue flag) {
            flag.set(!flag.get());
        } else if (row.value instanceof ForgeConfigSpec.DoubleValue number) {
            double next = at >= 0 ? at : number.get() + direction * 0.05;
            number.set(Mth.clamp(Math.round(next * 20) / 20.0, 0, 1));
            return;
        }
        ClientEvents.playUi(ModSounds.CLICK.get(), 1, 0.6F);
    }

    private float share(double mx) {
        return (float) Mth.clamp((mx - CONTROL_X) / (CONTROL_W - 26), 0, 1);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double mx = (mouseX - left) / scale, my = (mouseY - top) / scale;
        int row = rowAt(mx, my);
        if (my >= 3 && my < 16 && mx >= tab(0) && mx < tab(2)) {
            turn(mx >= tab(1));
        } else if (mx >= WIDTH - 80 && mx < WIDTH - 10 && my >= HEIGHT - 19 && my < HEIGHT - 6) {
            onClose();
        } else if (row >= 0) {
            chosen = row;
            if (world && button == InputConstants.MOUSE_BUTTON_RIGHT) {
                reset(row);
                return true;
            }
            boolean slider = !(rows()[row].value instanceof ForgeConfigSpec.BooleanValue);
            if (slider && mx < CONTROL_X - 4) return true;
            if (slider) dragged = row;
            change(row, share(mx), 1);
        }
        return true;
    }

    /** Back to what the mod comes with. */
    @SuppressWarnings("unchecked")
    private void reset(int index) {
        Row row = rows()[index];
        if (row.spec == null || locked()) return;
        ((ForgeConfigSpec.ConfigValue<Object>) row.value).set(row.spec.getDefault());
        ClientEvents.playUi(ModSounds.CLICK.get(), 1, 0.6F);
    }

    /** Moves the choice past the titles, and the page along with it. */
    private void choose(int direction) {
        int next = chosen;
        do next = Math.floorMod(next + direction, rows().length); while (rows()[next].value == null);
        chosen = next;
        if (world) scroll(Mth.clamp(first, chosen - SEEN + 1, Math.max(0, chosen - 1)));
    }

    private void scroll(int to) {
        first = Mth.clamp(to, 0, WORLD.length - SEEN);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (world) scroll(first - (int) Math.signum(amount) * 3);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragged >= 0) change(dragged, share((mouseX - left) / scale), 1);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragged >= 0) ClientEvents.playUi(ModSounds.CLICK.get(), 1, 0.6F);
        dragged = -1;
        return true;
    }

    /** Everything works without a mouse too. */
    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        switch (key) {
            case InputConstants.KEY_UP -> choose(-1);
            case InputConstants.KEY_DOWN -> choose(1);
            case InputConstants.KEY_TAB -> turn(!world);
            case InputConstants.KEY_DELETE -> reset(chosen);
            case InputConstants.KEY_LEFT -> change(chosen, -1, -1);
            case InputConstants.KEY_RIGHT, InputConstants.KEY_SPACE, InputConstants.KEY_RETURN -> change(chosen, -1, 1);
            default -> {
                return super.keyPressed(key, scanCode, modifiers);
            }
        }
        return true;
    }

    @Override
    public void removed() {
        ClientConfig.save();
        if (minecraft.hasSingleplayerServer() && Config.SPEC.isLoaded()) Config.SPEC.save();
    }
}
