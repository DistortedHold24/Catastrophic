package com.catastrophic.health;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

/** Everything that was done to one body in one life, oldest first. A new body starts an empty one. Only its owner gets to read it. */
public final class MedicalRecord {
    /** The oldest lines go first. */
    public static final int MOST = 240;
    /** The same thing again within this many ticks is one line with a count, or a fire would fill the book. */
    private static final int AGAIN = 400;

    public enum Kind { INJURY, EVENT, CONDITION, CRISIS, TREATMENT, MALPRACTICE, EXAMINATION }

    /** @param time ticks of the world's own days */
    public record Entry(long time, Kind kind, Component text, List<Component> details, int times) {
        public void write(FriendlyByteBuf buffer) {
            buffer.writeVarLong(time).writeEnum(kind).writeComponent(text).writeVarInt(times);
            buffer.writeCollection(details, FriendlyByteBuf::writeComponent);
        }

        public static Entry read(FriendlyByteBuf buffer) {
            long time = buffer.readVarLong();
            Kind kind = buffer.readEnum(Kind.class);
            Component text = buffer.readComponent();
            int times = buffer.readVarInt();
            return new Entry(time, kind, text, buffer.readList(FriendlyByteBuf::readComponent), times);
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    /** The worst severity of each condition since it began, so that each is written down once. */
    private byte[] known = new byte[Condition.ALL.length];
    /** Changes with every line. */
    private int version = 1;

    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    public int version() {
        return version;
    }

    public void add(long time, Kind kind, Component text, Component... details) {
        version++;
        List<Component> lines = List.of(details);
        for (int i = entries.size() - 1; i >= Math.max(0, entries.size() - 4); i--) {
            Entry old = entries.get(i);
            if (old.kind != kind || !old.text.equals(text) || time - old.time > AGAIN || kind == Kind.TREATMENT || kind == Kind.EXAMINATION) continue;
            entries.set(i, new Entry(time, kind, text, lines, old.times + 1));
            return;
        }
        entries.add(new Entry(time, kind, text, lines, 1));
        if (entries.size() > MOST) entries.remove(0);
    }

    /** Writes down what has become serious, and what has passed. */
    public void watch(HealthState s, long time) {
        for (Condition condition : Condition.ALL) {
            int now = condition.severity(s), before = known[condition.ordinal()];
            if (now >= 2 && now > before) {
                known[condition.ordinal()] = (byte) now;
                add(time, Kind.CONDITION, Component.translatable(now == 3 ? "record.catastrophic.critical" : "record.catastrophic.onset", condition.label(now)), vitals(s));
            } else if (now == 0 && before > 0) {
                known[condition.ordinal()] = 0;
                add(time, Kind.CONDITION, Component.translatable("record.catastrophic.passed", condition.label()));
            }
        }
    }

    /** The numbers of the moment, as they would stand on a chart. */
    public static Component vitals(HealthState s) {
        return Component.translatable("record.catastrophic.vitals", Integer.toString(Math.round(s.heartRate)), Math.round(s.systolic) + "/" + Math.round(s.diastolic()),
                Integer.toString(Math.round(s.oxygen)), Integer.toString(Math.round(s.respiration)), String.format(java.util.Locale.ROOT, "%.1f°C", s.temperature), String.format(java.util.Locale.ROOT, "%.1f", s.blood));
    }

    public CompoundTag save() {
        ListTag list = new ListTag();
        for (Entry entry : entries) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("time", entry.time);
            tag.putString("kind", entry.kind.name());
            tag.putString("text", Component.Serializer.toJson(entry.text));
            tag.putInt("times", entry.times);
            ListTag details = new ListTag();
            for (Component line : entry.details) details.add(StringTag.valueOf(Component.Serializer.toJson(line)));
            tag.put("details", details);
            list.add(tag);
        }
        CompoundTag tag = new CompoundTag();
        tag.put("entries", list);
        tag.putByteArray("known", known);
        return tag;
    }

    public void load(CompoundTag tag) {
        entries.clear();
        version++;
        for (Tag each : tag.getList("entries", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) each;
            Component text = Component.Serializer.fromJson(entry.getString("text"));
            Kind kind = null;
            for (Kind one : Kind.values()) if (one.name().equals(entry.getString("kind"))) kind = one;
            if (text == null || kind == null) continue;
            List<Component> details = new ArrayList<>();
            for (Tag line : entry.getList("details", Tag.TAG_STRING)) details.add(Component.Serializer.fromJson(line.getAsString()));
            entries.add(new Entry(entry.getLong("time"), kind, text, details, entry.getInt("times")));
        }
        byte[] saved = tag.getByteArray("known");
        known = java.util.Arrays.copyOf(saved, Condition.ALL.length);
    }
}
