package com.catastrophic.client;

import com.catastrophic.Catastrophic;
import com.catastrophic.ClientConfig;
import com.catastrophic.ModSounds;
import com.catastrophic.client.minigame.SettingsScreen;
import com.catastrophic.health.Hardship;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Lobe;
import com.catastrophic.health.BodyPart;
import com.catastrophic.item.Improvised;
import com.catastrophic.item.MedicalItem;
import com.catastrophic.item.MonitorSlot;
import com.catastrophic.network.Network;
import com.catastrophic.server.ServerEvents;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.client.KeyMapping;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.opengl.GL11;

@Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID, value = Dist.CLIENT)
public final class ClientEvents {
    private static final KeyMapping PANEL = new KeyMapping("key.catastrophic.panel", InputConstants.KEY_H, "key.categories.catastrophic");
    private static final int GIVE_UP_TICKS = 60;
    private static final Set<ResourceLocation> WORLDLY = Stream.of(VanillaGuiOverlay.CROSSHAIR, VanillaGuiOverlay.HOTBAR, VanillaGuiOverlay.ARMOR_LEVEL, VanillaGuiOverlay.FOOD_LEVEL,
            VanillaGuiOverlay.AIR_LEVEL, VanillaGuiOverlay.MOUNT_HEALTH, VanillaGuiOverlay.JUMP_BAR, VanillaGuiOverlay.EXPERIENCE_BAR, VanillaGuiOverlay.ITEM_NAME,
            VanillaGuiOverlay.BOSS_EVENT_PROGRESS, VanillaGuiOverlay.POTION_ICONS, VanillaGuiOverlay.VIGNETTE, VanillaGuiOverlay.HELMET).map(VanillaGuiOverlay::id).collect(Collectors.toSet());
    private static int giveUpTicks;
    private static boolean breathedIn;
    /** Ticks since the wave of a psychedelic was first heard. */
    private static int hummed;

    private ClientEvents() {}

    @Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    static final class Registration {
        /** The button "Config" in the list of mods. */
        @SubscribeEvent
        static void settings(FMLClientSetupEvent event) {
            ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                    () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> new SettingsScreen(parent)));
        }

        @SubscribeEvent
        static void keys(RegisterKeyMappingsEvent event) {
            event.register(PANEL);
            event.register(EpisodeHud.RESPOND);
        }

        @SubscribeEvent
        static void overlays(RegisterGuiOverlaysEvent event) {
            event.registerBelow(VanillaGuiOverlay.HOTBAR.id(), "senses", HudOverlay::senses);
            // Each lands right above its anchor, so the last one is drawn first.
            event.registerAbove(VanillaGuiOverlay.FOOD_LEVEL.id(), "hydration", HudOverlay::hydration);
            event.registerAbove(VanillaGuiOverlay.PLAYER_HEALTH.id(), "vitals", HudOverlay::vitals);
            event.registerAbove(VanillaGuiOverlay.PLAYER_HEALTH.id(), "hearts", HudOverlay::hearts);
            event.registerAbove(VanillaGuiOverlay.EXPERIENCE_BAR.id(), "temperature", HudOverlay::temperature);
            event.registerAboveAll("conditions", HudOverlay::conditions);
            event.registerAboveAll("episode", EpisodeHud::draw);
        }

        @SubscribeEvent
        static void layers(EntityRenderersEvent.AddLayers event) {
            for (String skin : event.getSkins()) {
                if (event.getPlayerSkin(skin) instanceof PlayerRenderer renderer) WoundLayer.addTo(renderer, skin.equals("slim"), event.getEntityModels());
            }
        }
    }

    public static void receive(int playerId, CompoundTag tag) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || tag == null || !(minecraft.level.getEntity(playerId) instanceof Player player)) return;
        HealthState state = HealthCapability.get(player);
        state.load(tag);
        ServerEvents.lieDown(player, state.unconscious || state.sprawled > 0);
    }

    static float giveUpProgress() {
        return (float) giveUpTicks / GIVE_UP_TICKS;
    }

    private static HealthState own() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? new HealthState() : HealthCapability.get(player);
    }

    public static void playUi(SoundEvent sound, float pitch, float volume) {
        volume *= ClientConfig.VOLUME.get().floatValue();
        if (volume > 0) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    /** How much the camera and the picture may move, 0 to 1: the vanilla "distortion effects" setting and the mod's own. */
    public static float cameraMotion() {
        return Minecraft.getInstance().options.screenEffectScale().get().floatValue() * ClientConfig.cameraMotion();
    }

    /** Early, so that nobody else (AppleSkin) draws on a bar that is not there. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void hideOverlays(RenderGuiOverlayEvent.Pre event) {
        if (event.getOverlay() == VanillaGuiOverlay.PLAYER_HEALTH.type() && !Hardship.off(Minecraft.getInstance().level)) event.setCanceled(true);
        if (event.getOverlay() == VanillaGuiOverlay.ITEM_NAME.type() && EpisodeHud.staged()) event.setCanceled(true);
        LocalPlayer player = Minecraft.getInstance().player;
        // Out cold there is nothing but black, so everything that shines through it goes too.
        if (player != null && HealthCapability.get(player).unconscious && WORLDLY.contains(event.getOverlay().id())) event.setCanceled(true);
    }

    /** The line above the hotbar would lie behind the picture of an episode, so it moves up. */
    @SubscribeEvent
    static void raiseMessage(RenderGuiOverlayEvent.Pre event) {
        if (event.getOverlay() != VanillaGuiOverlay.RECORD_OVERLAY.type() || event.isCanceled()) return;
        event.getGuiGraphics().pose().pushPose();
        int height = event.getWindow().getGuiScaledHeight();
        if (EpisodeHud.active()) event.getGuiGraphics().pose().translate(0, height / 2F - (own().unconscious ? 104 : 52) - (height - 68), 0);
    }

    @SubscribeEvent
    static void lowerMessage(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() == VanillaGuiOverlay.RECORD_OVERLAY.type()) event.getGuiGraphics().pose().popPose();
    }

    @SubscribeEvent
    static void hideMissingLimbs(RenderPlayerEvent.Pre event) {
        WoundLayer.hideMissing(event.getRenderer().getModel(), HealthCapability.get(event.getEntity()));
    }

    /** The world is drawn and the hands follow, on top of everything. */
    private static boolean handsNext;

    /** With Oculus, Lodestone leaves depth writing off after the world, so the game cannot clear the depth and every close block cuts into the hands. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void clearForHands(RenderHandEvent event) {
        if (!handsNext) return;
        handsNext = false;
        RenderSystem.depthMask(false); // Off and on, in case the game believes that it is on already.
        RenderSystem.depthMask(true);
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    @SubscribeEvent
    static void hideMissingHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean right = player.getMainArm() == HumanoidArm.RIGHT == (event.getHand() == InteractionHand.MAIN_HAND);
        if (HealthCapability.get(player).handless(right) || HealthCapability.get(player).unconscious || Forgetting.faceless(event.getItemStack())) event.setCanceled(true);
    }

    /** A new body, a new record. */
    @SubscribeEvent
    static void respawn(ClientPlayerNetworkEvent.Clone event) {
        if (!event.getOldPlayer().isDeadOrDying()) return;
        History.clear();
        RecordPage.clear();
    }

    @SubscribeEvent
    static void join(ClientPlayerNetworkEvent.LoggingIn event) {
        History.clear();
        RecordPage.clear();
        Memories.clear();
        Phantoms.clear();
    }

    @SubscribeEvent
    static void tick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) Hearing.listen(new HealthState()); // The menu is never muffled.
        if (event.phase != TickEvent.Phase.END || player == null || minecraft.isPaused()) return;
        HealthState state = HealthCapability.get(player);
        while (PANEL.consumeClick()) {
            if (state.unconscious || minecraft.screen != null) continue;
            if (MonitorSlot.equipped(player)) {
                playUi(ModSounds.MONITOR_ON.get(), 1, 0.5F);
                minecraft.setScreen(new HealthScreen(player));
            } else {
                player.displayClientMessage(Component.translatable("hud.catastrophic.no_monitor"), true);
            }
        }

        if (player.tickCount % 20 == 0) History.record(state);
        giveUpTicks = state.unconscious && minecraft.screen == null && minecraft.options.keyJump.isDown() ? giveUpTicks + 1 : 0;
        if (giveUpTicks == GIVE_UP_TICKS) Network.giveUp();

        if (state.deafness > 10 && player.tickCount % 80 == 0) playUi(ModSounds.TINNITUS.get(), 1, state.deafness / 100 * 0.25F);
        if (state.hubris() > 0.35F && !state.unconscious && !EpisodeHud.active() && player.tickCount % 440 == 0) player.displayClientMessage(Component.translatable("hubris.catastrophic." + player.getRandom().nextInt(6)), true);
        if (state.systolic < 70 && !state.unconscious && player.tickCount % 46 == 0) playUi(ModSounds.BLOOD_RUSH.get(), 1, (75 - state.systolic) / 60);
        // Not from running alone: it takes a racing or failing heart, or a blow that just landed.
        boolean pounding = ClientConfig.heartbeat() && (state.unconscious || state.heartRate > 165 || state.fibrillation > 0 || state.systolic < 60 || state.rush > 45 || state.shock > 55);
        if (pounding && state.heartRate > 0 && player.tickCount % Math.max(4, Math.round(1200 / state.heartRate)) == 0) {
            playUi(ModSounds.HEARTBEAT.get(), 1, 0.5F);
            Perception.beat();
        }
        if (!state.unconscious && player.tickCount % 90 == 0) noises(player, state);
        journey(player, state);
        // Short of breath, in and out, as fast as the chest really moves.
        if (ClientConfig.breathing() && !state.unconscious && !player.isUnderWater() && state.respiration > 29 && player.tickCount % Math.max(8, Math.round(600 / state.respiration)) == 0) {
            boolean panting = state.respiration > 38; // One sound for in and out: there is no time between them.
            if (panting && !breathedIn) playUi(ModSounds.PANT.get(), 0.95F + (state.respiration - 38) * 0.008F, 0.4F);
            else if (!panting) playUi(breathedIn ? ModSounds.BREATH_OUT.get() : ModSounds.BREATH_IN.get(), 1.15F + (state.respiration - 29) * 0.012F, Math.min(0.45F, 0.08F + (state.respiration - 29) * 0.02F));
            breathedIn = !breathedIn;
        }
        Hearing.listen(state);
        Perception.tick(player, state);
        EpisodeHud.tick(player, state);
        Memories.tick(player, state);
        Forgetting.tick();
        Phantoms.tick(player, state);
        WristScreens.tick(player);
        Vfx.tick(minecraft.level, player);
        if (minecraft.screen == null && !state.unconscious) {
            shakeAim(player, state);
            impulses(player, state);
        }
    }

    /** A wave of a psychedelic is heard as well. Each hum fades out inside the next. */
    private static void journey(LocalPlayer player, HealthState s) {
        float depth = s.tripDepth();
        boolean deep = depth > 0 && s.trip > 4 && !s.unconscious;
        if (deep && hummed == 0) playUi(ModSounds.TRIP_RISE.get(), 1, 0.7F);
        if (deep && hummed % 125 == 40) playUi(ModSounds.TRIP_DRONE.get(), (0.8F + s.luck().nextFloat() * 0.35F) * (0.95F + player.getRandom().nextFloat() * 0.1F) - Math.max(0, depth - 1) * 0.3F, 0.3F + 0.45F * Math.min(1.5F, depth));
        if (!deep && hummed > 0 && !s.unconscious) playUi(ModSounds.TRIP_FALL.get(), 1, 0.7F);
        hummed = deep ? hummed + 1 : 0;
    }

    /** Small sounds of a body that is not well, now and then. */
    private static void noises(LocalPlayer player, HealthState s) {
        RandomSource random = player.getRandom();
        if (random.nextInt(3) > 0) return;
        if (s.daysAwake() > 2.25F && random.nextInt(3) == 0) { // A yawn.
            playUi(ModSounds.BREATH_IN.get(), 0.55F, 0.5F);
            return;
        }
        if (s.lungWater > 5 || s.lungEdema > 25 || s.pneumonia > 40) {
            playUi(random.nextBoolean() ? ModSounds.LUNG_STRAIN.get() : ModSounds.COUGH.get(), 0.8F + random.nextFloat() * 0.2F, 0.4F);
            return;
        }
        if (s.lungCapacity() < 0.7F || s.oxygen < 80) playUi(ModSounds.LUNG_STRAIN.get(), 0.9F + random.nextFloat() * 0.2F, 0.4F);
        else if (s.pain > 60) playUi(ModSounds.GROAN.get(), 0.95F + random.nextFloat() * 0.1F, 0.35F);
        else if (com.catastrophic.health.Condition.FROSTBITE.severity(s) > 0) playUi(ModSounds.FROST_CRACKLE.get(), 0.9F + random.nextFloat() * 0.2F, 0.35F);
        else if (s.temperature < 35.3F) playUi(random.nextBoolean() ? ModSounds.TEETH.get() : ModSounds.SHIVER.get(), 1, 0.4F);
        else if (s.toxins > 40 || s.sepsis > 40 || player.getFoodData().getFoodLevel() < 5) playUi(ModSounds.STOMACH.get(), 0.9F + random.nextFloat() * 0.2F, 0.4F);
        else if (s.brain.cte > 45) playUi(ModSounds.HUM.get(), 1, 0.25F);
        else if (s.vigor() < 20) playUi(ModSounds.BREATH_OUT.get(), 0.85F, 0.35F);
    }

    @SubscribeEvent
    static void key(InputEvent.Key event) {
        if (event.getAction() == InputConstants.PRESS && Minecraft.getInstance().screen == null) EpisodeHud.key(event.getKey());
    }

    /** An injured frontal lobe acts before its owner has decided anything. */
    private static void impulses(LocalPlayer player, HealthState state) {
        RandomSource random = player.getRandom();
        float injury = state.brain.lobe(Lobe.FRONTAL) - 15;
        if (random.nextFloat() * 60000 >= injury) return;
        switch (random.nextInt(3)) {
            case 0 -> player.getInventory().selected = random.nextInt(9);
            case 1 -> player.swing(InteractionHand.MAIN_HAND);
            default -> KeyMapping.click(Minecraft.getInstance().options.keyAttack.getKey());
        }
    }

    /** Tremor moves the real aim, not only the picture. A seizure throws it around. */
    private static void shakeAim(LocalPlayer player, HealthState state) {
        RandomSource random = player.getRandom();
        double strength = state.brain.seizure > 0 ? 40 : Math.max(0, state.tremor() - 0.2F) * 5;
        // Without the cerebellum the eyes slide off whatever they look at.
        float drift = Math.max(0, state.brain.lobe(Lobe.CEREBELLUM) - 15) * 0.02F;
        if (drift > 0) player.turn(Mth.sin(player.tickCount * 0.06F) * drift * 5, Mth.cos(player.tickCount * 0.043F) * drift * 2);
        if (strength > 0) player.turn(random.nextGaussian() * strength, random.nextGaussian() * strength);
    }

    @SubscribeEvent
    static void move(MovementInputUpdateEvent event) {
        HealthState state = HealthCapability.get(event.getEntity());
        Input input = event.getInput();
        // Now and then a parietal injury swaps left and right.
        float confused = state.brain.lobe(Lobe.PARIETAL) - 35;
        if (confused > 0 && Mth.sin(event.getEntity().tickCount * 0.009F) > 1 - confused / 90) input.leftImpulse = -input.leftImpulse;
        if (event.getEntity() instanceof LocalPlayer player) {
            Straying.walk(player, state, input);
            Forgetting.walk(player, input);
        }
        if (!state.unconscious && state.brain.seizure <= 0) return;
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        input.jumping = false;
        input.shiftKeyDown = false;
    }

    @SubscribeEvent
    static void click(InputEvent.InteractionKeyMappingTriggered event) {
        // A blow at something that is not there only shows that it is not.
        boolean imagined = Minecraft.getInstance().hitResult instanceof net.minecraft.world.phys.EntityHitResult hit && Phantoms.touch(hit.getEntity());
        if (!own().unconscious && !Forgetting.dark()) {
            if (imagined) event.setCanceled(true);
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
    }

    @SubscribeEvent
    static void world(RenderLevelStageEvent event) {
        EpisodeHud.world(event);
        handsNext = event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL;
    }

    @SubscribeEvent
    static void sway(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        HealthState state = own();
        float strength = state.brain.concussion * 0.05F + Math.max(0, state.opioidEffect() - 10) * 0.04F + Math.max(0, 70 - state.oxygen) * 0.05F;
        float allowed = cameraMotion();
        strength *= allowed;
        event.setRoll(event.getRoll() + EpisodeHud.lean((float) event.getPartialTick()) * allowed);
        if (strength <= 0 || minecraft.player == null) return;
        double time = minecraft.player.tickCount + event.getPartialTick();
        event.setRoll(event.getRoll() + Mth.sin((float) time * 0.045F) * strength);
        event.setPitch(event.getPitch() + Mth.sin((float) time * 0.031F) * strength * 0.4F);
    }

    @SubscribeEvent
    static void useItem(PlayerInteractEvent.RightClickItem event) {
        if (!event.getLevel().isClientSide) return;
        BodyPart meant = Improvised.meant(event.getEntity(), event.getEntity(), event.getItemStack());
        if (meant != null || event.getItemStack().getItem() instanceof MedicalItem item && !item.treatment.byMouth()) open(event.getEntity(), meant);
    }

    private static void open(Player patient, @Nullable BodyPart part) {
        HealthScreen screen = new HealthScreen(patient);
        if (part != null) screen.show(part, BodyRenderer.Layer.SKIN);
        Minecraft.getInstance().setScreen(screen);
    }

    /** Crouching with an empty hand over water: a sip. */
    @SubscribeEvent
    static void drink(PlayerInteractEvent.RightClickEmpty event) {
        sip(event);
    }

    @SubscribeEvent
    static void drink(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide && sip(event)) event.setCanceled(true);
    }

    private static boolean sip(PlayerInteractEvent event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || Hardship.off(player.level())) return false;
        if (!(player.pick(4, 1, true) instanceof BlockHitResult hit) || !player.level().getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) return false;
        Network.sip();
        player.swing(InteractionHand.MAIN_HAND);
        return true;
    }

    /** Using a medical item on someone, or sneaking up to them with a monitor on the wrist, opens their body instead of your own. */
    @SubscribeEvent
    static void usePlayer(PlayerInteractEvent.EntityInteract event) {
        if (!event.getLevel().isClientSide || !(event.getTarget() instanceof Player patient)) return;
        boolean checking = event.getEntity().isShiftKeyDown() && MonitorSlot.equipped(event.getEntity());
        BodyPart meant = Improvised.meant(event.getEntity(), patient, event.getItemStack());
        if (!checking && !(event.getItemStack().getItem() instanceof MedicalItem) && meant == null) return;
        open(patient, meant);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }
}
