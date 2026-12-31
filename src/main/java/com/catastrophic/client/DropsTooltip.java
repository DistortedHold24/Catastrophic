package com.catastrophic.client;

import com.catastrophic.Catastrophic;
import com.catastrophic.Config;
import com.catastrophic.health.Hardship;
import com.catastrophic.item.Hydration;
import com.catastrophic.item.Nutrition;
import com.mojang.datafixers.util.Either;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The water in food and drink, as drops under its name, below what AppleSkin says about hunger. Dry food shows brown ones. */
record DropsTooltip(int halves) implements TooltipComponent, ClientTooltipComponent {
    private int drops() {
        return (Math.abs(halves) + 1) / 2;
    }

    @Override
    public int getHeight() {
        return 11;
    }

    @Override
    public int getWidth(Font font) {
        return drops() * 8 + 1;
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics g) {
        if (halves < 0) g.setColor(2.8F, 0.7F, 0.2F, 1); // More than all the red there is, because the drops are blue.
        for (int i = 0; i < drops(); i++) HudOverlay.drop(g, x + i * 8, y, Math.abs(halves) - i * 2);
        g.setColor(1, 1, 1, 1);
    }

    @Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    static final class Registration {
        @SubscribeEvent
        static void register(RegisterClientTooltipComponentFactoriesEvent event) {
            event.register(DropsTooltip.class, drops -> drops);
            event.register(NutrientTooltip.class, nutrients -> nutrients);
        }
    }

    @Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID, value = Dist.CLIENT)
    static final class Listener {
        @SubscribeEvent(priority = EventPriority.LOW)
        static void gather(RenderTooltipEvent.GatherComponents event) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || Hardship.off(minecraft.level)) return;
            var nutrients = Nutrition.of(event.getItemStack());
            if (!nutrients.isEmpty() && Config.NUTRITION.get() > 0) event.getTooltipElements().add(Either.right(new NutrientTooltip(nutrients)));
            float water = Hydration.of(event.getItemStack());
            if (water != 0 && Config.THIRST.get() > 0) event.getTooltipElements().add(Either.right(new DropsTooltip((int) Math.signum(water) * Mth.ceil(Math.abs(water) / 5))));
        }
    }
}
