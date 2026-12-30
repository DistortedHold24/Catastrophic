package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.health.Strain;
import com.catastrophic.procedure.CultureProcedure;
import com.catastrophic.procedure.CultureProcedure.Stage;
import com.catastrophic.procedure.Procedure;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** A glass slide, then what lives on it through a round lens, and four cards to compare it with. */
final class CultureGame extends Workspace<CultureProcedure> {
    private static final int VIEW = (int) CultureProcedure.LENS;

    CultureGame(CultureProcedure procedure, Setting setting) {
        super(procedure, setting);
    }

    /** Draws one creature around 0, 0 as single pixels. Second argument is its tone: 0 body, 1 light, 2 dark. */
    private interface Dots extends BiConsumer<int[], Integer> {}

    private static void creature(Strain strain, float angle, int seed, Dots dots) {
        RandomSource r = RandomSource.create(seed);
        float cos = Mth.cos(angle), sin = Mth.sin(angle);
        switch (strain) {
            case STREPTOCOCCUS -> {
                float x = 0, y = 0, a = angle;
                for (int i = 0; i < 6; i++) {
                    bead(dots, Math.round(x), Math.round(y));
                    a += (r.nextFloat() - 0.5F) * 0.9F;
                    x += Mth.cos(a) * 4;
                    y += Mth.sin(a) * 4;
                }
            }
            case STAPHYLOCOCCUS -> {
                int[][] places = {{0, 0}, {4, 1}, {-3, 2}, {1, 4}, {2, -4}, {-3, -3}, {5, 5}, {-2, 6}};
                for (int i = 0; i < 6 + r.nextInt(3); i++) bead(dots, places[i][0], places[i][1]);
            }
            case PSEUDOMONAS -> {
                for (int i = -5; i <= 5; i++) {
                    dots.accept(new int[] {Math.round(cos * i), Math.round(sin * i)}, 0);
                    if (Math.abs(i) < 5) dots.accept(new int[] {Math.round(cos * i - sin), Math.round(sin * i + cos)}, 2);
                }
                for (int i = 6; i < 14; i++) {
                    float wave = Mth.sin(i * 1.1F) * 1.6F;
                    dots.accept(new int[] {Math.round(cos * i - sin * wave), Math.round(sin * i + cos * wave)}, 1);
                }
            }
            case CLOSTRIDIUM -> {
                for (int i = -6; i <= 6; i++) for (int k = -2; k <= 1; k++) {
                    if (Math.abs(i) == 6 && k != 0) continue;
                    dots.accept(new int[] {Math.round(cos * i - sin * k), Math.round(sin * i + cos * k)}, k == -2 ? 1 : k == 1 ? 2 : 0);
                }
                for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) dots.accept(new int[] {Math.round(cos * 5) + x, Math.round(sin * 5) + y}, 3);
            }
            default -> {} // Shown as what it is taken for.
        }
    }

    private static void bead(Dots dots, int x, int y) {
        for (int dx = 0; dx < 3; dx++) for (int dy = 0; dy < 3; dy++) dots.accept(new int[] {x + dx, y + dy}, dx + dy == 0 ? 1 : dx + dy > 2 ? 2 : 0);
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        if (p.stage == Stage.SMEAR) {
            smear(g);
        } else {
            Props.scene(g, "culture");
            lens(g);
            knob(g);
            for (int i = 0; i < p.cards.length; i++) card(g, i);
        }
        drawSpecks(g, seconds);
    }

    private void smear(GuiGraphics g) {
        Props.scene(g, "smear");
        Draw.Pixels pixels = Draw.pixels(g);
        for (int i = 0; i < p.smeared.length; i++) {
            float x = CultureProcedure.SLIDE_X + i % CultureProcedure.COLUMNS * CultureProcedure.CELL, y = CultureProcedure.SLIDE_Y + i / CultureProcedure.COLUMNS * CultureProcedure.CELL;
            if (!p.smeared[i]) {
                pixels.add(x + 7, y + 7, 2, 2, 0x50406060);
                continue;
            }
            RandomSource r = RandomSource.create(i * 31L);
            for (int k = 0; k < 26; k++) {
                int color = k < 16 ? 0xB0C9A25E : k < 22 ? 0xC0A8713C : 0xD0B0483C;
                pixels.add(x + r.nextInt(15) - 1, y + r.nextInt(16), 2 + r.nextInt(5), 1 + r.nextInt(2), color);
            }
        }
        pixels.end();
    }

    /** The round picture. Out of focus everything falls apart into coarse blocks, never into a soft blur. */
    private void lens(GuiGraphics g) {
        float cx = CultureProcedure.LENS_X, cy = CultureProcedure.LENS_Y;
        Draw.disc(g, cx, cy, VIEW, 0xFFD9CFA4);
        float blur = p.blur();
        int block = 1 + Math.round(blur * 11);
        Draw.Pixels pixels = Draw.pixels(g);
        RandomSource r = RandomSource.create(7);
        for (int i = 0; i < 26; i++) { // Dust and cells in the background.
            int x = Math.floorMod(r.nextInt(180) + Math.round(p.slideX), 180) - 90, y = Math.floorMod(r.nextInt(180) + Math.round(p.slideY), 180) - 90;
            dot(pixels, cx, cy, x, y, Math.max(3, block), 0xFFCBBE8C);
        }
        for (int i = 0; i < 9; i++) {
            float drift = time * (0.3F + r.nextFloat() * 0.4F);
            int x = Math.floorMod(r.nextInt(190) + Math.round(p.slideX + Mth.sin(drift + i) * 4), 190) - 95, y = Math.floorMod(r.nextInt(190) + Math.round(p.slideY + Mth.cos(drift * 0.8F + i) * 4), 190) - 95;
            float angle = r.nextFloat() * Mth.TWO_PI + Mth.sin(drift) * 0.25F;
            boolean red = p.strain == Strain.PSEUDOMONAS;
            int body = red ? 0xFFC04A6A : 0xFF6A4AA0, light = red ? 0xFFE08AA0 : 0xFFA68CD0, dark = red ? 0xFF7A2444 : 0xFF3C2668;
            creature(p.strain, angle, i * 17 + 5, (at, tone) -> dot(pixels, cx, cy, x + at[0], y + at[1], block, Draw.alpha(tone == 0 ? body : tone == 1 ? light : tone == 2 ? dark : 0xFFF4F0DC, 1 - blur * 0.8F)));
        }
        pixels.end();
        // A shaded rim and the pointer of the eyepiece.
        Draw.arc(g, cx, cy, VIEW - 2, 4, 0, Mth.TWO_PI, 0x60201808);
        Draw.line(g, cx - 5, cy, cx + 6, cy, 1, 0x70201808);
        Draw.line(g, cx, cy - 5, cx, cy + 6, 1, 0x70201808);
    }

    /** A pixel of the picture, grown to a block while out of focus, cut off at the round edge. */
    private static void dot(Draw.Pixels pixels, float cx, float cy, int x, int y, int block, int color) {
        x = Math.floorDiv(x, block) * block;
        y = Math.floorDiv(y, block) * block;
        int far = Math.max(x * x, (x + block) * (x + block)) + Math.max(y * y, (y + block) * (y + block));
        if (far < VIEW * VIEW) pixels.add(cx + x, cy + y, block, block, color);
    }

    private void knob(GuiGraphics g) {
        Draw.Pixels pixels = Draw.pixels(g);
        float turned = p.focus * 170;
        for (int i = 0; i < 24; i++) { // A knurled wheel seen from the side: its ridges run past.
            float a = (i * 7 + turned) % 168 / 168 * Mth.PI;
            float x = 82 - Mth.cos(a) * 71;
            pixels.add(x, 164, 2, 13, Draw.mix(0xFF2A3034, 0xFFB9C6CA, Mth.sin(a)));
        }
        pixels.add(81, 160, 2, 3, Cmi.AMBER);
        pixels.end();
    }

    private void card(GuiGraphics g, int i) {
        float x = CultureProcedure.CARD_X, y = p.cardY(i);
        boolean open = p.stage == Stage.NAME, over = open && p.chosen < 0 && overCard(i);
        Strain strain = p.cards[i];
        Draw.Pixels pixels = Draw.pixels(g);
        if (over || p.chosen == i) pixels.add(x, y, CultureProcedure.CARD_W, CultureProcedure.CARD_H, p.chosen != i ? 0xFFFFF8E0 : strain == p.strain ? 0xFFBFE0B4 : 0xFFE8A898);
        float cx = x + 18, cy = y + 19;
        boolean red = strain == Strain.PSEUDOMONAS;
        creature(strain, strain == Strain.STREPTOCOCCUS ? 0.4F : -0.5F, 3, (at, tone) -> pixels.add(cx + at[0] - (strain == Strain.STREPTOCOCCUS ? 9 : 0), cy + at[1], 1, 1,
                tone == 0 ? red ? 0xFFC04A6A : 0xFF6A4AA0 : tone == 1 ? red ? 0xFFE08AA0 : 0xFFA68CD0 : tone == 2 ? red ? 0xFF7A2444 : 0xFF3C2668 : 0xFFFFFFFF));
        for (int k = 0; k < 3; k++) pixels.add(x + 38, y + 23 + k * 5, 28 - k * 7, 1, 0xFFB5AA88);
        if (!open) pixels.add(x, y, CultureProcedure.CARD_W, CultureProcedure.CARD_H, 0x60201C10);
        pixels.end();
        Draw.caption(g, text("card." + strain.name().toLowerCase(java.util.Locale.ROOT)), x + 37, y + 8, 0xFF4A4030);
    }

    private boolean overCard(int i) {
        return p.handX >= CultureProcedure.CARD_X && p.handX < CultureProcedure.CARD_X + CultureProcedure.CARD_W && p.handY >= p.cardY(i) && p.handY < p.cardY(i) + CultureProcedure.CARD_H;
    }

    @Override
    protected void tool(GuiGraphics g) {
        if (p.stage != Stage.SMEAR) return;
        Props.sprite(g, "swab", p.handX + 3, p.handY + (p.holding ? 2 : 6), 0, 1, 0x48000000);
        Props.sprite(g, "swab", p.handX, p.handY);
    }

    @Override
    protected boolean target() {
        if (p.stage == Stage.SMEAR) return false;
        if (p.stage == Stage.NAME) for (int i = 0; i < p.cards.length; i++) if (overCard(i)) return true;
        return Math.abs(p.handY - CultureProcedure.KNOB_Y) < 14 && Math.abs(p.handX - CultureProcedure.KNOB_X) < 76;
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        if (p.stage == Stage.SMEAR) {
            readout(g, Math.round(p.covered() * 100) + "%", text("progress"), x, y, w, Cmi.TEXT);
            Cmi.meter(g, x, y + 12, w, 5, p.covered(), Cmi.GREEN);
        } else {
            float sharp = 1 - p.blur();
            readout(g, Math.round(sharp * 100) + "%", text("sharp"), x, y, w, sharp >= 1 ? Cmi.GREEN : Cmi.TEXT);
            Cmi.meter(g, x, y + 12, w, 5, sharp, Cmi.grade(sharp));
        }
        Draw.caption(g, text("sample"), x, y + 26, Cmi.DIM);
        Cmi.meter(g, x, y + 36, w, 3, 1 - p.harm, Cmi.grade(1 - p.harm));
    }

    @Override
    protected String[][] keys() {
        return switch (p.stage) {
            case SMEAR -> new String[][] {{"hold", "rub"}};
            case FOCUS -> new String[][] {{"scroll", "focus"}, {"drag", "slide"}};
            case NAME -> new String[][] {{"lmb", "choose"}, {"scroll", "focus"}, {"drag", "slide"}};
        };
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case CAPTURED -> sound(ModSounds.SWAB, 1, 0.35F, 0.09F);
            case PLACED -> ClientEvents.playUi(ModSounds.GLASS.get(), 1, 0.6F);
            case READY -> ClientEvents.playUi(ModSounds.CLICK.get(), 1.4F, 0.6F);
            case CLICK -> sound(ModSounds.DIAL, 1, 0.4F, 0.03F);
            case SEATED -> ClientEvents.playUi(ModSounds.PAPER.get(), 1.1F, 0.7F);
            case WRONG -> ClientEvents.playUi(ModSounds.PAPER.get(), 0.7F, 0.7F);
            default -> {}
        }
    }
}
