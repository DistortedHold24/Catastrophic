package com.catastrophic.server;

import com.catastrophic.Catastrophic;
import com.catastrophic.network.Network;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerXpEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What a player has understood of the medical manual: all experience ever gained. Spending it or dying takes nothing away. */
@Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID)
public final class Manual {
    private static final String KEY = "CatastrophicManual";

    private Manual() {}

    /** The part of a player's data that Forge carries over a death. */
    private static CompoundTag data(Player player) {
        CompoundTag all = player.getPersistentData();
        if (!all.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) all.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return all.getCompound(Player.PERSISTED_NBT_TAG);
    }

    /** Whoever comes with experience from before the manual gets it counted once. */
    public static int experience(ServerPlayer player) {
        CompoundTag data = data(player);
        if (!data.contains(KEY)) data.putInt(KEY, held(player.experienceLevel) + Math.round(player.experienceProgress * player.getXpNeededForNextLevel()));
        return data.getInt(KEY);
    }

    public static void reset(ServerPlayer player) {
        data(player).putInt(KEY, 0);
    }

    public static void open(ServerPlayer player) {
        Network.openManual(player, experience(player));
    }

    /** Points in this many full levels, as the game counts them. */
    static int held(int level) {
        return level <= 16 ? level * level + 6 * level : level <= 31 ? Mth.floor(2.5F * level * level - 40.5F * level + 360) : Mth.floor(4.5F * level * level - 162.5F * level + 2220);
    }

    @SubscribeEvent
    static void learn(PlayerXpEvent.XpChange event) {
        // shortcut: levels given by a command are no points and do not count, use "/xp add <player> <amount> points".
        if (event.getAmount() > 0 && event.getEntity() instanceof ServerPlayer player) data(player).putInt(KEY, (int) Math.min(1_000_000, (long) experience(player) + event.getAmount()));
    }
}
