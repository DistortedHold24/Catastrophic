package com.catastrophic;

import com.catastrophic.health.Treatment;
import com.catastrophic.item.ModItems;
import com.catastrophic.network.Network;
import com.catastrophic.world.ModPlants;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.ServerLifecycleHooks;
import net.minecraftforge.registries.MissingMappingsEvent;

@Mod(Catastrophic.MOD_ID)
public final class Catastrophic {
    public static final String MOD_ID = "catastrophic";

    /** Uses the static contexts because early 47.x versions cannot pass one to the constructor. */
    @SuppressWarnings("removal")
    public Catastrophic() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModItems.ITEMS.register(bus);
        ModItems.TABS.register(bus);
        ModPlants.BLOCKS.register(bus);
        ModPlants.FEATURES.register(bus);
        ModSounds.SOUNDS.register(bus);
        ModParticles.PARTICLES.register(bus);
        MinecraftForge.EVENT_BUS.addListener(Catastrophic::rename);
        Network.register();
        bus.addListener(Catastrophic::rulesChanged);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }

    /** Forge tells players the rules of the world only when they join. A change while they play has to reach them too. */
    private static void rulesChanged(ModConfigEvent.Reloading event) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (event.getConfig().getSpec() == Config.SPEC && server != null) server.execute(() -> Network.sendRules(event.getConfig()));
    }

    /** Until 1.3 there was only one antibiotic. */
    private static void rename(MissingMappingsEvent event) {
        for (var old : event.getMappings(ForgeRegistries.Keys.ITEMS, MOD_ID)) {
            if (old.getKey().getPath().equals("antibiotics")) old.remap(ModItems.BY_TREATMENT.get(Treatment.AMOXICILLIN).get());
        }
    }
}
