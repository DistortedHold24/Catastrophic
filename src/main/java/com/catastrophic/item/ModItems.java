package com.catastrophic.item;

import com.catastrophic.Catastrophic;
import com.catastrophic.health.Treatment;
import com.catastrophic.world.ModPlants;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Catastrophic.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Catastrophic.MOD_ID);
    public static final Map<Treatment, RegistryObject<Item>> BY_TREATMENT = new EnumMap<>(Treatment.class);

    public static final RegistryObject<Item> VITAL_MONITOR = ITEMS.register("vital_monitor", VitalMonitorItem::new);
    public static final RegistryObject<Item> MEDICAL_MANUAL = ITEMS.register("medical_manual", MedicalManualItem::new);
    /** Nothing in a vial goes into a vein without one. */
    public static final RegistryObject<Item> SYRINGE = ITEMS.register("syringe", () -> new ToolItem(new Item.Properties().durability(24)));

    /** What the rest is made of. All but the last two come from a table, those grow in the wild. */
    public static final Map<String, RegistryObject<Item>> PARTS = new LinkedHashMap<>();

    /** What a garden gives. Each is its own seed. */
    public static final Map<String, RegistryObject<Item>> HERBS = new LinkedHashMap<>();

    static {
        for (String herb : List.of("yarrow", "calendula", "chamomile", "meadowsweet", "comfrey", "thyme")) HERBS.put(herb, ITEMS.register(herb, () -> new HerbItem(ModPlants.HERBS.get(herb).get())));
        PARTS.put("mortar_and_pestle", ITEMS.register("mortar_and_pestle", MortarItem::new));
        for (String part : List.of("surgical_steel", "needle", "empty_vial", "tablet_binder", "blister_pack", "pill_bottle", "gauze", "rubber_tubing", "circuit_board", "electrode",
                "beeswax", "silk_thread", "tea_bag", "dropper_bottle", "lens", "battery", "buckle", "ethanol", "reagent", "mold_culture", "ergot", "chacruna_leaves", "caapi_vine")) PARTS.put(part, ITEMS.register(part, () -> new ToolItem(new Item.Properties())));
        for (Treatment treatment : Treatment.ALL) {
            if (!treatment.hasItem()) continue;
            int uses = uses(treatment);
            BY_TREATMENT.put(treatment, ITEMS.register(treatment.name().toLowerCase(Locale.ROOT), () -> new MedicalItem(treatment,
                    uses > 1 ? new Item.Properties().durability(uses) : new Item.Properties().stacksTo(16))));
        }
        TABS.register("medical", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.catastrophic"))
                .icon(() -> BY_TREATMENT.get(Treatment.STERILE_DRESSING).get().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    output.accept(VITAL_MONITOR.get());
                    output.accept(SYRINGE.get());
                    output.accept(MEDICAL_MANUAL.get());
                    BY_TREATMENT.values().forEach(item -> output.accept(item.get()));
                    HERBS.values().forEach(item -> output.accept(item.get()));
                    PARTS.values().forEach(item -> output.accept(item.get()));
                })
                .build());
    }

    private ModItems() {}

    private static int uses(Treatment treatment) {
        if (treatment.measured()) return MedicalItem.VIAL_MARKS;
        return switch (treatment) {
            case RIPPED_DRESSING, STERILE_DRESSING -> MedicalItem.MOST_DRESSINGS;
            case HEART_LUNG_MACHINE -> 4;
            case BRUISE_KIT, SURGICAL_KIT, NITROUS_OXIDE -> 3;
            case SURGICAL_SAW -> 24;
            case SUTURE, BURN_GEL -> 4;
            case ANTISEPTIC, TREPAN -> 6;
            case CODEINE, ASPIRIN, MELATONIN, AMPHETAMINE, OSELTAMIVIR, ALBENDAZOLE, QUININE, AMOXICILLIN, DOXYCYCLINE, CIPROFLOXACIN, IBUPROFEN, PARACETAMOL, ANTIHISTAMINE, CAFFEINE, CHARCOAL, DEFIBRILLATOR, AED,
                    NAPROXEN, GABAPENTIN, SUMATRIPTAN, ONDANSETRON, NITROGLYCERIN, MODAFINIL, SALBUTAMOL, GLUCOSE, SUPPLEMENTS -> 8;
            case HEMOSTATIC_POWDER, CULTURE_KIT, EYE_WASH, THYME_SYRUP, CALENDULA_SALVE -> 5;
            case NEUROSTIMULATOR -> 12;
            case FORCEPS -> 32;
            case JOINT_WRENCH -> 64;
            default -> 1;
        };
    }
}
