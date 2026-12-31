package com.catastrophic.item;

import com.catastrophic.Catastrophic;
import com.catastrophic.health.Nutrient;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What is in a meal. The tags catastrophic:nutrition/... say what a food is rich in, how filling it is says how much of it there is. */
public final class Nutrition {
    private static final Map<Nutrient, TagKey<Item>> RICH = new EnumMap<>(Nutrient.class);

    static {
        for (Nutrient each : Nutrient.ALL) RICH.put(each, TagKey.create(Registries.ITEM, new ResourceLocation(Catastrophic.MOD_ID, "nutrition/" + each.name().toLowerCase(Locale.ROOT))));
    }

    private Nutrition() {}

    /** In percent of what a body can hold. Something from another mod that no tag knows is a meal with a little of everything, or meat. */
    // shortcut: cake is eaten as a block and feeds only hunger, as it does with thirst. Listen to the block if somebody lives on it.
    public static Map<Nutrient, Float> of(ItemStack stack) {
        Map<Nutrient, Float> found = new EnumMap<>(Nutrient.class);
        if (stack.isEmpty()) return found;
        if (stack.getItem() instanceof MedicalItem medicine) return medicine.treatment.feeds();
        FoodProperties food = stack.getItem().getFoodProperties(stack, null);
        float amount = 6 + 3 * (food == null ? 2 : Math.min(10, food.getNutrition()));
        for (Nutrient each : Nutrient.ALL) if (stack.is(RICH.get(each))) found.put(each, amount);
        if (!found.isEmpty() || food == null) return found;
        if (food.isMeat()) {
            found.put(Nutrient.PROTEIN, amount);
            found.put(Nutrient.IRON, amount * 0.6F);
        } else {
            for (Nutrient each : Nutrient.ALL) found.put(each, amount * 0.35F);
        }
        return found;
    }
}
