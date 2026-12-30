package com.catastrophic.client;

import com.catastrophic.Config;
import com.catastrophic.client.minigame.MinigameScreen;
import com.catastrophic.health.HealthState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** On a journey the legs go where they like, now and then: against walls, into water, over edges. Unlike in a lapse, nobody looks out for them. */
final class Straying {
    /** From here on the legs no longer ask. */
    private static final float DEEP = 0.5F;
    /** Ticks for which they still walk, and until they do again. */
    private static int left;
    private static int rest;
    private static float heading;

    private Straying() {}

    static void walk(LocalPlayer player, HealthState s, Input input) {
        float depth = s.tripDepth();
        if (depth < DEEP || !Config.STRAYING.get() || player.isPassenger() || player.isSleeping() || player.isSpectator() || player.getAbilities().flying
                || Minecraft.getInstance().screen instanceof MinigameScreen) {
            left = 0;
            rest = 120;
            return;
        }
        RandomSource random = player.getRandom();
        if (left <= 0) {
            if (--rest > 0) return;
            left = 60 + random.nextInt(100);
            rest = Math.round((120 + random.nextInt(440)) / depth);
            heading = random.nextFloat() * 360;
        }
        left--;
        if (player.tickCount % 20 == 0) heading += random.nextFloat() * 60 - 30;
        player.setYRot(Mth.approachDegrees(player.getYRot(), heading, 9));
        input.leftImpulse = 0;
        input.forwardImpulse = 0.85F;
        input.jumping = player.horizontalCollision || player.isInWater();
        input.shiftKeyDown = false; // Or it would hold on at the edge.
    }
}
