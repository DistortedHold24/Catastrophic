package com.catastrophic.health;

import com.catastrophic.Catastrophic;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Keeps one {@link HealthState} on every player, on both sides. */
@Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID)
public final class HealthCapability implements ICapabilitySerializable<CompoundTag> {
    private static final Capability<HealthState> TYPE = CapabilityManager.get(new CapabilityToken<>() {});

    private final HealthState state = new HealthState();
    private final LazyOptional<HealthState> holder = LazyOptional.of(() -> state);

    private HealthCapability() {}

    /** The player's body. A player being removed no longer has one and gets a healthy stand-in. */
    public static HealthState get(Player player) {
        return player.getCapability(TYPE).orElseGet(HealthState::new);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, Direction side) {
        return TYPE.orEmpty(capability, holder);
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = state.save();
        tag.put("record", state.record.save());
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        state.load(tag);
        state.record.load(tag.getCompound("record"));
    }

    @SubscribeEvent
    static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (!(event.getObject() instanceof Player)) return;
        HealthCapability capability = new HealthCapability();
        event.addCapability(new ResourceLocation(Catastrophic.MOD_ID, "health"), capability);
        // No listener to invalidate it with the player: that is final, and Clone still has to read the old one.
    }

    /** Leaving the End makes a new player with the same body. Death makes a new body. */
    @SubscribeEvent
    static void copy(PlayerEvent.Clone event) {
        event.getOriginal().reviveCaps();
        HealthState old = get(event.getOriginal()), body = get(event.getEntity());
        body.lostHand = old.lostHand; // The game remembers the main hand of the old body.
        if (!event.isWasDeath()) {
            body.load(old.save());
            body.record.load(old.record.save());
        }
        event.getOriginal().invalidateCaps();
    }
}
