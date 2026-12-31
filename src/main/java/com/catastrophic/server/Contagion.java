package com.catastrophic.server;

import com.catastrophic.Config;
import com.catastrophic.ModSounds;
import com.catastrophic.health.Episode;
import com.catastrophic.compat.Seasons;
import com.catastrophic.health.Hardship;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Illness;
import com.catastrophic.item.Hydration;
import com.catastrophic.item.MedicalItem;
import com.catastrophic.item.Nutrition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.Tags;

/** What comes into a body from outside: water, food, and whatever lives in them, in bites, in the air and in others. */
public final class Contagion {
    /** Ticks between two looks at the surroundings, and minutes in them. */
    static final int LOOK_TICKS = 200;
    private static final float LOOK_MINUTES = LOOK_TICKS / 1200F;
    private static final double REACH = 4;
    private static final double COUGH = 4;

    private Contagion() {}

    private static void perhaps(ServerPlayer player, HealthState state, Illness illness, float chance) {
        if (player.getRandom().nextFloat() < chance * state.course() * Config.of(Config.ILLNESS)) state.contract(illness);
    }

    /** Something has been eaten or drunk to the end. */
    static void swallow(ServerPlayer player, ItemStack stack) {
        HealthState state = HealthCapability.get(player);
        boolean drink = stack.getUseAnimation() == UseAnim.DRINK;
        if (!drink && !stack.isEdible() || stack.getItem() instanceof MedicalItem) return; // What a medicine does is up to its treatment.
        state.drink(Hydration.of(stack));
        Nutrition.of(stack).forEach(state::feed);
        Item item = stack.getItem();
        if (item == Items.CHICKEN) perhaps(player, state, Illness.SALMONELLA, 0.22F);
        else if (item == Items.ROTTEN_FLESH) perhaps(player, state, Illness.SALMONELLA, 0.15F);
        else if (item == Items.COD || item == Items.SALMON || item == Items.TROPICAL_FISH) perhaps(player, state, Illness.SALMONELLA, 0.04F);
        else if (item == Items.PORKCHOP) perhaps(player, state, Illness.TRICHINOSIS, 0.14F);
        else if (item == Items.BEEF || item == Items.MUTTON || item == Items.RABBIT) perhaps(player, state, Illness.TRICHINOSIS, 0.04F);
        if (!drink && state.episode == null && !state.busy && player.getRandom().nextFloat() < Config.of(Config.CHOKING)) state.begin(Episode.CHOKING);
    }

    /** Out of the hand, from whatever water lies there. The sea takes more than it gives. */
    public static void sip(ServerPlayer player) {
        if (Hardship.off(player.level()) || !player.isAlive() || player.isSpectator() || !player.getMainHandItem().isEmpty()) return;
        HealthState state = HealthCapability.get(player);
        HitResult hit = player.pick(REACH, 1, true);
        if (state.unconscious || state.hydration > 97 || !(hit instanceof BlockHitResult at) || !player.level().getFluidState(at.getBlockPos()).is(FluidTags.WATER)) return;
        Holder<Biome> biome = player.level().getBiome(at.getBlockPos());
        player.level().playSound(null, player.blockPosition(), ModSounds.SWALLOW.get(), SoundSource.PLAYERS, 0.6F, 0.95F + player.getRandom().nextFloat() * 0.1F);
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_BEACH)) {
            state.drink(-6);
            return;
        }
        state.drink(7);
        perhaps(player, state, Illness.CHOLERA, stale(biome) ? 0.05F : biome.is(BiomeTags.IS_RIVER) ? 0.008F : 0.018F);
    }

    private static boolean stale(Holder<Biome> biome) {
        return biome.is(Tags.Biomes.IS_SWAMP) || biome.is(BiomeTags.IS_JUNGLE);
    }

    /** Teeth that broke the skin. */
    static void bite(ServerPlayer player, HealthState state, Entity by) {
        EntityType<?> type = by.getType();
        float chance = type == EntityType.WOLF || type == EntityType.FOX ? 0.1F : type == EntityType.BAT ? 0.3F
                : type == EntityType.ZOMBIE || type == EntityType.HUSK || type == EntityType.DROWNED || type == EntityType.ZOMBIE_VILLAGER ? 0.012F : 0;
        if (chance > 0) perhaps(player, state, Illness.RABIES, chance);
    }

    /** What hangs in the air of this place. */
    static void look(ServerPlayer player, HealthState state) {
        BlockPos pos = player.blockPosition();
        Holder<Biome> biome = player.level().getBiome(pos);
        float season = Seasons.warmth(player.level(), biome); // Mosquitoes are gone in winter, and coughs are everywhere.
        if (stale(biome) && season > -6 && player.level().isNight() && player.level().canSeeSky(pos)) perhaps(player, state, Illness.MALARIA, 0.02F * LOOK_MINUTES);
        if (biome.is(Biomes.LUSH_CAVES) || biome.is(Biomes.MUSHROOM_FIELDS) || biome.is(Biomes.DEEP_DARK)) perhaps(player, state, Illness.ASPERGILLOSIS, 0.012F * LOOK_MINUTES);
        for (Player other : player.level().getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(COUGH), each -> each != player && each.isAlive())) {
            perhaps(player, state, Illness.INFLUENZA, 0.12F * (1 + Math.max(0, -season) / 10) * Illness.INFLUENZA.felt(HealthCapability.get(other)) * LOOK_MINUTES);
        }
    }
}
