package com.catastrophic.item;

import com.catastrophic.Catastrophic;
import com.catastrophic.compat.Curio;
import com.mojang.datafixers.util.Pair;
import java.lang.reflect.Method;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The place on the wrist for the vital monitor: one more slot in the inventory, above the off hand, that belongs to the player. */
@Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID)
public final class MonitorSlot extends Slot {
    /** Above the off hand, which sits at 77, 62. */
    public static final int X = 77;
    public static final int Y = 44;
    private static final ResourceLocation EMPTY = new ResourceLocation(Catastrophic.MOD_ID, "item/empty_monitor");

    private MonitorSlot(SimpleContainer wrist) {
        super(wrist, 0, X, Y);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return stack.is(ModItems.VITAL_MONITOR.get());
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
        return Pair.of(InventoryMenu.BLOCK_ATLAS, EMPTY);
    }

    /** What the player wears. A player being removed wears nothing. */
    public static SimpleContainer wrist(Player player) {
        return player.getCapability(Wrist.TYPE).orElseGet(() -> new SimpleContainer(1));
    }

    public static boolean equipped(Player player) {
        return onWrist(player) || Curio.wearsMonitor(player);
    }

    /** In this slot, not in one of another mod. */
    public static boolean onWrist(Player player) {
        return !wrist(player).getItem(0).isEmpty();
    }

    private static final class Wrist implements ICapabilitySerializable<CompoundTag> {
        static final Capability<SimpleContainer> TYPE = CapabilityManager.get(new CapabilityToken<>() {});
        private final SimpleContainer container = new SimpleContainer(1);
        private final LazyOptional<SimpleContainer> holder = LazyOptional.of(() -> container);

        @Override
        public <T> LazyOptional<T> getCapability(Capability<T> capability, Direction side) {
            return TYPE.orEmpty(capability, holder);
        }

        @Override
        public CompoundTag serializeNBT() {
            return container.getItem(0).save(new CompoundTag());
        }

        @Override
        public void deserializeNBT(CompoundTag tag) {
            container.setItem(0, ItemStack.of(tag));
        }
    }

    @SubscribeEvent
    static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (!(event.getObject() instanceof Player)) return;
        Wrist wrist = new Wrist();
        event.addCapability(new ResourceLocation(Catastrophic.MOD_ID, "wrist"), wrist);
        // No listener to invalidate it with the player: that is final, and Clone still has to read the old one.
    }

    /** Both sides do this before the first contents are sent, so slot numbers agree. */
    @SubscribeEvent
    static void join(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Player player) add(player);
    }

    public static void add(Player player) {
        for (Slot slot : player.inventoryMenu.slots) if (slot instanceof MonitorSlot) return;
        try {
            addSlot().invoke(player.inventoryMenu, new MonitorSlot(wrist(player)));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not add the monitor slot", e);
        }
    }

    /** Found by its shape, which is the same under development and release names. */
    private static Method addSlot() throws NoSuchMethodException {
        for (Method method : AbstractContainerMenu.class.getDeclaredMethods()) {
            if (method.getReturnType() == Slot.class && method.getParameterCount() == 1 && method.getParameterTypes()[0] == Slot.class) {
                method.setAccessible(true);
                return method;
            }
        }
        throw new NoSuchMethodException("AbstractContainerMenu.addSlot");
    }

    @SubscribeEvent
    static void drop(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        ItemStack worn = wrist(player).removeItemNoUpdate(0);
        if (!worn.isEmpty()) event.getDrops().add(new ItemEntity(player.level(), player.getX(), player.getEyeY() - 0.3, player.getZ(), worn));
    }

    /** What did not drop stays on. */
    @SubscribeEvent
    static void copy(PlayerEvent.Clone event) {
        event.getOriginal().reviveCaps();
        wrist(event.getEntity()).setItem(0, wrist(event.getOriginal()).getItem(0).copy());
        event.getOriginal().invalidateCaps();
    }
}
