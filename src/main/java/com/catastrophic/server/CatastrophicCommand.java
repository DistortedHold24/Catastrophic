package com.catastrophic.server;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.Drug;
import com.catastrophic.health.Episode;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Illness;
import com.catastrophic.health.Journey;
import com.catastrophic.health.LimbState;
import com.catastrophic.health.Lobe;
import com.catastrophic.health.Organ;
import com.catastrophic.health.Strain;
import com.catastrophic.health.Trauma;
import com.catastrophic.network.Network;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** /catastrophic heal &lt;player&gt; and /catastrophic inflict &lt;player&gt; &lt;condition&gt; [part], for operators and testing. */
public final class CatastrophicCommand {
    private static final Map<String, BiConsumer<HealthState, LimbState>> INFLICTIONS = new LinkedHashMap<>();
    private static final SimpleCommandExceptionType UNKNOWN = new SimpleCommandExceptionType(Component.translatable("command.catastrophic.unknown"));

    static {
        INFLICTIONS.put("bleeding", (s, l) -> { l.skin = 40; l.bleed = 0.4F; });
        INFLICTIONS.put("bruise", (s, l) -> l.muscle = 25);
        INFLICTIONS.put("fracture", (s, l) -> l.fracture = 30);
        INFLICTIONS.put("dislocation", (s, l) -> l.dislocation = 100);
        INFLICTIONS.put("shrapnel", (s, l) -> { l.shrapnel++; l.skin = Math.min(l.skin, 60); });
        INFLICTIONS.put("infection", (s, l) -> { l.skin = 40; l.infection = 60; });
        INFLICTIONS.put("severed", (s, l) -> {}); // Replaces the whole limb, so the command does it.
        INFLICTIONS.put("internal_bleeding", (s, l) -> s.internalBleed = 0.2F);
        INFLICTIONS.put("hemothorax", (s, l) -> s.hemothorax = 60);
        INFLICTIONS.put("blood_loss", (s, l) -> s.blood = 3.2F);
        INFLICTIONS.put("thick_blood", (s, l) -> s.viscosity = 80);
        INFLICTIONS.put("fibrillation", (s, l) -> s.fibrillation = 30);
        INFLICTIONS.put("cardiac_arrest", (s, l) -> s.arrested = true);
        INFLICTIONS.put("dehydration", (s, l) -> s.hydration = 12);
        INFLICTIONS.put("low_pressure", (s, l) -> s.takeDrug(Drug.LABETALOL, 160));
        INFLICTIONS.put("high_pressure", (s, l) -> s.takeDrug(Drug.NOREPINEPHRINE, 85));
        INFLICTIONS.put("frostbite", (s, l) -> l.frost = 85);
        for (Journey journey : Journey.ALL) INFLICTIONS.put("trip_" + journey.name().toLowerCase(Locale.ROOT), (s, l) -> s.travel(journey, net.minecraft.util.RandomSource.create()));
        for (Illness illness : Illness.ALL) INFLICTIONS.put(illness.name().toLowerCase(Locale.ROOT), (s, l) -> s.setIllness(illness, 70));
        for (Strain strain : Strain.ALL) INFLICTIONS.put("infected_" + strain.name().toLowerCase(Locale.ROOT), (s, l) -> { l.skin = 40; l.infection = 60; l.strain = strain; });
        INFLICTIONS.put("sepsis", (s, l) -> s.sepsis = 60);
        INFLICTIONS.put("collapsed_lung", (s, l) -> {
            s.setOrgan(Organ.LEFT_LUNG, 30);
            s.pneumothorax = 60;
            s.limb(BodyPart.THORAX).skin = 50;
        });
        INFLICTIONS.put("liver_failure", (s, l) -> s.setOrgan(Organ.LIVER, 5));
        INFLICTIONS.put("poisoned", (s, l) -> s.toxins = 70);
        INFLICTIONS.put("paralysis", (s, l) -> s.setOrgan(Organ.SPINE, 5));
        INFLICTIONS.put("burn", (s, l) -> { l.burn = 70; l.skin = 35; });
        INFLICTIONS.put("necrosis", (s, l) -> { l.necrosis = 45; l.infection = 90; l.skin = 40; });
        INFLICTIONS.put("hypothermia", (s, l) -> s.temperature = 30);
        INFLICTIONS.put("fever", (s, l) -> s.temperature = 41);
        INFLICTIONS.put("concussion", (s, l) -> s.brain.concussion = 65);
        INFLICTIONS.put("hematoma", (s, l) -> s.brain.hematoma = 45);
        INFLICTIONS.put("amnesia", (s, l) -> s.brain.amnesia = 80);
        INFLICTIONS.put("aphasia", (s, l) -> s.brain.aphasia = 80);
        INFLICTIONS.put("seizure", (s, l) -> s.brain.seizure = 12);
        INFLICTIONS.put("cte", (s, l) -> s.brain.cte = 70);
        INFLICTIONS.put("torn_artery", (s, l) -> { l.artery = 0.9F; l.skin = 45; });
        INFLICTIONS.put("eye_injury", (s, l) -> s.leftEye = s.rightEye = 85);
        INFLICTIONS.put("deafness", (s, l) -> s.deafness = 100);
        INFLICTIONS.put("addiction", (s, l) -> s.setHabit(Drug.OPIOID, 80));
        INFLICTIONS.put("swollen_airway", (s, l) -> s.airway = 60);
        INFLICTIONS.put("exhaustion", (s, l) -> s.energy = 8);
        INFLICTIONS.put("sleep_deprivation", (s, l) -> s.awake = 6 * HealthState.DAY);
        INFLICTIONS.put("sleepless_9_days", (s, l) -> s.awake = 9 * HealthState.DAY);
        INFLICTIONS.put("water_in_lungs", (s, l) -> s.lungWater = s.soaked = 55);
        INFLICTIONS.put("lung_edema", (s, l) -> s.lungEdema = 60);
        INFLICTIONS.put("pneumonia", (s, l) -> s.pneumonia = 60);
        INFLICTIONS.put("brain_swelling", (s, l) -> s.brain.edema = 60);
        INFLICTIONS.put("torn_nerves", (s, l) -> s.brain.axonal = 60);
        INFLICTIONS.put("skull_leak", (s, l) -> s.brain.leak = 60);
        INFLICTIONS.put("lasting_delirium", (s, l) -> s.brain.delirium = 80);
        for (Lobe lobe : Lobe.ALL) INFLICTIONS.put(lobe.name().toLowerCase(Locale.ROOT) + "_injury", (s, l) -> s.brain.hurt(lobe, 80));
        for (Episode episode : Episode.ALL) {
            // Holding on is only for the unconscious, who start it by themselves.
            if (episode != Episode.FADING) INFLICTIONS.put(episode.name().toLowerCase(Locale.ROOT), (s, l) -> s.begin(episode));
        }
    }

    private CatastrophicCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("catastrophic").requires(source -> source.hasPermission(2))
                .then(Commands.literal("heal").then(Commands.argument("player", EntityArgument.player()).executes(CatastrophicCommand::heal)))
                .then(Commands.literal("reset").then(Commands.literal("manual").then(Commands.argument("player", EntityArgument.player()).executes(CatastrophicCommand::resetManual))))
                .then(Commands.literal("inflict").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("condition", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(INFLICTIONS.keySet(), builder))
                                .executes(context -> inflict(context, BodyPart.RIGHT_FOREARM))
                                .then(Commands.argument("part", StringArgumentType.word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(BodyPart.ALL).map(part -> part.name().toLowerCase(Locale.ROOT)), builder))
                                        .executes(context -> inflict(context, part(StringArgumentType.getString(context, "part")))))))));
    }

    private static BodyPart part(String name) throws CommandSyntaxException {
        for (BodyPart part : BodyPart.ALL) if (part.name().equalsIgnoreCase(name)) return part;
        throw UNKNOWN.create();
    }

    private static int heal(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        HealthCapability.get(player).reset();
        Network.sync(player);
        context.getSource().sendSuccess(() -> Component.translatable("command.catastrophic.healed", player.getDisplayName()), true);
        return 1;
    }

    private static int resetManual(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        Manual.reset(player);
        context.getSource().sendSuccess(() -> Component.translatable("command.catastrophic.manual_reset", player.getDisplayName()), true);
        return 1;
    }

    private static int inflict(CommandContext<CommandSourceStack> context, BodyPart part) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        String name = StringArgumentType.getString(context, "condition");
        BiConsumer<HealthState, LimbState> infliction = INFLICTIONS.get(name);
        if (infliction == null) throw UNKNOWN.create();
        HealthState state = HealthCapability.get(player);
        if (name.equals("severed")) {
            if (!part.isLimb()) throw UNKNOWN.create();
            Trauma.sever(state, part, 0.8F);
        }
        infliction.accept(state, state.limb(part));
        Network.sync(player);
        context.getSource().sendSuccess(() -> Component.translatable("command.catastrophic.inflicted", name, player.getDisplayName()), true);
        return 1;
    }
}
