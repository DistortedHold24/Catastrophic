package com.catastrophic.client;

import com.catastrophic.ClientConfig;
import com.catastrophic.health.MedicalRecord;
import com.catastrophic.network.Network;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;

/** The medical record on the glass of the vital monitor, newest first. The server sends it while somebody reads. */
public final class RecordPage {
    private static List<MedicalRecord.Entry> entries = List.of();
    private static int version;
    private static float scroll;
    private static float length;

    private RecordPage() {}

    public static void receive(int newVersion, List<MedicalRecord.Entry> newEntries) {
        version = newVersion;
        entries = newEntries;
    }

    static void clear() {
        version = 0;
        entries = List.of();
        scroll = 0;
    }

    static void refresh() {
        Network.readRecord(version);
    }

    static void scroll(float by) {
        scroll += by;
    }

    private static int color(MedicalRecord.Kind kind) {
        return switch (kind) {
            case INJURY -> Draw.BAD;
            case EVENT -> Draw.WARN;
            case CONDITION -> 0xFFC79BE0;
            case CRISIS -> Draw.BREATH;
            case TREATMENT -> Draw.GOOD;
            case MALPRACTICE -> 0xFFFF6A5A;
            case EXAMINATION -> Draw.PULSE;
        };
    }

    /** The server writes in Celsius, and everybody reads what they know. */
    private static Component local(Component line) {
        if (!ClientConfig.FAHRENHEIT.get() || !(line.getContents() instanceof TranslatableContents text) || !text.getKey().equals("record.catastrophic.vitals")) return line;
        Object[] numbers = text.getArgs().clone();
        for (int i = 0; i < numbers.length; i++) {
            String number = numbers[i] instanceof Component each ? each.getString() : numbers[i].toString();
            if (number.endsWith("°C")) numbers[i] = ClientConfig.degrees(Float.parseFloat(number.substring(0, number.length() - 2)));
        }
        return Component.translatable(text.getKey(), numbers);
    }

    /** As a clock would show it: the sun rises at six. */
    private static String clock(long time) {
        return String.format(Locale.ROOT, "%02d:%02d", (time / 1000 + 6) % 24, time % 1000 * 60 / 1000);
    }

    /** @param toScreen from a point of the panel to one of the window: left, top and scale */
    static void draw(GuiGraphics g, float x, float y, float w, float h, float... toScreen) {
        Draw.glass(g, x, y, w, h);
        if (entries.isEmpty()) {
            Draw.captionBlock(g, Component.translatable("record.catastrophic.empty"), x + 8, y + h / 2 - 6, w - 16, 0xFF56625F);
            return;
        }
        scroll = Mth.clamp(scroll, 0, Math.max(0, length - h + 8));
        float left = toScreen[0], top = toScreen[1], scale = toScreen[2];
        g.flush();
        g.enableScissor(Mth.floor(left + (x + 2) * scale), Mth.floor(top + (y + 3) * scale), Mth.ceil(left + (x + w - 2) * scale), Mth.ceil(top + (y + h - 3) * scale));
        float at = y + 4 - scroll, start = at, line = Draw.captionHeight() + 1.5F;
        long day = -1;
        for (int i = entries.size() - 1; i >= 0; i--) {
            MedicalRecord.Entry entry = entries.get(i);
            if (entry.time() / 24000 != day) {
                day = entry.time() / 24000;
                if (visible(at, y, h)) {
                    Draw.caption(g, Component.translatable("record.catastrophic.day", Long.toString(day + 1)), x + 5, at, Draw.DIM);
                    Draw.rect(g, x + 28, at + line / 2 - 1, w - 34, 1, 0xFF1C2B29);
                }
                at += line + 1;
            }
            float from = at;
            int color = color(entry.kind());
            Component text = entry.times() > 1 ? Component.translatable("record.catastrophic.times", entry.text(), Integer.toString(entry.times())) : entry.text();
            // Far outside the glass a guess at the height is good enough.
            if (!visible(at, y, h) && at > y) {
                at += (entry.details().size() * 1.5F + 2) * line;
                continue;
            }
            Draw.caption(g, clock(entry.time()), x + 6, at, Draw.DIM);
            at = Draw.captionBlock(g, text, x + 28, at, w - 35, color);
            for (Component detail : entry.details()) at = Draw.captionBlock(g, local(detail), x + 28, at, w - 35, 0xFF7C8784);
            Draw.rect(g, x + 3, from, 1, at - from - 1.5F, color);
            at += 3;
        }
        length = at - start;
        g.flush();
        g.disableScissor();
        if (length <= h - 8) return;
        float knob = Math.max(8, (h - 8) * (h - 8) / length);
        Draw.rect(g, x + w - 4, y + 4 + (h - 8 - knob) * scroll / (length - h + 8), 1, knob, Draw.DIM);
    }

    private static boolean visible(float at, float y, float h) {
        return at > y - 60 && at < y + h;
    }
}
