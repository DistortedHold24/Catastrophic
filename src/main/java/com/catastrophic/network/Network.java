package com.catastrophic.network;

import com.catastrophic.Catastrophic;
import com.catastrophic.Config;
import com.catastrophic.ModSounds;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.RecordPage;
import com.catastrophic.client.Vfx;
import com.catastrophic.client.minigame.MinigameScreen;
import com.catastrophic.crisis.Crisis;
import com.catastrophic.health.BodyPart;
import com.catastrophic.health.Hardship;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.MedicalRecord;
import com.catastrophic.health.Minigame;
import com.catastrophic.health.Treatment;
import com.catastrophic.item.Improvised;
import com.catastrophic.item.MedicalItem;
import com.catastrophic.item.ModItems;
import com.catastrophic.item.MonitorSlot;
import com.catastrophic.procedure.Procedure;
import com.catastrophic.server.Contagion;
import com.catastrophic.server.Crises;
import com.catastrophic.server.Records;
import com.catastrophic.server.ServerEvents;
import com.catastrophic.server.Sessions;
import com.electronwill.nightconfig.toml.TomlFormat;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.server.ServerLifecycleHooks;

public final class Network {
    private static final String PROTOCOL = "9";
    private static final double REACH = 5;
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Catastrophic.MOD_ID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    /** Server to client: the body of the player or of someone they can see. */
    private record HealthSync(int playerId, CompoundTag state) {}

    /** Client to server: a treatment without a minigame. */
    private record TreatRequest(int patientId, BodyPart part, Treatment treatment) {}

    /** Client to server: the medic wants to start a treatment with a minigame. */
    private record OpenProcedure(int patientId, BodyPart part, Treatment treatment) {}

    /** Server to client: it may start. Both sides play it from the same seed. */
    private record ProcedureOpened(int session, int patientId, BodyPart part, Treatment treatment, long seed, float ease, float supply, CompoundTag patient) {}

    /** Client to server, about ten times a second: what the hand did, and which description of the patient it saw. */
    private record ProcedureInput(int session, int vitals, List<Procedure.Input> inputs) {}

    /** Server to client: the patient as the procedure should see them from now on. */
    private record ProcedureVitals(int session, int number, CompoundTag patient) {}

    /** Client to server: the medic walks away. */
    private record LeaveProcedure(int session) {}

    /** Server to client: how it ended. The lines are what the medic found out. */
    private record ProcedureEnded(int session, Sessions.End end, float quality, List<Component> lines) {}

    /** How a treatment came to its end. */
    public enum Work { DONE, LEFT, RUINED }

    /** Something everyone nearby should see, drawn by the client's Vfx. */
    public enum Effect { BLOOD, SPURT, BONE, HEAD, SHOCK, VOMIT, COUGH, COMPRESSION, HEARTBEAT, STROKE, ARTERY, EYE, WATER, LAPSE, NOD }

    /** Server to client. */
    private record ShowEffect(int entityId, Effect effect, BodyPart part) {}

    /** Client to server, twice a second: what a player did against an episode, their own or a friend's. The server judges it. */
    private record Respond(int patientId, int count, boolean first, Crisis.Vitals vitals, List<Crisis.Moves> moves) {}

    /** Client to server: one push on a still chest. */
    private record Compress(int patientId) {}

    /** Client to server: a hand on a wound, renewed while the mouse is held. */
    private record PressWound(int patientId, BodyPart part) {}

    /** Client to server, creative mode only: vanilla refuses slots it does not know. */
    private record WearMonitor(boolean worn) {}

    /** The tick of each player's last push, last touch and so on. Players who leave drop out by themselves. */
    private static final Map<ServerPlayer, Integer> LAST_PUSH = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> LAST_TREATMENT = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> LAST_OPENED = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> LAST_PRESSURE = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> LAST_READ = new WeakHashMap<>();

    /** Client to server: the player reads their own record, and has this version of it. */
    private record ReadRecord(int version) {}

    /** Server to client: the record of the player it goes to. */
    private record SendRecord(int version, List<MedicalRecord.Entry> entries) {}

    /** Client to server: the health panel has been opened or closed. A crisis waits for so long, but not for ever. */
    private record LookAtPanel(boolean open) {}

    private static final Map<ServerPlayer, Integer> PANEL_SINCE = new WeakHashMap<>();
    private static final int LONGEST_LOOK = 6000;

    /** Client to server: a sip out of the hand. The server looks for the water itself. */
    private record Sip() {}

    private static final Map<ServerPlayer, Integer> LAST_SIP = new WeakHashMap<>();

    /** The medical manual opens as far as this experience goes. */
    private record OpenManual(int experience) {}

    /** Server to client: the server's file as it is now, after a change while people play. */
    private record Rules(byte[] file) {}

    /** Client to server: an unconscious player stops fighting. */
    private record GiveUp() {}

    private Network() {}

    public static void register() {
        CHANNEL.messageBuilder(HealthSync.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeVarInt(message.playerId).writeNbt(message.state))
                .decoder(buffer -> new HealthSync(buffer.readVarInt(), buffer.readNbt()))
                .consumerMainThread((message, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> ClientEvents.receive(message.playerId, message.state)))
                .add();
        CHANNEL.messageBuilder(TreatRequest.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> buffer.writeVarInt(message.patientId).writeEnum(message.part).writeEnum(message.treatment))
                .decoder(buffer -> new TreatRequest(buffer.readVarInt(), buffer.readEnum(BodyPart.class), buffer.readEnum(Treatment.class)))
                .consumerMainThread((message, context) -> withPatient(context.get().getSender(), message.patientId, (medic, patient) -> {
                    if (message.treatment.minigame == Minigame.NONE && notTooFast(LAST_TREATMENT, medic, 4)) treat(medic, patient, message.part, message.treatment, 1, 1, Work.DONE);
                }))
                .add();
        CHANNEL.messageBuilder(GiveUp.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {})
                .decoder(buffer -> new GiveUp())
                .consumerMainThread((message, context) -> {
                    ServerPlayer player = context.get().getSender();
                    if (player != null && player.isAlive() && HealthCapability.get(player).unconscious) ServerEvents.kill(player);
                })
                .add();
        CHANNEL.messageBuilder(ShowEffect.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeVarInt(message.entityId).writeEnum(message.effect).writeEnum(message.part))
                .decoder(buffer -> new ShowEffect(buffer.readVarInt(), buffer.readEnum(Effect.class), buffer.readEnum(BodyPart.class)))
                .consumerMainThread((message, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> Vfx.show(message.entityId, message.effect, message.part)))
                .add();
        CHANNEL.messageBuilder(Respond.class, 4, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.patientId).writeVarInt(message.count).writeBoolean(message.first);
                    buffer.writeFloat(message.vitals.grip()).writeFloat(message.vitals.heartRate()).writeFloat(message.vitals.lungWater());
                    for (Crisis.Moves moves : message.moves) moves.write(buffer);
                })
                .decoder(buffer -> {
                    int patientId = buffer.readVarInt();
                    int count = buffer.readVarInt();
                    boolean first = buffer.readBoolean();
                    Crisis.Vitals vitals = new Crisis.Vitals(buffer.readFloat(), buffer.readFloat(), buffer.readFloat());
                    List<Crisis.Moves> moves = new ArrayList<>(Crises.BATCH);
                    for (int i = 0; i < Crises.BATCH; i++) moves.add(Crisis.Moves.read(buffer));
                    return new Respond(patientId, count, first, vitals, moves);
                })
                .consumerMainThread((message, context) -> withPatient(context.get().getSender(), message.patientId,
                        (helper, patient) -> Crises.play(helper, patient, message.count, message.first, message.vitals, message.moves, Util.getMillis())))
                .add();
        CHANNEL.messageBuilder(Compress.class, 5, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> buffer.writeVarInt(message.patientId))
                .decoder(buffer -> new Compress(buffer.readVarInt()))
                .consumerMainThread((message, context) -> withPatient(context.get().getSender(), message.patientId, Network::compress))
                .add();
        CHANNEL.messageBuilder(PressWound.class, 6, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> buffer.writeVarInt(message.patientId).writeEnum(message.part))
                .decoder(buffer -> new PressWound(buffer.readVarInt(), buffer.readEnum(BodyPart.class)))
                .consumerMainThread((message, context) -> withPatient(context.get().getSender(), message.patientId, (helper, patient) -> {
                    if (able(helper, patient) && notTooFast(LAST_PRESSURE, helper, 6)) HealthCapability.get(patient).limb(message.part).pressed = 1;
                }))
                .add();
        CHANNEL.messageBuilder(WearMonitor.class, 7, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> buffer.writeBoolean(message.worn))
                .decoder(buffer -> new WearMonitor(buffer.readBoolean()))
                .consumerMainThread((message, context) -> {
                    ServerPlayer player = context.get().getSender();
                    if (player == null || !player.isCreative()) return;
                    MonitorSlot.wrist(player).setItem(0, message.worn ? new ItemStack(ModItems.VITAL_MONITOR.get()) : ItemStack.EMPTY);
                })
                .add();
        CHANNEL.messageBuilder(LookAtPanel.class, 16, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> buffer.writeBoolean(message.open))
                .decoder(buffer -> new LookAtPanel(buffer.readBoolean()))
                .consumerMainThread((message, context) -> {
                    ServerPlayer player = context.get().getSender();
                    if (player == null) return;
                    if (message.open) PANEL_SINCE.putIfAbsent(player, player.tickCount);
                    else PANEL_SINCE.remove(player);
                })
                .add();
        CHANNEL.messageBuilder(Sip.class, 17, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {})
                .decoder(buffer -> new Sip())
                .consumerMainThread((message, context) -> {
                    ServerPlayer player = context.get().getSender();
                    if (player != null && notTooFast(LAST_SIP, player, 10)) Contagion.sip(player);
                })
                .add();
        CHANNEL.messageBuilder(OpenManual.class, 18, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeVarInt(message.experience))
                .decoder(buffer -> new OpenManual(buffer.readVarInt()))
                .consumerMainThread((message, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.catastrophic.client.ManualScreen.open(message.experience)))
                .add();
        CHANNEL.messageBuilder(Rules.class, 19, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeByteArray(message.file))
                .decoder(buffer -> new Rules(buffer.readByteArray()))
                .consumerMainThread((message, context) -> {
                    if (ServerLifecycleHooks.getCurrentServer() != null) return; // The host plays by the file itself.
                    for (ModConfig each : ConfigTracker.INSTANCE.configSets().get(ModConfig.Type.SERVER)) if (each.getSpec() == Config.SPEC) each.acceptSyncedConfig(message.file);
                })
                .add();
        registerProcedures();
    }

    public static void sendRules(ModConfig rules) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), new Rules(rules(rules)));
    }

    public static byte[] rules(ModConfig rules) {
        return TomlFormat.instance().createWriter().writeToString(rules.getConfigData()).getBytes(StandardCharsets.UTF_8);
    }

    public static void openManual(ServerPlayer player, int experience) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenManual(experience));
    }

    /** Whether this player has had their panel open for a time that somebody could need to read it. */
    public static boolean looksAtPanel(ServerPlayer player) {
        Integer since = PANEL_SINCE.get(player);
        return since != null && player.tickCount - since < LONGEST_LOOK;
    }

    public static void lookAtPanel(boolean open) {
        CHANNEL.sendToServer(new LookAtPanel(open));
    }

    public static void sip() {
        CHANNEL.sendToServer(new Sip());
    }

    private static void registerProcedures() {
        CHANNEL.messageBuilder(OpenProcedure.class, 8, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> buffer.writeVarInt(message.patientId).writeEnum(message.part).writeEnum(message.treatment))
                .decoder(buffer -> new OpenProcedure(buffer.readVarInt(), buffer.readEnum(BodyPart.class), buffer.readEnum(Treatment.class)))
                .consumerMainThread((message, context) -> withPatient(context.get().getSender(), message.patientId,
                        (medic, patient) -> {
                            if (notTooFast(LAST_OPENED, medic, 4)) Sessions.open(medic, patient, message.part, message.treatment, Util.getMillis());
                            else sendEnd(medic, 0, Sessions.End.REFUSED, null, List.of()); // The client waits for an answer.
                        }))
                .add();
        CHANNEL.messageBuilder(ProcedureOpened.class, 9, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeVarInt(message.session).writeVarInt(message.patientId).writeEnum(message.part)
                        .writeEnum(message.treatment).writeNbt(message.patient).writeLong(message.seed).writeFloat(message.ease).writeFloat(message.supply))
                .decoder(buffer -> {
                    int session = buffer.readVarInt();
                    int patientId = buffer.readVarInt();
                    BodyPart part = buffer.readEnum(BodyPart.class);
                    Treatment treatment = buffer.readEnum(Treatment.class);
                    CompoundTag patient = buffer.readNbt();
                    return new ProcedureOpened(session, patientId, part, treatment, buffer.readLong(), buffer.readFloat(), buffer.readFloat(), patient);
                })
                .consumerMainThread((message, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MinigameScreen.open(message.session,
                        message.patientId, message.part, message.treatment, message.seed, message.ease, message.supply, message.patient)))
                .add();
        CHANNEL.messageBuilder(ProcedureInput.class, 10, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.session).writeVarInt(message.vitals).writeVarInt(message.inputs.size());
                    for (Procedure.Input input : message.inputs) buffer.writeShort(input.x()).writeShort(input.y()).writeByte(input.buttons()).writeByte(input.wheel());
                })
                .decoder(buffer -> {
                    int session = buffer.readVarInt();
                    int vitals = buffer.readVarInt();
                    int count = Mth.clamp(buffer.readVarInt(), 0, Sessions.MOST_INPUTS);
                    List<Procedure.Input> inputs = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) inputs.add(new Procedure.Input(buffer.readShort(), buffer.readShort(), buffer.readByte(), buffer.readByte()));
                    buffer.skipBytes(buffer.readableBytes()); // Whatever an oversized message still holds.
                    return new ProcedureInput(session, vitals, inputs);
                })
                .consumerMainThread((message, context) -> {
                    ServerPlayer medic = context.get().getSender();
                    if (medic != null) Sessions.input(medic, message.session, message.vitals, message.inputs, Util.getMillis());
                })
                .add();
        CHANNEL.messageBuilder(ProcedureVitals.class, 11, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeVarInt(message.session).writeVarInt(message.number).writeNbt(message.patient))
                .decoder(buffer -> new ProcedureVitals(buffer.readVarInt(), buffer.readVarInt(), buffer.readNbt()))
                .consumerMainThread((message, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> MinigameScreen.vitals(message.session, message.number, message.patient)))
                .add();
        CHANNEL.messageBuilder(LeaveProcedure.class, 12, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> buffer.writeVarInt(message.session))
                .decoder(buffer -> new LeaveProcedure(buffer.readVarInt()))
                .consumerMainThread((message, context) -> {
                    ServerPlayer medic = context.get().getSender();
                    if (medic != null) Sessions.leave(medic, message.session);
                })
                .add();
        CHANNEL.messageBuilder(ProcedureEnded.class, 13, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.session).writeEnum(message.end).writeFloat(message.quality);
                    buffer.writeCollection(message.lines, FriendlyByteBuf::writeComponent);
                })
                .decoder(buffer -> new ProcedureEnded(buffer.readVarInt(), buffer.readEnum(Sessions.End.class), buffer.readFloat(), buffer.readList(FriendlyByteBuf::readComponent)))
                .consumerMainThread((message, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> MinigameScreen.ended(message.session, message.end, message.quality, message.lines)))
                .add();
        CHANNEL.messageBuilder(ReadRecord.class, 14, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> buffer.writeVarInt(message.version))
                .decoder(buffer -> new ReadRecord(buffer.readVarInt()))
                .consumerMainThread((message, context) -> {
                    ServerPlayer player = context.get().getSender();
                    if (player == null || !MonitorSlot.equipped(player) || !notTooFast(LAST_READ, player, 10)) return;
                    MedicalRecord record = HealthCapability.get(player).record;
                    if (record.version() != message.version) {
                        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SendRecord(record.version(), record.entries()));
                    }
                })
                .add();
        CHANNEL.messageBuilder(SendRecord.class, 15, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.version);
                    buffer.writeCollection(message.entries, (to, entry) -> entry.write(to));
                })
                .decoder(buffer -> new SendRecord(buffer.readVarInt(), buffer.readList(MedicalRecord.Entry::read)))
                .consumerMainThread((message, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> RecordPage.receive(message.version, message.entries)))
                .add();
    }

    private static void withPatient(@Nullable ServerPlayer helper, int patientId, BiConsumer<ServerPlayer, ServerPlayer> action) {
        if (helper != null && helper.level().getEntity(patientId) instanceof ServerPlayer patient) action.accept(helper, patient);
    }

    /** Awake, alive, close enough to lay hands on the patient, and not behind a wall. */
    public static boolean able(ServerPlayer medic, ServerPlayer patient) {
        return !Hardship.off(patient.level()) && medic.isAlive() && !medic.isSpectator() && patient.isAlive() && !HealthCapability.get(medic).unconscious
                && medic.level() == patient.level() && medic.distanceToSqr(patient) <= REACH * REACH && (medic == patient || medic.hasLineOfSight(patient));
    }

    /** True if enough time has passed since the player last did this. */
    private static boolean notTooFast(Map<ServerPlayer, Integer> last, ServerPlayer player, int ticks) {
        Integer before = last.get(player);
        if (before != null && player.tickCount >= before && player.tickCount - before < ticks) return false;
        last.put(player, player.tickCount);
        return true;
    }

    /** Chest compressions. The server times the pushes itself: about two a second move blood, others hardly do. */
    public static void compress(ServerPlayer medic, ServerPlayer patient) {
        HealthState state = HealthCapability.get(patient);
        if (medic == patient || !able(medic, patient) || !state.needsCompressions()) return;
        int since = medic.tickCount - LAST_PUSH.getOrDefault(medic, medic.tickCount - 100);
        if (!notTooFast(LAST_PUSH, medic, 5)) return;
        state.pushChest(since >= 8 && since <= 14, medic.getRandom());
        medic.level().playSound(null, patient.blockPosition(), ModSounds.COMPRESSION.get(), SoundSource.PLAYERS, 0.8F, 1);
        effect(patient, Effect.COMPRESSION, BodyPart.THORAX);
        ServerEvents.report(patient, state);
    }

    public static void effect(ServerPlayer at, Effect effect, BodyPart part) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> at), new ShowEffect(at.getId(), effect, part));
    }

    public static void sendMoves(Player patient, int count, boolean first, Crisis.Vitals vitals, List<Crisis.Moves> moves) {
        CHANNEL.sendToServer(new Respond(patient.getId(), count, first, vitals, moves));
    }

    public static void sendCompression(Player patient) {
        CHANNEL.sendToServer(new Compress(patient.getId()));
    }

    public static void sendPressure(Player patient, BodyPart part) {
        CHANNEL.sendToServer(new PressWound(patient.getId(), part));
    }

    public static void sendWorn(boolean worn) {
        CHANNEL.sendToServer(new WearMonitor(worn));
    }

    // shortcut: sends the full state twice a second (1 KB for a healthy body, up to 9 KB), send only changes when servers get crowded
    public static void sync(ServerPlayer player) {
        Crises.told(player);
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new HealthSync(player.getId(), HealthCapability.get(player).save()));
    }

    public static void requestTreatment(Player patient, BodyPart part, Treatment treatment) {
        CHANNEL.sendToServer(new TreatRequest(patient.getId(), part, treatment));
    }

    public static void openProcedure(Player patient, BodyPart part, Treatment treatment) {
        CHANNEL.sendToServer(new OpenProcedure(patient.getId(), part, treatment));
    }

    public static void sendInputs(int session, int vitals, List<Procedure.Input> inputs) {
        CHANNEL.sendToServer(new ProcedureInput(session, vitals, inputs));
    }

    public static void leaveProcedure(int session) {
        CHANNEL.sendToServer(new LeaveProcedure(session));
    }

    public static void sendOpened(ServerPlayer medic, int session, ServerPlayer patient, BodyPart part, Treatment treatment, long seed, float ease,
            float supply, HealthState state) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> medic), new ProcedureOpened(session, patient.getId(), part, treatment, seed, ease, supply, state.save()));
    }

    public static void sendVitals(ServerPlayer medic, int session, int number, HealthState state) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> medic), new ProcedureVitals(session, number, state.save()));
    }

    public static void sendEnd(ServerPlayer medic, int session, Sessions.End end, @Nullable Procedure procedure, List<Component> lines) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> medic), new ProcedureEnded(session, end, procedure == null ? 0 : procedure.quality(), lines));
    }

    public static void readRecord(int version) {
        CHANNEL.sendToServer(new ReadRecord(version));
    }

    public static void giveUp() {
        CHANNEL.sendToServer(new GiveUp());
    }

    /** Whether the medic carries what the treatment needs. */
    public static boolean has(Player medic, Treatment treatment) {
        if (treatment.examination()) return MonitorSlot.equipped(medic); // The scanner hangs on it.
        return treatment.byHand() || !find(medic.getInventory(), treatment).isEmpty() && (!treatment.measured() || !syringe(medic).isEmpty());
    }

    /** Applies a treatment if the medic may do it. Quality and dose come from the server's own copy of the minigame, see Sessions. */
    public static boolean treat(ServerPlayer medic, ServerPlayer patient, BodyPart part, Treatment treatment, float quality, float dose,
            Work work) {
        if (!Float.isFinite(quality) || !Float.isFinite(dose)) return false;
        HealthState state = HealthCapability.get(patient);
        if (!able(medic, patient) || !treatment.examination() && !treatment.usable(state, part) || !has(medic, treatment)) return false;
        float material = 1, dirt = 0;
        if (!treatment.byHand()) {
            ItemStack stack = find(medic.getInventory(), treatment);
            boolean makeshift = Improvised.standsIn(stack, treatment);
            if (makeshift) material = Improvised.quality(medic, stack, treatment);
            if (treatment.dressing()) {
                dose = makeshift ? material : MedicalItem.quality(stack);
                material = 1; // Said by the dose.
            }
            if (makeshift) dirt = Improvised.dirt(stack, treatment);
            // A vial is as long as the fluid in it: ten marks to the millilitre.
            if (treatment.measured()) dose = Math.min(dose, MedicalItem.millilitres(stack));
            if (!medic.getAbilities().instabuild) {
                if (makeshift) Improvised.spend(medic, stack, treatment);
                else if (treatment.measured()) {
                    stack.hurtAndBreak(Mth.ceil(dose * 10), medic, user -> {});
                    syringe(medic).hurtAndBreak(1, medic, user -> {});
                }
                else if (stack.isDamageableItem()) stack.hurtAndBreak(1, medic, user -> {});
                else stack.shrink(1);
            }
        }
        if (work != Work.DONE) treatment.abandon(state, part, work == Work.RUINED, medic.getRandom());
        else treatment.apply(state, part, Mth.clamp(quality, 0, 1), Mth.clamp(dose, 0, treatment.measured() ? Treatment.SYRINGE : 1), material, medic.getRandom());
        state.limb(part).dirt = Math.min(100, state.limb(part).dirt + dirt);
        Records.treatment(medic, patient, part, treatment, quality, dose, work);
        SoundEvent sound = sound(treatment);
        if (sound != null) patient.level().playSound(null, patient.blockPosition(), sound, SoundSource.PLAYERS, 0.7F, 1);
        if (treatment.minigame == Minigame.SAW || treatment.minigame == Minigame.SURGERY || work != Work.DONE) effect(patient, Effect.BLOOD, part);
        ServerEvents.report(patient, state);
        sync(patient);
        return true;
    }

    /** What bystanders hear when a treatment is done. */
    @Nullable
    private static SoundEvent sound(Treatment treatment) {
        return switch (treatment) {
            case RIPPED_DRESSING, STERILE_DRESSING, TOURNIQUET, BRUISE_KIT, BURN_GEL, SPLINT, REMOVE_SPLINT, REMOVE_TOURNIQUET, EMERGENCY_BLANKET,
                    PROSTHESIS, YARROW_POULTICE, COMFREY_POULTICE -> ModSounds.WRAP.get();
            case AMOXICILLIN, DOXYCYCLINE, CIPROFLOXACIN, IBUPROFEN, PARACETAMOL, ANTIHISTAMINE, CAFFEINE, CHARCOAL, CODEINE, ASPIRIN, MELATONIN, AMPHETAMINE,
                    OSELTAMIVIR, ALBENDAZOLE, QUININE, PSILOCYBIN, LYSERGIDE, MESCALINE, SALVINORIN, IBOGAINE, DRAGONFLY, YOPO,
                    NAPROXEN, GABAPENTIN, SUMATRIPTAN, ONDANSETRON, NITROGLYCERIN, MODAFINIL, GLUCOSE, SUPPLEMENTS -> ModSounds.PILLS.get();
            case SALBUTAMOL -> ModSounds.INHALER.get();
            case NITROUS_OXIDE, DIMETHYLTRYPTAMINE -> ModSounds.GAS.get();
            case LIDOCAINE_PATCH, CALENDULA_SALVE -> ModSounds.PATCH.get();
            case REHYDRATION_SALTS, AYAHUASCA, CHAMOMILE_TEA, MEADOWSWEET_TEA, THYME_SYRUP -> ModSounds.SWALLOW.get();
            case HEMOSTATIC_POWDER -> ModSounds.POWDER.get();
            case ICE_PACK -> ModSounds.ICE_CRUNCH.get();
            case ANTISEPTIC -> ModSounds.POUR.get();
            case AIRWAY_TUBE -> ModSounds.LUNG_STRAIN.get();
            case EYE_WASH -> ModSounds.DRIP.get();
            case CAUTERY -> SoundEvents.FIRE_EXTINGUISH;
            case EXAMINE, CULTURE_KIT -> ModSounds.CLICK.get();
            case SUTURE -> ModSounds.CLAMP.get();
            case HEART_LUNG_MACHINE -> ModSounds.PUMP_START.get();
            case FORCEPS, SURGICAL_KIT -> ModSounds.SQUELCH.get();
            case BARE_HANDS, JOINT_WRENCH -> ModSounds.JOINT_POP.get();
            case DEFIBRILLATOR, AED, SURGICAL_SAW, TREPAN, NEUROSTIMULATOR -> null;
            default -> ModSounds.INJECT.get();
        };
    }

    public static ItemStack syringe(Player medic) {
        Inventory inventory = medic.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) if (inventory.getItem(i).is(ModItems.SYRINGE.get())) return inventory.getItem(i);
        return ItemStack.EMPTY;
    }

    /** What the medic carries for this treatment: what is in the hand, else the best dressing or the fullest vial, else something that will do. */
    public static ItemStack find(Inventory inventory, Treatment treatment) {
        ItemStack best = inventory.getSelected();
        if (best.getItem() instanceof MedicalItem item && item.treatment == treatment) return best;
        best = ItemStack.EMPTY;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() instanceof MedicalItem item && item.treatment == treatment && (best.isEmpty()
                    || (treatment.dressing() ? MedicalItem.quality(stack) > MedicalItem.quality(best) : stack.getDamageValue() < best.getDamageValue()))) best = stack;
        }
        return best.isEmpty() ? Improvised.find(inventory.player, treatment) : best;
    }
}
