package com.catastrophic.health;

import com.catastrophic.Catastrophic;
import com.catastrophic.Config;
import com.catastrophic.compat.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** What the place around a player does to a body: warmth, wetness and the air there is to breathe. */
public final class Climate {
    /** Between these two a clothed body needs no help, in degrees Celsius. */
    private static final float COOL = 15, WARM = 30;
    private static final int SEA = 63;
    /** From here up the air gets thinner. */
    private static final int THIN = 140;
    private static final int FIRE_REACH = 3;
    /** For other mods and data packs: blocks that are always as hot as lava. */
    private static final TagKey<Block> HOT = BlockTags.create(new ResourceLocation(Catastrophic.MOD_ID, "heat_sources"));

    private Climate() {}

    /** The temperature of the air, in degrees Celsius. */
    public static float ambient(Player player) {
        Level level = player.level();
        BlockPos pos = player.blockPosition();
        var place = level.getBiome(pos);
        var biome = place.value();
        float base = biome.getBaseTemperature();
        float air = base <= 1 ? base * 25 - 3 : 22 + (base - 1) * 18;
        if (level.dimensionType().ultraWarm()) {
            air = 44;
        } else if (level.dimensionType().natural()) {
            air += Seasons.warmth(level, place);
            boolean open = level.canSeeSky(pos);
            float noon = Mth.cos(level.getTimeOfDay(1) * Mth.TWO_PI); // 1 at noon, -1 at midnight. Deserts have nothing that keeps the warmth.
            air += (noon - 1) * (biome.hasPrecipitation() ? 4 : 13) - Math.max(0, pos.getY() - 90) * 0.1F;
            if (open && level.isRaining()) air -= 3;
            if (!open && air > WARM) air = Math.max(WARM, air - 10); // Shade.
            if (!open && pos.getY() < SEA - 8) {
                float depth = 13 + Math.max(0, -pos.getY()) * 0.12F;
                air = Mth.lerp(Mth.clamp((SEA - 8 - pos.getY()) / 40F, 0, 1), air, depth);
            }
        }
        return air + fires(level, pos);
    }

    /** What burns nearby, in degrees. */
    private static float fires(Level level, BlockPos pos) {
        float total = 0;
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-FIRE_REACH, -1, -FIRE_REACH), pos.offset(FIRE_REACH, 2, FIRE_REACH))) {
            BlockState state = level.getBlockState(at);
            if (state.isAir()) continue;
            float heat = warmthOf(state);
            if (heat > 0) total += heat / (1 + (float) Math.sqrt(at.distSqr(pos)) * 0.5F);
        }
        return Math.min(total, 24);
    }

    /** What a block gives off right beside it, in degrees. Everything hot counts but torches: a tunnel full of them would be a sauna. */
    public static float warmthOf(BlockState state) {
        if (state.getBlock() instanceof TorchBlock) return 0;
        boolean lit = state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT);
        if (state.is(BlockTags.FIRE) || lit && state.is(BlockTags.CAMPFIRES)) return 14;
        if (lit && state.getBlock() instanceof AbstractFurnaceBlock) return 12; // Furnace, smoker, blast furnace, and those of other mods.
        if (state.getFluidState().is(FluidTags.LAVA) || state.is(Blocks.LAVA_CAULDRON) || state.is(HOT)) return 9;
        if (state.is(Blocks.BREWING_STAND)) return 5;
        if (state.is(Blocks.MAGMA_BLOCK)) return 4;
        if (state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN) || state.is(Blocks.JACK_O_LANTERN) || state.is(Blocks.REDSTONE_LAMP) && lit) return 2.5F;
        if (lit && state.getBlock() instanceof AbstractCandleBlock) return state.getLightEmission() / 3F; // One degree for every flame.
        return lit && state.getLightEmission() >= 13 ? 9 : 0; // Whatever else burns so brightly.
    }

    /**
     * How the surroundings push a body, in degrees Celsius per minute. Below 0.7 either way it holds its own, a little
     * warmer or cooler than it would like to be: also a mild day and a cool night can be read off a thermometer.
     */
    static float heat(Player player, float exertion, float air) {
        boolean fireproof = player.hasEffect(MobEffects.FIRE_RESISTANCE);
        if (player.isInLava() && !fireproof) return 25;
        if (player.isOnFire() && !fireproof) return 6;
        if (player.isInPowderSnow) return player.canFreeze() ? -7 : -1.5F;

        float kept = 0, heavy = 0; // Leather holds warmth, metal only gets hot.
        for (ItemStack worn : player.getArmorSlots()) {
            if (!(worn.getItem() instanceof ArmorItem armor)) continue;
            boolean leather = armor.getMaterial() == ArmorMaterials.LEATHER;
            kept += leather ? 0.19F : 0.1F;
            heavy += leather ? 0.06F : 0.12F;
        }
        if (player.isSleeping()) kept = Math.max(kept, 0.7F);
        boolean swims = player.isInWater();
        if (swims && air < COOL + 9) return (air - COOL - 9) * 0.08F * (1 - kept * 0.5F) + exertion * 0.4F;
        return push(fireproof || swims ? Math.min(air, WARM) : air, kept, heavy, exertion);
    }

    /** The further from comfortable, the faster: a cool night is a nuisance, a winter night wants a fire or clothes, a frozen peak at night is a matter of minutes. @param kept what clothes hold back, 0 to 1 */
    public static float push(float air, float kept, float heavy, float exertion) {
        float mild = (Mth.clamp(air, COOL, WARM) - (COOL + WARM) / 2) * 0.04F;
        float cold = Math.max(0, COOL - air), hot = Math.max(0, air - WARM);
        if (cold > 0) return Math.min(0, exertion * 0.5F - Math.min(3, cold * 0.035F + cold * cold * 0.001F) * (1 - kept)) + mild;
        return hot > 0 ? (hot * 0.05F + hot * hot * 0.002F) * (1 + heavy) + exertion * 0.3F + mild : mild;
    }

    /** How wet a body gets here, per minute. Negative where it dries. */
    static float moisture(Player player, float air) {
        if (player.isInWater()) return 1200;
        if (player.isInWaterOrRain()) return 45;
        return player.isInPowderSnow ? 20 : -14 - Math.max(0, air - 10) * 1.2F;
    }

    /** How much there is in a breath: 1 at the sea, about 0.55 at the top of the world. Deep caves, smoke and the void are not much better. */
    public static float air(Player player) {
        Level level = player.level();
        return Config.missing(share(player, level), Config.THIN_AIR);
    }

    private static float share(Player player, Level level) {
        if (level.dimensionType().ultraWarm()) return 0.86F;
        if (!level.dimensionType().natural()) return 0.82F;
        double y = player.getEyeY();
        if (y > THIN) return Math.max(0.5F, 1 - (float) (y - THIN) / 180 * 0.45F);
        if (y < 0 && !level.canSeeSky(player.blockPosition())) return Math.max(0.82F, 1 + (float) y / 64 * 0.16F);
        return 1;
    }
}
