package com.catastrophic.server;

import com.catastrophic.crisis.Crisis;
import com.catastrophic.health.Episode;
import com.catastrophic.health.Hardship;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.network.Network;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Plays every crisis along from the player's moves, and decides by itself how well it goes. Clients never send a result. */
public final class Crises {
    /** Ticks in one message. */
    public static final int BATCH = 10;
    /** Ticks a client may be ahead of the clock, because messages arrive in bursts. */
    private static final int HEAD_START = 40;
    /** Descriptions of the patient that a slow client may still go by. */
    private static final int KEPT = 12;

    private static final class Fight {
        ServerPlayer patient;
        int count = -1;
        Crisis crisis;
        float credit = HEAD_START;
        long last;
        Vec3 stood;
    }

    private static final Map<ServerPlayer, Fight> FIGHTS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Deque<Crisis.Vitals>> TOLD = new WeakHashMap<>();

    private Crises() {}

    /** Remembers what the clients are told about a patient. */
    public static void told(ServerPlayer patient) {
        Deque<Crisis.Vitals> told = TOLD.computeIfAbsent(patient, each -> new ArrayDeque<>());
        told.addLast(Crisis.Vitals.of(HealthCapability.get(patient)));
        if (told.size() > KEPT) told.removeFirst();
    }

    /** The unconscious can only answer for themselves. */
    public static void play(ServerPlayer helper, ServerPlayer patient, int count, boolean first, Crisis.Vitals seen, List<Crisis.Moves> moves, long millis) {
        boolean own = helper == patient;
        HealthState state = HealthCapability.get(patient);
        if (state.episode == null || state.crises != count || moves.size() != BATCH || !(own ? patient.isAlive() && !Hardship.off(patient.level()) : Network.able(helper, patient))) return;
        for (Crisis.Moves each : moves) if (!each.finite()) return;
        Fight fight = FIGHTS.computeIfAbsent(helper, each -> new Fight());
        if (first) {
            fight.patient = patient;
            fight.count = count;
            fight.crisis = Crisis.create(state.episode.response, helper, count, Crisis.Senses.NONE);
            fight.stood = helper.position();
        } else if (fight.patient != patient || fight.count != count) return;

        // Only what the clients were told counts. Whoever claims something else gets the latest.
        Deque<Crisis.Vitals> told = TOLD.get(patient);
        Crisis.Vitals vitals = told == null || told.isEmpty() ? Crisis.Vitals.of(state) : told.contains(seen) ? seen : told.getLast();
        float walked = helper.isPassenger() ? 0 : (float) helper.position().subtract(fight.stood).horizontalDistance() / BATCH;
        fight.stood = helper.position();
        float sum = 0;
        for (Crisis.Moves each : moves) {
            if (walked > 0.1F && each.speed() < walked) each = each.withSpeed(walked);
            if (each.eye() == null || each.eye().distanceToSqr(helper.getEyePosition()) > 100) each = each.from(helper.getEyePosition());
            sum += fight.crisis.tick(each, vitals);
        }
        // Moves that come faster than time passes are played, but do not count.
        fight.credit = Mth.clamp(fight.credit + (millis - fight.last) * 0.021F, 0, HEAD_START);
        fight.last = millis;
        if (fight.credit < BATCH) return;
        fight.credit -= BATCH;
        Episode.respond(state, sum / BATCH, own);
    }
}
