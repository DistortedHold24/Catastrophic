package com.catastrophic.server;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.Episode;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.LimbState;
import com.catastrophic.health.MedicalEvent;
import com.catastrophic.health.MedicalRecord;
import com.catastrophic.health.MedicalRecord.Kind;
import com.catastrophic.health.Minigame;
import com.catastrophic.health.Trauma;
import com.catastrophic.health.Treatment;
import com.catastrophic.network.Network;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;

/** Writes the medical record: what happened, to which part, by whose hand, and what the numbers were. */
public final class Records {
    private Records() {}

    private static void add(ServerPlayer patient, Kind kind, Component text, Component... details) {
        HealthCapability.get(patient).record.add(patient.level().getDayTime(), kind, text, details);
    }

    private static MutableComponent text(String key, Object... arguments) {
        return Component.translatable("record.catastrophic." + key, arguments);
    }

    /** Plain, without what a display name carries for the chat. */
    private static Object name(Entity entity) {
        Component name = entity.getName();
        return name.getContents() instanceof TranslatableContents ? name : name.getString();
    }

    private static Component by(ServerPlayer medic, ServerPlayer patient) {
        return medic == patient ? text("self") : text("medic", name(medic));
    }

    static void injury(ServerPlayer player, HealthState state, DamageSource source, Trauma.Kind kind, BodyPart part, float amount) {
        boolean aimed = kind == Trauma.Kind.BLUNT || kind == Trauma.Kind.SLASH || kind == Trauma.Kind.PIERCE || kind == Trauma.Kind.BURN;
        Component what = text("injury." + kind.name().toLowerCase(Locale.ROOT));
        Component weight = text("weight." + (amount < 3 ? "slight" : amount < 7 ? "moderate" : amount < 13 ? "severe" : "extreme"));
        Component by = source.getEntity() == null || source.getEntity() == player ? weight : text("by", weight, name(source.getEntity()));
        LimbState limb = state.limb(part);
        if (aimed) {
            add(player, Kind.INJURY, text("at", what, part.label()), by, text("wound", Integer.toString(Math.round(limb.skin)), Integer.toString(Math.round(limb.muscle)),
                    String.format(Locale.ROOT, "%.2f", state.bleedRate(part))), MedicalRecord.vitals(state));
        } else {
            add(player, Kind.INJURY, what, by, MedicalRecord.vitals(state));
        }
    }

    static void event(ServerPlayer player, HealthState state, MedicalEvent event) {
        // Head blows, slips of a medic and lost crises are written down where more is known about them.
        if (event == MedicalEvent.HEAD_STRUCK || event == MedicalEvent.COUGHED || event == MedicalEvent.NODDED_OFF || event == MedicalEvent.MALPRACTICE) return;
        add(player, Kind.EVENT, text("event." + event.name().toLowerCase(Locale.ROOT)), MedicalRecord.vitals(state));
    }

    static void crisis(ServerPlayer player, HealthState state, Episode episode, boolean well) {
        add(player, Kind.CRISIS, text("crisis." + episode.name().toLowerCase(Locale.ROOT)), text(well ? "crisis.won" : "crisis.lost"), MedicalRecord.vitals(state));
    }

    /** What was given or done, by whom, and how well. Work that did harm gets a line of its own. */
    public static void treatment(ServerPlayer medic, ServerPlayer patient, BodyPart part, Treatment treatment, float quality, float dose, Network.Work work) {
        HealthState state = HealthCapability.get(patient);
        if (treatment.examination()) return; // Written down with what it found.
        Component what = text("at", treatment.label(), part.label());
        Component by = by(medic, patient);
        Component amount = treatment.measured() ? text("dose", String.format(Locale.ROOT, "%.1f", dose))
                : treatment.dressing() ? text("cloth", Integer.toString(Math.round(dose * 100)), Integer.toString(Math.round(state.limb(part).dressing * 100))) : MedicalRecord.vitals(state);
        add(patient, Kind.TREATMENT, what, by, amount);
        if (treatment.minigame == Minigame.NONE || treatment.minigame.risk <= 0) return;
        int blunder = work == Network.Work.DONE ? Treatment.blunder(quality) : work == Network.Work.LEFT ? Treatment.blunder(Treatment.LEFT_HALFWAY) : 3;
        if (blunder == 0) return;
        add(patient, Kind.MALPRACTICE, text("malpractice." + blunder, what), text(work == Network.Work.DONE ? "work.poor" : work == Network.Work.LEFT ? "work.left" : "work.ruined"), by,
                MedicalRecord.vitals(state));
    }

    static void examination(ServerPlayer medic, ServerPlayer patient, List<Component> findings) {
        Component[] lines = new Component[findings.size() + 1];
        lines[0] = by(medic, patient);
        for (int i = 0; i < findings.size(); i++) lines[i + 1] = findings.get(i);
        add(patient, Kind.EXAMINATION, Treatment.EXAMINE.label(), lines);
    }
}
