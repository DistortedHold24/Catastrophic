package com.catastrophic.gametest;

import com.catastrophic.compat.Seasons;
import com.catastrophic.Config;
import com.catastrophic.Catastrophic;
import com.catastrophic.crisis.Crisis;
import com.catastrophic.health.BodyPart;
import com.catastrophic.health.Climate;
import com.catastrophic.health.Condition;
import com.catastrophic.health.DeathCause;
import com.catastrophic.health.Dosage;
import com.catastrophic.health.Drug;
import com.catastrophic.health.Episode;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.Hardship;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Illness;
import com.catastrophic.health.Journey;
import com.catastrophic.health.LimbState;
import com.catastrophic.health.Lobe;
import com.catastrophic.health.MedicalEvent;
import com.catastrophic.health.MedicalRecord;
import com.catastrophic.health.Minigame;
import com.catastrophic.health.Nutrient;
import com.catastrophic.health.Organ;
import com.catastrophic.health.Physiology;
import com.catastrophic.health.Response;
import com.catastrophic.health.Trauma;
import com.catastrophic.health.Treatment;
import com.catastrophic.health.Strain;
import com.catastrophic.item.Improvised;
import com.catastrophic.item.MedicalItem;
import com.catastrophic.item.MedicalManualItem;
import com.catastrophic.item.ModItems;
import com.catastrophic.item.Nutrition;
import com.catastrophic.item.MonitorSlot;
import com.catastrophic.network.Network;
import com.catastrophic.procedure.DiagnoseProcedure;
import com.catastrophic.procedure.ExamineProcedure;
import com.catastrophic.procedure.Pads;
import com.catastrophic.procedure.Procedure;
import com.catastrophic.procedure.WrapProcedure;
import com.catastrophic.server.Aphasia;
import com.catastrophic.server.Crises;
import com.catastrophic.server.Lapse;
import com.catastrophic.server.Manual;
import com.catastrophic.server.ServerEvents;
import com.catastrophic.server.Sessions;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

@GameTestHolder(Catastrophic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HealthGameTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String EMPTY = "gametest/empty";
    private static final Physiology.Surroundings REST = new Physiology.Surroundings(true, 0, 1, false, 0);

    private static final Physiology.Surroundings UNDER_WATER = new Physiology.Surroundings(false, 0, 1, false, 0, false, 0, true);
    private static final Physiology.Surroundings IN_BED = new Physiology.Surroundings(true, 0, 1, false, 0, true, 0, false);

    private HealthGameTests() {}

    private static void run(HealthState s, float minutes) {
        RandomSource random = RandomSource.create(7);
        for (float t = 0; t < minutes * 60 && !s.isDead(); t += Physiology.STEP) {
            s.hydration = 100; // Somebody brings water.
            Physiology.step(s, REST, random);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new GameTestAssertException(message);
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-patient")) {
            @Override
            public boolean isInvulnerableTo(DamageSource source) {
                return false;
            }
        };
        try {
            // Normally counted down by the player's own tick.
            var spawnProtection = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            spawnProtection.setAccessible(true);
            spawnProtection.setInt(player, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 2, 1))));
        return player;
    }

    @GameTest(template = EMPTY)
    public static void healthyBodyStaysHealthy(GameTestHelper helper) {
        HealthState s = new HealthState();
        run(s, 60);
        check(Condition.SLEEP_DEPRIVATION.severity(s) > 0, "Three days awake and not tired");
        for (int i = 0; i < 60; i++) {
            s.hydration = 100;
            Physiology.step(s, IN_BED, RandomSource.create(i));
        }
        for (Condition condition : Condition.ALL) check(condition.severity(s) == 0, "A healthy body got " + condition);
        check(s.events.isEmpty() && s.episode == null && s.ended == null, "Events in a healthy body: " + s.events + s.ended);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void anOrdinaryFightIsSurvivable(GameTestHelper helper) {
        RandomSource random = RandomSource.create(3);
        HealthState s = new HealthState();
        for (int i = 0; i < 6; i++) Trauma.hit(s, Trauma.Kind.SLASH, BodyPart.ALL[2 + i], 3, false, random);
        run(s, 15);
        check(!s.isDead(), "Six zombie hits killed: " + s.deathCause());
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void heavyBleedingKillsUnlessTreated(GameTestHelper helper) {
        for (int i = 0; i < 3; i++) {
            HealthState s = new HealthState();
            s.limb(BodyPart.LEFT_THIGH).bleed = 0.9F;
            s.limb(BodyPart.LEFT_THIGH).skin = 30;
            if (i == 1) Treatment.STERILE_DRESSING.apply(s, BodyPart.LEFT_THIGH, 1, 1, RandomSource.create(1));
            if (i == 2) Treatment.SUTURE.apply(s, BodyPart.LEFT_THIGH, 1, 1, RandomSource.create(1));
            run(s, 10);
            check(s.isDead() == (i == 0), "Case " + i + ": dead=" + s.isDead() + " blood=" + s.blood);
            if (i == 0) check(s.deathCause() == DeathCause.BLOOD_LOSS, "Wrong cause: " + s.deathCause());
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void tourniquetStopsEverythingPastItAndKillsTheLimb(GameTestHelper helper) {
        HealthState s = new HealthState();
        s.limb(BodyPart.LEFT_FOOT).bleed = 1;
        Treatment.TOURNIQUET.apply(s, BodyPart.LEFT_THIGH, 1, 1, RandomSource.create(1));
        check(s.totalBleedRate() == 0, "The foot still bleeds");
        run(s, 12);
        check(s.limb(BodyPart.LEFT_THIGH).muscle < 80, "No harm after 12 minutes");
        check(!Treatment.TOURNIQUET.usable(s, BodyPart.HEAD), "A tourniquet around the neck");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void fibrillationStopsTheHeartAndEpinephrineRestartsIt(GameTestHelper helper) {
        HealthState s = new HealthState();
        s.fibrillation = 1;
        run(s, 2.1F);
        check(s.arrested && s.events.contains(MedicalEvent.CARDIAC_ARREST), "The heart still beats");
        Treatment.DEFIBRILLATOR.apply(s, BodyPart.THORAX, 1, 1, RandomSource.create(1));
        check(s.arrested, "A shock restarted a stopped heart");
        for (int i = 0; i < 4 && s.arrested; i++) {
            s.compression = 1;
            Treatment.EPINEPHRINE.apply(s, BodyPart.RIGHT_UPPER_ARM, 1, 1.5F, RandomSource.create(i));
        }
        run(s, 5);
        check(!s.arrested && !s.isDead() && !s.unconscious, "Not recovered: " + s.save());

        HealthState untreated = new HealthState();
        untreated.arrested = true;
        run(untreated, 4);
        check(untreated.isDead() && untreated.deathCause() == DeathCause.CARDIAC_ARREST, "Survived without a heartbeat");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void goodShockEndsFibrillation(GameTestHelper helper) {
        HealthState s = new HealthState();
        s.fibrillation = 50;
        Treatment.DEFIBRILLATOR.apply(s, BodyPart.THORAX, 1, 1, RandomSource.create(1));
        check(s.fibrillation == 0, "Still fibrillating");
        Treatment.DEFIBRILLATOR.apply(s, BodyPart.THORAX, 1, 1, RandomSource.create(1));
        check(s.fibrillation > 0 || s.arrested, "Shocking a steady heart did nothing");
        check(s.organ(Organ.HEART) < 75, "Shocking a steady heart left it at " + s.organ(Organ.HEART));
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void secondImpactIsFarWorse(GameTestHelper helper) {
        HealthState rested = new HealthState();
        HealthState rushed = new HealthState();
        for (HealthState s : new HealthState[] {rested, rushed}) {
            Trauma.hitHead(s, 4, false, RandomSource.create(5));
            Trauma.hitHead(s, 4, false, RandomSource.create(5));
            if (s == rested) {
                s.brain.concussion = 0;
                s.brain.hematoma = 0;
                s.events.clear();
            }
            Trauma.hitHead(s, 4, false, RandomSource.create(5));
        }
        check(rushed.events.contains(MedicalEvent.SECOND_IMPACT) && !rested.events.contains(MedicalEvent.SECOND_IMPACT), "Events: " + rushed.events);
        check(rushed.brain.hematoma > rested.brain.hematoma + 20, "No swelling after a second impact");
        check(rushed.brain.cte > rested.brain.cte, "CTE does not add up");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void hematomaIsSilentThenDeadlyAndTrepanningCuresIt(GameTestHelper helper) {
        HealthState s = new HealthState();
        s.brain.hematoma = 20;
        run(s, 1);
        check(Condition.CRANIAL_PRESSURE.severity(s) == 0 && !s.unconscious, "No lucid interval");
        run(s, 4);
        check(Condition.CRANIAL_PRESSURE.severity(s) > 0 && !s.isDead(), "Pressure never showed");
        HealthState drilled = new HealthState();
        drilled.load(s.save());
        Treatment.TREPAN.apply(drilled, BodyPart.HEAD, 1, 1, RandomSource.create(1));
        run(s, 15);
        run(drilled, 15);
        check(s.isDead() && s.deathCause() == DeathCause.BRAIN_DEATH, "Untreated: " + s.save());
        check(!drilled.isDead() && drilled.brain.hematoma == 0, "Treated: " + drilled.save());
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void aFullSyringeIsAnOverdoseAndNaloxoneReversesIt(GameTestHelper helper) {
        HealthState one = new HealthState();
        Treatment.OPIUM.apply(one, BodyPart.LEFT_FOREARM, 1, 2, RandomSource.create(1));
        run(one, 5);
        check(!one.isDead() && !one.unconscious, "Two millilitres are already an overdose");
        for (boolean rescue : new boolean[] {false, true}) {
            HealthState s = new HealthState();
            Treatment.OPIUM.apply(s, BodyPart.LEFT_FOREARM, 1, Treatment.SYRINGE, RandomSource.create(1));
            run(s, 0.75F);
            check(s.oxygen < 85, "Oxygen " + s.oxygen);
            if (rescue) {
                Treatment.NALOXONE.apply(s, BodyPart.LEFT_FOREARM, 1, 5, RandomSource.create(1));
                s.fibrillation = 0; // Low oxygen can also upset the heart, by chance. This test is about breathing.
                s.rhythmGuard = 60;
            }
            run(s, 4);
            check(s.isDead() != rescue, "rescue=" + rescue + " " + s.deathCause() + " " + s.events + " " + s.save());
        }
        helper.succeed();
    }

    /** A sensible dose of anything is safe, and ten millilitres of anything measured or a whole box of pills is not. */
    @GameTest(template = EMPTY)
    public static void everyDrugHasATooMuch(GameTestHelper helper) {
        for (Treatment treatment : new Treatment[] {Treatment.OPIUM, Treatment.MORPHINE, Treatment.KETAMINE, Treatment.DIAZEPAM, Treatment.HALOPERIDOL,
                Treatment.EPINEPHRINE, Treatment.ATROPINE, Treatment.AMIODARONE, Treatment.VANCOMYCIN, Treatment.MANNITOL, Treatment.CEFTRIAXONE}) {
            for (boolean much : new boolean[] {false, true}) {
                HealthState s = new HealthState();
                Treatment.valueOf(treatment.name()).apply(s, BodyPart.LEFT_FOREARM, 1, much ? Treatment.SYRINGE : 1.2F, RandomSource.create(1));
                boolean over = false;
                for (int i = 0; i < 60 && !s.isDead(); i++) {
                    run(s, 1 / 60F);
                    over |= s.worstDrug() != null && s.overdose(s.worstDrug()) > 0;
                }
                check(over == much, treatment + (much ? " has no overdose" : " is an overdose at 1.2 mL"));
            }
        }
        for (Treatment pill : new Treatment[] {Treatment.PARACETAMOL, Treatment.IBUPROFEN}) {
            HealthState s = new HealthState();
            for (int i = 0; i < 6; i++) pill.apply(s, BodyPart.HEAD, 1, 1, RandomSource.create(1));
            run(s, 8);
            check(s.organ(Organ.LIVER) < 90 || s.organ(Organ.KIDNEYS) < 90 || s.isDead(), "Six of " + pill + " did nothing");
        }
        helper.succeed();
    }

    /** Rest, work, and what is left of a body that never drinks. */
    @GameTest(template = EMPTY)
    public static void waterRunsOutFasterAtWork(GameTestHelper helper) {
        HealthState resting = new HealthState(), working = new HealthState();
        Physiology.Surroundings work = new Physiology.Surroundings(true, 1, 1, false, 0);
        for (int i = 0; i < 10 * 120; i++) {
            Physiology.step(resting, REST, null);
            Physiology.step(working, work, null);
        }
        LOGGER.info("Ten minutes leave {} of the water at rest and {} at work", resting.hydration, working.hydration);
        check(resting.hydration > 80 && working.hydration < resting.hydration - 8, "Work takes no more water than rest");
        check(working.heartRate < 160 && working.rush < 45, "Running alone makes the heart pound: " + working.heartRate);
        HealthState dry = new HealthState();
        dry.hydration = 0;
        float defence = resting.immunity;
        int minutes = 0;
        for (; minutes < 200 && !dry.isDead(); minutes++) for (int i = 0; i < 120; i++) Physiology.step(dry, REST, null);
        LOGGER.info("Without a drop left it takes {} minutes, immunity {} instead of {}", minutes, dry.immunity, defence);
        check(dry.isDead() && dry.deathCause() == DeathCause.DEHYDRATION && minutes > 5, "Dried out after " + minutes + " minutes: " + dry.deathCause());
        check(dry.immunity < defence - 15, "Thirst does nothing to the defences");
        dry = new HealthState();
        dry.hydration = 40;
        Treatment.REHYDRATION_SALTS.apply(dry, BodyPart.HEAD, 1, 1, RandomSource.create(1));
        check(dry.hydration > 80, "Salts do not help");
        helper.succeed();
    }

    /** Every illness takes days, is felt before its end, and has something that works against it, except rabies, which has to be met early. */
    @GameTest(template = EMPTY)
    public static void illnessesTakeDaysAndHaveAnAnswer(GameTestHelper helper) {
        for (Illness illness : Illness.ALL) {
            float[] worst = new float[2];
            float felt = -1, hottest = 0;
            for (int treated = 0; treated < 2; treated++) {
                HealthState s = new HealthState();
                s.contract(illness);
                for (float day = 0; day < 9 && !s.isDead(); day += Physiology.STEP / 60 / 20) {
                    s.hydration = 100;
                    s.awake = 0;
                    s.energy = 100;
                    if (treated == 1) switch (illness) {
                        case RABIES, TETANUS -> s.setAntibodies(illness, Math.max(s.antibodies(illness), 60));
                        case INFLUENZA -> hold(s, Drug.OSELTAMIVIR);
                        case CHOLERA -> hold(s, Drug.DOXYCYCLINE);
                        case SALMONELLA -> hold(s, Drug.CIPROFLOXACIN);
                        case TRICHINOSIS -> hold(s, Drug.ALBENDAZOLE);
                        case MALARIA -> hold(s, Drug.QUININE);
                        case ASPERGILLOSIS -> hold(s, Drug.AMPHOTERICIN);
                    }
                    Physiology.step(s, REST, null);
                    s.setOrgan(Organ.KIDNEYS, 100); // This is about the illness, not about what the cure costs.
                    worst[treated] = Math.max(worst[treated], s.illness(illness));
                    hottest = Math.max(hottest, s.temperature);
                    if (treated == 0 && felt < 0 && illness.felt(s) > 0) felt = day;
                }
            }
            LOGGER.info("Illness {}: felt after {} days, at worst {}, treated {}, hottest {}", illness, felt, worst[0], worst[1], hottest);
            check(felt > 0.1F && felt < 5, illness + " is felt after " + felt + " days");
            check(worst[1] < worst[0] * 0.8F, "Nothing helps against " + illness + ": " + worst[1] + " of " + worst[0]);
        }
        helper.succeed();
    }

    private static void hold(HealthState s, Drug drug) {
        if (s.drug(drug) < 40) s.addDrug(drug, 40);
    }

    /** An infected shin that nobody looks after: over days it moves up the leg and kills what it lives in. So does frost. */
    @GameTest(template = EMPTY)
    public static void infectionSpreadsAndFrostRots(GameTestHelper helper) {
        for (Strain strain : Strain.ALL) {
            HealthState s = new HealthState();
            LimbState shin = s.limb(BodyPart.LEFT_SHIN);
            shin.infection = 25;
            shin.skin = 45;
            shin.strain = strain;
            float bad = -1, spread = -1, dead = -1, day = 0;
            RandomSource random = RandomSource.create(3);
            for (; day < 12 && !s.isDead(); day += Physiology.STEP / 60 / 20) {
                s.hydration = 100;
                s.awake = 0;
                shin.skin = Math.min(shin.skin, 45);
                Physiology.step(s, REST, random);
                if (bad < 0 && shin.infection > 60) bad = day;
                if (dead < 0 && shin.necrosis > 20) dead = day;
                if (spread < 0 && (s.limb(BodyPart.LEFT_THIGH).infection > 0 || s.limb(BodyPart.LEFT_FOOT).infection > 0)) spread = day;
            }
            LOGGER.info("Strain {}: bad after {} days, spreads after {}, tissue dies after {}, ends after {} with {}", strain, bad, spread, dead, day, s.deathCause());
            check(bad > 0.3F || strain == Strain.VIBRIO, strain + " is bad after " + bad + " days");
            check(spread > 0 && dead > 0, strain + " never spreads or never kills tissue: " + spread + ", " + dead);
        }
        HealthState s = new HealthState();
        s.limb(BodyPart.LEFT_FOOT).frost = 95;
        for (int i = 0; i < 20 * 120; i++) {
            s.limb(BodyPart.LEFT_FOOT).frost = Math.max(80, s.limb(BodyPart.LEFT_FOOT).frost);
            s.hydration = 100;
            Physiology.step(s, REST, null);
        }
        check(s.limb(BodyPart.LEFT_FOOT).necrosis > 10, "A day of frostbite leaves " + s.limb(BodyPart.LEFT_FOOT).necrosis + " dead");
        s.limb(BodyPart.LEFT_FOOT).frost = 0;
        RandomSource chance = RandomSource.create(5);
        for (int i = 0; i < 40 * 120 && s.limb(BodyPart.LEFT_FOOT).infection <= 0; i++) Physiology.step(s, REST, chance);
        check(s.limb(BodyPart.LEFT_FOOT).infection > 0, "Dead tissue stays clean");
        helper.succeed();
    }

    /** A fuller world on day four than on day one, and never on the wrong side. */
    @GameTest(template = EMPTY)
    public static void theFirstDaysAreMilder(GameTestHelper helper) {
        float before = 0;
        for (int day = 0; day < 6; day++) {
            float share = Hardship.early(day, 0.45F);
            check(share >= before && share <= 1, "Day " + (day + 1) + " is easier than the one before");
            before = share;
        }
        check(Hardship.early(0, 0.45F) < 0.5F && Hardship.early(2, 0.45F) < 1 && Hardship.early(3, 0.45F) == 1, "The fourth day is not the full one");
        helper.succeed();
    }

    /** Nothing comes over a healthy body, however long it waits. */
    @GameTest(template = EMPTY)
    public static void crisesNeedACause(GameTestHelper helper) {
        HealthState s = new HealthState();
        RandomSource random = RandomSource.create(9);
        for (int i = 0; i < 3 * 20 * 120; i++) {
            s.hydration = 100;
            s.awake = 0;
            s.energy = 100;
            Physiology.step(s, REST, random);
            check(s.episode == null, "Out of nowhere: " + s.episode);
        }
        for (int i = 0; i < 20 * 120 && s.episode == null; i++) {
            s.stress = 100;
            s.pain = 90;
            s.busy = true;
            Physiology.step(s, REST, random);
        }
        check(s.episode == null, "It came while the panel was open: " + s.episode);
        s.busy = false;
        for (int i = 0; i < 20 * 120 && s.episode == null; i++) {
            s.stress = 100;
            s.pain = 90;
            Physiology.step(s, REST, random);
        }
        check(s.episode != null, "All that stress and nothing comes of it");
        helper.succeed();
    }

    /** The hand that is gone lets go, the other one takes over, and a new one gives it back. */
    @GameTest(template = EMPTY)
    public static void aLostHandHoldsNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setMainArm(net.minecraft.world.entity.HumanoidArm.RIGHT);
        HealthState s = HealthCapability.get(player);
        ItemStack sword = new ItemStack(Items.IRON_SWORD), shield = new ItemStack(Items.SHIELD);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        player.setItemInHand(InteractionHand.OFF_HAND, shield);
        Trauma.sever(s, BodyPart.RIGHT_FOREARM, 0);
        MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, player));
        check(player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT && player.getOffhandItem().isEmpty() && player.getMainHandItem().is(Items.IRON_SWORD), "Still two hands");
        check(player.getInventory().contains(shield), "The shield is lost");
        Trauma.sever(s, BodyPart.LEFT_UPPER_ARM, 0);
        MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, player));
        check(player.getMainHandItem().isEmpty() && player.getInventory().contains(sword), "Held without hands");
        s.load(new HealthState().save());
        MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, player));
        helper.succeed();
    }

    /** With a certain chance of it, one bite is enough. Without a bite, no body ever chokes. */
    @GameTest(template = EMPTY)
    public static void onlyFoodChokes(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        HealthState s = HealthCapability.get(player);
        s.hydration = 50;
        double usual = Config.CHOKING.get();
        try {
            Config.CHOKING.set(1.0);
            MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Finish(player, new ItemStack(Items.MILK_BUCKET), 0, ItemStack.EMPTY));
            check(s.episode == null && s.hydration > 80, "Milk: " + s.episode + ", " + s.hydration);
            MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Finish(player, new ItemStack(Items.BREAD), 0, ItemStack.EMPTY));
            check(s.episode == Episode.CHOKING, "A crumb went the right way: " + s.episode);
        } finally {
            Config.CHOKING.set(usual);
        }
        RandomSource random = RandomSource.create(4);
        for (int seed = 0; seed < 30; seed++) {
            HealthState hurt = new HealthState();
            hurt.stress = hurt.pain = 80;
            hurt.brain.hurt(Lobe.BRAINSTEM, 60);
            hurt.blood = 3.4F;
            for (int i = 0; i < 600 && !hurt.isDead(); i++) {
                Physiology.step(hurt, REST, random);
                check(hurt.episode != Episode.CHOKING, "Choked on nothing");
            }
        }
        helper.succeed();
    }

    /** Whoever does it right learns the name. Whoever opens the cover and pushes learns nothing. */
    @GameTest(template = EMPTY)
    public static void onlyTheFullExaminationNamesAnIllness(GameTestHelper helper) {
        for (int seed = 0; seed < 6; seed++) {
            HealthState s = new HealthState();
            check(!Treatment.FULL_EXAMINATION.usable(s, BodyPart.THORAX), "Offered to a healthy body");
            s.setIllness(Illness.MALARIA, 70);
            s.setIllness(Illness.INFLUENZA, 40);
            check(Treatment.FULL_EXAMINATION.usable(s, BodyPart.THORAX) && !s.named(Illness.MALARIA), "Not offered, or known already");
            Procedure exam = Procedure.create(Treatment.FULL_EXAMINATION, BodyPart.THORAX, seed, s, 1);
            if (seed % 2 == 0) {
                Bot bot = new Bot(exam);
                for (int i = 0; i < 60 * 180 && !exam.done(); i++) {
                    Bot.Move move = bot.next();
                    exam.step(Procedure.Input.of(move.x(), move.y(), move.main(), move.second(), move.confirm(), move.wheel()));
                }
            } else {
                float x = DiagnoseProcedure.BUTTONS_X + 3.5F * DiagnoseProcedure.BUTTON_W, y = DiagnoseProcedure.BUTTONS_Y + 1.5F * DiagnoseProcedure.BUTTON_H;
                for (int i = 0; i < 300 && !exam.done(); i++) exam.step(Procedure.Input.of(x, y, i % 20 < 10, false, false, 0));
            }
            check(exam.done(), "The examination never ends");
            Treatment.FULL_EXAMINATION.apply(s, BodyPart.THORAX, exam.quality(), exam.dose(), RandomSource.create(seed));
            check((s.named(Illness.MALARIA) && s.named(Illness.INFLUENZA)) == (seed % 2 == 0), "Seed " + seed + ": quality " + exam.quality() + ", " + exam.findings(true));
        }
        helper.succeed();
    }

    /** Points count for ever, spending and dying take nothing, only the command does. No opiate and no psychedelic is in the book, everything else is. */
    @GameTest(template = EMPTY)
    public static void theManualRemembers(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        check(Manual.experience(player) == 0, "Born wise");
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.player.PlayerXpEvent.XpChange(player, 120));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.player.PlayerXpEvent.XpChange(player, -100));
        check(Manual.experience(player) == 120, "Learned " + Manual.experience(player));
        var source = helper.getLevel().getServer().createCommandSourceStack().withEntity(player);
        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, "catastrophic reset manual @s");
        check(Manual.experience(player) == 0, "The command changed nothing");
        for (Treatment treatment : Treatment.ALL) {
            boolean product = treatment.hasItem() && java.util.EnumSet.of(Minigame.NONE, Minigame.WRAP, Minigame.INJECT, Minigame.TRANSFUSE).contains(treatment.minigame);
            check(MedicalManualItem.MEDICINES.contains(treatment) == (product && !treatment.opiate() && !treatment.psychedelic()), treatment + " is on the wrong side of the manual");
        }
        for (Minigame game : Minigame.values()) check(game == Minigame.NONE || MedicalManualItem.PROCEDURES.contains(game), game + " is missing in the manual");
        helper.succeed();
    }

    /** A pad where it belongs, one a little off, one on the wrong side. The automatic one refuses, the manual one does not say a word. */
    @GameTest(template = EMPTY)
    public static void padsHaveTheirPlace(GameTestHelper helper) {
        float[][] places = {{47, 58, 108, 116}, {55, 64, 102, 122}, {40, 120, 60, 150}, {108, 58, 47, 116}};
        float[] contact = new float[places.length];
        for (int i = 0; i < places.length; i++) {
            Pads pads = new Pads();
            for (int k = 0; k < 2; k++) {
                pads.x[k] = places[i][k * 2];
                pads.y[k] = places[i][k * 2 + 1];
                pads.stuck[k] = true;
            }
            contact[i] = pads.contact(1);
        }
        check(contact[0] == 1 && contact[1] > 0.8F && contact[2] < 0.15F && contact[3] < 0.15F, "Contact: " + Arrays.toString(contact));
        HealthState right = new HealthState(), wrong = new HealthState();
        right.fibrillation = wrong.fibrillation = 40;
        Treatment.DEFIBRILLATOR.apply(right, BodyPart.THORAX, 1, 1, RandomSource.create(1));
        Treatment.DEFIBRILLATOR.apply(wrong, BodyPart.THORAX, 0, 1, RandomSource.create(1));
        check(right.fibrillation == 0 && wrong.fibrillation > 40, "The place makes no difference");
        check(wrong.limb(BodyPart.THORAX).burn > right.limb(BodyPart.THORAX).burn + 15, "Wrong pads do not burn");
        HealthState slow = new HealthState();
        slow.temperature = 29;
        slow.heartRate = 35;
        Treatment.DEFIBRILLATOR.apply(slow, BodyPart.THORAX, 1, Treatment.PACED, RandomSource.create(1));
        for (int i = 0; i < 40; i++) Physiology.step(slow, REST, null);
        check(slow.heartRate > 60, "The pacemaker leaves " + slow.heartRate);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void antibioticsOnlyKillWhatTheyAreFor(GameTestHelper helper) {
        for (com.catastrophic.health.Strain strain : com.catastrophic.health.Strain.ALL) {
            Drug best = null, worst = null;
            for (Drug drug : Drug.ALL) {
                if (!drug.antibiotic()) continue;
                if (best == null || drug.against(strain) > best.against(strain)) best = drug;
                if (worst == null || drug.against(strain) < worst.against(strain)) worst = drug;
            }
            float[] left = new float[2];
            for (int i = 0; i < 2; i++) {
                HealthState s = new HealthState();
                s.limb(BodyPart.LEFT_SHIN).infection = 45;
                s.limb(BodyPart.LEFT_SHIN).skin = 60;
                s.limb(BodyPart.LEFT_SHIN).strain = strain;
                s.addDrug(i == 0 ? best : worst, 80);
                run(s, 3);
                left[i] = s.limb(BodyPart.LEFT_SHIN).infection;
            }
            check(left[0] < left[1] - 5, strain + ": " + best + " leaves " + left[0] + ", " + worst + " leaves " + left[1]);
        }
        helper.succeed();
    }

    /** Harder blows do more than their share, and a wrong shock can kill. */
    @GameTest(template = EMPTY)
    public static void headDamageGrowsFasterThanTheBlow(GameTestHelper helper) {
        float light = 0, heavy = 0;
        for (int seed = 0; seed < 60; seed++) {
            HealthState a = new HealthState(), b = new HealthState();
            Trauma.hitHead(a, 3, false, RandomSource.create(seed));
            Trauma.hitHead(b, 12, false, RandomSource.create(seed));
            light += a.brain.concussion + a.brain.hematoma + a.brain.edema + a.brain.axonal + a.brain.amnesia;
            heavy += b.brain.concussion + b.brain.hematoma + b.brain.edema + b.brain.axonal + b.brain.amnesia;
        }
        check(heavy > light * 4, "Light blows add up to " + light + ", four times as heavy ones to " + heavy);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void lostEpisodesLingerAndWonOnesDoNot(GameTestHelper helper) {
        for (boolean fight : new boolean[] {true, false}) {
            HealthState s = new HealthState();
            s.begin(Episode.DELIRIUM);
            RandomSource random = RandomSource.create(4);
            for (int i = 0; i < 240 && s.ended == null; i++) {
                if (fight) Episode.respond(s, 1, true);
                Physiology.step(s, REST, random);
            }
            run(s, 0.4F);
            check((s.aftermath(Episode.DELIRIUM) > 0.2F) != fight, "fight=" + fight + " leaves " + s.aftermath(Episode.DELIRIUM));
            if (!fight) run(s, 15);
            check(s.aftermath(Episode.DELIRIUM) < 0.2F, "It never ends");
        }
        helper.succeed();
    }

    /** Blood lost in half a minute after the same blow: what a level of difficulty is worth as a whole. */
    private static float cost(float hardship) {
        HealthState s = new HealthState();
        s.hardship = hardship;
        Trauma.hit(s, Trauma.Kind.SLASH, BodyPart.LEFT_THIGH, 4 * s.severity(), false, RandomSource.create(3));
        float lost = 0;
        for (int i = 0; i < 60; i++) {
            lost += s.totalBleedRate();
            Physiology.step(s, REST, null);
        }
        return lost;
    }

    @GameTest(template = EMPTY)
    public static void theDifficultyLevelsAreAsFarApartAsPromised(GameTestHelper helper) {
        float easy = cost(Config.EASY.get().floatValue()), normal = cost(Config.NORMAL.get().floatValue()), hard = cost(Config.HARD.get().floatValue()), hardcore = cost(Config.HARDCORE.get().floatValue());
        LOGGER.info("Hardship: easy {}, normal {}, hard {}, hardcore {}", easy, normal, hard, hardcore);
        check(normal > easy * 2, "Normal is only " + normal / easy + " times Easy");
        check(hard > normal * 1.8F && hard < normal * 2.3F, "Hard is " + hard / normal + " times Normal");
        check(hard > easy * 5 && hard < easy * 6.2F, "Hard is " + hard / easy + " times Easy");
        check(hardcore > hard * 1.8F && hardcore < hard * 2.3F, "Hardcore is " + hardcore / hard + " times Hard");
        helper.succeed();
    }

    /** In peaceful nothing may ever reach the body, whatever was wrong with it before, and vanilla health is back. */
    @GameTest(template = EMPTY, batch = "peaceful")
    public static void peacefulLeavesEverythingToVanilla(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ServerPlayer player = player(helper), medic = equipped(helper, Treatment.OPIUM);
        HealthState s = HealthCapability.get(player);
        s.limb(BodyPart.LEFT_THIGH).bleed = 1;
        s.limb(BodyPart.LEFT_SHIN).fracture = 60;
        server.setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
        try {
            ServerEvents.update(player);
            check(s.save().equals(healthyIn(s)), "Still hurt in peaceful");
            check(player.getAttributeValue(Attributes.MOVEMENT_SPEED) == player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), "Still slow in peaceful");
            player.hurt(player.damageSources().fall(), 6);
            check(player.getHealth() == player.getMaxHealth() - 6, "A fall took " + (player.getMaxHealth() - player.getHealth()) + " instead of 6");
            check(s.save().equals(healthyIn(s)), "A fall reached the body");
            check(!Network.treat(medic, player, BodyPart.LEFT_THIGH, Treatment.OPIUM, 1, 10, Network.Work.DONE), "An overdose in peaceful");
        } finally {
            server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        }
        helper.succeed();
    }

    private static CompoundTag healthyIn(HealthState world) {
        HealthState healthy = new HealthState();
        healthy.hardship = world.hardship;
        return healthy.save();
    }

    /** What went wrong costs more the worse it was, more with a drill than with cloth, and nothing when it was done well. */
    @GameTest(template = EMPTY)
    public static void malpracticeCostsWhatItDeserves(GameTestHelper helper) {
        for (Treatment treatment : new Treatment[] {Treatment.SUTURE, Treatment.TREPAN, Treatment.SURGICAL_KIT, Treatment.OPIUM}) {
            BodyPart part = treatment == Treatment.TREPAN ? BodyPart.HEAD : treatment == Treatment.SURGICAL_KIT ? BodyPart.ABDOMEN : BodyPart.LEFT_THIGH;
            float last = -1;
            for (float quality : new float[] {1, 0.45F, 0.25F, 0}) {
                HealthState s = new HealthState();
                treatment.apply(s, part, quality, 0.5F, RandomSource.create(6));
                float harm = 100 - s.limb(part).muscle + s.limb(part).dirt + s.limb(part).nerve + s.shock;
                check(quality < 1 || !s.events.contains(MedicalEvent.MALPRACTICE), treatment + " done well is malpractice");
                check(harm > last, treatment + " at " + quality + " harms " + harm + " after " + last);
                last = harm;
            }
        }
        HealthState cut = new HealthState(), drilled = new HealthState();
        Treatment.RIPPED_DRESSING.apply(cut, BodyPart.HEAD, 0, 1, RandomSource.create(6));
        Treatment.TREPAN.apply(drilled, BodyPart.HEAD, 0, 1, RandomSource.create(6));
        check(drilled.limb(BodyPart.HEAD).dirt > cut.limb(BodyPart.HEAD).dirt * 2, "A drill does no more than a cloth");
        helper.succeed();
    }

    /** Ordinary weather is felt, hard weather is dangerous, and the body holds its own in between. */
    @GameTest(template = EMPTY)
    public static void theBodyFollowsTheWeather(GameTestHelper helper) {
        float[] heats = {0, -0.5F, -1.5F, -3.2F, 0.9F, 1.5F};
        float[] after = new float[heats.length];
        for (int i = 0; i < heats.length; i++) {
            HealthState s = new HealthState();
            for (int step = 0; step < 15 * 120; step++) {
                s.hydration = 100;
                Physiology.step(s, new Physiology.Surroundings(true, 0, 1, false, heats[i]), null);
            }
            after[i] = s.temperature;
        }
        LOGGER.info("Fifteen minutes at {} leave {}", Arrays.toString(heats), Arrays.toString(after));
        check(Math.abs(after[0] - 37) < 0.15F && after[1] > 36.4F && after[1] < 36.95F, "Mild weather leaves " + after[0] + " and " + after[1]);
        check(after[2] < 35.5F && after[2] > 33, "A cold night leaves " + after[2]);
        check(after[3] < 30, "A frozen peak leaves " + after[3]);
        check(after[4] > 37.4F && after[5] > 38.5F && after[5] < 41, "Heat leaves " + after[4] + " and " + after[5]);
        HealthState dry = new HealthState(), wet = new HealthState();
        for (int step = 0; step < 5 * 120; step++) {
            Physiology.step(dry, new Physiology.Surroundings(true, 0, 1, false, -1.2F), null);
            Physiology.step(wet, new Physiology.Surroundings(true, 0, 1, false, -1.2F, false, 0, false, 1, 100), null);
        }
        check(wet.temperature < dry.temperature - 0.5F, "Wet clothes make no difference: " + wet.temperature + " and " + dry.temperature);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void thinAirMakesTheChestWork(GameTestHelper helper) {
        float lastOxygen = 100, lastBreath = 0;
        for (float air : new float[] {1, 0.85F, 0.7F, 0.55F}) {
            HealthState s = new HealthState();
            for (int step = 0; step < 5 * 120; step++) Physiology.step(s, new Physiology.Surroundings(true, 0, 1, false, 0, false, 0, false, air, -20), null);
            LOGGER.info("Air {}: oxygen {}, breath {}", air, s.oxygen, s.respiration);
            check(s.oxygen < lastOxygen - 0.5F && s.respiration > lastBreath, "Air " + air + " leaves oxygen " + s.oxygen + " and breath " + s.respiration);
            check(!s.unconscious && !s.isDead(), "Height alone knocks out");
            lastOxygen = s.oxygen;
            lastBreath = s.respiration;
        }
        check(lastOxygen < 85 && lastBreath > 32, "The top of the world is easy: " + lastOxygen + ", " + lastBreath);
        ServerPlayer player = player(helper);
        player.setPos(player.getX(), 300, player.getZ());
        check(com.catastrophic.health.Climate.air(player) < 0.65F, "The air at 300 is " + com.catastrophic.health.Climate.air(player));
        helper.succeed();
    }

    private static DeathCause fate(Consumer<HealthState> injury, float minutes) {
        HealthState s = new HealthState();
        injury.accept(s);
        run(s, minutes);
        return s.deathCause();
    }

    private static void expect(DeathCause expected, DeathCause actual) {
        check(expected == actual, "Expected " + expected + " but got " + actual);
    }

    @GameTest(template = EMPTY)
    public static void everySlowDeathHasItsOwnCause(GameTestHelper helper) {
        expect(DeathCause.SEPSIS, fate(s -> {
            s.limb(BodyPart.LEFT_SHIN).infection = 95;
            s.limb(BodyPart.LEFT_SHIN).skin = 30;
            s.immunity = 10;
        }, 60));
        expect(DeathCause.ORGAN_FAILURE, fate(s -> {
            s.setOrgan(Organ.LIVER, 0);
            s.setOrgan(Organ.KIDNEYS, 0);
        }, 60));
        expect(DeathCause.BURNS, fate(s -> {
            for (BodyPart part : BodyPart.ALL) s.limb(part).burn = 90;
        }, 1));
        expect(DeathCause.HEART_RUPTURE, fate(s -> s.setOrgan(Organ.HEART, 0), 1));
        expect(DeathCause.SHOCK, fate(s -> {
            for (BodyPart part : BodyPart.ALL) s.limb(part).burn = 50;
        }, 20));
        expect(DeathCause.OVERDOSE, fate(s -> s.addDrug(Drug.OPIOID, 160), 10));

        HealthState cold = new HealthState();
        RandomSource random = RandomSource.create(2);
        for (int i = 0; i < 2400 && !cold.isDead(); i++) Physiology.step(cold, new Physiology.Surroundings(true, 0, 1, false, -7), random);
        check(cold.isDead(), "Survived twenty minutes in powder snow at " + cold.temperature);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void heavyBlowsCanKillAtOnceButOrdinaryOnesNever(GameTestHelper helper) {
        Set<DeathCause> causes = EnumSet.noneOf(DeathCause.class);
        for (int seed = 0; seed < 400; seed++) {
            for (Trauma.Kind kind : new Trauma.Kind[] {Trauma.Kind.BLUNT, Trauma.Kind.SLASH, Trauma.Kind.FALL, Trauma.Kind.BLAST}) {
                HealthState light = new HealthState();
                Trauma.hit(light, kind, BodyPart.HEAD, 6, false, RandomSource.create(seed));
                check(light.fatal == null, kind + " killed with an ordinary hit");
                HealthState heavy = new HealthState();
                Trauma.hit(heavy, kind, BodyPart.HEAD, 32, false, RandomSource.create(seed));
                if (heavy.fatal != null) causes.add(heavy.fatal);
            }
        }
        for (DeathCause cause : new DeathCause[] {DeathCause.SKULL_CRUSHED, DeathCause.DECAPITATION, DeathCause.BROKEN_NECK, DeathCause.TORN_APART}) {
            check(causes.contains(cause), cause + " never happened, only " + causes);
        }
        HealthState chest = new HealthState();
        for (int i = 0; i < 6 && chest.fatal == null; i++) Trauma.hit(chest, Trauma.Kind.BLUNT, BodyPart.THORAX, 14, false, RandomSource.create(i));
        check(chest.isDead(), "A chest beaten flat still works");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void amputationSavesFromNecrosisAndAllowsAProsthesis(GameTestHelper helper) {
        HealthState s = new HealthState();
        s.limb(BodyPart.LEFT_SHIN).necrosis = 45;
        s.limb(BodyPart.LEFT_SHIN).infection = 60;
        s.limb(BodyPart.LEFT_SHIN).skin = 40;
        run(s, 3);
        check(s.limb(BodyPart.LEFT_SHIN).necrosis > 45, "Deep necrosis healed by itself");
        Treatment.TOURNIQUET.apply(s, BodyPart.LEFT_THIGH, 1, 1, RandomSource.create(1));
        Treatment.SURGICAL_SAW.apply(s, BodyPart.LEFT_SHIN, 1, 1, RandomSource.create(1));
        check(s.limb(BodyPart.LEFT_SHIN).severed && s.limb(BodyPart.LEFT_FOOT).severed && !s.limb(BodyPart.LEFT_THIGH).severed, "Cut in the wrong place");
        Treatment.STERILE_DRESSING.apply(s, BodyPart.LEFT_SHIN, 1, 1, RandomSource.create(1));
        Treatment.REMOVE_TOURNIQUET.apply(s, BodyPart.LEFT_THIGH, 1, 1, RandomSource.create(1));
        float without = s.legFunction();
        run(s, 25);
        check(!s.isDead(), "Died of " + s.deathCause());
        check(!Treatment.PROSTHESIS.usable(s, BodyPart.LEFT_FOOT) && Treatment.PROSTHESIS.usable(s, BodyPart.LEFT_SHIN), "No place for a prosthesis: skin " + s.limb(BodyPart.LEFT_SHIN).skin);
        Treatment.PROSTHESIS.apply(s, BodyPart.LEFT_SHIN, 1, 1, RandomSource.create(1));
        check(s.legFunction() > without + 0.1F && s.limb(BodyPart.LEFT_FOOT).prosthesis, "The prosthesis does nothing");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void collapsedLungNeedsASealAndADrain(GameTestHelper helper) {
        for (boolean treated : new boolean[] {false, true}) {
            HealthState s = new HealthState();
            s.setOrgan(Organ.LEFT_LUNG, 30);
            s.limb(BodyPart.THORAX).skin = 40;
            s.pneumothorax = 40;
            if (treated) Treatment.STERILE_DRESSING.apply(s, BodyPart.THORAX, 1, 1, RandomSource.create(1));
            if (treated) Treatment.CHEST_DRAIN.apply(s, BodyPart.THORAX, 1, 1, RandomSource.create(1));
            run(s, 4);
            check((s.pneumothorax > 70) != treated, "treated=" + treated + " air=" + s.pneumothorax);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void surgeryMendsAndAbandoningHurts(GameTestHelper helper) {
        HealthState s = new HealthState();
        s.setOrgan(Organ.LIVER, 10);
        s.internalBleed = 0.6F;
        check(!Treatment.SURGICAL_KIT.usable(s, BodyPart.HEAD) && Treatment.SURGICAL_KIT.usable(s, BodyPart.ABDOMEN), "Wrong place to operate");
        Treatment.SURGICAL_KIT.apply(s, BodyPart.ABDOMEN, 1, 1, RandomSource.create(1));
        check(s.organ(Organ.LIVER) > 50 && s.internalBleed < 0.05F, "Surgery did not help");
        HealthState left = new HealthState();
        Treatment.SURGICAL_KIT.abandon(left, BodyPart.ABDOMEN, false, RandomSource.create(1));
        check(left.limb(BodyPart.ABDOMEN).bleed > 0, "Walking away is free");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void forecastMatchesWhatHappens(GameTestHelper helper) {
        HealthState s = new HealthState();
        check(Physiology.forecast(s, REST) == null, "A healthy body is going to die");
        s.limb(BodyPart.LEFT_THIGH).bleed = 1.2F;
        s.limb(BodyPart.LEFT_THIGH).skin = 20;
        CompoundTag before = s.save();
        Physiology.Forecast forecast = Physiology.forecast(s, REST);
        check(forecast != null && forecast.cause() == DeathCause.BLOOD_LOSS, "Forecast " + forecast);
        check(s.save().equals(before), "Looking ahead changed the patient");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void bodiesFromTheFirstVersionLoadWhole(GameTestHelper helper) {
        CompoundTag old = new HealthState().save();
        for (String key : new String[] {"organs", "pneumothorax", "toxins", "temperature", "shock", "rush", "warmth"}) old.remove(key);
        for (String key : new String[] {"episode", "grip", "lobes", "scars", "sprawled"}) {
            old.remove(key);
            old.getCompound("brain").remove(key);
        }
        old.putFloat("blood", 3.5F);
        HealthState s = new HealthState();
        s.load(old);
        check(s.blood == 3.5F && s.organ(Organ.HEART) == 100 && s.temperature == 37 && !s.isDead(), "Loaded as " + s.save());
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void stateSurvivesSaving(GameTestHelper helper) {
        HealthState s = new HealthState();
        RandomSource random = RandomSource.create(11);
        for (Trauma.Kind kind : Trauma.Kind.values()) Trauma.hit(s, kind, Trauma.randomPart(random), 5, false, random);
        s.addDrug(Drug.MANNITOL, 30);
        run(s, 0.2F);
        HealthState copy = new HealthState();
        copy.load(s.save());
        check(copy.save().equals(s.save()), "Saved state differs");
        copy.load(new CompoundTag());
        check(copy.save().equals(s.save()), "An empty tag wiped the state");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void vanillaDamageBecomesInjuries(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.hurt(player.damageSources().fall(), 8);
        HealthState s = HealthCapability.get(player);
        check(player.getHealth() == player.getMaxHealth(), "Vanilla health went down to " + player.getHealth());
        check(s.limb(BodyPart.LEFT_FOOT).muscle < 100 && s.pain > 0, "A fall did nothing");
        Trauma.breakBone(s, BodyPart.LEFT_SHIN, 1, player.getRandom());
        ServerEvents.update(player);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        check(speed < player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), "A broken shin does not slow the player: " + speed);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void deathStillWorks(GameTestHelper helper) {
        ServerPlayer bled = player(helper);
        HealthCapability.get(bled).blood = 1;
        ServerEvents.update(bled);
        check(bled.getHealth() <= 0, "Alive without blood");

        ServerPlayer voided = player(helper);
        voided.hurt(voided.damageSources().fellOutOfWorld(), 1000);
        check(voided.getHealth() <= 0, "The void no longer kills");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void totemGivesBackALivingBody(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        HealthState s = HealthCapability.get(player);
        s.blood = 1;
        ServerEvents.update(player);
        check(player.getHealth() > 0 && !s.isDead() && s.blood >= 4, "The totem did not help");
        run(s, 3);
        check(!s.isDead(), "Died right after the totem");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void treatmentNeedsItemReachAndSaneNumbers(GameTestHelper helper) {
        ServerPlayer medic = player(helper);
        ServerPlayer patient = player(helper);
        HealthCapability.get(patient).limb(BodyPart.LEFT_SHIN).bleed = 0.3F;
        check(!Network.treat(medic, patient, BodyPart.LEFT_SHIN, Treatment.STERILE_DRESSING, 1, 1, Network.Work.DONE), "Treated without an item");
        ItemStack cloth = MedicalItem.grade(new ItemStack(ModItems.BY_TREATMENT.get(Treatment.STERILE_DRESSING).get()), 100);
        medic.getInventory().setItem(0, cloth);
        check(!Network.treat(medic, patient, BodyPart.LEFT_SHIN, Treatment.STERILE_DRESSING, Float.NaN, 1, Network.Work.DONE), "Accepted NaN");
        check(!Network.treat(medic, patient, BodyPart.HEAD, Treatment.STERILE_DRESSING, 1, 1, Network.Work.DONE), "Dressed a healthy head");
        patient.setPos(patient.position().add(8, 0, 0));
        check(!Network.treat(medic, patient, BodyPart.LEFT_SHIN, Treatment.STERILE_DRESSING, 1, 1, Network.Work.DONE), "Treated from 8 blocks away");
        patient.setPos(medic.position());
        check(Network.treat(medic, patient, BodyPart.LEFT_SHIN, Treatment.STERILE_DRESSING, 5, 1, Network.Work.DONE), "Refused a valid treatment");
        check(HealthCapability.get(patient).limb(BodyPart.LEFT_SHIN).dressing == 1, "Quality was not limited to 1");
        check(cloth.getDamageValue() == 1 && MedicalItem.usesLeft(cloth) == MedicalItem.MOST_DRESSINGS - 1, "One use did not cost one use");
        HealthCapability.get(medic).unconscious = true;
        HealthCapability.get(patient).limb(BodyPart.LEFT_SHIN).dressing = 0;
        check(!Network.treat(medic, patient, BodyPart.LEFT_SHIN, Treatment.STERILE_DRESSING, 1, 1, Network.Work.DONE), "An unconscious medic worked");
        helper.succeed();
    }

    private static JsonObject lang() throws IOException {
        try (var stream = Catastrophic.class.getResourceAsStream("/assets/catastrophic/lang/en_us.json")) {
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static ServerPlayer equipped(GameTestHelper helper, Treatment treatment) {
        ServerPlayer medic = player(helper);
        if (!treatment.byHand()) medic.getInventory().add(new ItemStack(ModItems.BY_TREATMENT.get(treatment).get()));
        if (treatment.measured()) medic.getInventory().add(new ItemStack(ModItems.SYRINGE.get()));
        if (treatment.examination()) MonitorSlot.wrist(medic).setItem(0, new ItemStack(ModItems.VITAL_MONITOR.get()));
        return medic;
    }

    /** Good cloth lasts longer and holds better, and none lasts longer than eight times. */
    @GameTest(template = EMPTY)
    public static void dressingsAreAsGoodAsTheirCloth(GameTestHelper helper) {
        for (int percent : new int[] {1, 30, 70, 100}) {
            ServerPlayer medic = player(helper), patient = player(helper);
            ItemStack cloth = MedicalItem.grade(new ItemStack(ModItems.BY_TREATMENT.get(Treatment.RIPPED_DRESSING).get()), percent);
            medic.getInventory().setItem(0, cloth);
            LimbState limb = HealthCapability.get(patient).limb(BodyPart.LEFT_SHIN);
            int used = 0;
            for (; used < 20 && !cloth.isEmpty(); used++) {
                limb.bleed = 0.3F;
                limb.dressing = 0;
                check(Network.treat(medic, patient, BodyPart.LEFT_SHIN, Treatment.RIPPED_DRESSING, 1, 1, Network.Work.DONE), "Refused at use " + used);
                check(Math.abs(limb.dressing - percent / 100F) < 0.001F, percent + "% cloth holds " + limb.dressing);
            }
            check(used == 1 + Math.round(percent * 7 / 100F) && used <= 8, percent + "% cloth lasted " + used + " times");
        }
        ServerPlayer finder = player(helper);
        for (Treatment treatment : new Treatment[] {Treatment.RIPPED_DRESSING, Treatment.STERILE_DRESSING}) {
            ItemStack fresh = new ItemStack(ModItems.BY_TREATMENT.get(treatment).get());
            fresh.inventoryTick(helper.getLevel(), finder, 0, false);
            float quality = MedicalItem.quality(fresh);
            check(quality * 100 >= treatment.leastQuality - 0.1F && quality * 100 <= treatment.mostQuality + 0.1F, treatment + " came out at " + quality);
            fresh.inventoryTick(helper.getLevel(), finder, 0, false);
            check(quality == MedicalItem.quality(fresh), "The quality changed in the hand");
        }
        helper.succeed();
    }

    /** Keeping pace pays, rushing does not, and the roll never gets far from the cloth. */
    @GameTest(template = EMPTY)
    public static void rushedWrappingIsSloppy(GameTestHelper helper) {
        for (Treatment treatment : new Treatment[] {Treatment.STERILE_DRESSING, Treatment.TOURNIQUET, Treatment.BURN_GEL}) {
            float[] quality = new float[3], seconds = new float[3];
            float[] paces = {0.8F, 1.6F, 4};
            for (int i = 0; i < 3; i++) {
                WrapProcedure wrap = (WrapProcedure) Procedure.create(treatment, BodyPart.LEFT_SHIN, 1, new HealthState(), 1);
                float at = 0;
                while (!wrap.done() && wrap.time < 60) {
                    at += wrap.limit * paces[i] * Procedure.STEP;
                    wrap.step(Procedure.Input.of(WrapProcedure.CX + Mth.cos(at) * WrapProcedure.TRACK, WrapProcedure.CY + Mth.sin(at) * WrapProcedure.TRACK, true, false, false, 0));
                    check(Math.abs(wrap.lead) < 0.8F, "The cloth stretches by " + wrap.lead);
                }
                check(wrap.done(), treatment + " never ended");
                quality[i] = wrap.quality();
                seconds[i] = wrap.time;
            }
            LOGGER.info("Wrapping {} at 0.8, 1.6 and 4 times the pace: quality {}, seconds {}", treatment, Arrays.toString(quality), Arrays.toString(seconds));
            check(quality[0] > 0.95F && quality[1] < 0.8F && quality[2] < 0.35F, treatment + ": " + Arrays.toString(quality));
        }
        helper.succeed();
    }

    /** One life, written down: the wound, who sewed it, how badly, and what the numbers were. */
    @GameTest(template = EMPTY)
    public static void theRecordTellsWhatHappened(GameTestHelper helper) {
        ServerPlayer medic = equipped(helper, Treatment.SUTURE), patient = player(helper);
        HealthState s = HealthCapability.get(patient);
        for (int i = 0; i < 3; i++) {
            patient.invulnerableTime = 0;
            patient.hurt(patient.damageSources().cactus(), 6);
        }
        check(s.record.entries().stream().anyMatch(entry -> entry.kind() == MedicalRecord.Kind.INJURY && entry.details().size() == 3), "No injury in " + s.record.entries());
        BodyPart part = Bot.prepare(s, Treatment.SUTURE);
        check(Network.treat(medic, patient, part, Treatment.SUTURE, 1, 1, Network.Work.DONE), "Refused");
        check(s.record.entries().stream().noneMatch(entry -> entry.kind() == MedicalRecord.Kind.MALPRACTICE), "Good work was called malpractice");
        Bot.prepare(s, Treatment.SUTURE);
        check(Network.treat(medic, patient, part, Treatment.SUTURE, 0.1F, 1, Network.Work.DONE), "Refused");
        List<MedicalRecord.Entry> entries = s.record.entries();
        check(entries.stream().filter(entry -> entry.kind() == MedicalRecord.Kind.TREATMENT).count() == 2, "Not both treatments in " + entries);
        check(entries.stream().filter(entry -> entry.kind() == MedicalRecord.Kind.MALPRACTICE).count() == 1, "No malpractice in " + entries);

        MedicalRecord copy = new MedicalRecord();
        copy.load(s.record.save());
        check(copy.entries().equals(entries), "The saved record reads differently: " + copy.entries());
        check(!s.save().contains("record"), "The record goes out to everyone nearby");
        for (int i = 0; i < 1000; i++) copy.add(i * 1000L, MedicalRecord.Kind.EVENT, Component.literal("" + i));
        check(copy.entries().size() == MedicalRecord.MOST, "The record grows without end");
        for (int i = 0; i < 50; i++) copy.add(2_000_000 + i, MedicalRecord.Kind.EVENT, Component.literal("again"));
        check(copy.entries().get(MedicalRecord.MOST - 1).times() == 50, "Repeats fill the book");
        helper.succeed();
    }

    /** Matching every trace is not enough to be sure, and less so on your own body. */
    @GameTest(template = EMPTY)
    public static void examinationsAreNotAlwaysCertain(GameTestHelper helper) {
        ServerPlayer bare = player(helper);
        check(Sessions.open(bare, bare, BodyPart.THORAX, Treatment.EXAMINE, 0) == 0, "Examined without a monitor");
        int[] certain = new int[2];
        int all = 0;
        for (int seed = 0; seed < 60; seed++) {
            HealthState s = new HealthState();
            Bot.prepare(s, Treatment.EXAMINE);
            ExamineProcedure exam = (ExamineProcedure) Procedure.create(Treatment.EXAMINE, BodyPart.THORAX, seed, s, 1);
            Bot bot = new Bot(exam);
            while (!exam.done()) {
                Bot.Move move = bot.next();
                exam.step(Procedure.Input.of(move.x(), move.y(), move.main(), move.second(), move.confirm(), move.wheel()));
            }
            all += 4;
            for (int self = 0; self < 2; self++) {
                for (Component line : exam.findings(self == 1)) if (((TranslatableContents) line.getContents()).getKey().equals("finding.catastrophic.line")) certain[self]++;
            }
        }
        LOGGER.info("Certain findings of {}: {} on others, {} on oneself", all, certain[0], certain[1]);
        check(certain[1] > all * 0.15F && certain[1] < all * 0.6F && certain[0] > certain[1], "Certain " + Arrays.toString(certain) + " of " + all);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void vialsNeedASyringe(GameTestHelper helper) {
        ServerPlayer medic = player(helper);
        ItemStack vial = new ItemStack(ModItems.BY_TREATMENT.get(Treatment.MANNITOL).get()), syringe = new ItemStack(ModItems.SYRINGE.get());
        medic.getInventory().setItem(3, vial);
        check(Sessions.open(medic, medic, BodyPart.LEFT_FOREARM, Treatment.MANNITOL, 0) == 0
                && !Network.treat(medic, medic, BodyPart.LEFT_FOREARM, Treatment.MANNITOL, 1, 2, Network.Work.DONE), "Injected without a syringe");
        medic.getInventory().setItem(4, syringe);
        check(Network.treat(medic, medic, BodyPart.LEFT_FOREARM, Treatment.MANNITOL, 1, 2, Network.Work.DONE), "Refused with a syringe");
        check(syringe.getDamageValue() == 1 && MedicalItem.millilitres(vial) == 18, "Used up " + syringe.getDamageValue() + ", left " + MedicalItem.millilitres(vial));
        helper.succeed();
    }

    /** The label must not make anyone ill: the most it allows, six times in a row, in a healthy body. */
    @GameTest(template = EMPTY)
    public static void recommendedDosesAreSafe(GameTestHelper helper) {
        List<String> bad = new ArrayList<>();
        for (Treatment treatment : Treatment.ALL) {
            Dosage dosage = Dosage.of(treatment);
            boolean drug = treatment.measured() || treatment.minigame == Minigame.TRANSFUSE;
            check(!drug || dosage != null, "No recommended dose for " + treatment);
            if (dosage == null) continue;
            HealthState s = new HealthState();
            BodyPart part = treatment.usable(s, BodyPart.LEFT_FOREARM) ? BodyPart.LEFT_FOREARM : BodyPart.HEAD;
            float highest = 0, thinnest = 0, thickest = 0, breath = 99, oxygen = 100;
            for (int dose = 0; dose < 6; dose++) {
                if (treatment.measured()) treatment.apply(s, part, 1, dosage.most(), RandomSource.create(5));
                else for (int i = 0; i < dosage.most(); i++) treatment.apply(s, part, 1, 1, RandomSource.create(5));
                s.episode = null; // The one in twenty-five that no label can rule out.
                for (int i = 0; i < dosage.minutes() * 120; i++) {
                    s.hydration = 100;
                    Physiology.step(s, REST, null);
                    for (Drug each : Drug.ALL) highest = Math.max(highest, s.drug(each) / each.limit);
                    thinnest = Math.min(thinnest, s.viscosity);
                    thickest = Math.max(thickest, s.viscosity);
                    breath = Math.min(breath, s.respiration);
                    oxygen = Math.min(oxygen, s.oxygen);
                }
            }
            float worst = 100;
            for (Organ organ : Organ.ALL) worst = Math.min(worst, s.organ(organ));
            String result = String.format(Locale.ROOT, "%s: %.2f of the limit, viscosity %.0f to %.0f, breath %.0f, oxygen %.0f, worst organ %.0f", treatment, highest, thinnest, thickest, breath, oxygen, worst);
            LOGGER.info("Dosage {}", result);
            if (highest > 1 || thinnest < -50 || thickest > 50 || breath < 8 || oxygen < 90 || worst < 97 || s.isDead()) bad.add(result);
        }
        check(bad.isEmpty(), "Harmful as recommended: " + String.join("; ", bad));
        helper.succeed();
    }

    private static List<Procedure.Input> still(int count) {
        List<Procedure.Input> inputs = new ArrayList<>();
        for (int i = 0; i < count; i++) inputs.add(Procedure.Input.of(5, 5, false, false, false, 0));
        return inputs;
    }

    /** Every minigame can be won, by the rules the server itself applies, and what is on the screen meanwhile has text. */
    @GameTest(template = EMPTY, timeoutTicks = 2400)
    public static void everyProcedureCanBeWonOnTheServer(GameTestHelper helper) throws IOException {
        JsonObject lang = lang();
        List<String> bad = new ArrayList<>();
        for (Treatment treatment : Treatment.values()) {
            if (treatment.minigame == Minigame.NONE) continue;
            for (int round = 0; round < 4; round++) {
                ServerPlayer medic = equipped(helper, treatment), patient = player(helper);
                HealthState state = HealthCapability.get(patient);
                BodyPart part = Bot.prepare(state, treatment);
                CompoundTag before = state.save();
                int id = Sessions.open(medic, patient, part, treatment, 0);
                check(id != 0, "The server refused " + treatment);
                Procedure procedure = Sessions.procedure(medic);
                Bot bot = new Bot(procedure);
                Set<String> seen = new HashSet<>();
                int steps = 0;
                while (Sessions.active(medic) && steps < 60 * 180) {
                    Bot.Move move = bot.next();
                    steps++;
                    seen.add("do." + procedure.objective());
                    Sessions.input(medic, id, 0, List.of(Procedure.Input.of(move.x(), move.y(), move.main(), move.second(), move.confirm(), move.wheel())), steps * 1000L / 60);
                }
                for (String key : seen) need(lang, "procedure.catastrophic.", treatment.minigame, "." + key);
                for (int i = 0; i < procedure.marks().length; i++) {
                    String key = ((TranslatableContents) procedure.stageLabel(i).getContents()).getKey();
                    check(lang.has(key), "No text for " + key);
                }
                String result = treatment + " round " + round + ": quality " + procedure.quality() + ", dose " + procedure.dose() + ", harm " + procedure.harm + ", " + steps / 60 + " s, " + Arrays.toString(procedure.marks());
                if (!procedure.done() || procedure.failed() || procedure.quality() < 0.7F) bad.add(result);
                if (procedure.done() && !treatment.examination()) check(!before.equals(state.save()), treatment + " changed nothing");
                if (round == 0) LOGGER.info("Bot: {}", result);
            }
        }
        check(bad.isEmpty(), "A good medic fails at " + String.join("; ", bad));
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void doingNothingUsefulIsNotRewarded(GameTestHelper helper) {
        RandomSource random = RandomSource.create(5);
        for (Treatment treatment : Treatment.values()) {
            if (treatment.minigame == Minigame.NONE) continue;
            float worth = 0;
            for (int seed = 0; seed < 6; seed++) {
                HealthState state = new HealthState();
                BodyPart part = Bot.prepare(state, treatment);
                Procedure procedure = Procedure.create(treatment, part, seed, state, 1.4F);
                for (int i = 0; i < 60 * 40 && !procedure.done(); i++) {
                    procedure.step(Procedure.Input.of(random.nextInt(Procedure.W), random.nextInt(Procedure.H), i % 8 < 4, i % 14 < 5, i % 60 == 59, random.nextInt(3) - 1));
                    procedure.events.clear();
                }
                if (procedure.done() && !procedure.failed()) worth += procedure.quality() * (treatment.measured() ? 1 : procedure.dose()) / 6;
            }
            check(worth < 0.6F, "Flailing at " + treatment + " was worth " + worth);
        }
        helper.succeed();
    }

    /** The server's copy only works if both sides always come to the same result. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void bothSidesPlayTheSameProcedure(GameTestHelper helper) {
        for (Treatment treatment : Treatment.values()) {
            if (treatment.minigame == Minigame.NONE) continue;
            HealthState state = new HealthState(), copy = new HealthState();
            BodyPart part = Bot.prepare(state, treatment);
            copy.load(state.save());
            Procedure client = Procedure.create(treatment, part, 1234, state, 1), server = Procedure.create(treatment, part, 1234, copy, 1);
            Bot bot = new Bot(client);
            RandomSource shake = RandomSource.create(2);
            for (int i = 0; i < 60 * 90 && !client.done(); i++) {
                Bot.Move move = bot.next();
                Procedure.Input input = Procedure.Input.of(move.x() + shake.nextFloat() * 3, move.y() + shake.nextFloat() * 3, move.main(), move.second(), move.confirm(), move.wheel());
                client.step(input);
                server.step(input);
                server.events.clear();
            }
            check(client.done() == server.done() && client.quality() == server.quality() && client.dose() == server.dose() && client.harm == server.harm
                    && Arrays.equals(client.marks(), server.marks()), "The two sides disagree about " + treatment);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void sessionsAreOpenedOnlyForWhatIsPossible(GameTestHelper helper) {
        ServerPlayer medic = player(helper), patient = player(helper);
        Bot.prepare(HealthCapability.get(patient), Treatment.SUTURE);
        check(Sessions.open(medic, patient, BodyPart.LEFT_THIGH, Treatment.SUTURE, 0) == 0, "Opened without an item");
        medic.getInventory().add(new ItemStack(ModItems.BY_TREATMENT.get(Treatment.SUTURE).get(), 3));
        check(Sessions.open(medic, patient, BodyPart.HEAD, Treatment.SUTURE, 0) == 0, "Opened for a healthy head");
        check(Sessions.open(medic, patient, BodyPart.LEFT_THIGH, Treatment.REMOVE_SPLINT, 0) == 0, "Opened for something without a minigame");
        patient.setPos(patient.position().add(8, 0, 0));
        check(Sessions.open(medic, patient, BodyPart.LEFT_THIGH, Treatment.SUTURE, 0) == 0, "Opened from 8 blocks away");
        patient.setPos(medic.position());

        int first = Sessions.open(medic, patient, BodyPart.LEFT_THIGH, Treatment.SUTURE, 0);
        int second = Sessions.open(medic, patient, BodyPart.LEFT_THIGH, Treatment.SUTURE, 0);
        check(first != 0 && second != 0 && first != second, "Numbers " + first + " and " + second);
        Procedure procedure = Sessions.procedure(medic);
        Sessions.input(medic, first, 0, still(5), 1000);
        Sessions.leave(medic, first);
        check(procedure.time == 0 && Sessions.active(medic), "A message for a closed session reached the next one");
        Sessions.input(medic, second, 0, still(5), 1000);
        check(procedure.time > 0, "The right session ignored its input");
        patient.setPos(patient.position().add(8, 0, 0));
        Sessions.input(medic, second, 0, still(5), 1000);
        check(!Sessions.active(medic), "Went on from 8 blocks away");
        check(medic.getInventory().countItem(ModItems.BY_TREATMENT.get(Treatment.SUTURE).get()) == 3, "An interruption before the first cut cost an item");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void inputFasterThanTimeEndsTheSession(GameTestHelper helper) {
        ServerPlayer medic = equipped(helper, Treatment.SUTURE), patient = player(helper);
        Bot.prepare(HealthCapability.get(patient), Treatment.SUTURE);
        int id = Sessions.open(medic, patient, BodyPart.LEFT_THIGH, Treatment.SUTURE, 0);
        for (int i = 0; i < 10; i++) Sessions.input(medic, id, 0, still(60), 1000 + i * 1000);
        check(Sessions.active(medic), "Refused an honest pace");
        for (int i = 0; i < 10; i++) Sessions.input(medic, id, 0, still(60), 10000);
        check(!Sessions.active(medic), "Ten seconds passed in none");
        id = Sessions.open(medic, patient, BodyPart.LEFT_THIGH, Treatment.SUTURE, 0);
        Sessions.input(medic, id, 0, still(Sessions.MOST_INPUTS + 1), 100000);
        check(!Sessions.active(medic), "Accepted an oversized message");
        helper.succeed();
    }

    /** Walking away after the first cut costs the item and leaves a wound, once. Before it, it costs nothing. */
    @GameTest(template = EMPTY)
    public static void leavingHalfwayHurtsOnlyOnce(GameTestHelper helper) {
        ServerPlayer medic = equipped(helper, Treatment.SUTURE), patient = player(helper);
        HealthState state = HealthCapability.get(patient);
        Bot.prepare(state, Treatment.SUTURE);
        ItemStack kit = medic.getInventory().getItem(0);
        CompoundTag before = state.save();
        Sessions.leave(medic, Sessions.open(medic, patient, BodyPart.LEFT_THIGH, Treatment.SUTURE, 0));
        check(before.equals(state.save()) && kit.getDamageValue() == 0, "Looking cost something");

        int id = Sessions.open(medic, patient, BodyPart.LEFT_THIGH, Treatment.SUTURE, 0);
        Procedure procedure = Sessions.procedure(medic);
        Bot bot = new Bot(procedure);
        for (int i = 1; i < 1200 && !procedure.committed(); i++) {
            Bot.Move move = bot.next();
            Sessions.input(medic, id, 0, List.of(Procedure.Input.of(move.x(), move.y(), move.main(), move.second(), move.confirm(), move.wheel())), i * 1000L / 60);
        }
        check(procedure.committed(), "Never got to the first cut");
        Sessions.leave(medic, id);
        CompoundTag after = state.save();
        check(!before.equals(after) && kit.getDamageValue() == 1, "Leaving halfway was free");
        Sessions.leave(medic, id);
        Sessions.input(medic, id, 0, still(5), 100000);
        check(after.equals(state.save()) && kit.getDamageValue() == 1, "It counted twice");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void bodyFollowsThroughTheEndButNotThroughDeath(GameTestHelper helper) {
        for (boolean died : new boolean[] {false, true}) {
            ServerPlayer before = player(helper);
            ServerPlayer after = player(helper);
            HealthCapability.get(before).brain.cte = 50;
            HealthCapability.get(before).record.add(5, MedicalRecord.Kind.EVENT, Component.literal("test"));
            before.invalidateCaps(); // As the game does when it removes the old player.
            MinecraftForge.EVENT_BUS.post(new PlayerEvent.Clone(after, before, died));
            check((HealthCapability.get(after).brain.cte == 50) != died, "died=" + died);
            check(HealthCapability.get(after).record.entries().isEmpty() == died, "The record, died=" + died);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void aphasiaGarblesOnlyWhenPresent(GameTestHelper helper) {
        String text = "please bring the sterile dressing over here quickly";
        check(Aphasia.garble(text, 0, RandomSource.create(1)).equals(text), "Garbled without aphasia");
        check(!Aphasia.garble(text, 100, RandomSource.create(1)).equals(text), "Clear speech with severe aphasia");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void everyEpisodeCanBeWonAndLostExceptFading(GameTestHelper helper) {
        for (Episode episode : Episode.ALL) {
            for (boolean fight : new boolean[] {true, false}) {
                HealthState s = new HealthState();
                if (episode == Episode.FADING) s.unconscious = true;
                s.begin(episode);
                Physiology.Surroundings around = REST;
                if (episode == Episode.DROWNING) around = UNDER_WATER;
                RandomSource random = RandomSource.create(4);
                for (int i = 0; i < 240 && s.ended == null; i++) {
                    if (fight) Episode.respond(s, 1, true);
                    if (episode == Episode.FADING) s.consciousness = 0;
                    if (fight && episode == Episode.LOW_SUGAR && i == 10) s.feed(Nutrient.SUGAR, 12); // Food alone decides this one.
                    Physiology.step(s, around, random);
                    if (episode == Episode.FADING && i > 60) break;
                }
                if (episode == Episode.FADING) check(s.ended == null, "Fading has an end");
                else check(s.ended == episode && s.endedWell == fight, episode + " fight=" + fight + " ended=" + s.ended + " well=" + s.endedWell + " grip=" + s.grip);
                check(!s.isDead(), episode + " alone killed: " + s.deathCause());
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void headInjuriesHurtLobesThatStaySaved(GameTestHelper helper) {
        HealthState s = new HealthState();
        for (int i = 0; i < 4; i++) Trauma.hitHead(s, 5, false, RandomSource.create(i));
        float worst = 0;
        for (Lobe lobe : Lobe.ALL) worst = Math.max(worst, s.brain.lobe(lobe));
        check(worst > 10, "Four blows left every lobe whole");
        HealthState copy = new HealthState();
        copy.load(s.save());
        for (Lobe lobe : Lobe.ALL) check(copy.brain.lobe(lobe) == s.brain.lobe(lobe), lobe + " was not saved");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void compressionsKeepTheBrainAliveOnlyOnTheBeat(GameTestHelper helper) {
        float[] brain = new float[3];
        for (int run = 0; run < 3; run++) {
            HealthState s = new HealthState();
            s.arrested = true;
            RandomSource random = RandomSource.create(9);
            for (int i = 0; i < 120 && !s.isDead(); i++) {
                if (run > 0) s.pushChest(run == 2, random);
                s.arrested = true;
                Physiology.step(s, REST, random);
            }
            brain[run] = s.isDead() ? 0 : s.brain.integrity;
        }
        check(brain[2] > brain[0] + 10 && brain[2] > brain[1], "Without " + brain[0] + ", off the beat " + brain[1] + ", on it " + brain[2]);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void aHandOnAWoundSlowsIt(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        HealthState s = HealthCapability.get(player);
        s.limb(BodyPart.LEFT_SHIN).bleed = 0.8F;
        float open = s.bleedRate(BodyPart.LEFT_SHIN);
        s.limb(BodyPart.LEFT_SHIN).pressed = 1;
        check(s.bleedRate(BodyPart.LEFT_SHIN) < open * 0.6F, "Pressing changes " + open + " to " + s.bleedRate(BodyPart.LEFT_SHIN));
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void friendsMustBeCloseToHelp(GameTestHelper helper) {
        ServerPlayer friend = player(helper);
        ServerPlayer patient = player(helper);
        HealthState s = HealthCapability.get(patient);
        s.begin(Episode.PANIC);
        Crises.told(patient);
        float before = s.grip;
        fight(friend, patient, 1, 20, Float.NaN, 0);
        check(s.grip == before, "NaN got through");
        patient.setPos(patient.position().add(9, 0, 0));
        fight(friend, patient, 1, 20, 0, 0);
        check(s.grip == before, "Helped from nine blocks away");
        patient.setPos(friend.position());
        fight(friend, patient, 2, 20, 0, 0);
        check(s.grip == before, "Helped with a crisis that is not this one");
        fight(friend, patient, 1, 20, 0, 0);
        check(s.grip != before, "A friend cannot help");
        helper.succeed();
    }

    /** Batches of idle moves, a given time apart. */
    private static void fight(ServerPlayer friend, ServerPlayer patient, int count, int batches, float yaw, int millis) {
        for (int i = 0; i < batches; i++) {
            Crisis.Moves idle = new Crisis.Moves(false, false, 0, 0, 0, yaw, 0, 0, -1, null);
            Crises.play(friend, patient, count, i == 0, new Crisis.Vitals(100, 60, 0), Collections.nCopies(Crises.BATCH, idle), 10_000_000L + (long) i * millis);
        }
    }

    @GameTest(template = EMPTY)
    public static void crisesCannotBeRushed(GameTestHelper helper) {
        float[] won = new float[2];
        for (int slow = 0; slow < 2; slow++) {
            ServerPlayer player = player(helper);
            HealthState s = HealthCapability.get(player);
            s.begin(Episode.SEIZURE_AURA); // Idle moves lose this one.
            fight(player, player, 1, 40, 0, slow * 500);
            won[slow] = s.grip;
        }
        // Four of the forty batches fit into no time at all.
        check(58 - won[0] > 0 && 58 - won[0] < 4 * 4.7F, "Forty messages at once moved the grip to " + won[0]);
        check(won[1] < won[0] - 20, "Twenty seconds of nothing left the grip at " + won[1]);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void clientAndServerSeeTheSameCrisis(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (Response response : Response.values()) {
            Crisis one = Crisis.create(response, player, 7, Crisis.Senses.NONE), two = Crisis.create(response, player, 7, Crisis.Senses.NONE);
            RandomSource random = RandomSource.create(response.ordinal());
            float yaw = 0;
            for (int i = 0; i < 900; i++) {
                float turn = random.nextFloat() * 12 - 6;
                yaw += turn;
                boolean held = i / 13 % 2 == 0;
                Crisis.Moves moves = new Crisis.Moves(held, !held && i % 13 == 0, i % 17 == 0 ? 1 : 0, turn, 0, yaw, random.nextFloat() * 40, 0,
                        i % 9 == 0 ? random.nextInt(4) : -1, player.getEyePosition());
                FriendlyByteBuf wire = new FriendlyByteBuf(Unpooled.buffer());
                moves.write(wire);
                Crisis.Vitals vitals = new Crisis.Vitals(50 + i % 50, 60 + i % 90, i % 100);
                float here = one.tick(moves, vitals), there = two.tick(Crisis.Moves.read(wire), vitals);
                check(here == there, response + " differs at tick " + i + ": " + here + " and " + there);
                two.turn();
                two.nod();
                two.lean(0.5F);
            }
        }
        helper.succeed();
    }

    /** Only says something when the Curios API is there. */
    @GameTest(template = EMPTY)
    public static void theMonitorIsABraceletAsWell(GameTestHelper helper) {
        if (net.minecraftforge.fml.ModList.get().isLoaded("curios")) {
            ServerPlayer player = player(helper);
            var server = helper.getLevel().getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withEntity(player), "curios replace bracelet 0 @s with catastrophic:vital_monitor");
            check(MonitorSlot.equipped(player) && !MonitorSlot.onWrist(player), "Not worn as a bracelet");
            LOGGER.info("The monitor is worn as a bracelet");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void theMonitorHasItsOwnSlot(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        MonitorSlot.add(player);
        MonitorSlot.add(player);
        var slots = player.inventoryMenu.slots.stream().filter(MonitorSlot.class::isInstance).toList();
        check(slots.size() == 1 && slots.get(0).index == 46, "Slots: " + slots.size());
        ItemStack monitor = new ItemStack(ModItems.VITAL_MONITOR.get());
        check(slots.get(0).mayPlace(monitor) && !slots.get(0).mayPlace(new ItemStack(Items.STONE)), "The slot takes the wrong things");
        check(!MonitorSlot.equipped(player), "Worn from the start");
        slots.get(0).set(monitor);
        check(MonitorSlot.equipped(player), "Not worn");

        ServerPlayer after = player(helper);
        player.invalidateCaps();
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.Clone(after, player, false));
        player.reviveCaps();
        check(MonitorSlot.equipped(after), "Lost on the way back from the End");
        CompoundTag saved = player.saveWithoutId(new CompoundTag());
        ServerPlayer loaded = player(helper);
        loaded.load(saved);
        check(MonitorSlot.equipped(loaded), "Lost on saving");
        // A FakePlayer does not die like a real one, so the drop is asked for by hand.
        LivingDropsEvent drops = new LivingDropsEvent(player, player.damageSources().generic(), new ArrayList<>(), 0, true);
        MinecraftForge.EVENT_BUS.post(drops);
        check(drops.getDrops().size() == 1 && !MonitorSlot.equipped(player), "Did not drop on death");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void everythingHasText(GameTestHelper helper) throws IOException {
        JsonObject lang = lang();
        for (BodyPart part : BodyPart.ALL) need(lang, "part.catastrophic.", part, "");
        for (Condition condition : Condition.ALL) {
            need(lang, "condition.catastrophic.", condition, "");
            need(lang, "condition.catastrophic.", condition, ".desc");
        }
        for (Treatment treatment : Treatment.ALL) {
            need(lang, treatment.hasItem() ? "item.catastrophic." : "treatment.catastrophic.", treatment, "");
            if (treatment.hasItem()) need(lang, "item.catastrophic.", treatment, ".desc");
        }
        need(lang, "item.catastrophic.vital_monitor", "");
        need(lang, "item.catastrophic.vital_monitor", ".desc");
        for (Episode episode : Episode.ALL) for (String suffix : new String[] {"", ".won", ".lost"}) need(lang, "episode.catastrophic.", episode, suffix);
        for (Response response : Response.values()) need(lang, "response.catastrophic.", response, "");
        for (Lobe lobe : Lobe.ALL) for (String suffix : new String[] {"", ".desc"}) need(lang, "lobe.catastrophic.", lobe, suffix);
        for (ResourceLocation sound : ForgeRegistries.SOUND_EVENTS.getKeys()) if (sound.getNamespace().equals(Catastrophic.MOD_ID)) need(lang, "subtitles.catastrophic." + sound.getPath(), "");
        for (MedicalEvent event : MedicalEvent.values()) {
            if (event == MedicalEvent.NODDED_OFF) continue; // Only felt.
            need(lang, "event.catastrophic.", event, "");
            if (event != MedicalEvent.HEAD_STRUCK && event != MedicalEvent.MALPRACTICE) need(lang, "record.catastrophic.event.", event, "");
        }
        for (Episode episode : Episode.ALL) need(lang, "record.catastrophic.crisis.", episode, "");
        for (Trauma.Kind kind : Trauma.Kind.values()) need(lang, "record.catastrophic.injury.", kind, "");
        for (DeathCause cause : DeathCause.values()) {
            need(lang, "cause.catastrophic.", cause, "");
            need(lang, "death.attack.catastrophic.", cause, "");
            need(lang, "death.attack.catastrophic.", cause, ".player");
        }
        for (Organ organ : Organ.ALL) {
            need(lang, "organ.catastrophic.", organ, "");
            need(lang, "organ.catastrophic.", organ, ".desc");
        }
        for (Drug drug : Drug.values()) need(lang, "drug.catastrophic.", drug, "");
        for (Minigame game : Minigame.values()) if (game != Minigame.NONE) for (String suffix : new String[] {".about", ".help"}) need(lang, "procedure.catastrophic.", game, suffix);
        for (ExamineProcedure.Finding finding : ExamineProcedure.Finding.values()) need(lang, "finding.catastrophic.", finding, "");
        helper.succeed();
    }

    private static void need(JsonObject lang, String prefix, Enum<?> value, String suffix) {
        need(lang, prefix + value.name().toLowerCase(Locale.ROOT), suffix);
    }

    private static void need(JsonObject lang, String name, String suffix) {
        String key = name + suffix;
        check(lang.has(key), "No text for " + key);
    }

    @GameTest(template = EMPTY)
    public static void everyCauseOfDeathHasADamageType(GameTestHelper helper) {
        var types = helper.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        for (DeathCause cause : DeathCause.values()) {
            check(types.containsKey(new ResourceLocation(Catastrophic.MOD_ID, cause.name().toLowerCase(Locale.ROOT))), "No damage type for " + cause);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void everyItemCanBeCrafted(GameTestHelper helper) {
        for (var item : ModItems.BY_TREATMENT.values()) {
            craft(helper, item.getId());
        }
        craft(helper, ModItems.VITAL_MONITOR.getId());
        craft(helper, ModItems.SYRINGE.getId());
        ModItems.PARTS.forEach((name, item) -> {
            if (!name.equals("chacruna_leaves") && !name.equals("caapi_vine")) craft(helper, item.getId());
        });
        check(helper.getLevel().getRecipeManager().getRecipes().stream().noneMatch(each -> each.getResultItem(helper.getLevel().registryAccess()).is(ModItems.MEDICAL_MANUAL.get())), "The manual can be made");
        helper.succeed();
    }

    /** The manual is somewhere out there, but not in every chest, and nobody is born with it. */
    @GameTest(template = EMPTY)
    public static void theManualIsFound(GameTestHelper helper) {
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(helper.getLevel()).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.ZERO)
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
        for (String table : List.of("chests/village/village_weaponsmith", "chests/village/village_plains_house", "chests/pillager_outpost", "chests/woodland_mansion", "chests/simple_dungeon")) {
            var loot = helper.getLevel().getServer().getLootData().getLootTable(new ResourceLocation(table));
            int found = 0;
            for (int i = 0; i < 2000; i++) for (ItemStack each : loot.getRandomItems(params)) if (each.is(ModItems.MEDICAL_MANUAL.get())) found++;
            float expected = com.catastrophic.server.Finds.manual(table);
            check(Math.abs(found / 2000F - expected) < 0.05F && (expected > 0) == (found > 0), table + " has " + found + " in 2000");
        }
        check(player(helper).getInventory().countItem(ModItems.MEDICAL_MANUAL.get()) == 0, "Born with a book");
        helper.succeed();
    }

    /** What goes into the mouth is taken out of the hand. A vial is not. */
    @GameTest(template = EMPTY)
    public static void tabletsNeedNoPanel(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (Treatment treatment : Treatment.ALL) {
            if (!treatment.hasItem()) continue;
            HealthCapability.get(player).load(new HealthState().save());
            HealthCapability.get(player).hydration = 40;
            player.getInventory().clearContent();
            ItemStack stack = new ItemStack(ModItems.BY_TREATMENT.get(treatment).get());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
            int left = MedicalItem.usesLeft(stack);
            boolean takes = stack.use(helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND).getResult().consumesAction();
            check(takes == treatment.byMouth() && takes == player.isUsingItem(), treatment + " out of the hand: " + takes);
            check(!treatment.measured() || !takes, treatment + " is drunk from the vial");
            if (!takes) continue;
            float water = com.catastrophic.item.Hydration.of(stack);
            stack.finishUsingItem(helper.getLevel(), player);
            player.stopUsingItem();
            HealthState s = HealthCapability.get(player);
            check((stack.isEmpty() ? 0 : MedicalItem.usesLeft(stack)) == left - 1, treatment + " is not used up");
            check(Math.abs(s.hydration - 40 - water) < 0.01F, treatment + " holds " + (s.hydration - 40) + " of water and says " + water);
            check(treatment.psychedelic() == s.travelling(), treatment + " takes the mind somewhere: " + s.travelling());
        }
        HealthCapability.get(player).load(new HealthState().save());
        HealthCapability.get(player).unconscious = true;
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.BY_TREATMENT.get(Treatment.IBUPROFEN).get()));
        check(!player.getMainHandItem().use(helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND).getResult().consumesAction(), "Swallows while unconscious");
        HealthCapability.get(player).load(new HealthState().save());
        helper.succeed();
    }

    /** Sticks hold a leg if something ties them, a strap wants a stick, a wet torch burns nothing, and the real thing always comes first. */
    @GameTest(template = EMPTY)
    public static void whatIsAtHandWillDo(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        HealthState s = HealthCapability.get(player);
        BodyPart shin = BodyPart.LEFT_SHIN;
        s.limb(shin).fracture = 60;
        s.limb(shin).bleed = 0.4F;
        s.limb(shin).skin = 60;
        check(!Network.has(player, Treatment.SPLINT), "A splint out of nothing");
        ItemStack sticks = new ItemStack(Items.STICK, 4), string = new ItemStack(Items.STRING, 4);
        player.getInventory().setItem(3, sticks);
        float loose = Improvised.quality(player, sticks, Treatment.SPLINT);
        player.getInventory().setItem(4, string);
        float tied = Improvised.quality(player, sticks, Treatment.SPLINT);
        check(loose > 0 && tied > loose * 1.5F && tied < 0.8F, "Sticks are worth " + loose + " loose and " + tied + " tied");
        check(Network.find(player.getInventory(), Treatment.SPLINT) == sticks && Network.treat(player, player, shin, Treatment.SPLINT, 1, 1, Network.Work.DONE), "Refused the sticks");
        check(s.limb(shin).splint && Math.abs(s.limb(shin).fit - tied) < 0.01F && sticks.getCount() == 3 && string.getCount() == 3, "Fits " + s.limb(shin).fit + ", left " + sticks + string);
        check(Network.treat(player, player, shin, Treatment.TOURNIQUET, 1, 1, Network.Work.DONE) && s.limb(shin).tourniquet && string.getCount() == 2 && sticks.getCount() == 2, "String and a stick hold no blood");

        player.getInventory().setItem(5, new ItemStack(Items.WHITE_WOOL));
        float dirt = s.limb(shin).dirt;
        check(Network.treat(player, player, shin, Treatment.RIPPED_DRESSING, 1, 1, Network.Work.DONE) && s.limb(shin).dressing > 0.2F && s.limb(shin).dressing < 0.5F && s.limb(shin).dirt > dirt, "Wool dresses to " + s.limb(shin).dressing);
        ItemStack real = new ItemStack(ModItems.BY_TREATMENT.get(Treatment.SPLINT).get());
        player.getInventory().setItem(9, real);
        check(Network.find(player.getInventory(), Treatment.SPLINT) == real, "Sticks before a splint");

        player.getInventory().setItem(6, new ItemStack(Items.HONEY_BOTTLE));
        check(Network.treat(player, player, shin, Treatment.ANTISEPTIC, 1, 1, Network.Work.DONE) && s.limb(shin).antiseptic > 200 && s.limb(shin).antiseptic < 400 && player.getInventory().countItem(Items.GLASS_BOTTLE) == 1, "Honey keeps it clean for " + s.limb(shin).antiseptic);
        ItemStack torch = new ItemStack(Items.TORCH);
        player.getInventory().setItem(7, torch);
        s.limb(shin).bleed = 0.4F;
        check(Network.treat(player, player, shin, Treatment.CAUTERY, 1, 1, Network.Work.DONE) && s.limb(shin).bleed < 0.25F && s.limb(shin).burn > 15 && torch.isEmpty(), "Burned shut to " + s.limb(shin).bleed);
        ItemStack shears = new ItemStack(Items.SHEARS), worn = new ItemStack(Items.SHEARS);
        worn.setDamageValue(worn.getMaxDamage() - 1);
        check(Improvised.quality(player, worn, Treatment.FORCEPS) < Improvised.quality(player, shears, Treatment.FORCEPS) * 0.6F, "Worn shears are as good as new ones");
        check(Improvised.quality(player, new ItemStack(ModItems.PARTS.get("needle").get()), Treatment.SUTURE) > 0, "Needle and string sew nothing");
        player.getInventory().clearContent();
        check(Improvised.quality(player, new ItemStack(ModItems.PARTS.get("needle").get()), Treatment.SUTURE) == 0, "A needle sews without thread");
        for (Treatment treatment : Treatment.ALL) check(Improvised.quality(player, new ItemStack(Items.DIRT), treatment) == 0, "Dirt is a " + treatment);

        s.load(new HealthState().save());
        player.setShiftKeyDown(true);
        check(Improvised.meant(player, player, new ItemStack(Items.SNOWBALL)) == null && Improvised.meant(player, player, new ItemStack(Items.STRING)) == null, "A healthy body wants treatment");
        s.limb(shin).swelling = 40;
        check(Improvised.meant(player, player, new ItemStack(Items.SNOWBALL)) == shin, "Nobody cools a swollen leg");
        player.setShiftKeyDown(false);
        check(Improvised.meant(player, player, new ItemStack(Items.SNOWBALL)) == null, "Snowballs cannot be thrown any more");
        helper.succeed();
    }

    /** A herb grows on any soil and faster on a field, gives itself back, more of it in flower, and what is made of it differs from cup to cup. */
    @GameTest(template = EMPTY)
    public static void herbsGrowBack(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        ModItems.HERBS.forEach((name, herb) -> {
            Block plant = com.catastrophic.world.ModPlants.HERBS.get(name).get();
            for (Block soil : new Block[] {Blocks.GRASS_BLOCK, Blocks.FARMLAND}) {
                level.setBlock(at.below(), soil.defaultBlockState(), 2);
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                ServerPlayer gardener = player(helper);
                ItemStack sprig = new ItemStack(herb.get());
                gardener.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sprig);
                sprig.useOn(new net.minecraft.world.item.context.UseOnContext(gardener, net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.phys.BlockHitResult(at.below().getCenter().add(0, 0.5, 0), net.minecraft.core.Direction.UP, at.below(), false)));
                check(level.getBlockState(at).is(plant), name + " cannot be planted on " + soil);
            }
            int young = 0, ripe = 0;
            for (int stage = 0; stage < 3; stage++) {
                check(((net.minecraft.world.level.block.BonemealableBlock) plant).isValidBonemealTarget(level, at, level.getBlockState(at), false), name + " stops at " + stage);
                for (ItemStack each : Block.getDrops(level.getBlockState(at), level, at, null)) young += each.getCount();
                ((net.minecraft.world.level.block.BonemealableBlock) plant).performBonemeal(level, level.random, at, level.getBlockState(at));
            }
            for (int i = 0; i < 20; i++) for (ItemStack each : Block.getDrops(level.getBlockState(at), level, at, null)) ripe += each.is(herb.get()) ? each.getCount() : 0;
            check(young == 3 && ripe >= 40 && ripe <= 60, name + " gives " + young + " in three stages and " + ripe + " in twenty harvests");
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        });
        level.setBlock(at.below(), Blocks.AIR.defaultBlockState(), 2);
        float least = 99, most = 0;
        RandomSource random = RandomSource.create(1);
        for (int i = 0; i < 40; i++) {
            HealthState s = new HealthState();
            s.limb(BodyPart.LEFT_SHIN).bleed = 1;
            Treatment.YARROW_POULTICE.apply(s, BodyPart.LEFT_SHIN, 1, 1, random);
            least = Math.min(least, s.limb(BodyPart.LEFT_SHIN).bleed);
            most = Math.max(most, s.limb(BodyPart.LEFT_SHIN).bleed);
        }
        check(least > 0.35F && most > least + 0.2F && most < 0.85F, "Yarrow leaves between " + least + " and " + most);
        ItemStack mortar = new ItemStack(ModItems.PARTS.get("mortar_and_pestle").get());
        check(mortar.getCraftingRemainingItem().getDamageValue() == 1, "The mortar is gone");
        mortar.setDamageValue(mortar.getMaxDamage() - 1);
        check(mortar.getCraftingRemainingItem().isEmpty(), "The mortar never breaks");
        helper.succeed();
    }

    /** The place for v1.5: whatever is registered for a creature is asked after the wound, and only for that creature. */
    @GameTest(template = EMPTY)
    public static void creaturesCanLeaveASignature(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        int[] asked = new int[1];
        var type = net.minecraft.world.entity.EntityType.SILVERFISH;
        com.catastrophic.server.Signatures.set(type, (body, part, amount, random) -> asked[0]++);
        try {
            for (var each : List.of(type, net.minecraft.world.entity.EntityType.ENDERMITE)) {
                var creature = (net.minecraft.world.entity.LivingEntity) each.create(helper.getLevel());
                player.invulnerableTime = 0;
                player.hurt(helper.getLevel().damageSources().mobAttack(creature), 2);
            }
        } finally {
            com.catastrophic.server.Signatures.set(type, null);
        }
        check(asked[0] == 1, "Asked " + asked[0] + " times");
        helper.succeed();
    }

    /** The year is warmest in midsummer, coldest in midwinter, and has no jump at its end. */
    @GameTest(template = EMPTY)
    public static void theYearHasSeasons(GameTestHelper helper) {
        check(Math.abs(Seasons.warmth(0.375F, false) - 6) < 0.1F && Math.abs(Seasons.warmth(0.875F, false) + 10) < 0.1F, "Summer or winter is wrong");
        check(Seasons.warmth(0.5F, true) > 2 && Seasons.warmth(0, true) < -1, "The dry season is not the warm one");
        for (boolean tropical : new boolean[] {false, true}) check(Math.abs(Seasons.warmth(0, tropical) - Seasons.warmth(1, tropical)) < 0.01F, "New year jumps");
        helper.succeed();
    }

    /** Everything that burns warms, only torches do not. */
    @GameTest(template = EMPTY)
    public static void whatBurnsWarms(GameTestHelper helper) {
        var lit = net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;
        for (Block block : new Block[] {Blocks.FURNACE, Blocks.SMOKER, Blocks.BLAST_FURNACE, Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE, Blocks.CANDLE, Blocks.REDSTONE_LAMP}) {
            check(Climate.warmthOf(block.defaultBlockState().setValue(lit, true)) > 0, block + " burns and does not warm");
            check(Climate.warmthOf(block.defaultBlockState().setValue(lit, false)) == 0, block + " warms without burning");
        }
        for (Block block : new Block[] {Blocks.FIRE, Blocks.SOUL_FIRE, Blocks.LAVA, Blocks.LAVA_CAULDRON, Blocks.MAGMA_BLOCK, Blocks.BREWING_STAND, Blocks.LANTERN})
            check(Climate.warmthOf(block.defaultBlockState()) > 0, block + " does not warm");
        for (Block block : new Block[] {Blocks.TORCH, Blocks.WALL_TORCH, Blocks.SOUL_TORCH, Blocks.SOUL_WALL_TORCH, Blocks.REDSTONE_TORCH, Blocks.REDSTONE_WALL_TORCH, Blocks.GLOWSTONE, Blocks.STONE})
            check(Climate.warmthOf(block.defaultBlockState()) == 0, block + " warms");
        helper.succeed();
    }

    /** A few days on bread alone show, a mixed table does not, and a fight on an empty stomach ends with shaking hands. */
    @GameTest(template = EMPTY)
    public static void foodIsMoreThanAFullStomach(GameTestHelper helper) {
        var level = helper.getLevel();
        Item[][] tables = {{Items.BREAD}, {Items.COOKED_BEEF}, {Items.BREAD, Items.COOKED_BEEF, Items.APPLE}};
        for (int table = 0; table < tables.length; table++) {
            HealthState s = new HealthState();
            for (int i = 0; i < 8 * 2400; i++) { // Eight days, a meal every five minutes.
                s.hydration = s.energy = 100;
                s.awake = 0;
                if (i % 600 == 0) Nutrition.of(new ItemStack(tables[table][i / 600 % tables[table].length])).forEach(s::feed);
                Physiology.step(s, new Physiology.Surroundings(true, 0.2F, 0.9F, false, 0), null);
            }
            boolean scurvy = Condition.SCURVY.severity(s) > 0, wasting = Condition.WASTING.severity(s) > 0;
            LOGGER.info("Eight days at table {} leave {}", table, Arrays.stream(Nutrient.ALL).map(each -> each + " " + s.nutrient(each)).toList());
            check(scurvy == (table < 2) && wasting == (table == 0), "Table " + table + " gives scurvy=" + scurvy + " wasting=" + wasting);
            check(!s.isDead() && !s.unconscious, "Food alone killed at table " + table);
            HealthState copy = new HealthState();
            copy.load(s.save());
            for (Nutrient each : Nutrient.ALL) check(copy.nutrient(each) == s.nutrient(each), each + " was not saved");
        }
        HealthState s = new HealthState(), old = new HealthState();
        for (int i = 0; i < 12 * 120; i++) Physiology.step(s, new Physiology.Surroundings(true, 1, 0.1F, false, 0), null);
        check(Condition.LOW_SUGAR.severity(s) > 0 && s.tremor() > new HealthState().tremor(), "A long fight leaves sugar at " + s.nutrient(Nutrient.SUGAR));
        var tag = s.save();
        tag.remove("nutrients");
        old.load(tag);
        check(old.nutrient(Nutrient.IRON) == 75, "An older body wakes up starved");
        for (Item item : ForgeRegistries.ITEMS) {
            ItemStack stack = new ItemStack(item);
            if (stack.isEdible() && !(item instanceof MedicalItem)) check(!Nutrition.of(stack).isEmpty(), item + " feeds nothing");
        }
        helper.succeed();
    }

    /** Whoever does not sleep closes the eyes for a moment, again and again, and stays on their feet. */
    @GameTest(template = EMPTY)
    public static void nobodyFaintsFromTiredness(GameTestHelper helper) {
        for (float days : new float[] {4, 6, 8}) {
            HealthState s = new HealthState();
            RandomSource random = RandomSource.create(3);
            int nods = 0;
            for (int i = 0; i < 10 * 120; i++) {
                s.awake = days * HealthState.DAY;
                s.hydration = 100;
                s.episode = null;
                s.brain.seizure = 0;
                Physiology.step(s, REST, random);
                if (s.events.contains(MedicalEvent.NODDED_OFF)) nods++;
                check(!s.events.contains(MedicalEvent.FAINTED) && !s.unconscious, "Faints after " + days + " days without sleep");
                s.events.clear();
            }
            LOGGER.info("{} days without sleep close the eyes {} times in ten minutes", days, nods);
            check(nods > 0 && nods < 60, days + " days without sleep close the eyes " + nods + " times");
        }
        helper.succeed();
    }

    /** Every wild plant grows in some biome, stands only where it can, and gives something. */
    @GameTest(template = EMPTY)
    public static void plantsGrowWild(GameTestHelper helper) throws IOException {
        var level = helper.getLevel();
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        var texts = lang();
        for (var plant : com.catastrophic.world.ModPlants.BLOCKS.getEntries()) {
            ResourceLocation id = plant.getId();
            var feature = net.minecraft.resources.ResourceKey.create(Registries.PLACED_FEATURE, id);
            int homes = 0;
            for (var biome : biomes.holders().toList()) {
                boolean grows = biome.value().getGenerationSettings().features().stream().anyMatch(step -> step.stream().anyMatch(each -> each.is(feature)));
                check(grows == biome.is(net.minecraft.tags.TagKey.create(Registries.BIOME, new ResourceLocation(id.getNamespace(), "has_" + id.getPath()))), id + " in " + biome.key().location() + ": " + grows);
                if (grows) homes++;
            }
            check(homes > 0, id + " grows nowhere");
            check(texts.has("block.catastrophic." + id.getPath()), "No name for " + id);
            var state = plant.get().defaultBlockState();
            check(!state.canSurvive(level, at), id + " stands in the air");
            boolean tree = state.hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
            var host = !tree ? id.getPath().equals("wild_peyote") ? Blocks.SAND : Blocks.GRASS_BLOCK : id.getPath().equals("wild_yopo") ? Blocks.ACACIA_LOG : Blocks.JUNGLE_LOG;
            level.setBlockAndUpdate(tree ? at.south() : at.below(), host.defaultBlockState());
            check(state.canSurvive(level, at), id + " does not like " + host);
            if (tree) {
                var hanging = net.minecraft.world.level.block.state.properties.BlockStateProperties.HANGING;
                check(!state.setValue(hanging, true).canSurvive(level, at), id + " hangs from nothing");
                for (int up = 1; up < 4; up++) level.setBlock(at.south().above(up), host.defaultBlockState(), 2);
                for (int x = -1; x < 2; x++) level.setBlock(at.offset(x, 3, -1), Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 2);
                var configured = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(id);
                boolean placed = false; // It tries places at random, and here is far less of a tree than in a forest.
                for (int seed = 0; seed < 4; seed++) placed |= configured.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), at);
                check(placed, id + " finds no trunk");
                int hung = 0, below = 0;
                for (BlockPos each : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 3, 2))) if (level.getBlockState(each).is(plant.get())) {
                    if (level.getBlockState(each).getValue(hanging)) below++;
                    else hung++;
                    level.setBlock(each, Blocks.AIR.defaultBlockState(), 2);
                }
                for (int up = 1; up < 4; up++) level.setBlock(at.south().above(up), Blocks.AIR.defaultBlockState(), 2);
                for (int x = -1; x < 2; x++) level.setBlock(at.offset(x, 3, -1), Blocks.AIR.defaultBlockState(), 2);
                check(hung > 0 && below > 0, id + " grows " + hung + " times beside the bark and hangs " + below + " times");
            }
            level.setBlockAndUpdate(at, state);
            var drops = net.minecraft.world.level.block.Block.getDrops(state, level, at, null);
            check(drops.size() == 1 && drops.get(0).is(state.getCloneItemStack(null, level, at, null).getItem()), id + " gives " + drops);
            level.setBlockAndUpdate(tree ? at.south() : at.below(), Blocks.AIR.defaultBlockState());
            check(level.getBlockState(at).isAir(), id + " stays without its host");
        }
        helper.succeed();
    }

    /** Lays the recipe out on a table, so that one that is already taken by something else shows. */
    private static void craft(GameTestHelper helper, ResourceLocation id) {
        var recipe = helper.getLevel().getRecipeManager().byKey(id).orElse(null);
        check(recipe instanceof ShapedRecipe, "No recipe for " + id);
        ShapedRecipe shaped = (ShapedRecipe) recipe;
        var table = new TransientCraftingContainer(new AbstractContainerMenu(null, -1) {
            @Override
            public ItemStack quickMoveStack(Player player, int slot) {
                return ItemStack.EMPTY;
            }

            @Override
            public boolean stillValid(Player player) {
                return true;
            }
        }, 3, 3);
        for (int i = 0; i < shaped.getIngredients().size(); i++) {
            var ingredient = shaped.getIngredients().get(i);
            if (ingredient.isEmpty()) continue;
            check(ingredient.getItems().length > 0 && !ingredient.getItems()[0].is(Items.BARRIER), "Nothing fits into " + id);
            table.setItem(i / shaped.getWidth() * 3 + i % shaped.getWidth(), ingredient.getItems()[0].copy());
        }
        var made = helper.getLevel().getRecipeManager().getRecipesFor(RecipeType.CRAFTING, table, helper.getLevel());
        check(made.size() == 1 && made.get(0).getId().equals(id), id + " crafts " + made.stream().map(Recipe::getId).toList());
        check(helper.getLevel().getServer().getAdvancements().getAdvancement(id.withPrefix("recipes/")) != null, id + " never shows in the recipe book");
    }

    /** Minutes until something is true, or -1. */
    private static float minutesUntil(HealthState s, Physiology.Surroundings around, float limit, Predicate<HealthState> done) {
        RandomSource random = RandomSource.create(11);
        for (float t = 0; t < limit * 60; t += Physiology.STEP) {
            if (done.test(s)) return t / 60;
            Physiology.step(s, around, random);
        }
        return -1;
    }

    @GameTest(template = EMPTY)
    public static void waterInTheLungsKillsAndLeavesItsMark(GameTestHelper helper) {
        HealthState s = new HealthState();
        float dead = minutesUntil(s, UNDER_WATER, 5, HealthState::isDead);
        check(dead > 0.4F && dead < 4, "Drowned after " + dead + " minutes");
        check(s.deathCause() == DeathCause.DROWNING, "Drowning is called " + s.deathCause());

        HealthState saved = new HealthState();
        saved.lungWater = saved.soaked = 50;
        check(minutesUntil(saved, REST, 3, h -> h.lungWater <= 0) > 0, "The water never comes up: " + saved.lungWater);
        check(!saved.isDead() && saved.lungEdema < 10, "Out of the water and already dying");
        check(minutesUntil(saved, REST, 12, h -> Condition.LUNG_EDEMA.severity(h) > 0) > 0, "Nothing follows: " + saved.lungEdema);
        HealthState copy = new HealthState();
        copy.load(saved.save());
        check(copy.lungEdema == saved.lungEdema && copy.soaked == saved.soaked, "The lungs were not saved");

        HealthState out = new HealthState();
        out.unconscious = true;
        out.lungWater = 40;
        for (int i = 0; i < 20; i++) out.pushChest(true, RandomSource.create(i));
        check(out.lungWater < 15, "Pushing on the chest leaves " + out.lungWater);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void nobodyLivesWithoutSleep(GameTestHelper helper) {
        HealthState s = new HealthState();
        minutesUntil(s, REST, 2 * 20, h -> false);
        check(!s.isDead() && Condition.SLEEP_DEPRIVATION.severity(s) == 0, "Two days are already too much");
        minutesUntil(s, REST, 20, h -> false);
        int early = Condition.SLEEP_DEPRIVATION.severity(s);
        check(early > 0 && !s.isDead(), "Three days leave no trace");
        for (int seed = 0; seed < 4; seed++) {
            HealthState worn = new HealthState();
            worn.awake = 8 * HealthState.DAY;
            RandomSource random = RandomSource.create(seed);
            check(Condition.SLEEP_DEPRIVATION.severity(worn) > early, "Eight days are like three");
            float minutes = 0;
            for (; minutes < 80 && !worn.isDead(); minutes += Physiology.STEP / 60) Physiology.step(worn, REST, random);
            float days = 8 + minutes / 20;
            LOGGER.info("Without sleep, seed {} died after {} days of {}", seed, days, worn.deathCause());
            check(worn.isDead() && days >= 8.9F && days <= 11.5F, "Without sleep dead after " + days + " days");
            check(worn.deathCause() == DeathCause.SLEEPLESSNESS, "Sleeplessness is called " + worn.deathCause());
        }
        HealthState slept = new HealthState();
        slept.awake = 6 * HealthState.DAY;
        for (int i = 0; i < 12; i++) Physiology.step(slept, IN_BED, null);
        check(slept.daysAwake() < 2, "A night does not help");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void heartsFollowTheBody(GameTestHelper helper) {
        HealthState s = new HealthState();
        check(s.overall() > 0.999F, "A healthy body should have full hearts: " + s.overall());
        s.blood = 3;
        float bled = s.overall();
        check(bled < 0.75F && bled > 0.2F, "Hearts after heavy blood loss: " + bled);
        s.arrested = true;
        check(s.overall() <= 0.05F, "Hearts without a pulse: " + s.overall());
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void aLapseLosesTimeButNotItems(GameTestHelper helper) {
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        BlockPos start = helper.absolutePos(new BlockPos(1, 2, 1));
        // High above everything: a floor with an edge all around, a pool of lava and a wall.
        BlockPos high = start.above(40);
        for (BlockPos at : BlockPos.betweenClosed(high.offset(-4, -1, -4), high.offset(4, -1, 4))) helper.getLevel().setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(high.offset(2, -1, 1), Blocks.LAVA.defaultBlockState());
        for (int i = -4; i < 2; i++) for (int y = 0; y < 2; y++) helper.getLevel().setBlockAndUpdate(high.offset(i, y, -2), Blocks.STONE.defaultBlockState());
        float farthest = 0;
        for (int way = 0; way < 24; way++) {
            var random = net.minecraft.util.RandomSource.create(way);
            var at = net.minecraft.world.phys.Vec3.atBottomCenterOf(high);
            float yaw = way * 15;
            for (int i = 0; i < 120; i++) {
                if (i % 15 == 0) yaw += random.nextFloat() * 50 - 25;
                float next = Lapse.heading(helper.getLevel(), at, yaw);
                if (Float.isNaN(next)) break;
                yaw = next;
                at = at.add(net.minecraft.world.phys.Vec3.directionFromRotation(0, yaw).scale(0.16));
                BlockPos under = BlockPos.containing(at).below();
                check(helper.getLevel().getBlockState(under).is(Blocks.STONE) && helper.getLevel().getBlockState(under.above()).isAir(), "Walked somewhere deadly: " + under.subtract(high));
                farthest = Math.max(farthest, (float) at.distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(high)));
            }
        }
        check(farthest > 2, "Never went anywhere: " + farthest);
        for (BlockPos at : BlockPos.betweenClosed(high.offset(-4, -1, -4), high.offset(4, 1, 4))) helper.getLevel().setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        var stands = player.position();
        player.getInventory().clearContent();
        for (int i = 0; i < 9; i++) player.getInventory().setItem(i, new ItemStack(Items.DIRT, i + 1));
        HealthState s = new HealthState();
        s.brain.amnesia = 100;
        for (int i = 0; i < 20; i++) Lapse.happen(player, s);
        check(player.position().equals(stands), "The server moved the player");
        int dirt = player.getInventory().countItem(Items.DIRT);
        check(dirt == 45, "Items were lost: " + dirt);
        helper.succeed();
    }

    /** Every wave goes deeper than the one before, there are never more than six, the sixth is the deepest there is, and no journey is like the last. */
    @GameTest(template = EMPTY)
    public static void journeysComeInWaves(GameTestHelper helper) {
        for (Journey journey : Journey.ALL) {
            java.util.Set<List<Integer>> kinds = new java.util.HashSet<>();
            for (int seed = 0; seed < 6; seed++) {
                HealthState s = new HealthState();
                s.travel(journey, RandomSource.create(seed));
                RandomSource random = RandomSource.create(4);
                List<Float> peaks = new java.util.ArrayList<>();
                List<Integer> lengths = new java.util.ArrayList<>();
                boolean quiet = true;
                for (int i = 0; i < 3600 && s.travelling(); i++) {
                    Physiology.step(s, REST, random);
                    if (i == 100) { // Whoever leaves the game on the way comes back on the way.
                        HealthState again = new HealthState();
                        again.load(s.save());
                        check(again.travelling() == s.travelling() && Math.abs(again.tripDepth() - s.tripDepth()) < 0.01F && again.tripSeed == s.tripSeed, journey + " is forgotten by a save");
                    }
                    float depth = s.tripDepth();
                    if (depth > 0 && quiet) {
                        peaks.add(0F);
                        lengths.add(Math.round(s.tripLength));
                    }
                    quiet = depth <= 0;
                    if (!quiet) peaks.set(peaks.size() - 1, Math.max(peaks.get(peaks.size() - 1), depth));
                }
                check(!s.travelling(), journey + " never ends");
                check(!peaks.isEmpty() && peaks.size() <= Journey.MOST_WAVES, journey + " came in " + peaks);
                for (int i = 1; i < peaks.size(); i++) check(peaks.get(i) > peaks.get(i - 1), journey + " does not get deeper: " + peaks);
                if (journey == Journey.IBOGAINE && peaks.size() == 6) check(peaks.get(5) > 1.5F, "The sixth wave: " + peaks);
                check(lengths.stream().allMatch(each -> each >= 50), journey + " is over too soon: " + lengths);
                kinds.add(lengths);
            }
            check(kinds.size() >= 5, journey + " is always the same: " + kinds);
        }
        HealthState more = new HealthState();
        more.travel(Journey.YOPO, RandomSource.create(1));
        more.travel(Journey.YOPO, RandomSource.create(1));
        int waves = 0;
        for (int i = 0; i < 3600 && more.travelling(); i++) {
            int before = more.wave;
            Physiology.step(more, REST, RandomSource.create(i));
            if (more.wave > before) waves++;
        }
        check(waves >= 1, "More on the way brings nothing");
        helper.succeed();
    }

    /** Fear on a journey takes strength, brings crises even on the way, and leaves with the last of the drug. */
    @GameTest(template = EMPTY)
    public static void journeysCanBringPanic(GameTestHelper helper) {
        int scared = 0;
        for (int seed = 0; seed < 300; seed++) {
            HealthState s = new HealthState();
            s.travel(Journey.PSILOCYBIN, RandomSource.create(seed));
            for (int i = 0; i < 3600 && s.travelling(); i++) Physiology.step(s, REST, null);
            if (s.panicking) scared++;
        }
        check(scared > 60 && scared < 180, "Panic on " + scared + " of 300 journeys");

        HealthState calm = new HealthState(), s = new HealthState();
        for (HealthState each : List.of(calm, s)) {
            each.travel(Journey.PSILOCYBIN, RandomSource.create(1));
            each.panicking = each == s;
        }
        check(calm.armFunction(true) > 0.8F && s.armFunction(true) < 0.6F && s.legFunction() < 0.6F, "Strength on a journey: " + calm.armFunction(true) + ", in panic " + s.armFunction(true));
        RandomSource random = RandomSource.create(3);
        boolean attack = false;
        for (int i = 0; i < 480 && !attack; i++) {
            Physiology.step(s, REST, random);
            attack = s.episode == Episode.PANIC && s.travelling();
        }
        check(attack, "No panic attack in four minutes");
        HealthState again = new HealthState();
        again.load(s.save());
        check(again.panicking && again.dread() == s.dread(), "A save takes the fear away");
        again.addDrug(Drug.DIAZEPAM, 60);
        for (int i = 0; i < 60; i++) Physiology.step(again, REST, null);
        check(again.dread() < 0.3F, "Diazepam leaves " + again.dread() + " of the fear");
        for (int i = 0; i < 20000 && s.panicking; i++) {
            check(s.travelling() || s.drug(Drug.PSYCHEDELIC) > 0.4F, "Panic outlives the drug");
            Physiology.step(s, REST, null);
        }
        check(!s.panicking && s.armFunction(true) > 0.95F, "Panic never ends, strength " + s.armFunction(true));
        helper.succeed();
    }

    /** What is in the blood has the name of what was given, not of its family. */
    @GameTest(template = EMPTY)
    public static void bloodKnowsNames(GameTestHelper helper) {
        HealthState s = new HealthState();
        for (Treatment each : List.of(Treatment.MORPHINE, Treatment.CODEINE, Treatment.LYSERGIDE, Treatment.KETOROLAC)) each.apply(s, BodyPart.LEFT_FOREARM, 1, 1, RandomSource.create(1));
        for (int i = 0; i < 40; i++) Physiology.step(s, REST, null);
        HealthState again = new HealthState();
        again.load(s.save());
        for (HealthState body : List.of(s, again)) {
            List<String> names = body.taken().stream().map(each -> each.label().getString()).toList();
            for (Treatment each : List.of(Treatment.MORPHINE, Treatment.CODEINE, Treatment.LYSERGIDE, Treatment.KETOROLAC)) check(names.contains(each.label().getString()), each + " is not in " + names);
            check(names.size() == 4, "Too much in " + names);
        }
        helper.succeed();
    }

    /** Against pain without an opioid: it helps, and nobody stops breathing. */
    @GameTest(template = EMPTY)
    public static void nonOpioidsLeaveTheBreath(GameTestHelper helper) {
        for (Treatment each : new Treatment[] {null, Treatment.NAPROXEN, Treatment.KETOROLAC, Treatment.METAMIZOLE, Treatment.NITROUS_OXIDE, Treatment.PARACETAMOL}) {
            float[] pain = new float[2], breath = new float[2];
            for (int k = 0; k < 2; k++) {
                HealthState s = new HealthState();
                s.limb(BodyPart.LEFT_THIGH).fracture = 60;
                s.limb(BodyPart.LEFT_THIGH).muscle = 50;
                if (k == 1 && each != null) each.apply(s, BodyPart.LEFT_FOREARM, 1, each.measured() ? 2 : 1, RandomSource.create(1));
                for (int i = 0; i < 50; i++) Physiology.step(s, REST, null);
                pain[k] = s.pain;
                breath[k] = s.respiration;
            }
            check(each == null ? pain[0] > 5 : pain[1] < pain[0] - 3, each + " leaves the pain at " + pain[1] + " of " + pain[0]);
            check(breath[1] > 10, each + " leaves " + breath[1] + " breaths");
        }
        helper.succeed();
    }

    /** What the server sends when its rules change is what its players' games can read. */
    @GameTest(template = EMPTY)
    public static void rulesTravelWhole(GameTestHelper helper) {
        for (var each : net.minecraftforge.fml.config.ConfigTracker.INSTANCE.configSets().get(net.minecraftforge.fml.config.ModConfig.Type.SERVER)) {
            if (each.getSpec() != com.catastrophic.Config.SPEC) continue;
            var read = com.electronwill.nightconfig.toml.TomlFormat.instance().createParser().parse(new java.io.ByteArrayInputStream(com.catastrophic.network.Network.rules(each)));
            check(com.catastrophic.Config.SPEC.isCorrect(read), "Players would correct what the server says");
            check(read.get("players.mayReduceEffects") instanceof Boolean && read.get("jade.forgets") instanceof Boolean && ((Number) read.get("drugs.psychedelicWaves")).intValue() == com.catastrophic.Config.WAVES.get(), "Rules are missing");
            helper.succeed();
            return;
        }
        check(false, "The rules are not registered");
    }

    /** Every chapter has its text, every drawing in a text is there, and every reference leads somewhere. */
    @GameTest(template = EMPTY)
    public static void theManualIsComplete(GameTestHelper helper) throws IOException {
        java.util.Map<String, List<String>> parts = java.util.Map.of("instructions", MedicalManualItem.INSTRUCTIONS, "equipment", MedicalManualItem.EQUIPMENT,
                "procedure", MedicalManualItem.PROCEDURES.stream().map(each -> each.name().toLowerCase(Locale.ROOT)).toList(),
                "medicine", MedicalManualItem.MEDICINES.stream().map(each -> each.name().toLowerCase(Locale.ROOT)).toList());
        var texts = lang();
        parts.forEach((part, chapters) -> {
            for (String chapter : chapters) {
                String key = "manual.catastrophic." + part + "." + chapter + ".text";
                check(texts.has(key), "No text for " + key);
                for (String line : texts.get(key).getAsString().split("\n")) {
                    if (line.startsWith("@")) check(Catastrophic.class.getResource("/assets/catastrophic/textures/manual/" + line.substring(1) + ".png") != null, key + " has no drawing " + line);
                    if (!line.startsWith(">")) continue;
                    String to = line.substring(1);
                    int dot = to.indexOf('.');
                    check(parts.getOrDefault(dot < 0 ? "instructions" : to.substring(0, dot), List.of()).contains(to.substring(dot + 1)), key + " leads nowhere: " + to);
                }
                if (part.equals("equipment") || part.equals("medicine")) check(Catastrophic.class.getResource("/assets/catastrophic/textures/manual/item/" + chapter + ".png") != null, "No drawing of " + chapter);
            }
        });
        for (Treatment treatment : Treatment.ALL) {
            if (!treatment.hasItem() || treatment.opiate() || treatment.psychedelic() || MedicalManualItem.MEDICINES.contains(treatment)) continue;
            check(MedicalManualItem.EQUIPMENT.contains(treatment.name().toLowerCase(Locale.ROOT)), treatment + " is not in the manual");
        }
        helper.succeed();
    }

    /** Whoever leaves the game comes back to the body they left, down to the last number. Every field is filled, so a new one that is not saved fails here. */
    @GameTest(template = EMPTY)
    public static void leavingChangesNothing(GameTestHelper helper) throws IllegalAccessException {
        ServerPlayer before = player(helper), after = player(helper);
        HealthState s = HealthCapability.get(before), again = HealthCapability.get(after);
        RandomSource random = RandomSource.create(7);
        s.travel(Journey.AYAHUASCA, random);
        fill(s, random);
        fill(s.brain, random);
        for (LimbState limb : s.limbs()) fill(limb, random);
        CompoundTag file = new CompoundTag();
        s.begin(Episode.PANIC);
        before.saveWithoutId(file);
        after.load(file);
        compare(s, again);
        compare(s.brain, again.brain);
        for (BodyPart part : BodyPart.ALL) compare(s.limb(part), again.limb(part));
        FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer()), full = new FriendlyByteBuf(Unpooled.buffer());
        packet.writeNbt(new HealthState().save());
        full.writeNbt(s.save());
        LOGGER.info("A body takes {} bytes when healthy, {} at its worst", packet.readableBytes(), full.readableBytes());
        check(packet.readableBytes() < 2000, "A healthy body takes " + packet.readableBytes() + " bytes");
        HealthState old = new HealthState();
        CompoundTag older = old.save();
        older.putFloat("dependence", 60);
        old.load(older);
        check(old.habit(Drug.OPIOID) == 60, "An addiction from an older version is gone");
        helper.succeed();
    }

    private static final Set<String> NEVER_SAVED = Set.of("busy", "ended", "endedWell", "fatal", "giving", "record", "events", "limbs", "brain", "sources", "episode", "journey", "pressed");

    private static void fill(Object body, RandomSource random) throws IllegalAccessException {
        for (var field : body.getClass().getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(field.getModifiers()) || NEVER_SAVED.contains(field.getName())) continue;
            field.setAccessible(true);
            if (field.getType() == float.class) field.setFloat(body, 1 + random.nextInt(60) + random.nextFloat());
            else if (field.getType() == int.class) field.setInt(body, 1 + random.nextInt(5));
            else if (field.getType() == boolean.class) field.setBoolean(body, true);
            else if (field.getType() == byte.class) field.setByte(body, (byte) 2);
            else if (field.get(body) instanceof float[] all) for (int i = 0; i < all.length; i++) all[i] = 1 + random.nextInt(60) + random.nextFloat();
            else if (field.getType() == Strain.class) field.set(body, Strain.MUCOR);
            else check(false, "How is " + field + " filled?");
        }
    }

    private static void compare(Object body, Object again) throws IllegalAccessException {
        for (var field : body.getClass().getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(field.getModifiers()) || NEVER_SAVED.contains(field.getName()) && !Set.of("episode", "journey").contains(field.getName())) continue;
            field.setAccessible(true);
            Object was = field.get(body), is = field.get(again);
            check(was instanceof float[] all ? Arrays.equals(all, (float[]) is) : java.util.Objects.equals(was, is), field + " was " + was + " and is " + is);
        }
    }

    /** The tenth dose does far less than the first, the body asks for the next, and a clean week makes up for it. */
    @GameTest(template = EMPTY)
    public static void bodiesGetUsedToDrugs(GameTestHelper helper) {
        for (Drug drug : new Drug[] {Drug.OPIOID, Drug.DIAZEPAM, Drug.AMPHETAMINE, Drug.KETAMINE}) {
            HealthState s = new HealthState();
            float first = 0, last = 0;
            for (int dose = 0; dose < 14; dose++) {
                s.takeDrug(drug, 50);
                float peak = 0;
                for (int i = 0; i < 3 * 120; i++) {
                    s.hydration = s.energy = 100;
                    s.awake = 0;
                    Physiology.step(s, REST, null);
                    peak = Math.max(peak, s.drug(drug));
                }
                if (dose == 0) first = peak;
                for (int i = 0; i < 20000 && s.drug(drug) > 10; i++) {
                    s.hydration = s.energy = 100;
                    s.awake = 0;
                    Physiology.step(s, REST, null);
                }
                last = peak;
            }
            LOGGER.info("{}: the first dose reaches {}, the last {}, habit {}", drug, first, last, s.habit(drug));
            check(last < first * (drug == Drug.KETAMINE ? 0.92F : 0.8F), drug + " never gets weaker: " + first + " and " + last);
            s.setHabit(drug, 80);
            for (int i = 0; i < 6 * 120 * 5 && !s.inWithdrawal(); i++) Physiology.step(s, REST, null);
            check(s.inWithdrawal() && Condition.WITHDRAWAL.severity(s) > 0 && Condition.TOLERANCE.severity(s) > 0, drug + " is not missed");
        }
        HealthState used = new HealthState(), fresh = new HealthState(), other = new HealthState();
        used.setHabit(Drug.PSYCHEDELIC, 80);
        for (HealthState s : new HealthState[] {used, fresh}) {
            s.travel(Journey.LYSERGIDE, RandomSource.create(1));
            for (int i = 0; i < 40; i++) Physiology.step(s, REST, null);
        }
        check(used.tripDepth() < fresh.tripDepth() * 0.6F && used.tripDepth() > 0, "A journey is as deep as ever: " + used.tripDepth() + " and " + fresh.tripDepth());
        float weak = used.tripDepth();
        used.travel(Journey.LYSERGIDE, RandomSource.create(1));
        check(used.tripDepth() > weak, "More does not help");
        other.setHabit(Drug.AMOXICILLIN, 0);
        check(other.potency(Drug.AMOXICILLIN) == 1, "Antibiotics wear out");
        helper.succeed();
    }

    /** Ears come back within a minute, one blow to the head never takes all of them, and it takes many to leave a trace. */
    @GameTest(template = EMPTY)
    public static void earsComeBack(GameTestHelper helper) {
        float loudest = 0;
        for (int seed = 0; seed < 100; seed++) {
            HealthState s = new HealthState();
            Trauma.hit(s, Trauma.Kind.BLUNT, BodyPart.HEAD, 9, false, RandomSource.create(seed));
            loudest = Math.max(loudest, s.deafness);
            check(s.brain.cte < 3, "One blow leaves CTE at " + s.brain.cte);
        }
        check(loudest > 30 && loudest <= 60, "A blow leaves the ears at " + loudest);
        HealthState s = new HealthState();
        s.deafness = 100;
        check(Condition.DEAFNESS.severity(s) == 3, "Not deaf");
        int seconds = 0;
        for (; seconds < 300 && s.deafness > 0; seconds++) for (int i = 0; i < 2; i++) Physiology.step(s, REST, null);
        check(seconds >= 30 && seconds <= 75, "Deaf for " + seconds + " seconds");
        for (int blast = 0; blast < 20; blast++) Trauma.hit(s, Trauma.Kind.BLAST, BodyPart.THORAX, 6, false, RandomSource.create(blast));
        check(s.deafness < HealthState.DEAF, "Small blasts add up to deafness");
        Trauma.hit(s, Trauma.Kind.BLAST, BodyPart.THORAX, 22, false, RandomSource.create(1));
        check(s.deafness >= HealthState.DEAF, "A shell beside the head leaves the ears at " + s.deafness);
        helper.succeed();
    }

    /** Naked in the snow is a matter of time, leather makes it bearable, and a night in winter is cold but kills nobody. */
    @GameTest(template = EMPTY)
    public static void coldIsQuick(GameTestHelper helper) {
        // Air of a snowy plain at noon and at midnight, of plains at midnight in winter, of a desert at noon.
        float[] air = {-3, -11, -1, 40};
        for (float each : air) for (float kept : new float[] {0, 0.68F}) {
            HealthState s = new HealthState();
            float three = 0, lowest = 37;
            int minutes = 0;
            for (; minutes < 12 && !s.isDead(); minutes++) {
                for (int i = 0; i < 120 && !s.isDead(); i++) {
                    s.hydration = 100;
                    Physiology.step(s, new Physiology.Surroundings(true, 0.2F, 1, false, com.catastrophic.health.Climate.push(each, kept, kept * 0.35F, 0.2F)), null);
                }
                if (minutes == 2) three = s.temperature;
                lowest = Math.min(lowest, s.temperature);
            }
            LOGGER.info("Air of {} with {} kept: {} after three minutes, {} at the lowest, {} after {}", each, kept, three, lowest, s.temperature, minutes);
            if (each == -3) check(kept > 0 ? three > 36.4F : three > 35.5F && lowest < 35.8F && lowest > 33, "A snowy plain by day leaves " + three + ", then " + lowest);
            if (each == -11) check(kept > 0 ? lowest > 35.5F : three > 34.5F && lowest < 33.5F, "A snowy plain at night leaves " + lowest);
            if (each == -1) check(kept > 0 ? lowest > 36.3F : lowest > 34.8F, "A winter night on the plains leaves " + lowest);
            if (each == 40) check(three > 37.3F && s.temperature < 40, "A desert leaves " + s.temperature);
        }
        helper.succeed();
    }
}
