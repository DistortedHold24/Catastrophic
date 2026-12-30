package com.catastrophic.client;

import com.catastrophic.Catastrophic;
import com.catastrophic.item.ModItems;
import com.catastrophic.item.MonitorSlot;
import com.catastrophic.network.Network;
import java.lang.reflect.Constructor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ContainerScreenEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Shows the monitor slot in the survival and the creative inventory. */
@Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID, value = Dist.CLIENT)
final class WristScreens {
    private static final ResourceLocation SURVIVAL = new ResourceLocation("textures/gui/container/inventory.png");
    private static final ResourceLocation CREATIVE = new ResourceLocation("textures/gui/container/creative_inventory/tab_inventory.png");
    /** Left of the off hand, the only free place on that page. */
    private static final int CREATIVE_X = 17;
    private static final int CREATIVE_Y = 20;
    private static boolean sentWorn;

    private WristScreens() {}

    /** The frame is cut out of the off hand's, so that it fits every resource pack. */
    @SubscribeEvent
    static void frame(ContainerScreenEvent.Render.Background event) {
        AbstractContainerScreen<?> screen = event.getContainerScreen();
        int x = screen.getGuiLeft();
        int y = screen.getGuiTop();
        if (screen instanceof InventoryScreen) event.getGuiGraphics().blit(SURVIVAL, x + MonitorSlot.X - 1, y + MonitorSlot.Y - 1, 76, 61, 18, 18);
        else if (screen instanceof CreativeModeInventoryScreen creative && creative.isInventoryOpen()) {
            event.getGuiGraphics().blit(CREATIVE, x + CREATIVE_X - 1, y + CREATIVE_Y - 1, 34, 19, 18, 18);
        }
    }

    /** The creative screen lays out slots it does not know on top of the hotbar. This one moves to its own place. */
    @SubscribeEvent
    static void arrange(ScreenEvent.Render.Pre event) {
        if (!(event.getScreen() instanceof CreativeModeInventoryScreen screen) || !screen.isInventoryOpen()) return;
        LocalPlayer player = Minecraft.getInstance().player;
        var slots = screen.getMenu().slots;
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            if (slot.container != MonitorSlot.wrist(player) || slot.x == CREATIVE_X) continue;
            Slot real = player.inventoryMenu.slots.stream().filter(MonitorSlot.class::isInstance).findFirst().orElseThrow();
            try {
                Constructor<?> wrapper = slot.getClass().getDeclaredConstructor(Slot.class, int.class, int.class, int.class);
                wrapper.setAccessible(true);
                slots.set(i, (Slot) wrapper.newInstance(real, slot.index, CREATIVE_X, CREATIVE_Y));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Could not place the monitor slot", e);
            }
        }
    }

    /** Shift-clicking a monitor puts it on, as it does with armour. */
    @SubscribeEvent
    static void quickEquip(ScreenEvent.MouseButtonPressed.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.getButton() != 0 || !(event.getScreen() instanceof InventoryScreen screen) || !net.minecraft.client.gui.screens.Screen.hasShiftDown()) return;
        Slot from = screen.getSlotUnderMouse();
        if (from == null || from instanceof MonitorSlot || !from.getItem().is(ModItems.VITAL_MONITOR.get()) || MonitorSlot.equipped(player)
                || !screen.getMenu().getCarried().isEmpty()) return;
        Slot wrist = player.inventoryMenu.slots.stream().filter(MonitorSlot.class::isInstance).findFirst().orElseThrow();
        for (Slot slot : new Slot[] {from, wrist}) {
            Minecraft.getInstance().gameMode.handleInventoryMouseClick(screen.getMenu().containerId, slot.index, 0, ClickType.PICKUP, player);
        }
        event.setCanceled(true);
    }

    /** Creative players own their inventory, and vanilla only tells the server about slots it knows. */
    static void tick(LocalPlayer player) {
        boolean worn = MonitorSlot.onWrist(player);
        if (player.isCreative() && worn != sentWorn) Network.sendWorn(worn);
        sentWorn = worn;
    }
}
