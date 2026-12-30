package com.catastrophic.compat;

import com.catastrophic.item.ModItems;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;
import top.theillusivec4.curios.api.CuriosApi;

/** With the Curios API, the vital monitor can be worn as a bracelet as well. */
public final class Curio {
    private Curio() {}

    public static boolean wearsMonitor(Player player) {
        return ModList.get().isLoaded("curios") && Loaded.wears(player);
    }

    /** Apart, so that nobody looks for the other mod when it is not there. */
    private static final class Loaded {
        static boolean wears(Player player) {
            return CuriosApi.getCuriosInventory(player).map(worn -> worn.isEquipped(ModItems.VITAL_MONITOR.get())).orElse(false);
        }
    }
}
