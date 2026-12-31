package com.catastrophic.world;

import com.catastrophic.Catastrophic;
import com.catastrophic.health.Treatment;
import com.catastrophic.item.ModItems;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.BlockStateConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** What grows in the wild. Where, how often and what it gives is in WILD in tools/gen_assets.py. */
public final class ModPlants {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Catastrophic.MOD_ID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, Catastrophic.MOD_ID);

    /** Those that can be sown, by the name of their item. */
    public static final Map<String, RegistryObject<Block>> HERBS = new HashMap<>();

    static {
        ground("wild_psilocybe", 9, ModItems.BY_TREATMENT.get(Treatment.PSILOCYBIN), SoundType.FUNGUS, BlockTags.DIRT);
        ground("wild_peyote", 6, ModItems.BY_TREATMENT.get(Treatment.MESCALINE), SoundType.WOOL, BlockTags.SAND, BlockTags.TERRACOTTA);
        ground("wild_salvia", 14, ModItems.BY_TREATMENT.get(Treatment.SALVINORIN), SoundType.GRASS, BlockTags.DIRT);
        ground("wild_iboga", 14, ModItems.BY_TREATMENT.get(Treatment.IBOGAINE), SoundType.AZALEA, BlockTags.DIRT);
        ground("wild_chacruna", 14, ModItems.PARTS.get("chacruna_leaves"), SoundType.AZALEA, BlockTags.DIRT);
        BLOCKS.register("wild_caapi", () -> new TreePlant(look(SoundType.VINE), ModItems.PARTS.get("caapi_vine"), BlockTags.JUNGLE_LOGS));
        BLOCKS.register("wild_yopo", () -> new TreePlant(look(SoundType.CAVE_VINES), ModItems.BY_TREATMENT.get(Treatment.YOPO), BlockTags.ACACIA_LOGS));
        ModItems.HERBS.forEach((name, herb) -> HERBS.put(name, BLOCKS.register(name, () -> new HerbPlant(look(SoundType.CROP).randomTicks(), switch (name) {
            case "thyme" -> 9;
            case "calendula", "chamomile" -> 11;
            default -> 15;
        }, herb))));
        FEATURES.register("on_trees", () -> new TreeFeature(BlockStateConfiguration.CODEC));
    }

    private ModPlants() {}

    @SafeVarargs
    private static void ground(String name, int high, RegistryObject<Item> gives, SoundType sound, TagKey<Block>... soils) {
        BLOCKS.register(name, () -> new GroundPlant(look(sound).offsetType(BlockBehaviour.OffsetType.XZ), high, (Supplier<Item>) gives, soils));
    }

    private static BlockBehaviour.Properties look(SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(sound).pushReaction(PushReaction.DESTROY);
    }
}
