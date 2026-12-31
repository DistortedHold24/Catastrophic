package com.catastrophic.item;

import com.catastrophic.Config;
import com.catastrophic.health.Minigame;
import com.catastrophic.health.Treatment;
import com.catastrophic.server.Manual;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import static com.catastrophic.health.Treatment.*;

/**
 * A book about all of it. The instructions and the equipment are open to everybody, the chapters about procedures and medicines open one
 * after the other with the experience a player has gained in all their lives.
 */
public final class MedicalManualItem extends ToolItem {
    /** Chapters of instructions, as the last part of a text key. */
    public static final List<String> INSTRUCTIONS = List.of("start", "reading", "order", "organs", "bleeding", "breath", "pressure", "water", "food", "temperature", "wounds", "improvise", "illness", "mind", "crises", "doses", "parts", "garden", "limbs", "days");
    /** Things that are used and not taken, by the names of their items. */
    public static final List<String> EQUIPMENT = List.of("vital_monitor", "syringe", "splint", "suture", "forceps", "joint_wrench", "culture_kit", "aed", "chest_drain", "defibrillator", "surgical_saw",
            "prosthesis", "airway_tube", "trepan", "neurostimulator", "surgical_kit", "heart_lung_machine");
    /** From the first one a player needs to the last. */
    public static final List<Minigame> PROCEDURES = List.of(Minigame.WRAP, Minigame.EXAMINE, Minigame.SPLINT, Minigame.INJECT, Minigame.REDUCE, Minigame.SUTURE, Minigame.EXTRACT, Minigame.CULTURE,
            Minigame.AED, Minigame.TRANSFUSE, Minigame.DRAIN, Minigame.DEFIBRILLATE, Minigame.SAW, Minigame.PROSTHESIS, Minigame.INTUBATE, Minigame.DIAGNOSE, Minigame.TREPAN, Minigame.NEUROSTIMULATE,
            Minigame.SURGERY, Minigame.PERFUSE);
    /** Opiates and psychedelics are not in it. They are no medicine in the eyes of whoever wrote this. */
    public static final List<Treatment> MEDICINES = List.of(RIPPED_DRESSING, STERILE_DRESSING, TOURNIQUET, ANTISEPTIC, REHYDRATION_SALTS, GLUCOSE, YARROW_POULTICE, CALENDULA_SALVE, CHAMOMILE_TEA, MEADOWSWEET_TEA, SUPPLEMENTS, COMFREY_POULTICE, THYME_SYRUP, CHARCOAL, PARACETAMOL, IBUPROFEN, ASPIRIN, HEMOSTATIC_POWDER,
            ICE_PACK, BURN_GEL, BRUISE_KIT, EMERGENCY_BLANKET, EYE_WASH, NAPROXEN, LIDOCAINE_PATCH, CAFFEINE, MELATONIN, ANTIHISTAMINE, ONDANSETRON, SALBUTAMOL, NITROUS_OXIDE, SUMATRIPTAN, METAMIZOLE, SALINE, BLOOD_BAG, AMOXICILLIN, DOXYCYCLINE, CIPROFLOXACIN, CEFTRIAXONE, VANCOMYCIN,
            EPINEPHRINE, NALOXONE, PROCOAGULANT, TRANEXAMIC_ACID, STREPTOKINASE, LIDOCAINE, KETOROLAC, GABAPENTIN, NITROGLYCERIN, DIAZEPAM, LEVETIRACETAM, FUROSEMIDE, OSELTAMIVIR, ALBENDAZOLE, QUININE, IMMUNOGLOBULIN, ATROPINE, AMIODARONE, MANNITOL, HALOPERIDOL, DEXAMETHASONE,
            LABETALOL, NOREPINEPHRINE, DEXMEDETOMIDINE, KETAMINE, MODAFINIL, AMPHETAMINE, MEROPENEM, AMPHOTERICIN, PROPOFOL);

    public MedicalManualItem() {
        super(new Properties().stacksTo(1));
    }

    /** Experience points a chapter needs. @param index its place in one of the lists above */
    public static int cost(int index, int chapters) {
        float share = (index + 1F) / chapters;
        return Math.round((12 + 1380 * share * share) * Config.of(Config.MANUAL_EXPERIENCE));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer reader) Manual.open(reader);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
