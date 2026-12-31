package com.catastrophic.item;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.Dosage;
import com.catastrophic.health.Hardship;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.Treatment;
import com.catastrophic.network.Network;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** An item that carries one treatment. What goes into the mouth is taken at once. Anything else opens the health panel, which the client does on its own. */
public class MedicalItem extends ToolItem {
    /** Millilitres in a full vial. */
    private static final float VIAL = 20;
    /** Durability of a vial: ten marks to the millilitre. */
    static final int VIAL_MARKS = (int) (VIAL * 10);
    /** How often the best dressing there is can be used. */
    public static final int MOST_DRESSINGS = 8;
    private static final String QUALITY = "Quality";

    public final Treatment treatment;

    public MedicalItem(Treatment treatment, Properties properties) {
        super(properties);
        this.treatment = treatment;
    }

    // --- Eaten, drunk or breathed in, straight from the hand ---

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!treatment.byMouth() || Hardship.off(level) || !treatment.usable(HealthCapability.get(player), BodyPart.HEAD)) return super.use(level, player, hand);
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return !treatment.byMouth() ? 0 : getUseAnimation(stack) == UseAnim.TOOT_HORN ? 20 : 32;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        if (!treatment.byMouth()) return UseAnim.NONE;
        return switch (treatment) {
            case REHYDRATION_SALTS, AYAHUASCA, CHAMOMILE_TEA, MEADOWSWEET_TEA, THYME_SYRUP -> UseAnim.DRINK;
            case SALBUTAMOL, NITROUS_OXIDE, DIMETHYLTRYPTAMINE -> UseAnim.TOOT_HORN;
            default -> UseAnim.EAT;
        };
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof ServerPlayer player) Network.treat(player, player, BodyPart.HEAD, treatment, 1, 1, Network.Work.DONE);
        return stack;
    }

    /** How much is left in a vial. */
    public static float millilitres(ItemStack stack) {
        return stack.isEmpty() ? 0 : usesLeft(stack) / 10F;
    }

    public static int usesLeft(ItemStack stack) {
        return stack.isDamageableItem() ? stack.getMaxDamage() - stack.getDamageValue() : stack.getCount();
    }

    // --- Dressings: no two are alike, and good cloth lasts longer ---

    private static boolean graded(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains(QUALITY);
    }

    /** How good the cloth of a dressing is, 0 to 1. One that nobody has held yet counts as an average one. */
    public static float quality(ItemStack stack) {
        if (!(stack.getItem() instanceof MedicalItem item) || !item.treatment.dressing()) return 1;
        return (graded(stack) ? Math.max(1, Math.min(100, stack.getTag().getInt(QUALITY))) : (item.treatment.leastQuality + item.treatment.mostQuality) / 2) / 100F;
    }

    public static ItemStack grade(ItemStack stack, int percent) {
        stack.getOrCreateTag().putInt(QUALITY, percent);
        return stack;
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return treatment.dressing() ? 1 + Math.round((MOST_DRESSINGS - 1) * quality(stack)) : super.getMaxDamage(stack);
    }

    /** Whatever a dressing comes from, a table, a chest or a machine, it gets its quality the moment someone holds it. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (level.isClientSide || !treatment.dressing() || graded(stack)) return;
        grade(stack, level.random.nextIntBetweenInclusive(treatment.leastQuality, treatment.mostQuality));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, level, lines, flag);
        Dosage dosage = Dosage.of(treatment);
        if (dosage != null) lines.add(dosage.text().copy().withStyle(ChatFormatting.GREEN));
        if (treatment.measured()) {
            lines.add(Component.translatable("item.catastrophic.ml", String.format(Locale.ROOT, "%.1f", millilitres(stack)), String.format(Locale.ROOT, "%.0f", VIAL)).withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("item.catastrophic.needs_syringe").withStyle(ChatFormatting.DARK_GRAY));
        } else if (treatment.dressing() && graded(stack)) {
            float quality = quality(stack);
            lines.add(Component.translatable("item.catastrophic.quality", Math.round(quality * 100))
                    .withStyle(quality >= 0.75F ? ChatFormatting.GREEN : quality >= 0.45F ? ChatFormatting.YELLOW : ChatFormatting.RED));
            lines.add(Component.translatable("item.catastrophic.uses", usesLeft(stack), stack.getMaxDamage()).withStyle(ChatFormatting.AQUA));
        } else if (stack.isDamageableItem() && !treatment.dressing()) {
            lines.add(Component.translatable("item.catastrophic.uses", usesLeft(stack), stack.getMaxDamage()).withStyle(ChatFormatting.AQUA));
        }
    }
}
