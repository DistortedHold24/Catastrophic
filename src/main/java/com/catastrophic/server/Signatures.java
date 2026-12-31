package com.catastrophic.server;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;

/** What one kind of creature does to a body besides the wound. Nothing has one yet: this is where those of v1.5 go, and those of other mods. */
public final class Signatures {
    @FunctionalInterface
    public interface Signature {
        /** Called after the wound itself. @param amount the damage, as the game counts it */
        void leave(HealthState body, BodyPart part, float amount, RandomSource random);
    }

    private static final Map<EntityType<?>, Signature> ALL = new HashMap<>();

    private Signatures() {}

    /** Null takes it away again. Call it while the mods load, or from the server thread. */
    public static void set(EntityType<?> creature, Signature signature) {
        if (signature == null) ALL.remove(creature);
        else ALL.put(creature, signature);
    }

    static void leave(DamageSource source, HealthState body, BodyPart part, float amount, RandomSource random) {
        Signature signature = source.getEntity() == null ? null : ALL.get(source.getEntity().getType());
        if (signature != null) signature.leave(body, part, amount, random);
    }
}
