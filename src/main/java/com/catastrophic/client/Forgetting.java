package com.catastrophic.client;

import com.catastrophic.Catastrophic;
import com.catastrophic.Config;
import com.catastrophic.ModSounds;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.server.Lapse;
import java.lang.reflect.Field;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ContainerScreenEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Memory loss, as far as the eyes go: things lose their names and then their faces, friends become strangers, and whole
 * parts of the interface slip the mind. What is forgotten stays so for two minutes, then it is something else.
 */
@Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID, value = Dist.CLIENT)
public final class Forgetting {
    /** Ticks since the last lapse began, which blackens the view. */
    private static int lapse = 1000;
    /** Ticks without anybody at home, and until the picture is whole again. */
    private static int dark = 26;
    private static final int RETURN = 54;
    private static float heading;

    private Forgetting() {}

    static void lapse() {
        lapse = 0;
        LocalPlayer player = Minecraft.getInstance().player;
        dark = 50 + Math.round(HealthCapability.get(player).brain.memoryLoss() * 0.6F);
        heading = player.getRandom().nextFloat() * 360;
        ClientEvents.playUi(ModSounds.AUTOPILOT.get(), 1, 0.8F);
        ClientEvents.playUi(ModSounds.MIND_BLANK.get(), 1, 0.9F);
        Memories.flash(24, 1);
    }

    static void tick() {
        if (++lapse == dark + RETURN - 20) ClientEvents.playUi(ModSounds.RECALL.get(), 0.7F, 0.4F);
    }

    /** @return whether something is gone from memory at the moment, the same answer for a while. From is the loss at which it can begin. */
    static boolean gone(int what, float from) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator()) return false;
        float loss = HealthCapability.get(player).brain.memoryLoss();
        int hash = (what * 0x9E3779B9 ^ player.tickCount / 2400 * 0x85EBCA6B);
        hash ^= hash >>> 15;
        return loss > from && Math.floorMod(hash * 0x2C1B3C6D, 100) < (loss - from) * 100 / (100 - from) * 1.15F;
    }

    /** The view is black from a lapse. */
    static boolean dark() {
        return lapse < dark;
    }

    /** The legs go on without anybody. They stop at edges, fire and walls, and a blow brings their owner back. */
    static void walk(LocalPlayer player, Input input) {
        if (!dark() || lapse < 4 || !Config.WANDERING.get() || player.isPassenger() || player.isSleeping() || player.getAbilities().flying || player.isInWater() || player.isInLava()) return;
        if (player.hurtTime > 0) lapse = dark;
        input.forwardImpulse = input.leftImpulse = 0;
        input.jumping = input.shiftKeyDown = false;
        if (!player.onGround() || Minecraft.getInstance().screen != null) return;
        if (player.tickCount % 15 == 0) heading += player.getRandom().nextFloat() * 50 - 25;
        float next = Lapse.heading(player.level(), player.position(), heading);
        if (Float.isNaN(next)) return;
        heading = next;
        player.setYRot(Mth.rotLerp(0.4F, player.getYRot(), heading));
        if (Math.abs(Mth.wrapDegrees(player.getYRot() - heading)) > 12) return; // Turns first.
        input.forwardImpulse = 0.75F;
        input.jumping = player.horizontalCollision;
    }

    private static boolean gone(ItemStack stack, float from) {
        return !stack.isEmpty() && gone(stack.getItem().hashCode(), from);
    }

    /** Things look familiar, but their names are gone. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void tooltip(ItemTooltipEvent event) {
        if (event.getEntity() == null || event.getToolTip().isEmpty() || !gone(event.getItemStack(), 3)) return;
        event.getToolTip().clear();
        event.getToolTip().add(Component.translatable("tooltip.catastrophic.forgotten").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** Pictures in the text, such as AppleSkin's, would give away what it is. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void pictures(RenderTooltipEvent.GatherComponents event) {
        if (gone(event.getItemStack(), 3)) event.getTooltipElements().removeIf(element -> element.right().isPresent());
    }

    /** The thing itself is gone, not only its name. */
    public static boolean faceless(ItemStack stack) {
        return gone(stack, 22);
    }

    @SubscribeEvent
    static void slots(ContainerScreenEvent.Render.Foreground event) {
        ItemStack carried = event.getContainerScreen().getMenu().getCarried();
        for (Slot slot : event.getContainerScreen().getMenu().slots) {
            ItemStack stack = faceless(carried) && spreadOver(event.getContainerScreen()).contains(slot) ? carried : slot.getItem();
            if (slot.isActive() && faceless(stack)) smudge(event.getGuiGraphics(), slot.x, slot.y, stack.getItem().hashCode());
        }
    }

    /** Taking it in hand does not bring it back. */
    @SubscribeEvent
    static void carried(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen) || !faceless(screen.getMenu().getCarried())) return;
        event.getGuiGraphics().pose().pushPose();
        event.getGuiGraphics().pose().translate(0, 0, 150); // Above the thing on the cursor and its number.
        smudge(event.getGuiGraphics(), event.getMouseX() - 8, event.getMouseY() - 8, screen.getMenu().getCarried().getItem().hashCode());
        event.getGuiGraphics().pose().popPose();
    }

    /** The slots a stack is being dragged across, which show it before they hold it. The only set in the screen. */
    private static Set<?> spreadOver(AbstractContainerScreen<?> screen) {
        try {
            for (Field field : AbstractContainerScreen.class.getDeclaredFields()) {
                if (field.getType() != Set.class) continue;
                field.setAccessible(true);
                return (Set<?>) field.get(screen);
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        return Set.of();
    }

    /** A blot where a picture should be. */
    private static void smudge(GuiGraphics g, int x, int y, int seed) {
        RandomSource random = RandomSource.create(seed);
        int turn = Minecraft.getInstance().player == null ? 0 : Minecraft.getInstance().player.tickCount / 7;
        g.pose().pushPose();
        g.pose().translate(0, 0, 350);
        Draw.Pixels p = Draw.pixels(g);
        for (int i = 0; i < 64; i++) {
            int shade = 40 + random.nextInt(70) + (Math.floorMod(i * 7 + turn * 5, 11) == 0 ? 30 : 0);
            p.add(x + i % 8 * 2, y + i / 8 * 2, 2, 2, 0xF4000000 | shade << 16 | shade << 8 | shade + 6);
        }
        p.end();
        g.pose().popPose();
    }

    /** Parts of the interface, one by one. Early, so that nobody else draws on a bar that is not there. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void before(RenderGuiOverlayEvent.Pre event) {
        var id = event.getOverlay().id();
        if (id.equals(VanillaGuiOverlay.ITEM_NAME.id()) && Minecraft.getInstance().player != null && gone(Minecraft.getInstance().player.getMainHandItem(), 3)
                || id.equals(VanillaGuiOverlay.FOOD_LEVEL.id()) && gone(101, 35) || id.equals(VanillaGuiOverlay.EXPERIENCE_BAR.id()) && gone(102, 30)
                || id.equals(VanillaGuiOverlay.ARMOR_LEVEL.id()) && gone(103, 35) || id.equals(VanillaGuiOverlay.AIR_LEVEL.id()) && gone(104, 50)
                || id.equals(VanillaGuiOverlay.CROSSHAIR.id()) && gone(105, 60)) event.setCanceled(true);
    }

    @SubscribeEvent
    static void after(RenderGuiOverlayEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id()) || minecraft.player == null || minecraft.options.hideGui) return;
        int x = event.getWindow().getGuiScaledWidth() / 2 - 88, y = event.getWindow().getGuiScaledHeight() - 19;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = minecraft.player.getInventory().getItem(i);
            if (faceless(stack)) smudge(event.getGuiGraphics(), x + i * 20, y, stack.getItem().hashCode());
        }
    }

    /** Whose face is that? */
    @SubscribeEvent
    static void name(RenderNameTagEvent event) {
        if (!(event.getEntity() instanceof Player other) || other == Minecraft.getInstance().player || !gone(other.getUUID().hashCode(), 12)) return;
        event.setContent(Component.translatable("tooltip.catastrophic.stranger").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        event.setResult(Event.Result.DEFAULT);
    }

    /** Time is missing: the light goes out, and when it comes back, somebody has walked on. */
    static void draw(GuiGraphics g, float partialTick, int width, int height) {
        float time = lapse + partialTick;
        if (time > dark + RETURN) return;
        float black = time < dark ? Mth.clamp(time / 3, 0, 1) : 1 - Mth.clamp((time - dark) / RETURN, 0, 1);
        Draw.rect(g, 0, 0, width, height, Draw.alpha(0x050507, black));
        // It returns in blocks, not all at once.
        if (time <= dark) return;
        RandomSource random = RandomSource.create(77);
        Draw.Pixels p = Draw.pixels(g);
        for (int y = 0; y < height; y += 12) for (int x = 0; x < width; x += 12) if (random.nextFloat() < black) p.add(x, y, 12, 12, 0xFF050507);
        p.end();
    }
}
