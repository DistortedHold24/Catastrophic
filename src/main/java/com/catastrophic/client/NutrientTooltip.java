package com.catastrophic.client;

import com.catastrophic.health.Nutrient;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/** What a food is made of, one to three pictures for each, below what AppleSkin says about hunger. */
record NutrientTooltip(Map<Nutrient, Float> in) implements TooltipComponent, ClientTooltipComponent {
    private static final ResourceLocation ICONS = Draw.texture("gui/nutrients");
    /** One picture stands for this much. */
    private static final float EACH = 13;
    private static final int STEP = 6, GAP = 5;

    private static int pictures(float amount) {
        return Mth.clamp(Math.round(amount / EACH), 1, 3);
    }

    @Override
    public int getHeight() {
        return 11;
    }

    @Override
    public int getWidth(Font font) {
        int width = -GAP;
        for (float amount : in.values()) width += pictures(amount) * STEP + 3 + GAP;
        return width;
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics g) {
        for (Map.Entry<Nutrient, Float> each : in.entrySet()) {
            for (int i = 0; i < pictures(each.getValue()); i++, x += STEP) g.blit(ICONS, x, y, each.getKey().ordinal() * 9, 0, 9, 9, Nutrient.ALL.length * 9, 9);
            x += 3 + GAP;
        }
    }
}
