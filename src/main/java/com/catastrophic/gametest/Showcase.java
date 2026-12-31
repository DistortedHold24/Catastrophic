package com.catastrophic.gametest;

import com.catastrophic.Catastrophic;
import com.catastrophic.ClientConfig;
import com.catastrophic.client.BodyRenderer;
import com.catastrophic.client.Forgetting;
import com.catastrophic.client.HealthScreen;
import com.catastrophic.client.ManualScreen;
import com.catastrophic.client.Memories;
import com.catastrophic.client.Perception;
import com.catastrophic.client.Phantoms;
import com.catastrophic.client.Vfx;
import com.catastrophic.client.minigame.MinigameScreen;
import com.catastrophic.client.minigame.SettingsScreen;
import com.catastrophic.health.BodyPart;
import com.catastrophic.health.Episode;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Journey;
import com.catastrophic.health.Lobe;
import com.catastrophic.health.MedicalEvent;
import com.catastrophic.health.Minigame;
import com.catastrophic.health.Organ;
import com.catastrophic.health.Trauma;
import com.catastrophic.health.Treatment;
import com.catastrophic.item.ModItems;
import com.catastrophic.item.MonitorSlot;
import com.catastrophic.network.Network;
import com.catastrophic.procedure.Procedure;
import com.catastrophic.server.ServerEvents;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import javax.annotation.Nullable;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;

/** Opens every screen in a throwaway world, saves screenshots and quits: ./gradlew runClient -Pshowcase */
@Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID, value = Dist.CLIENT)
final class Showcase {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Null when off, otherwise what the names of the wanted pictures start with, separated by commas. */
    @Nullable
    private static final String WANTED = System.getProperty("catastrophic.showcase");

    /** Does something, waits for it to show, then takes a picture. A step with a condition may wait up to its ticks for it. */
    private record Step(String picture, int ticks, Runnable action, @Nullable BooleanSupplier ready) {
        Step(String picture, int ticks, Runnable action) {
            this(picture, ticks, action, null);
        }
    }

    private static net.minecraft.world.phys.Vec3 before = net.minecraft.world.phys.Vec3.ZERO;
    private static float looking;

    /** Plays the open minigame through the real screen, mouse and keys. */
    private static boolean playing;
    /** Where the player stops for a picture. */
    private static BooleanSupplier rest = () -> false;
    private static Bot bot;
    private static Procedure botPlays;
    private static Bot.Move last = new Bot.Move(0, 0, false, false, false, 0);

    private static final Block[] COLORS = {Blocks.RED_WOOL, Blocks.LIME_WOOL, Blocks.BLUE_WOOL, Blocks.YELLOW_WOOL, Blocks.SEA_LANTERN, Blocks.OAK_LOG, Blocks.MAGENTA_WOOL, Blocks.DIAMOND_BLOCK};

    private static List<Step> steps;
    private static int current = -1;
    private static int waited;
    private static boolean loading;
    private static int clock, pictures, handsOf = -1;
    private static long spent;

    private Showcase() {}

    /** Not peaceful, which would switch the mod off, but nobody comes to visit. */
    private static GameRules calm() {
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        return rules;
    }

    private static boolean wanted(String picture) {
        for (String start : WANTED.split(",", -1)) if (picture.startsWith(start)) return true;
        return false;
    }

    @SubscribeEvent
    static void tick(TickEvent.ClientTickEvent event) {
        if (WANTED == null || event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (!loading) {
            minecraft.options.onboardAccessibility = false;
            minecraft.options.pauseOnLostFocus = false;
            minecraft.options.tutorialStep = TutorialSteps.NONE;
            minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
            minecraft.options.guiScale().set(2);
            minecraft.getToasts().clear();
            if (minecraft.getOverlay() != null || !(minecraft.screen instanceof TitleScreen)) return;
            loading = true;
            minecraft.createWorldOpenFlows().createFreshLevel("showcase-" + System.currentTimeMillis(),
                    new LevelSettings("Showcase", GameType.SURVIVAL, false, Difficulty.NORMAL, true, calm(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(0, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (minecraft.player == null || minecraft.player.tickCount < 40) return;
        minecraft.getToasts().clear();
        if (steps == null) steps = steps(minecraft);
        if (current >= 0) {
            Step step = steps.get(current);
            boolean wanted = wanted(step.picture);
            if (++waited < (wanted ? step.ticks : 1) && !(wanted && step.ready != null && waited > 20 && step.ready.getAsBoolean())) return;
            if (wanted) Screenshot.grab(minecraft.gameDirectory, step.picture + ".png", minecraft.getMainRenderTarget(), message -> {});
        }
        waited = 0;
        if (++current == steps.size()) {
            minecraft.stop();
            current = Integer.MIN_VALUE;
        } else if (current >= 0) {
            steps.get(current).action.run();
        }
    }

    @SubscribeEvent
    static void play(TickEvent.RenderTickEvent event) {
        if (WANTED == null || event.phase != TickEvent.Phase.START || !playing || rest.getAsBoolean()) return;
        Minecraft minecraft = Minecraft.getInstance();
        Procedure procedure = MinigameScreen.playing();
        if (procedure == null) return;
        if (procedure != botPlays) {
            botPlays = procedure;
            bot = new Bot(procedure);
            last = new Bot.Move(0, 0, false, false, false, 0);
        }
        Bot.Move move = bot.next();
        MinigameScreen screen = (MinigameScreen) minecraft.screen;
        float[] at = screen.onScreen(move.x(), move.y());
        try {
            for (int i = 0; i < 2; i++) {
                var position = MouseHandler.class.getDeclaredField(i == 0 ? "xpos" : "ypos");
                position.setAccessible(true);
                position.setDouble(minecraft.mouseHandler, at[i] * minecraft.getWindow().getGuiScale());
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        if (move.main() != last.main()) press(screen, at, 0, move.main());
        if (move.second() != last.second()) press(screen, at, 1, move.second());
        if (move.confirm() && !last.confirm()) screen.keyPressed(InputConstants.KEY_SPACE, 0, 0);
        if (!move.confirm() && last.confirm()) screen.keyReleased(InputConstants.KEY_SPACE, 0, 0);
        if (move.wheel() != 0) screen.mouseScrolled(at[0], at[1], move.wheel());
        last = move;
    }

    /** Hands are drawn on an empty depth buffer. Whatever is left in it cuts pieces out of them. */
    @SubscribeEvent
    static void hands(net.minecraftforge.client.event.RenderHandEvent event) {
        if (WANTED == null || steps == null || current < 0 || !wanted(steps.get(current).picture) || handsOf == current) return;
        if (waited < 20) return;
        handsOf = current;
        float[] depth = new float[1];
        var main = Minecraft.getInstance().getMainRenderTarget();
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GL11.glReadPixels(main.width / 2, 4, 1, 1, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, depth);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
        LOGGER.info("SHOWCASE hands judged {} in {}: depth {}, written {}, canvas {} of {}", depth[0] < 1 ? "WRONG" : "right", steps.get(current).picture, depth[0],
                GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK), GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING), main.frameBufferId);
    }

    /** The first and the last to hear of the finished interface stand on both sides of the picture's shader. */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    static void startClock(net.minecraftforge.client.event.RenderGuiEvent.Post event) {
        if (travelling()) startClock();
    }

    /** Anything but a journey is drawn under the interface. */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    static void startClock(net.minecraftforge.client.event.RenderGuiEvent.Pre event) {
        if (!travelling()) startClock();
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    static void stopClock(net.minecraftforge.client.event.RenderGuiEvent.Pre event) {
        if (!travelling()) stopClock();
    }

    private static boolean travelling() {
        return Minecraft.getInstance().player != null && com.catastrophic.health.HealthCapability.get(Minecraft.getInstance().player).trip > 0;
    }

    private static void startClock() {
        if (!timing()) return;
        if (clock == 0) clock = org.lwjgl.opengl.GL15.glGenQueries();
        org.lwjgl.opengl.GL15.glBeginQuery(org.lwjgl.opengl.GL33.GL_TIME_ELAPSED, clock);
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    static void stopClock(net.minecraftforge.client.event.RenderGuiEvent.Post event) {
        if (travelling()) stopClock();
    }

    private static void stopClock() {
        if (!timing() || clock == 0) return;
        org.lwjgl.opengl.GL15.glEndQuery(org.lwjgl.opengl.GL33.GL_TIME_ELAPSED);
        long took = org.lwjgl.opengl.GL33.glGetQueryObjectui64(clock, org.lwjgl.opengl.GL15.GL_QUERY_RESULT);
        if (waited < 80) return; // The wave has to rise first.
        spent += took;
        pictures++;
    }

    private static boolean timing() {
        return WANTED != null && steps != null && current >= 0 && wanted(steps.get(current).picture) && steps.get(current).picture.startsWith("60_cost_") && steps.get(current).ticks > 100;
    }

    private static void press(MinigameScreen screen, float[] at, int button, boolean down) {
        // A mouse button only counts over the workspace, where the bot always is.
        if (down) screen.mouseClicked(at[0], at[1], button);
        else screen.mouseReleased(at[0], at[1], button);
    }

    private static void treat(Minecraft minecraft, Treatment treatment) {
        playing = false;
        HealthState prepared = new HealthState();
        BodyPart part = Bot.prepare(prepared, treatment);
        if (treatment == Treatment.HEART_LUNG_MACHINE) { // Nobody runs it on their own still heart.
            prepared.arrested = false;
            prepared.toxins = 40;
        }
        HealthCapability.get(minecraft.player).load(prepared.save());
        onServer((player, s) -> {
            s.load(prepared.save());
            if (!treatment.byHand()) player.getInventory().setItem(8, new ItemStack(ModItems.BY_TREATMENT.get(treatment).get()));
            if (treatment.measured()) player.getInventory().setItem(7, new ItemStack(ModItems.SYRINGE.get()));
        });
        minecraft.setScreen(new MinigameScreen(new HealthScreen(minecraft.player), treatment, part));
    }

    /** Ticks until the bot is in the thick of it. */
    private static int midway(Treatment treatment) {
        return switch (treatment) {
            case BARE_HANDS -> 12;
            case SPLINT -> 22;
            case CHEST_DRAIN, SURGICAL_SAW -> 130;
            case AED, DEFIBRILLATOR, AIRWAY_TUBE -> 90;
            case HEART_LUNG_MACHINE -> 420;
            case FULL_EXAMINATION -> 300;
            case TREPAN, BLOOD_BAG, SUTURE -> 80;
            default -> 40;
        };
    }

    private static void accessible(boolean on) {
        ClientConfig.REDUCED_EFFECTS.set(on);
        ClientConfig.PERSISTENT_INSTRUCTIONS.set(on);
    }

    private static List<Step> steps(Minecraft minecraft) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("00_no_monitor", 14, () -> {
            onServer((player, s) -> {
                for (int i = 0; i < 8; i++) player.serverLevel().setBlock(player.blockPosition().offset(i % 4 * 3 - 4, 0, 6 + i / 4 * 4), COLORS[i].defaultBlockState(), 3);
                player.teleportTo(player.serverLevel(), player.getX(), player.getY(), player.getZ(), 0, 4);
                s.limb(BodyPart.LEFT_THIGH).bleed = 0.3F;
                s.limb(BodyPart.LEFT_THIGH).skin = 40;
            });
            panel(minecraft, BodyPart.LEFT_THIGH, BodyRenderer.Layer.SKIN);
        }));
        steps.add(new Step("00_no_monitor_pain", 14, () -> onServer((player, s) -> {
            s.pain = 95;
            s.limb(BodyPart.RIGHT_FOOT).bleed = 0.3F;
        })));
        steps.add(new Step("00_inventory", 14, () -> {
            onServer((player, s) -> {
                s.load(new HealthState().save());
                MonitorSlot.wrist(player).setItem(0, new ItemStack(ModItems.VITAL_MONITOR.get()));
                ModItems.BY_TREATMENT.values().forEach(item -> player.getInventory().add(new ItemStack(item.get())));
            });
            minecraft.setScreen(new InventoryScreen(minecraft.player));
        }));
        steps.add(new Step("00_creative", 14, () -> {
            onServer((player, s) -> player.setGameMode(GameType.CREATIVE));
            minecraft.gameMode.setLocalMode(GameType.CREATIVE);
            CreativeModeInventoryScreen screen = new CreativeModeInventoryScreen(minecraft.player, minecraft.player.connection.enabledFeatures(), false);
            minecraft.setScreen(screen);
            for (var tab : BuiltInRegistries.CREATIVE_MODE_TAB) if (tab.getType() == CreativeModeTab.Type.INVENTORY) select(screen, tab);
        }));
        steps.add(new Step("10_sense_none", 14, () -> {
            onServer((player, s) -> player.setGameMode(GameType.SURVIVAL));
            minecraft.gameMode.setLocalMode(GameType.SURVIVAL);
            minecraft.setScreen(null);
            Perception.force(Perception.Sense.TUNNEL, 0);
        }));
        for (Perception.Sense sense : Perception.Sense.values()) {
            steps.add(new Step("10_sense_" + sense.name().toLowerCase(java.util.Locale.ROOT), 8, () -> Perception.force(sense, 0.8F)));
        }
        for (Episode episode : Episode.ALL) {
            if (episode == Episode.FADING) continue;
            steps.add(new Step("11_episode_" + episode.name().toLowerCase(java.util.Locale.ROOT), 34, () -> {
                Perception.force();
                onServer((player, s) -> {
                    s.load(new HealthState().save());
                    if (episode == Episode.DROWNING) {
                        flood(player, true);
                        s.lungWater = 30;
                    }
                    s.begin(episode);
                });
            }));
        }
        steps.add(new Step("11_sleepless", 60, () -> {
            onServer((player, s) -> {
                flood(player, false);
                s.load(new HealthState().save());
                s.awake = 7.5F * HealthState.DAY;
            });
        }));
        for (Network.Effect effect : Network.Effect.values()) {
            steps.add(new Step("12_effect_" + effect.name().toLowerCase(java.util.Locale.ROOT), 5, () -> {
                onServer((player, s) -> s.load(new HealthState().save()));
                Perception.force(Perception.Sense.TUNNEL, 0);
                minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                Vfx.show(minecraft.player.getId(), effect, effect == Network.Effect.HEAD ? BodyPart.HEAD : BodyPart.THORAX);
            }));
        }
        steps.add(new Step("12_dripping", 70, () -> onServer((player, s) -> {
            s.limb(BodyPart.LEFT_FOREARM).bleed = 1.4F;
            s.limb(BodyPart.LEFT_FOREARM).skin = 20;
            s.limb(BodyPart.RIGHT_SHIN).infection = 100;
            s.limb(BodyPart.RIGHT_SHIN).necrosis = 90;
            s.temperature = 34;
        })));
        steps.add(new Step("14_calm", 90, () -> {
            Perception.force();
            onServer((player, s) -> s.load(new HealthState().save()));
        }));
        steps.add(new Step("14_mind_phantoms", 30, () -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            onServer((player, s) -> {
                s.load(new HealthState().save());
                s.brain.delirium = 90;
                s.brain.amnesia = 70;
            });
            for (int i = 0; i < 6; i++) Phantoms.appear(minecraft.player);
        }));
        steps.add(new Step("14_mind_nod", 3, () -> Vfx.show(minecraft.player.getId(), Network.Effect.NOD, BodyPart.HEAD)));
        steps.add(new Step("14_mind_nod_shut", 9, () -> {}));
        steps.add(new Step("14_mind_dissolve", 8, () -> Vfx.dissolve(minecraft.player)));
        steps.add(new Step("14_mind_forgotten", 14, () -> minecraft.setScreen(new InventoryScreen(minecraft.player))));
        steps.add(new Step("14_mind_forgotten_carried", 14, () -> {
            for (int slot = 9; slot < 36 && minecraft.player.inventoryMenu.getCarried().isEmpty(); slot++) {
                ItemStack stack = minecraft.player.getInventory().getItem(slot);
                if (Forgetting.faceless(stack)) minecraft.player.inventoryMenu.setCarried(stack.copyWithCount(3));
            }
        }));
        steps.add(new Step("14_mind_flashback", 100, () -> minecraft.setScreen(null)));
        steps.add(new Step("14_mind_flashback_a", 14, () -> {
            Perception.force();
            Memories.flash(60, 1);
        }));
        steps.add(new Step("14_mind_flashback_b", 26, () -> {}));
        steps.add(new Step("14_mind_flashback_end", 80, () -> {}));
        steps.add(new Step("14_mind_lapse", 125, () -> {
            before = minecraft.player.position();
            looking = minecraft.player.getYRot();
            Vfx.show(minecraft.player.getId(), Network.Effect.LAPSE, BodyPart.HEAD);
        }));
        steps.add(new Step("13_healed", 5, () -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            Perception.force();
            if (wanted("14_mind_lapse")) LOGGER.info("SHOWCASE: the legs went {} blocks on their own", before.distanceTo(minecraft.player.position()));
            minecraft.player.setPos(before);
            minecraft.player.setYRot(looking);
            onServer((player, s) -> s.load(new HealthState().save()));
        }));
        steps.add(new Step("01_hud", 12, () -> onServer((player, s) -> {
            s.limb(BodyPart.LEFT_THIGH).skin = 35;
            s.limb(BodyPart.LEFT_THIGH).bleed = 0.3F;
            s.limb(BodyPart.LEFT_THIGH).shrapnel = 1;
            s.limb(BodyPart.RIGHT_FOREARM).fracture = 30;
            s.limb(BodyPart.RIGHT_FOREARM).muscle = 40;
            s.limb(BodyPart.LEFT_FOREARM).dislocation = 100;
            s.limb(BodyPart.RIGHT_SHIN).tourniquet = true;
            s.limb(BodyPart.ABDOMEN).infection = 60;
            s.limb(BodyPart.ABDOMEN).skin = 60;
            s.limb(BodyPart.LEFT_FOREARM).splint = true;
            s.limb(BodyPart.LEFT_FOREARM).tourniquet = true;
            s.limb(BodyPart.LEFT_FOREARM).infection = 20;
            s.limb(BodyPart.LEFT_FOREARM).shrapnel = 2;
            s.limb(BodyPart.LEFT_FOREARM).fracture = 20;
            s.brain.concussion = 45;
            s.brain.cte = 30;
            s.brain.integrity = 70;
            s.brain.hurt(Lobe.OCCIPITAL, 60);
            s.brain.hurt(Lobe.FRONTAL, 25);
            s.blood = 4;
        })));
        steps.add(new Step("02_panel_skin", 40, () -> panel(minecraft, BodyPart.LEFT_THIGH, BodyRenderer.Layer.SKIN)));
        steps.add(new Step("02_panel_muscle", 12, () -> panel(minecraft, BodyPart.THORAX, BodyRenderer.Layer.MUSCLE)));
        steps.add(new Step("02_panel_bones", 12, () -> panel(minecraft, BodyPart.LEFT_FOREARM, BodyRenderer.Layer.BONES)));
        steps.add(new Step("02_panel_organs", 12, () -> panel(minecraft, BodyPart.HEAD, BodyRenderer.Layer.ORGANS)));
        steps.add(new Step("02_panel_labs", 12, () -> {
            panel(minecraft, BodyPart.THORAX, BodyRenderer.Layer.SKIN);
            ((HealthScreen) minecraft.screen).show(HealthScreen.Page.LABS);
        }));
        steps.add(new Step("02_panel_record", 40, () -> {
            onServer((player, s) -> {
                s.record.watch(s, player.level().getDayTime());
                s.events.add(MedicalEvent.BONE_BROKEN);
                s.events.add(MedicalEvent.ARTERY_TORN);
                ServerEvents.report(player, s);
                Network.treat(player, player, BodyPart.LEFT_THIGH, Treatment.SUTURE, 0.3F, 1, Network.Work.DONE);
                Network.treat(player, player, BodyPart.LEFT_FOREARM, Treatment.MORPHINE, 1, 1, Network.Work.DONE);
            });
            panel(minecraft, BodyPart.THORAX, BodyRenderer.Layer.SKIN);
            ((HealthScreen) minecraft.screen).show(HealthScreen.Page.RECORD);
        }));
        steps.add(new Step("02_panel_crowded", 40, () -> {
            onServer((player, s) -> s.setHabit(com.catastrophic.health.Drug.OPIOID, 60));
            onServer((player, s) -> {
                for (BodyPart part : BodyPart.ALL) {
                    if (!part.isLimb()) continue;
                    s.limb(part).bleed = 0.4F;
                    s.limb(part).skin = 40;
                }
                s.pain = 95;
            });
            panel(minecraft, BodyPart.RIGHT_FOOT, BodyRenderer.Layer.SKIN);
        }));
        steps.add(new Step("02_panel_useless", 12, () -> {
            panel(minecraft, BodyPart.RIGHT_UPPER_ARM, BodyRenderer.Layer.SKIN);
            ((HealthScreen) minecraft.screen).say(net.minecraft.network.chat.Component.translatable("screen.catastrophic.useless", Treatment.AED.label(), BodyPart.RIGHT_UPPER_ARM.label()));
        }));
        // Nothing medical in the bag, and a broken arm that bleeds.
        steps.add(new Step("02_panel_makeshift", 40, () -> {
            onServer((player, s) -> {
                kept.clear();
                s.limb(BodyPart.LEFT_FOREARM).splint = s.limb(BodyPart.LEFT_FOREARM).tourniquet = false;
                s.limb(BodyPart.LEFT_FOREARM).dressing = 0;
                for (int i = 0; i < 36; i++) kept.add(player.getInventory().items.set(i, ItemStack.EMPTY));
                for (var item : List.of(net.minecraft.world.item.Items.STICK, net.minecraft.world.item.Items.STRING, net.minecraft.world.item.Items.LEATHER, net.minecraft.world.item.Items.WHITE_WOOL,
                        net.minecraft.world.item.Items.HONEY_BOTTLE, net.minecraft.world.item.Items.TORCH, net.minecraft.world.item.Items.SHEARS, net.minecraft.world.item.Items.IRON_AXE)) player.getInventory().add(new ItemStack(item, item.getDefaultInstance().isDamageableItem() ? 1 : 8));
            });
            HealthScreen panel = new HealthScreen(minecraft.player);
            panel.show(BodyPart.LEFT_FOREARM, BodyRenderer.Layer.SKIN);
            minecraft.setScreen(new Screen(Component.empty()) {
                @Override
                protected void init() {
                    panel.init(minecraft, width, height);
                }

                @Override
                public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                    panel.render(g, width * 7 / 10, height * 62 / 100, partialTick);
                }
            });
        }));
        steps.add(new Step("02_panel_makeshift_gone", 5, () -> onServer((player, s) -> {
            for (int i = 0; i < kept.size(); i++) player.getInventory().items.set(i, kept.get(i));
        })));
        steps.add(new Step("02_panel_again", 5, () -> panel(minecraft, BodyPart.RIGHT_UPPER_ARM, BodyRenderer.Layer.SKIN)));
        steps.add(new Step("03_after_antiseptic", 12, () -> {
            ((HealthScreen) minecraft.screen).show(HealthScreen.Page.VITALS);
            Network.requestTreatment(minecraft.player, BodyPart.LEFT_THIGH, Treatment.ANTISEPTIC);
        }));
        Treatment[] shown = {Treatment.RIPPED_DRESSING, Treatment.OPIUM, Treatment.BARE_HANDS, Treatment.FORCEPS, Treatment.SUTURE,
                Treatment.DEFIBRILLATOR, Treatment.TREPAN, Treatment.NEUROSTIMULATOR, Treatment.SURGICAL_KIT, Treatment.SURGICAL_SAW,
                Treatment.SPLINT, Treatment.CHEST_DRAIN, Treatment.PROSTHESIS, Treatment.EXAMINE, Treatment.FULL_EXAMINATION, Treatment.BLOOD_BAG, Treatment.TOURNIQUET, Treatment.BURN_GEL,
                Treatment.AED, Treatment.CULTURE_KIT, Treatment.AIRWAY_TUBE, Treatment.SALINE, Treatment.HEART_LUNG_MACHINE};
        for (Treatment treatment : shown) {
            String name = treatment.name().toLowerCase(java.util.Locale.ROOT);
            // Three pictures: untouched, at work, and the panel after a game played to its end.
            steps.add(new Step("game_" + name + "_1", 20, () -> treat(minecraft, treatment)));
            steps.add(new Step("game_" + name + "_2", midway(treatment), () -> playing = true));
            steps.add(new Step("play_" + name, 20 * 120, () -> playing = true, () -> MinigameScreen.judged >= 0 || !(minecraft.screen instanceof MinigameScreen)));
            steps.add(new Step("play_" + name + "_after", 40, () -> {
                playing = false;
                if (wanted("play_" + name)) LOGGER.info("SHOWCASE: {} was judged {}", name, MinigameScreen.judged);
            }));
        }
        steps.add(new Step("cmi_leave", 100, () -> {
            treat(minecraft, Treatment.SUTURE);
            playing = true;
        }, () -> {
            Procedure procedure = MinigameScreen.playing();
            if (procedure == null || !procedure.committed()) return false;
            minecraft.screen.onClose();
            return false;
        }));
        steps.add(new Step("cmi_left", 60, () -> {
            playing = false;
            if (!(minecraft.screen instanceof MinigameScreen screen)) return;
            float[] leave = screen.onScreen(Procedure.W / 2F + 20, Procedure.H / 2F + 17);
            screen.mouseClicked(leave[0], leave[1], 0);
        }));
        steps.add(new Step("cmi_accessible", 50, () -> {
            accessible(true);
            treat(minecraft, Treatment.SUTURE);
            playing = true;
        }));
        steps.add(new Step("cmi_settings", 12, () -> {
            accessible(false);
            playing = false;
            minecraft.setScreen(new SettingsScreen(new HealthScreen(minecraft.player)));
        }));
        steps.add(new Step("cmi_settings_world", 12, () -> minecraft.screen.keyPressed(InputConstants.KEY_TAB, 0, 0)));
        for (com.catastrophic.procedure.DiagnoseProcedure.Stage stage : com.catastrophic.procedure.DiagnoseProcedure.Stage.values()) {
            steps.add(new Step("cmi_exam_" + (stage.ordinal() + 1), 20 * 90, () -> {
                if (stage.ordinal() == 0) treat(minecraft, Treatment.FULL_EXAMINATION);
                rest = () -> MinigameScreen.playing() instanceof com.catastrophic.procedure.DiagnoseProcedure exam && exam.stage == stage
                        && (stage != com.catastrophic.procedure.DiagnoseProcedure.Stage.SPIN || exam.spinning > 0) && (stage != com.catastrophic.procedure.DiagnoseProcedure.Stage.GEL || exam.fixed);
                playing = true;
            }, () -> rest.getAsBoolean()));
        }
        steps.add(new Step("cmi_wrong_pads", 160, () -> {
            playing = false;
            rest = () -> false;
            treat(minecraft, Treatment.AED);
        }, () -> {
            if (MinigameScreen.playing() instanceof com.catastrophic.procedure.AedProcedure aed) {
                for (int i = 0; i < 2; i++) { // Side by side on the belly.
                    aed.pads.x[i] = 40 + i * 45;
                    aed.pads.y[i] = 140;
                    aed.pads.sealed[i] = false;
                    aed.pads.stuck[i] = true;
                }
                aed.stage = com.catastrophic.procedure.AedProcedure.Stage.ATTACH;
                aed.misplaced = true;
            }
            return false;
        }));
        steps.add(new Step("cmi_pacer_before", 30, () -> minecraft.setScreen(null)));
        steps.add(new Step("cmi_pacer", 40, () -> {
            treat(minecraft, Treatment.DEFIBRILLATOR);
            playing = true;
        }));
        steps.add(new Step("cmi_pacer_on", 50, () -> {
            playing = false;
            if (MinigameScreen.playing() instanceof com.catastrophic.procedure.DefibrillateProcedure game) game.pacing = true;
        }));
        // Name, experience, part, chapter, spread of the chapter.
        Object[][] pages = {{"title", 400, -1, 0, 0}, {"contents", 5000, 0, -1, 0}, {"start", 5000, 0, 0, 0}, {"reading", 5000, 0, 1, 0}, {"organs", 5000, 0, 3, 0}, {"food", 5000, 0, 8, 0}, {"food_more", 5000, 0, 8, 1}, {"wounds", 5000, 0, 10, 0}, {"wounds_more", 5000, 0, 10, 1}, {"improvise", 5000, 0, 11, 0}, {"improvise_more", 5000, 0, 11, 1}, {"garden", 5000, 0, 17, 0}, {"garden_more", 5000, 0, 17, 1}, {"yarrow", 5000, 3, 6, 0},
                {"mind", 5000, 0, 13, 0}, {"doses", 5000, 0, 15, 0}, {"limbs", 5000, 0, 18, 0}, {"equipment", 5000, 1, -1, 0}, {"defibrillator", 5000, 1, 9, 0}, {"procedures", 5000, 2, -1, 0}, {"inject", 5000, 2, 3, 0},
                {"diagnose", 5000, 2, 15, 0}, {"diagnose_more", 5000, 2, 15, 1}, {"medicines", 400, 3, -1, 0}, {"ibuprofen", 5000, 3, 15, 0}, {"vancomycin", 5000, 3, 39, 0}, {"epinephrine", 5000, 3, 40, 0}, {"sealed", 400, 3, 48, 0}};
        for (Object[] page : pages) steps.add(new Step("40_manual_" + page[0], 14, () -> ManualScreen.open((int) page[1], (int) page[2], (int) page[3], (int) page[4])));
        steps.add(new Step("40_manual_parts", 14, () -> {
            var misfits = ManualScreen.misfits();
            LOGGER.info("SHOWCASE manual judged {} {}", misfits.isEmpty() ? "right" : "WRONG", misfits);
            ManualScreen.open(5000, 0, 14, 0);
        }));
        steps.add(new Step("40_manual_turning", 3, () -> minecraft.screen.keyPressed(InputConstants.KEY_RIGHT, 0, 0)));
        // Each in both of its looks, and next to them what grows there anyway.
        steps.add(new Step("39_plants", 40, () -> {
            minecraft.setScreen(null);
            minecraft.options.hideGui = true;
            minecraft.player.setXRot(28);
            minecraft.player.setYRot(minecraft.player.getDirection().toYRot());
            onServer((player, s) -> {
                s.load(new HealthState().save());
                var level = player.serverLevel();
                Direction ahead = player.getDirection(), side = ahead.getClockWise();
                BlockPos at = player.blockPosition().relative(ahead, 3).relative(side, -3);
                var usual = List.of(Blocks.BROWN_MUSHROOM, Blocks.DEAD_BUSH, Blocks.ALLIUM, Blocks.SWEET_BERRY_BUSH, Blocks.FERN);
                int i = 0;
                for (var plant : com.catastrophic.world.ModPlants.BLOCKS.getEntries()) {
                    if (plant.get().defaultBlockState().hasProperty(BlockStateProperties.HANGING) || com.catastrophic.world.ModPlants.HERBS.containsValue(plant)) continue;
                    BlockPos here = at.relative(side, i);
                    for (int row = 0; row < 3; row++) {
                        BlockPos each = here.relative(ahead, row);
                        level.setBlock(each.below(), (plant.getId().getPath().equals("wild_peyote") ? Blocks.SAND : Blocks.GRASS_BLOCK).defaultBlockState(), 2);
                        level.setBlock(each, (row < 2 ? plant.get() : usual.get(i)).defaultBlockState(), 2);
                    }
                    i++;
                }
            });
        }));
        // A garden: every herb from the sprout to the flower.
        steps.add(new Step("39_garden", 40, () -> onServer((player, s) -> {
            clearAhead(player);
            var level = player.serverLevel();
            Direction ahead = player.getDirection(), side = ahead.getClockWise();
            BlockPos at = player.blockPosition().relative(ahead, 2).relative(side, -3);
            int i = 0;
            for (var herb : com.catastrophic.world.ModPlants.HERBS.values()) {
                for (int age = 0; age < 4; age++) {
                    BlockPos each = at.relative(side, i).relative(ahead, age);
                    level.setBlock(each.below(), Blocks.FARMLAND.defaultBlockState(), 2);
                    level.setBlock(each, herb.get().defaultBlockState().setValue(BlockStateProperties.AGE_3, age), 2);
                }
                i++;
            }
        })));
        steps.add(new Step("39_plants_gone", 5, () -> onServer((player, s) -> clearAhead(player))));
        steps.add(new Step("39_trees", 40, () -> {
            minecraft.player.setXRot(-12);
            minecraft.player.setYRot(minecraft.player.getDirection().toYRot());
            onServer((player, s) -> {
                var level = player.serverLevel();
                Direction ahead = player.getDirection(), side = ahead.getClockWise();
                int i = -3;
                for (String name : new String[] {"wild_caapi", "wild_yopo"}) {
                    var state = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new net.minecraft.resources.ResourceLocation(Catastrophic.MOD_ID, name)).defaultBlockState();
                    boolean yopo = name.equals("wild_yopo");
                    BlockPos trunk = player.blockPosition().relative(ahead, 4).relative(side, i);
                    for (int up = 0; up < 4; up++) level.setBlock(trunk.above(up), (yopo ? Blocks.ACACIA_LOG : Blocks.JUNGLE_LOG).defaultBlockState(), 2);
                    for (int x = -1; x < 3; x++) for (int z = -1; z < 2; z++) level.setBlock(trunk.above(4).relative(side, x).relative(ahead, z), (yopo ? Blocks.ACACIA_LEAVES : Blocks.JUNGLE_LEAVES).defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 2);
                    for (int up = 1; up < 3; up++) level.setBlock(trunk.above(up).relative(ahead, -1), state.setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, ahead.getOpposite()), 2);
                    level.setBlock(trunk.above(2).relative(side), state.setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, side), 2);
                    for (int x = 1; x < 3; x++) level.setBlock(trunk.above(3).relative(side, x), state.setValue(BlockStateProperties.HANGING, true), 2);
                    i += 5;
                }
            });
        }));
        steps.add(new Step("39_trees_gone", 5, () -> {
            minecraft.options.hideGui = false;
            minecraft.player.setXRot(0);
            onServer((player, s) -> clearAhead(player));
        }));
        // Crouching with a snowball and a swollen arm: it goes on the arm, not through the air.
        steps.add(new Step("41_crouch_before", 20, () -> {
            minecraft.setScreen(null);
            minecraft.options.keyShift.setDown(true);
            onServer((player, s) -> {
                s.load(new HealthState().save());
                s.limb(BodyPart.LEFT_FOREARM).swelling = 60;
                player.getInventory().setItem(player.getInventory().selected, new ItemStack(net.minecraft.world.item.Items.SNOWBALL, 8));
            });
        }));
        steps.add(new Step("41_crouch", 20, () -> minecraft.gameMode.useItem(minecraft.player, net.minecraft.world.InteractionHand.MAIN_HAND)));
        steps.add(new Step("41_crouch_after", 5, () -> {
            if (wanted("41_crouch")) LOGGER.info("SHOWCASE crouching judged {}", minecraft.screen instanceof HealthScreen && minecraft.player.getMainHandItem().getCount() == 8 ? "right" : "WRONG");
            minecraft.options.keyShift.setDown(false);
            minecraft.setScreen(null);
        }));
        steps.add(new Step("41_thirst", 20, () -> {
            minecraft.setScreen(null);
            onServer((player, s) -> {
                s.load(new HealthState().save());
                s.hydration = 33;
            });
        }));
        for (float warmth : new float[] {28, 30, 33, 35.5F, 37, 38, 39.5F, 41, 42}) {
            steps.add(new Step("41_orb_" + warmth, 14, () -> onServer((player, s) -> {
                s.load(new HealthState().save());
                s.temperature = warmth;
                player.getInventory().selected = 1 + (int) warmth % 2;
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(player.getInventory().selected));
            })));
        }
        steps.add(new Step("41_hydration_gain", 26, () -> onServer((player, s) -> {
            s.hydration = 33;
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.MUSHROOM_STEW));
            player.getFoodData().setFoodLevel(9);
        })));
        steps.add(new Step("41_food_tooltips", 5, () -> foods(minecraft)));
        steps.add(new Step("41_food_tooltips_forgotten", 25, () -> {
            foods(minecraft);
            onServer((player, s) -> s.brain.amnesia = 100);
        }));
        if (net.minecraftforge.fml.ModList.get().isLoaded("sereneseasons")) {
            for (String season : new String[] {"mid_summer", "mid_autumn", "mid_winter", "mid_spring"}) {
                steps.add(new Step("41_season_" + season, 60, () -> {
                    onServer((player, s) -> {
                        s.load(new HealthState().save());
                        player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4), "season set " + season);
                    });
                    panel(minecraft, BodyPart.THORAX, BodyRenderer.Layer.SKIN);
                }, () -> {
                    if (minecraft.player.tickCount % 20 == 0) LOGGER.info("SHOWCASE {}: {} degrees in {}", season, com.catastrophic.health.Climate.ambient(minecraft.player), minecraft.level.getBiome(minecraft.player.blockPosition()).unwrapKey().get().location());
                    return false;
                }));
            }
        }
        for (Journey journey : Journey.ALL) {
            String name = "41_journey_" + journey.name().toLowerCase(java.util.Locale.ROOT);
            steps.add(new Step(name + "_1", 130, () -> {
                minecraft.setScreen(null);
                com.catastrophic.Config.STRAYING.set(false); // Or the pictures would be taken somewhere else.
                onServer((player, s) -> {
                    s.load(new HealthState().save());
                    s.travel(journey, net.minecraft.util.RandomSource.create(7));
                    s.wave = journey == Journey.IBOGAINE ? 6 : 1;
                });
            }));
            steps.add(new Step(name + "_2", 90, () -> {}));
            steps.add(new Step(name + "_3", 90, () -> {}));
            steps.add(new Step(name + "_other", 130, () -> onServer((player, s) -> {
                s.load(new HealthState().save());
                s.travel(journey, net.minecraft.util.RandomSource.create(2024));
            })));
        }
        steps.add(new Step("41_journey_panic", 60, () -> onServer((player, s) -> {
            s.load(new HealthState().save());
            s.travel(Journey.PSILOCYBIN, net.minecraft.util.RandomSource.create(7));
            s.panicking = true;
            s.begin(Episode.PANIC);
        })));
        steps.add(new Step("41_journey_panic_after", 60, () -> {
            onServer((player, s) -> {
                s.load(new HealthState().save());
                s.addDrug(com.catastrophic.health.Drug.PSYCHEDELIC, 40);
                s.panicking = true;
            });
            panel(minecraft, BodyPart.THORAX, BodyRenderer.Layer.SKIN);
        }));
        steps.add(new Step("41_straying", 700, () -> {
            minecraft.setScreen(null);
            com.catastrophic.Config.STRAYING.set(true);
            before = minecraft.player.position();
            onServer((player, s) -> {
                s.load(new HealthState().save());
                s.travel(Journey.YOPO, net.minecraft.util.RandomSource.create(7));
            });
        }, () -> minecraft.player.position().distanceTo(before) > 4));
        steps.add(new Step("41_strayed", 1, () -> {
            if (wanted("41_strayed")) LOGGER.info("SHOWCASE straying judged {}", minecraft.player.position().distanceTo(before) > 4 ? "right" : "WRONG");
            com.catastrophic.Config.STRAYING.set(false);
            onServer((player, s) -> player.teleportTo(before.x, before.y, before.z));
        }));
        steps.add(new Step("41_journey_panel", 60, () -> panel(minecraft, BodyPart.THORAX, BodyRenderer.Layer.SKIN)));
        steps.add(new Step("42_lost_arm_and_leg", 30, () -> {
            onServer((player, s) -> {
                s.load(new HealthState().save());
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(net.minecraft.world.item.Items.GOLDEN_LEGGINGS));
                Trauma.sever(s, BodyPart.RIGHT_UPPER_ARM, 0);
                Trauma.sever(s, BodyPart.LEFT_SHIN, 0);
            });
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        steps.add(new Step("42_lost_hand", 30, () -> onServer((player, s) -> {
            s.load(new HealthState().save());
            for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) if (slot.isArmor()) player.setItemSlot(slot, ItemStack.EMPTY);
            Trauma.sever(s, BodyPart.RIGHT_FOREARM, 0);
            Trauma.sever(s, BodyPart.LEFT_FOOT, 0);
        })));
        steps.add(new Step("44_before", 60, () -> {
            onServer((player, s) -> s.load(new HealthState().save())); // Whatever a journey before this one has left behind.
            minecraft.setScreen(null);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        steps.add(new Step("44_bandages", 30, () -> onServer((player, s) -> {
            s.load(new HealthState().save());
            for (BodyPart part : new BodyPart[] {BodyPart.HEAD, BodyPart.ABDOMEN, BodyPart.LEFT_FOREARM, BodyPart.RIGHT_UPPER_ARM, BodyPart.LEFT_THIGH, BodyPart.RIGHT_SHIN}) {
                s.limb(part).skin = 40;
                s.limb(part).dressing = 0.8F;
            }
            s.limb(BodyPart.THORAX).burn = 70;
            s.limb(BodyPart.LEFT_SHIN).skin = 20;
            Trauma.sever(s, BodyPart.RIGHT_FOOT, 0);
            s.limb(BodyPart.RIGHT_FOOT).dressing = 0.8F;
        })));
        steps.add(new Step("45_hand_wall", 40, () -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.player.setXRot(40);
            onServer((player, s) -> {
                s.load(new HealthState().save());
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.getInventory().selected = 0;
                for (Direction side : Direction.Plane.HORIZONTAL) player.serverLevel().setBlockAndUpdate(player.blockPosition().relative(side), Blocks.STONE.defaultBlockState());
            });
        }));
        steps.add(new Step("45_hand_bleeding", 60, () -> onServer((player, s) -> {
            s.limb(BodyPart.LEFT_FOREARM).bleed = 1.4F;
            s.limb(BodyPart.LEFT_FOREARM).skin = 20;
        })));
        steps.add(new Step("45_hand_cold", 60, () -> onServer((player, s) -> {
            s.load(new HealthState().save());
            s.temperature = 34;
        })));
        steps.add(new Step("45_hand_concussed", 40, () -> onServer((player, s) -> {
            s.load(new HealthState().save());
            s.brain.concussion = 80;
        })));
        steps.add(new Step("45_hand_fallen", 40, () -> onServer((player, s) -> {
            s.load(new HealthState().save());
            s.sprawled = 8;
        })));
        if (net.minecraftforge.fml.ModList.get().isLoaded("oculus")) steps.add(new Step("45_hand_reloaded", 40, () -> {
            try {
                Class.forName("net.irisshaders.iris.Iris").getMethod("reload").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }));
        steps.add(new Step("45_hand_weather", 60, () -> onServer((player, s) -> player.serverLevel().setWeatherParameters(0, 6000, true, false))));
        steps.add(new Step("45_hand_water", 60, () -> onServer((player, s) -> flood(player, true))));
        steps.add(new Step("45_hand_night", 60, () -> onServer((player, s) -> {
            flood(player, false);
            player.serverLevel().setWeatherParameters(6000, 0, false, false);
            player.serverLevel().setDayTime(18000);
        })));
        steps.add(new Step("45_hand_gone", 2, () -> {
            minecraft.player.setXRot(0);
            onServer((player, s) -> {
                s.load(new HealthState().save());
                for (Direction side : Direction.Plane.HORIZONTAL) player.serverLevel().setBlockAndUpdate(player.blockPosition().relative(side), Blocks.AIR.defaultBlockState());
            });
        }));
        steps.add(new Step("42_first_person", 30, () -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        if (net.minecraftforge.fml.ModList.get().isLoaded("jade")) {
            steps.add(new Step("43_jade", 40, () -> {
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                minecraft.player.setYRot(minecraft.player.getDirection().toYRot());
                minecraft.player.setXRot(0);
                onServer((player, s) -> {
                    s.load(new HealthState().save());
                    player.serverLevel().setBlockAndUpdate(player.blockPosition().relative(player.getDirection(), 2).above(), net.minecraft.world.level.block.Blocks.DIAMOND_ORE.defaultBlockState());
                });
            }));
            steps.add(new Step("43_jade_clouded", 40, () -> onServer((player, s) -> s.brain.amnesia = 15)));
            steps.add(new Step("43_jade_amnesia", 40, () -> onServer((player, s) -> s.brain.amnesia = 100)));
            steps.add(new Step("43_jade_journey", 80, () -> onServer((player, s) -> {
                s.load(new HealthState().save());
                s.travel(Journey.LYSERGIDE, net.minecraft.util.RandomSource.create(7));
            })));
            steps.add(new Step("43_jade_unconscious", 60, () -> onServer((player, s) -> {
                s.load(new HealthState().save());
                s.unconscious = true;
                s.consciousness = 0;
            })));
        }
        steps.add(new Step("50_ruined_body", 40, () -> {
            onServer((player, s) -> {
                s.fibrillation = 0;
                s.limb(BodyPart.HEAD).burn = 40;
                s.limb(BodyPart.HEAD).skin = 60;
                s.limb(BodyPart.THORAX).burn = 75;
                s.limb(BodyPart.THORAX).skin = 40;
                s.limb(BodyPart.RIGHT_UPPER_ARM).burn = 45;
                s.limb(BodyPart.RIGHT_SHIN).tourniquet = false;
                s.limb(BodyPart.RIGHT_SHIN).necrosis = 60;
                s.limb(BodyPart.RIGHT_FOOT).necrosis = 90;
                s.setOrgan(Organ.LEFT_LUNG, 35);
                s.setOrgan(Organ.LIVER, 15);
                s.pneumothorax = 45;
                s.toxins = 50;
                s.temperature = 39;
                Trauma.sever(s, BodyPart.LEFT_FOREARM, 0.6F);
                Trauma.sever(s, BodyPart.LEFT_SHIN, 0.1F);
                s.limb(BodyPart.LEFT_SHIN).prosthesis = true;
                s.limb(BodyPart.LEFT_FOOT).prosthesis = true;
            });
            panel(minecraft, BodyPart.THORAX, BodyRenderer.Layer.SKIN);
        }));
        steps.add(new Step("51_ruined_organs", 12, () -> panel(minecraft, BodyPart.ABDOMEN, BodyRenderer.Layer.ORGANS)));
        steps.add(new Step("51_small_window", 20, () -> {
            minecraft.getWindow().setWindowed(854, 480);
            panel(minecraft, BodyPart.LEFT_THIGH, BodyRenderer.Layer.SKIN);
        }));
        steps.add(new Step("51_small_window_game", 60, () -> {
            treat(minecraft, Treatment.SUTURE);
            playing = true;
        }));
        int[][] windows = {{640, 480}, {1000, 1000}, {1920, 800}};
        for (int[] window : windows) {
            for (int gui = 1; gui <= 3; gui += 2) {
                int scale = gui;
                steps.add(new Step("cmi_window_" + window[0] + "x" + window[1] + "_scale" + scale, 24, () -> {
                    minecraft.getWindow().setWindowed(window[0], window[1]);
                    minecraft.options.guiScale().set(scale);
                    minecraft.resizeDisplay();
                }));
            }
        }
        steps.add(new Step("52_third_person", 20, () -> {
            playing = false;
            minecraft.setScreen(null);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }));
        steps.add(new Step("98_fading", 24, () -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.setScreen(null);
            onServer((player, s) -> {
                s.load(new HealthState().save());
                s.arrested = true;
                s.consciousness = 5;
                s.unconscious = true;
                s.begin(Episode.FADING);
            });
        }));
        // What a journey costs the graphics card at 2560x1440, in the log. Not a picture to look at.
        steps.add(new Step("60_cost", 20, () -> {
            minecraft.setScreen(null);
            minecraft.options.hideGui = false;
            minecraft.options.enableVsync().set(false);
            minecraft.options.framerateLimit().set(260);
            minecraft.getWindow().setWindowed(2560, 1440);
            com.catastrophic.Config.STRAYING.set(false);
        }));
        java.util.Map<String, java.util.function.Consumer<HealthState>> costs = new java.util.LinkedHashMap<>();
        costs.put("healthy", s -> {});
        costs.put("concussion", s -> {
            s.brain.concussion = 95;
            s.brain.delirium = 70;
        });
        for (Journey journey : Journey.ALL) costs.put(journey.name().toLowerCase(java.util.Locale.ROOT), s -> {
            s.travel(journey, net.minecraft.util.RandomSource.create(7));
            s.wave = 6;
        });
        costs.forEach((what, cause) -> {
            String name = "60_cost_" + what;
            steps.add(new Step(name, 130, () -> {
                onServer((player, s) -> {
                    s.load(new HealthState().save());
                    cause.accept(s);
                });
                spent = pictures = 0;
            }));
            steps.add(new Step(name + "_log", 1, () -> {
                if (wanted(name)) LOGGER.info("SHOWCASE judged {}: {} ms a frame at {}x{}, {} fps", name, String.format("%.2f", spent / 1e6 / Math.max(1, pictures)), minecraft.getMainRenderTarget().width, minecraft.getMainRenderTarget().height, minecraft.getFps());
            }));
        });
        steps.add(new Step("60_cost_done", 10, () -> {
            minecraft.getWindow().setWindowed(854, 480);
            onServer((player, s) -> s.load(new HealthState().save()));
        }));
        steps.add(new Step("99_unconscious", 15, () -> {
            minecraft.setScreen(null);
            onServer((player, s) -> {
                s.load(new HealthState().save());
                s.fibrillation = 60;
                s.consciousness = 5;
                s.unconscious = true;
            });
        }));
        steps.add(new Step("99_unconscious_f1", 15, () -> minecraft.options.hideGui = true));
        return steps;
    }

    private static void select(CreativeModeInventoryScreen screen, CreativeModeTab tab) {
        try {
            var method = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
            method.setAccessible(true);
            method.invoke(screen, tab);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final List<ItemStack> kept = new ArrayList<>();

    /** What the tooltips of food and drink say about water. */
    private static void foods(Minecraft minecraft) {
        minecraft.setScreen(new Screen(Component.empty()) {
            @Override
            public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                renderBackground(g);
                int i = 0;
                for (var item : List.of(net.minecraft.world.item.Items.APPLE, net.minecraft.world.item.Items.BREAD, net.minecraft.world.item.Items.MUSHROOM_STEW, net.minecraft.world.item.Items.POTION,
                        net.minecraft.world.item.Items.MILK_BUCKET, com.catastrophic.item.ModItems.BY_TREATMENT.get(Treatment.REHYDRATION_SALTS).get())) {
                    g.renderTooltip(font, new ItemStack(item), i % 2 * 190, 24 + i++ / 2 * 70);
                }
            }
        });
    }

    private static void panel(Minecraft minecraft, BodyPart part, BodyRenderer.Layer layer) {
        HealthScreen panel = new HealthScreen(minecraft.player);
        panel.show(part, layer);
        minecraft.setScreen(panel);
    }

    /** Puts the player into a glass box full of water, or takes it away again. */
    private static void flood(ServerPlayer player, boolean in) {
        BlockPos feet = player.blockPosition();
        for (int y = 0; y < 2; y++) {
            for (Direction side : Direction.Plane.HORIZONTAL) player.level().setBlockAndUpdate(feet.above(y).relative(side), (in ? Blocks.GLASS : Blocks.AIR).defaultBlockState());
            player.level().setBlockAndUpdate(feet.above(y), (in ? Blocks.WATER : Blocks.AIR).defaultBlockState());
        }
        player.setAirSupply(in ? 0 : player.getMaxAirSupply());
    }

    private static void onServer(BiConsumer<ServerPlayer, HealthState> change) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            change.accept(player, HealthCapability.get(player));
            Network.sync(player);
        });
    }

    private static void clearAhead(net.minecraft.server.level.ServerPlayer player) {
        Direction ahead = player.getDirection(), side = ahead.getClockWise();
        BlockPos at = player.blockPosition().relative(ahead, 2);
        for (BlockPos each : BlockPos.betweenClosed(at.relative(side, -5), at.relative(side, 5).relative(ahead, 3).above(5))) player.serverLevel().setBlock(each, Blocks.AIR.defaultBlockState(), 2);
    }
}
