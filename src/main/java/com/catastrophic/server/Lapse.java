package com.catastrophic.server;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.network.Network;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;

/** Lost time. The body goes on without its owner: it walks somewhere, and puts things where they do not belong. */
public final class Lapse {
    private Lapse() {}

    public static void happen(ServerPlayer player, HealthState state) {
        RandomSource random = player.getRandom();
        float loss = state.brain.memoryLoss();
        Network.effect(player, Network.Effect.LAPSE, BodyPart.HEAD);
        player.closeContainer();
        Inventory bag = player.getInventory();
        for (int i = 0; i < 1 + loss / 25; i++) {
            int a = random.nextInt(Inventory.INVENTORY_SIZE), b = random.nextInt(Inventory.INVENTORY_SIZE);
            ItemStack moved = bag.getItem(a);
            bag.setItem(a, bag.getItem(b));
            bag.setItem(b, moved);
        }
        bag.selected = random.nextInt(Inventory.getSelectionSize());
        player.connection.send(new ClientboundSetCarriedItemPacket(bag.selected));
    }

    /**
     * Where the legs go while nobody is at home: on, or around what is in the way. They are the player's own legs on the
     * player's own machine, so to a server it is somebody walking, and nobody is put anywhere.
     *
     * @return the direction in degrees, the nearest to the given one that is safe, or NaN if there is none
     */
    public static float heading(BlockGetter level, Vec3 at, float yaw) {
        for (int i = 0; i < 8; i++) {
            float turned = yaw + (i + 1) / 2 * (i % 2 == 0 ? -45 : 45);
            if (safe(level, at, turned)) return turned;
        }
        return Float.NaN;
    }

    /** Whether there is ground a step ahead, for the whole width of a body. */
    private static boolean safe(BlockGetter level, Vec3 at, float yaw) {
        for (int side = -1; side <= 1; side++) {
            Vec3 ahead = at.add(Vec3.directionFromRotation(0, yaw + side * 35).scale(1.1));
            if (floor(level, BlockPos.containing(ahead.x, at.y + 0.01, ahead.z)) == null) return false;
        }
        return true;
    }

    /** The ground at this place, no more than one block up or two down, with nothing deadly on it or beside it. */
    @Nullable
    public static BlockPos floor(BlockGetter level, BlockPos near) {
        for (int y = 1; y >= -2; y--) {
            BlockPos at = near.above(y);
            BlockPathTypes type = WalkNodeEvaluator.getBlockPathTypeStatic(level, at.mutable());
            var head = level.getBlockState(at.above());
            if (type == BlockPathTypes.WALKABLE && head.getFluidState().isEmpty() && head.getCollisionShape(level, at.above()).isEmpty()) return at;
            // Only air can be fallen through, not lava or fire.
            if (y <= 0 && type != BlockPathTypes.OPEN) return null;
        }
        return null;
    }
}
