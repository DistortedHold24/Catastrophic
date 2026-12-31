package com.catastrophic.item;

import com.catastrophic.Catastrophic;
import com.catastrophic.Config;
import com.catastrophic.health.BodyPart;
import com.catastrophic.health.Hardship;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.LimbState;
import com.catastrophic.health.Treatment;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.common.Tags;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * What a medic makes do with when the right thing is not at hand. How good it is depends on the thing itself, how worn and how wet it is, and what else is
 * in the bag to hold it together. The work stays the same, only the result is worse, and dirtier.
 */
public final class Improvised {
    /** @param dirt what it leaves in the part it is used on */
    private record Rule(Treatment treatment, Predicate<ItemStack> fits, float quality, float dirt) {}

    /** Whatever other mods brew that burns in a wound. */
    private static final Pattern SPIRITS = Pattern.compile("(^|_)(whiske?y|vodka|rum|gin|brandy|tequila|moonshine|absinthe|cognac|bourbon)(_|$)");

    /** The first one that fits counts. */
    private static final List<Rule> RULES = List.of(
            rule(Treatment.SPLINT, 0.6F, 2, Items.BAMBOO, Items.SCAFFOLDING), rule(Treatment.SPLINT, 0.55F, 2, Tags.Items.RODS), rule(Treatment.SPLINT, 0.5F, 6, Items.BONE), rule(Treatment.SPLINT, 0.35F, 2, ItemTags.ARROWS),
            rule(Treatment.TOURNIQUET, 0.75F, 0, tag("belts")), rule(Treatment.TOURNIQUET, 0.65F, 0, Items.LEATHER_LEGGINGS, Items.LEATHER_CHESTPLATE), rule(Treatment.TOURNIQUET, 0.6F, 0, Items.LEAD),
            rule(Treatment.TOURNIQUET, 0.5F, 0, Tags.Items.LEATHER), rule(Treatment.TOURNIQUET, 0.38F, 4, Items.VINE), rule(Treatment.TOURNIQUET, 0.32F, 0, Tags.Items.STRING), rule(Treatment.TOURNIQUET, 0.3F, 4, Items.CHAIN),
            new Rule(Treatment.RIPPED_DRESSING, stack -> stack.is(ModItems.PARTS.get("gauze").get()), 0.55F, 0), rule(Treatment.RIPPED_DRESSING, 0.38F, 4, ItemTags.WOOL), rule(Treatment.RIPPED_DRESSING, 0.32F, 8, ItemTags.WOOL_CARPETS),
            rule(Treatment.RIPPED_DRESSING, 0.3F, 6, Items.COBWEB), rule(Treatment.RIPPED_DRESSING, 0.26F, 14, Items.MOSS_CARPET, Items.MOSS_BLOCK), rule(Treatment.RIPPED_DRESSING, 0.15F, 3, Items.PAPER),
            rule(Treatment.RIPPED_DRESSING, 0.12F, 20, ItemTags.LEAVES),
            new Rule(Treatment.ANTISEPTIC, stack -> stack.is(ModItems.PARTS.get("ethanol").get()), 0.85F, 0), new Rule(Treatment.ANTISEPTIC, Improvised::spirit, 0.65F, 0), rule(Treatment.ANTISEPTIC, 0.45F, 0, Items.HONEY_BOTTLE),
            new Rule(Treatment.SUTURE, stack -> stack.is(ModItems.PARTS.get("needle").get()), 0.6F, 10),
            rule(Treatment.FORCEPS, 0.5F, 14, Tags.Items.SHEARS), rule(Treatment.SURGICAL_SAW, 0.35F, 30, ItemTags.AXES),
            new Rule(Treatment.AIRWAY_TUBE, stack -> stack.is(ModItems.PARTS.get("rubber_tubing").get()), 0.7F, 0), rule(Treatment.AIRWAY_TUBE, 0.45F, 0, Items.BAMBOO, Items.SUGAR_CANE),
            rule(Treatment.ICE_PACK, 0.9F, 0, Items.BLUE_ICE), rule(Treatment.ICE_PACK, 0.8F, 0, Items.PACKED_ICE), rule(Treatment.ICE_PACK, 0.7F, 0, Items.ICE), rule(Treatment.ICE_PACK, 0.5F, 0, Items.SNOW_BLOCK),
            rule(Treatment.ICE_PACK, 0.35F, 0, Items.SNOWBALL),
            rule(Treatment.EMERGENCY_BLANKET, 0.55F, 0, ItemTags.WOOL), rule(Treatment.EMERGENCY_BLANKET, 0.45F, 0, ItemTags.WOOL_CARPETS), rule(Treatment.EMERGENCY_BLANKET, 0.35F, 0, Tags.Items.LEATHER),
            rule(Treatment.CAUTERY, 0.8F, 0, Items.BLAZE_ROD), rule(Treatment.CAUTERY, 0.65F, 0, Items.FIRE_CHARGE), rule(Treatment.CAUTERY, 0.5F, 6, Items.TORCH, Items.SOUL_TORCH), rule(Treatment.CAUTERY, 0.4F, 0, Items.FLINT_AND_STEEL));

    private Improvised() {}

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, new ResourceLocation(Catastrophic.MOD_ID, "improvised/" + name));
    }

    private static Rule rule(Treatment treatment, float quality, float dirt, TagKey<Item> things) {
        return new Rule(treatment, stack -> stack.is(things), quality, dirt);
    }

    private static Rule rule(Treatment treatment, float quality, float dirt, ItemLike... things) {
        return new Rule(treatment, Ingredient.of(things), quality, dirt);
    }

    private static final TagKey<Item> SPIRIT = tag("spirits");

    private static boolean spirit(ItemStack stack) {
        return stack.is(SPIRIT) || SPIRITS.matcher(ForgeRegistries.ITEMS.getKey(stack.getItem()).getPath()).find();
    }

    private static Rule rule(ItemStack stack, Treatment treatment) {
        for (Rule each : RULES) if (each.treatment == treatment && !stack.isEmpty() && each.fits.test(stack)) return each;
        return null;
    }

    /** What has to be there as well: what ties a splint, what twists a strap tight, what goes through the needle. */
    private static boolean helps(ItemStack stack, Treatment treatment) {
        return switch (treatment) {
            case SPLINT -> stack.is(Tags.Items.STRING) || stack.is(Tags.Items.LEATHER) || stack.is(Items.VINE) || stack.is(Items.LEAD) || stack.is(ModItems.PARTS.get("gauze").get());
            case TOURNIQUET -> stack.is(Tags.Items.RODS_WOODEN) || stack.is(ModItems.PARTS.get("buckle").get());
            case SUTURE -> stack.is(Tags.Items.STRING) || stack.is(ModItems.PARTS.get("silk_thread").get());
            default -> false;
        };
    }

    private static ItemStack helper(Player medic, Treatment treatment) {
        for (ItemStack each : medic.getInventory().items) if (!each.isEmpty() && helps(each, treatment)) return each;
        return ItemStack.EMPTY;
    }

    /** Whether this is something else than what the treatment is meant to be done with. */
    public static boolean standsIn(ItemStack stack, Treatment treatment) {
        return !stack.isEmpty() && !(stack.getItem() instanceof MedicalItem item && item.treatment == treatment);
    }

    /** How well it does here and now, 0 to 1 of the real thing. 0 if it cannot stand in for it. */
    public static float quality(Player medic, ItemStack stack, Treatment treatment) {
        Rule rule = rule(stack, treatment);
        if (rule == null || Config.of(Config.IMPROVISATION) <= 0) return 0;
        float quality = rule.quality * Config.of(Config.IMPROVISATION);
        if (stack.isDamageableItem()) quality *= 1 - 0.5F * stack.getDamageValue() / stack.getMaxDamage();
        boolean helped = !helper(medic, treatment).isEmpty(), wet = medic.isInWaterOrRain();
        quality *= switch (treatment) {
            case SPLINT -> helped ? 1 : 0.5F;
            case TOURNIQUET -> helped ? 1.3F : 0.85F;
            case SUTURE -> helped ? 1 : 0;
            case RIPPED_DRESSING, EMERGENCY_BLANKET -> wet ? 0.6F : 1;
            case CAUTERY -> wet ? 0 : 1; // Nothing stays hot.
            default -> 1;
        };
        return Mth.clamp(quality, 0, 0.95F);
    }

    public static float dirt(ItemStack stack, Treatment treatment) {
        Rule rule = rule(stack, treatment);
        return rule == null ? 0 : rule.dirt;
    }

    /** The best there is in the bag. What is in the hand is meant. */
    public static ItemStack find(Player medic, Treatment treatment) {
        ItemStack best = medic.getInventory().getSelected();
        float most = quality(medic, best, treatment);
        if (most > 0) return best;
        best = ItemStack.EMPTY;
        for (ItemStack each : medic.getInventory().items) {
            float quality = quality(medic, each, treatment);
            if (quality <= most) continue;
            most = quality;
            best = each;
        }
        return best;
    }

    /** A tool wears, everything else is gone, and so is what held it together. */
    public static void spend(Player medic, ItemStack stack, Treatment treatment) {
        ItemStack helper = helper(medic, treatment);
        if (stack.isDamageableItem() && !(stack.getItem() instanceof ArmorItem)) {
            stack.hurtAndBreak(6, medic, user -> {});
        } else {
            ItemStack left = stack.getCraftingRemainingItem();
            stack.shrink(1);
            if (!left.isEmpty() && !medic.addItem(left)) medic.drop(left, false);
        }
        helper.shrink(1);
    }

    /** Whether anybody would think of it: a belt for a leg that bleeds, not for one that is well. */
    public static boolean sensible(HealthState s, BodyPart part, Treatment treatment) {
        LimbState limb = s.limb(part);
        return treatment.usable(s, part) && switch (treatment) {
            case TOURNIQUET -> limb.bleed > 0.05F || limb.artery > 0;
            case SPLINT -> limb.fracture > 0;
            case SURGICAL_SAW -> limb.necrosis > LimbState.NECROSIS_LIMIT || limb.infection > 60;
            case AIRWAY_TUBE -> s.airway > 30 || s.unconscious;
            case ICE_PACK -> limb.swelling > 5 || part == BodyPart.THORAX && s.temperature > 38;
            case EMERGENCY_BLANKET -> s.temperature < 36;
            default -> true;
        };
    }

    /** Crouching with something in the hand that this body could use: that is not meant to be thrown, drunk or lit. @return the part that needs it most, or null */
    @Nullable
    public static BodyPart meant(Player medic, Player patient, ItemStack stack) {
        if (!medic.isShiftKeyDown() || Hardship.off(medic.level())) return null;
        HealthState s = HealthCapability.get(patient);
        BodyPart worst = null;
        for (Treatment treatment : Treatment.ALL) {
            if (quality(medic, stack, treatment) <= 0) continue;
            for (BodyPart part : BodyPart.ALL) if (sensible(s, part, treatment) && (worst == null || s.bleedRate(part) > s.bleedRate(worst))) worst = part;
        }
        return worst;
    }
}
