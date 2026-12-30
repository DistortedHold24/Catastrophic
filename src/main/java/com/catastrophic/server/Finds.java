package com.catastrophic.server;

import com.catastrophic.Catastrophic;
import com.catastrophic.item.ModItems;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The medical manual cannot be made. Somebody left it in a village, an outpost or a mansion, or did not. */
@Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID)
public final class Finds {
    private Finds() {}

    /** @return the chance that a chest of this kind holds the manual */
    public static float manual(String table) {
        if (table.startsWith("chests/village/")) return 0.08F; // A village has several chests, but not each of its houses has one.
        return switch (table) {
            case "chests/pillager_outpost" -> 0.35F;
            case "chests/woodland_mansion" -> 0.2F;
            default -> 0;
        };
    }

    @SubscribeEvent
    static void load(LootTableLoadEvent event) {
        float chance = event.getName().getNamespace().equals("minecraft") ? manual(event.getName().getPath()) : 0;
        if (chance <= 0) return;
        event.getTable().addPool(LootPool.lootPool().name("catastrophic_manual").when(LootItemRandomChanceCondition.randomChance(chance))
                .add(LootItem.lootTableItem(ModItems.MEDICAL_MANUAL.get())).build());
    }
}
