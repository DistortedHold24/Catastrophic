package com.catastrophic.client;

import com.catastrophic.Config;
import com.catastrophic.health.BodyPart;
import com.catastrophic.health.Condition;
import com.catastrophic.health.Hardship;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Journey;
import com.catastrophic.health.LimbState;
import com.catastrophic.item.Hydration;
import com.catastrophic.item.MonitorSlot;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.fml.ModList;

final class HudOverlay {
    private static final Waves WAVES = new Waves();
    private static final int AWARE = 0xFF8FB6C9;
    /** The little figure: x, y, width and height of each part in the order of BodyPart, seen from the front. */
    private static final int[][] FIGURE = {
            {5, 0, 6, 6}, {5, 7, 6, 5}, {5, 13, 6, 3}, {12, 7, 3, 4}, {12, 12, 3, 4}, {1, 7, 3, 4}, {1, 12, 3, 4},
            {8, 17, 3, 4}, {8, 22, 3, 3}, {8, 26, 3, 2}, {5, 17, 3, 4}, {5, 22, 3, 3}, {5, 26, 3, 2}};
    private static final int FIGURE_WIDTH = 16;

    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");
    private static final ResourceLocation DROPS = Draw.texture("gui/hydration");
    private static final ResourceLocation ORB = Draw.texture("gui/temperature");
    /** The pictures in the sheet of the orb: one for each step between these two temperatures, and how many it takes to move. */
    private static final int ORB_SIZE = 19, ORB_HEIGHT = 23, ORB_STEPS = 13, ORB_FRAMES = 6;
    private static final float ORB_COLDEST = 28, ORB_HOTTEST = 42;
    private static int shownHalves = 20;
    private static int blinkUntil;
    /** When the last microsleep began and ended, in the ticks of the player. */
    private static int nodFrom, nodUntil;

    private HudOverlay() {}

    private static boolean hidden(ForgeGui gui, Minecraft minecraft) {
        return minecraft.options.hideGui || minecraft.player == null || Hardship.off(minecraft.player.level()) || !gui.shouldDrawSurvivalElements();
    }

    /** The row of hearts everyone knows. It follows the body as a whole, but nothing dies of it. */
    static void hearts(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (hidden(gui, minecraft)) return;
        HealthState state = HealthCapability.get(minecraft.player);
        if (state.unconscious) return;
        // A body is never quite still. The row only moves once it is clear which way, and only a blow makes it blink.
        float left = state.hubris() > 0.35F ? 20 : state.overall() * 20; // Whoever feels invincible sees no wounds.
        int halves = left > shownHalves || left < shownHalves - 1.3F ? Mth.ceil(left) : shownHalves;
        int tick = minecraft.player.tickCount;
        if (halves < shownHalves - 1) blinkUntil = tick + 12;
        if (blinkUntil > tick + 12) blinkUntil = 0; // Another body, another clock.
        shownHalves = halves;
        boolean blink = blinkUntil > tick && (blinkUntil - tick) / 3 % 2 == 1;
        RandomSource random = RandomSource.create(tick * 312871L);
        // The vanilla sheet: poisoned, frozen and hardcore hearts are there as well.
        int kind = state.toxins > 45 || state.sepsis > 45 ? 52 + 36 : state.temperature < 33 ? 52 + 126 : 52;
        int row = minecraft.level.getLevelData().isHardcore() ? 45 : 0;
        int x = width / 2 - 91, y = height - gui.leftHeight;
        gui.leftHeight += 10;
        for (int i = 9; i >= 0; i--) {
            int at = y + (halves <= 4 ? random.nextInt(2) : 0);
            g.blit(ICONS, x + i * 8, at, blink ? 25 : 16, row, 9, 9);
            if (i * 2 + 1 < halves) g.blit(ICONS, x + i * 8, at, kind, row, 9, 9);
            else if (i * 2 + 1 == halves) g.blit(ICONS, x + i * 8, at, kind + 9, row, 9, 9);
        }
    }

    /** Ten drops above the food: the water that is left in the body. */
    static void hydration(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (hidden(gui, minecraft) || Config.THIRST.get() <= 0) return;
        HealthState state = HealthCapability.get(minecraft.player);
        if (state.unconscious) return;
        int halves = Mth.ceil(state.hydration / 5), x = width / 2 + 91 - 9, y = height - gui.rightHeight;
        gui.rightHeight += 10;
        RandomSource random = RandomSource.create(minecraft.player.tickCount * 312871L);
        for (int i = 0; i < 10; i++) {
            int at = y + (halves <= 5 && minecraft.player.tickCount % (halves * 3 + 1) == 0 ? random.nextInt(3) - 1 : 0);
            drop(g, x - i * 8, at, halves - i * 2);
        }
        // What the food in the hand would add, blinking as AppleSkin does it for hunger.
        if (!ModList.get().isLoaded("appleskin")) return;
        float gain = Hydration.of(minecraft.player.getMainHandItem());
        if (gain == 0) gain = Hydration.of(minecraft.player.getOffhandItem());
        int then = Mth.ceil(Math.min(100, state.hydration + gain) / 5);
        RenderSystem.enableBlend();
        g.setColor(1, 1, 1, 0.35F + 0.3F * Mth.sin((minecraft.player.tickCount + partialTick) * 0.25F));
        for (int i = halves / 2; i * 2 < then && then > halves; i++) drop(g, x - i * 8, y, then - i * 2);
        g.setColor(1, 1, 1, 1);
    }

    /** One drop: full with two halves or more, half with one, empty without. */
    static void drop(GuiGraphics g, int x, int y, int halves) {
        g.blit(DROPS, x, y, halves > 1 ? 9 : halves == 1 ? 18 : 0, 0, 9, 9, 27, 9);
    }

    /** Between the hearts and the food: how warm the body is, for everybody who can feel it. A number takes a thermometer. */
    static void temperature(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (hidden(gui, minecraft)) return;
        HealthState state = HealthCapability.get(minecraft.player);
        if (state.unconscious) return;
        g.blit(ORB, width / 2 - ORB_SIZE / 2, height - 57, warmth(state.temperature) * ORB_SIZE, minecraft.player.tickCount / 4 % ORB_FRAMES * ORB_HEIGHT, ORB_SIZE, ORB_HEIGHT,
                ORB_SIZE * ORB_STEPS, ORB_HEIGHT * ORB_FRAMES);
        gui.leftHeight = Math.max(gui.leftHeight, 67); // The name of the item in hand goes above the flames.
    }

    /** Which picture of the orb. Around 37 degrees every half degree counts, further out it takes more. */
    static int warmth(float temperature) {
        float off = temperature - 37;
        float steps = off < 0 ? -6 * (float) Math.pow(Math.min(1, -off / (37 - ORB_COLDEST)), 0.6) : 6 * (float) Math.pow(Math.min(1, off / (ORB_HOTTEST - 37)), 0.7);
        return Mth.clamp(6 + Math.round(steps), 0, ORB_STEPS - 1);
    }

    /** Below the hearts, what they are made of: pulse, blood and awareness. */
    static void vitals(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        // An episode needs the room, and without the instrument there is nothing to read.
        if (hidden(gui, minecraft) || EpisodeHud.staged() || !MonitorSlot.equipped(minecraft.player)) return;
        HealthState state = HealthCapability.get(minecraft.player);
        if (state.unconscious) return;
        WAVES.advance(state);
        float x = width / 2F - 91;
        float y = height - gui.leftHeight - 2;
        gui.leftHeight += 13;

        boolean alarm = state.fibrillation > 0 || state.arrested;
        Draw.chamfer(g, x, y, 81, 11, 2.5F, 0xE0161C1E, 0xE00B0F10);
        Draw.chamferEdge(g, x, y, 81, 11, 2.5F, 0.5F, alarm ? Draw.BAD : Draw.EDGE);
        WAVES.draw(g, Waves.Channel.HEART, x + 2, y + 1, 25, 9, alarm ? Draw.BAD : Draw.ECG);
        boolean leaking = state.totalBleedRate() > 0.005F;
        float beat = leaking ? 0.5F + 0.5F * Mth.sin((minecraft.player.tickCount + partialTick) * 0.4F) : 0;
        Draw.bar(g, x + 30, y + 2, 48, 5, (state.blood - 1.5F) / 3.5F, Draw.mix(0xFFC4323A, 0xFFFF9A8A, beat));
        Draw.bar(g, x + 30, y + 8, 48, 1, state.consciousness / 100, AWARE);
    }

    static void conditions(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (hidden(gui, minecraft) || minecraft.screen instanceof HealthScreen) return;
        HealthState state = HealthCapability.get(minecraft.player);
        if (state.unconscious) return;
        float time = minecraft.player.tickCount + partialTick;
        int left = 5 + FIGURE_WIDTH + 5;
        int perRow = Math.max(1, (width / 2 - 95 - left) / (Draw.BADGE + 2));
        int count = 0;
        for (Condition condition : Condition.ALL) {
            int severity = condition.severity(state);
            if (severity == 0) continue;
            Draw.badge(g, condition, severity, left + count % perRow * (Draw.BADGE + 2), height - 18 - count / perRow * (Draw.BADGE + 2), time);
            count++;
        }
        if (count > 0) figure(g, state, 5, height - 33, time);
        if (!state.unconscious && MonitorSlot.equipped(minecraft.player) && (state.arrested || state.fibrillation > 0 || state.blood < 3 || state.oxygen < 65 || state.systolic < 55
                || state.shock > 75 || state.sepsis > 75 || state.toxins > 75)) {
            Component text = Component.translatable("hud.catastrophic.critical");
            float w = minecraft.font.width(text) + 16;
            float pulse = 0.55F + 0.45F * Mth.sin(time * 0.2F);
            Draw.chamfer(g, (width - w) / 2, height - 78, w, 14, 3, Draw.alpha(0x5A1512, 0.5F + pulse * 0.4F), 0xD0200A09);
            Draw.chamferEdge(g, (width - w) / 2, height - 78, w, 14, 3, 0.7F, Draw.alpha(Draw.BAD, 0.4F + pulse * 0.6F));
            Draw.text(g, text, (width - w) / 2 + 8, height - 75, 0xFFFFD9D2);
        }
    }

    /** Which part is hurt, at a glance. */
    private static void figure(GuiGraphics g, HealthState state, int x, int y, float time) {
        Draw.chamfer(g, x - 2, y - 2, FIGURE_WIDTH + 4, 32, 3, 0xB0161C1E, 0xB00B0F10);
        for (BodyPart part : BodyPart.ALL) {
            int[] box = FIGURE[part.ordinal()];
            LimbState limb = state.limb(part);
            if (limb.severed) {
                if (limb.prosthesis) Draw.rect(g, x + box[0] + box[2] / 2F - 0.5F, y + box[1], 1, box[3], Draw.STEEL);
                continue;
            }
            float health = Math.min(Math.min(limb.skin, limb.muscle), 100 - Math.max(limb.infection, Math.max(limb.burn, limb.necrosis)));
            if (limb.fracture > 0 || limb.dislocation > 0) health = Math.min(health, 35);
            int color = health > 97 ? 0xFF55635F : Draw.grade(health, 95, 25);
            if (limb.bleed * (1 - limb.dressing) > 0.02F) color = Draw.mix(color, 0xFFFFFFFF, 0.3F + 0.3F * Mth.sin(time * 0.4F));
            Draw.gradient(g, x + box[0], y + box[1], box[2], box[3], color, Draw.mix(color, Draw.INK, 0.35F));
        }
    }

    /** What the player sees through damaged senses. Drawn under the HUD. */
    static void senses(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.player.isSpectator()) return;
        HealthState state = HealthCapability.get(minecraft.player);
        float time = minecraft.player.tickCount + partialTick;
        float hubris = state.hubris();
        float faint = 1 - Mth.clamp((state.consciousness - 20) / 60, 0, 1);
        Draw.vignette(g, 0, 0, width, height, 0x9CC4E0, (35.5F - state.temperature) / 9);
        Draw.vignette(g, 0, 0, width, height, 0xB4501E, (state.temperature - 39) / 5);
        Draw.vignette(g, 0, 0, width, height, 0x000000, Math.max(faint, (state.shock - 45) / 70));
        Draw.vignette(g, 0, 0, width, height, 0x7A1010, (1 - hubris) * (state.pain - 30) / 110 * (0.8F + 0.2F * Mth.sin(time * 0.12F)));
        if (faint > 0.3F) Draw.rect(g, 0, 0, width, height, Draw.alpha(0, (faint - 0.3F) * 0.9F));
        Memories.draw(g, partialTick, width, height);
        Forgetting.draw(g, partialTick, width, height);
        eyelids(g, time, width, height);
        Draw.vignette(g, 0, 0, width, height, 0xFFC24A, hubris * (0.3F + 0.08F * Mth.sin(time * 0.05F)));
        float trip = state.journey == Journey.DIMETHYLTRYPTAMINE ? 0 : state.tripping();
        for (int i = 0; i < 3 && trip > 0; i++) Draw.vignette(g, 0, 0, width, height, Mth.hsvToRgb((time * 0.004F + i / 3F) % 1, 0.75F, 1), trip * (0.45F + 0.4F * Mth.sin(time * 0.07F + i * 2.1F)));
        if (state.unconscious) {
            WAVES.advance(state);
            unconscious(minecraft, g, width, height, state);
        }
    }

    /** A microsleep, one or two seconds long. Hands and feet do not notice. */
    static void nod(HealthState state) {
        LocalPlayer player = Minecraft.getInstance().player;
        nodFrom = player.tickCount;
        nodUntil = nodFrom + 18 + player.getRandom().nextInt(8) + Math.round(16 * state.sleepDebt());
    }

    /** They fall, stay shut, and come up again in two attempts. */
    private static void eyelids(GuiGraphics g, float time, int width, int height) {
        if (time < nodFrom || time > nodUntil) return; // The second also when the player is a new one with a new clock.
        float left = nodUntil - time;
        float shut = Math.min(Mth.clamp((time - nodFrom) / 5, 0, 1), left > 9 ? 1 : left > 6 ? 1 - (9 - left) / 3 * 0.45F : left > 4 ? 0.55F + (6 - left) / 2 * 0.3F : left / 4 * 0.85F);
        for (int i = 0; i < 3; i++) { // Lashes: the edge is not sharp.
            int lid = Math.round(height * 0.52F * shut + (2 - i) * 24 * shut * (1 - shut));
            int color = Draw.alpha(0x050304, i == 2 ? 1 : 0.45F);
            Draw.rect(g, 0, 0, width, lid, color);
            Draw.rect(g, 0, height - lid, width, lid, color);
        }
    }

    private static void unconscious(Minecraft minecraft, GuiGraphics g, int width, int height, HealthState state) {
        float cx = width / 2F;
        float cy = height / 2F;
        g.fill(0, 0, width, height, 0xFF000000);
        WAVES.draw(g, Waves.Channel.HEART, cx - 140, cy - 72, 280, 42, state.arrested || state.fibrillation > 0 ? Draw.BAD : Draw.ECG);
        // The fight to stay has its own two lines in this place.
        if (!EpisodeHud.active()) centered(g, minecraft, Component.translatable("hud.catastrophic.unconscious"), cx, cy - 20, Draw.TEXT);
        Draw.bar(g, cx - 50, cy - 3, 100, 2, state.consciousness / 35, AWARE);
        centered(g, minecraft, Component.translatable("hud.catastrophic.give_up", minecraft.options.keyJump.getTranslatedKeyMessage()), cx, cy - 88, Draw.DIM);
        Draw.bar(g, cx - 50, cy - 77, 100, 2, ClientEvents.giveUpProgress(), Draw.BAD);
    }

    private static void centered(GuiGraphics g, Minecraft minecraft, Component text, float cx, float y, int color) {
        Draw.text(g, text, cx - minecraft.font.width(text) / 2F, y, color);
    }
}
