package com.catastrophic.server;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.Hardship;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.LimbState;
import com.catastrophic.health.Minigame;
import com.catastrophic.health.Steadiness;
import com.catastrophic.health.Trauma;
import com.catastrophic.health.Treatment;
import com.catastrophic.item.MedicalItem;
import com.catastrophic.network.Network;
import com.catastrophic.procedure.Procedure;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Minigames in progress, one per medic. The server starts each one, plays it along from the medic's hand movements, and
 * applies the treatment by itself when its own copy ends. Clients never send a score, and there is nothing they could
 * finish twice.
 */
public final class Sessions {
    public enum End { DONE, FAILED, ABANDONED, CANCELLED, REFUSED }

    /** Most input steps in one message, and how many a client may be ahead of the clock because messages arrive in bursts. */
    public static final int MOST_INPUTS = 60;
    private static final int HEAD_START = 180;
    private static final long LONGEST_MILLIS = 15 * 60 * 1000;
    private static final int VITALS_TICKS = 20;
    /** Older descriptions of the patient than this many are gone. */
    private static final int VITALS_KEPT = 4;

    private static final Map<ServerPlayer, Session> ACTIVE = new WeakHashMap<>();
    private static int lastId;

    private static final class Session {
        final int id = ++lastId;
        final ServerPlayer patient;
        final Procedure procedure;
        final long opened;
        /** What the client has been told about the patient, by number. It says with each input which one it used. */
        final TreeMap<Integer, HealthState> vitals = new TreeMap<>();
        long steps;

        Session(ServerPlayer patient, Procedure procedure, long opened) {
            this.patient = patient;
            this.procedure = procedure;
            this.opened = opened;
        }
    }

    private Sessions() {}

    private static HealthState copy(HealthState state) {
        HealthState copy = new HealthState();
        copy.load(state.save());
        return copy;
    }

    /** Whether this medic could carry out this treatment here and now. */
    private static boolean possible(ServerPlayer medic, ServerPlayer patient, BodyPart part, Treatment treatment) {
        // Examining somebody takes longer than some of their numbers stay bad, so only the start asks for a reason.
        return Network.able(medic, patient) && (active(medic) && treatment.examination() || treatment.usable(HealthCapability.get(patient), part)) && Network.has(medic, treatment);
    }

    /** Starts a minigame, and ends one the medic may have left open. Returns its number, or 0 if the medic may not. */
    public static int open(ServerPlayer medic, ServerPlayer patient, BodyPart part, Treatment treatment, long millis) {
        leave(medic);
        if (treatment.minigame == Minigame.NONE || !possible(medic, patient, part, treatment)) {
            Network.sendEnd(medic, 0, End.REFUSED, null, List.of());
            return 0;
        }
        long seed = medic.getRandom().nextLong();
        float ease = Hardship.margin(patient.level()) * Steadiness.of(HealthCapability.get(medic), medic.getMainArm() == HumanoidArm.RIGHT, medic == patient, part);
        HealthState now = copy(HealthCapability.get(patient));
        Procedure procedure = Procedure.create(treatment, part, seed, now, ease);
        if (treatment.measured()) procedure.supply = MedicalItem.millilitres(Network.find(medic.getInventory(), treatment));
        Session session = new Session(patient, procedure, millis);
        session.vitals.put(0, now);
        ACTIVE.put(medic, session);
        Network.sendOpened(medic, session.id, patient, part, treatment, seed, ease, procedure.supply, now);
        return session.id;
    }

    /** Plays the medic's movements. Whatever does not belong to a running session is ignored. */
    public static void input(ServerPlayer medic, int id, int vitals, List<Procedure.Input> inputs, long millis) {
        Session session = ACTIVE.get(medic);
        if (session == null || session.id != id) return;
        session.steps += inputs.size();
        if (inputs.size() > MOST_INPUTS || session.steps > (millis - session.opened) * 63 / 1000 + HEAD_START) {
            end(medic, session, End.CANCELLED);
            return;
        }
        if (!possible(medic, session.patient, session.procedure.part, session.procedure.treatment)) {
            end(medic, session, End.CANCELLED);
            return;
        }
        // A client may lag a little behind, but not go back or stay with a healthier patient.
        session.vitals.headMap(vitals).clear();
        if (session.vitals.isEmpty()) {
            end(medic, session, End.CANCELLED);
            return;
        }
        session.procedure.patient = session.vitals.firstEntry().getValue();
        for (Procedure.Input input : inputs) session.procedure.step(input);
        session.procedure.events.clear();
        if (session.procedure.done()) end(medic, session, session.procedure.failed() ? End.FAILED : End.DONE);
    }

    /** The medic walks away, by choice or by leaving the game. */
    public static void leave(ServerPlayer medic) {
        Session session = ACTIVE.get(medic);
        if (session != null) end(medic, session, End.ABANDONED);
    }

    public static void leave(ServerPlayer medic, int id) {
        Session session = ACTIVE.get(medic);
        if (session != null && session.id == id) end(medic, session, End.ABANDONED);
    }

    public static boolean active(ServerPlayer medic) {
        return ACTIVE.containsKey(medic);
    }

    /** Every tick of a medic: ends what cannot go on, and keeps the client's picture of the patient fresh. */
    static void tick(ServerPlayer medic) {
        Session session = ACTIVE.get(medic);
        if (session == null) return;
        if (Util.getMillis() - session.opened > LONGEST_MILLIS || !possible(medic, session.patient, session.procedure.part, session.procedure.treatment)) {
            end(medic, session, End.CANCELLED);
        } else if (medic.tickCount % VITALS_TICKS == 0) {
            if (session.procedure.carries()) HealthCapability.get(session.patient).carry();
            HealthState now = copy(HealthCapability.get(session.patient));
            int number = session.vitals.lastKey() + 1;
            session.vitals.put(number, now);
            while (session.vitals.size() > VITALS_KEPT) session.vitals.pollFirstEntry();
            Network.sendVitals(medic, session.id, number, now);
        }
    }

    private static void end(ServerPlayer medic, Session session, End end) {
        ACTIVE.remove(medic); // First of all, so that nothing below can end it again.
        Procedure procedure = session.procedure;
        ServerPlayer patient = session.patient;
        HealthState state = HealthCapability.get(patient);
        List<Component> lines = List.of();
        if (procedure.hitMedic() && medic.isAlive()) {
            Trauma.hit(HealthCapability.get(medic), Trauma.Kind.ELECTRIC, BodyPart.THORAX, 5, false, medic.getRandom());
            ServerEvents.report(medic, HealthCapability.get(medic));
        }
        if (end == End.DONE) {
            if (Network.treat(medic, patient, procedure.part, procedure.treatment, procedure.quality(), procedure.dose(), Network.Work.DONE)) {
                lines = found(procedure, state, medic == patient);
                if (procedure.treatment.examination()) Records.examination(medic, patient, lines);
            } else {
                end = End.CANCELLED;
            }
        } else if (end == End.FAILED || procedure.committed()) {
            // Out of reach or knocked out, the medic cannot pay with the item, but the patient is still cut open.
            if (!Network.treat(medic, patient, procedure.part, procedure.treatment, 0, 0, end == End.FAILED ? Network.Work.RUINED : Network.Work.LEFT) && patient.isAlive()
                    && !Hardship.off(patient.level())) {
                procedure.treatment.abandon(state, procedure.part, end == End.FAILED, medic.getRandom());
                ServerEvents.report(patient, state);
            }
        }
        Network.sendEnd(medic, session.id, end, procedure, lines);
    }

    /** What only a look inside can tell. Everything else the medic sees on the patient. */
    private static List<Component> found(Procedure procedure, HealthState state, boolean self) {
        LimbState limb = state.limb(procedure.part);
        return switch (procedure.treatment.minigame) {
            case EXAMINE, DIAGNOSE -> procedure.findings(self);
            case CULTURE -> List.of(limb.cultured ? Component.translatable("found.catastrophic.culture", limb.strain.shape()) : Component.translatable("found.catastrophic.nothing"));
            default -> List.of();
        };
    }

    /** For tests: the server's own copy of what a medic is doing. */
    @Nullable
    public static Procedure procedure(ServerPlayer medic) {
        Session session = ACTIVE.get(medic);
        return session == null ? null : session.procedure;
    }
}
