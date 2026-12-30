package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.Draw;
import com.catastrophic.procedure.Procedure;
import com.catastrophic.procedure.SplintProcedure;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** A limb on a measuring mat, a rack of padded boards, and four straps. */
final class SplintGame extends Workspace<SplintProcedure> {
    private static final float CX = SplintProcedure.CX;
    private static final float Y = SplintProcedure.LIMB_Y;
    private static final float CELL = SplintProcedure.CELL;
    private static final int CELLS = SplintProcedure.CELLS;
    /** Height of one level of padding, and thickness of the wood behind it. */
    private static final float LEVEL = 5;
    private static final float WOOD = 5;
    private static final float CORE = SplintProcedure.BOARD - WOOD - SplintProcedure.FULL * LEVEL;

    private final float[] needles = new float[SplintProcedure.STRAPS];

    SplintGame(SplintProcedure procedure, Setting setting) {
        super(procedure, setting);
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        Props.scene(g, "splint");
        if (p.fastening) straps(g, false);
        limb(g);
        for (int side = 0; side < 2; side++) {
            float y = SplintProcedure.slotY(side);
            int board = p.seated[side];
            if (board < 0) {
                slot(g, side, y);
                continue;
            }
            board(g, p.boards[board], CX + p.shift[side], y, 1, side == 1);
            if (!p.fastening) misfit(g, side);
        }
        if (p.fastening) straps(g, true);
        for (int i = 0; i < SplintProcedure.BOARDS; i++) {
            if (p.held == i || p.seated[0] == i || p.seated[1] == i) continue;
            float x = SplintProcedure.rackX(i), y = SplintProcedure.rackY(i);
            boolean over = p.held < 0 && !p.fastening && Math.abs(p.handX - x) < 38 && Math.abs(p.handY - y) < 12;
            if (over) Draw.rect(g, x - 37, y - 10.5F, 74, 21, 0x307FB898);
            board(g, p.boards[i], x, y - 4, 0.48F, false);
        }
        if (p.fastening) Draw.rect(g, 3, 134, W - 6, 53, 0x90101618);
        drawSpecks(g, seconds);
    }

    /** How far the skin is from the middle of the limb at this place. */
    private float surface(int side, float x) {
        float at = (x - CX) / CELL + CELLS / 2F - 0.5F;
        int i = Mth.floor(at);
        float t = at - i;
        // Steep between two cells, flat on them, so that the pads can be compared with the skin.
        t = Mth.clamp((t - 0.5F) * 3.2F + 0.5F, 0, 1);
        float a = p.limb[side][Mth.clamp(i, 0, CELLS - 1)], b = p.limb[side][Mth.clamp(i + 1, 0, CELLS - 1)];
        return CORE + LEVEL * Mth.lerp(t * t * (3 - 2 * t), a, b);
    }

    private void limb(GuiGraphics g) {
        Draw.Pixels pixels = Draw.pixels(g);
        int skin = Draw.mix(0xFFD6A088, pallor() | 0xFF000000, (pallor() >>> 24) / 255F);
        for (float x = 8; x < W - 8; x += 0.5F) {
            float up = Math.round(surface(0, x) * 2) / 2F, down = Math.round(surface(1, x) * 2) / 2F;
            float grain = Mth.sin(x * 0.9F) * 0.03F + Mth.sin(x * 0.37F) * 0.04F;
            pixels.add(x + 1.5F, Y + down, 0.5F, 5, 0x60000000, 0x00000000);
            pixels.add(x, Y - up, 0.5F, 1, Draw.mix(skin, 0xFF3A1C16, 0.5F));
            pixels.add(x, Y - up + 1, 0.5F, up * 0.6F, Draw.mix(skin, 0xFFFFF0E4, 0.32F + grain), Draw.mix(skin, 0xFFFFF0E4, 0.12F + grain));
            pixels.add(x, Y - up * 0.4F + 1, 0.5F, up * 0.4F - 1, Draw.mix(skin, 0xFFFFF0E4, 0.12F + grain), Draw.mix(skin, 0xFF000000, 0.03F - grain));
            pixels.add(x, Y, 0.5F, down - 1, Draw.mix(skin, 0xFF000000, 0.03F - grain), Draw.mix(skin, 0xFF2A120E, 0.5F));
            pixels.add(x, Y + down - 1, 0.5F, 1, 0xFF3A1C16);
        }
        pixels.end();
        // The break: a bruise, and the bone under it.
        Draw.disc(g, CX + 5, Y + 2, 44, 17, 0x70583070, 0x00583070);
        Draw.disc(g, CX + 1, Y - 3, 22, 11, 0x609A2C34, 0x009A2C34);
        for (int side = -1; side <= 1; side += 2) {
            Draw.line(g, CX + side * 96, Y, CX + side * 5, Y - side * 2.5F, 7, 0x24FFF6DC);
            Draw.line(g, CX + side * 5, Y - side * 2.5F - 4, CX + side * 1.5F, Y - side * 2.5F + 4, 1, 0x60FFF6DC);
        }
    }

    /** A board seen from the side. The wood is at y, the pads point towards the limb. */
    private static void board(GuiGraphics g, int[] pads, float x, float y, float scale, boolean up) {
        float w = CELLS * CELL * scale;
        float left = x - w / 2, wood = WOOD * scale, dir = up ? -1 : 1;
        float back = up ? y - wood : y;
        Draw.rect(g, left + 1.5F, back + 2.5F, w, wood, 0x50000000);
        for (int i = 0; i < CELLS; i++) {
            float h = pads[i] * LEVEL * scale;
            if (h <= 0) continue;
            float px = left + i * CELL * scale + 0.5F, py = up ? back - h : back + wood, pw = CELL * scale - 1;
            Draw.rect(g, px + 1, py + 1.5F, pw, h, 0x40000000);
            Props.piece(g, "pad_foam", px, py, 0, scale, 0, 0, pw / scale, h / scale, Props.WHITE);
            Draw.rect(g, px, up ? py : py + h - 0.5F, pw, 0.5F, 0xFFF4EFDC);
            for (int level = 1; level < pads[i]; level++) Draw.rect(g, px, back + (up ? 0 : wood) + dir * level * LEVEL * scale, pw, 0.5F, 0x506A6450);
        }
        for (int i = 0; i < CELLS; i++) Props.piece(g, "pad_wood", left + i * CELL * scale, back - i % 3 * 6 * scale, 0, scale, 0, i % 3 * 6, CELL, WOOD, Props.WHITE);
        Draw.rect(g, left, back, w, 0.5F, 0xB0F0CFA0);
        Draw.rect(g, left, back + wood - 0.5F, w, 0.5F, 0x80281408);
    }

    private void slot(GuiGraphics g, int side, float y) {
        boolean near = p.held >= 0 && Math.abs(p.handX - CX) < 28 && Math.abs(p.handY - y) < 18;
        float w = CELLS * CELL, top = side == 0 ? y : y - WOOD;
        int color = Draw.alpha(near ? Cmi.GREEN : Cmi.DIM, p.held >= 0 ? near ? 1 : 0.8F : 0.4F);
        for (float x = CX - w / 2; x < CX + w / 2; x += 8) {
            Draw.rect(g, x, top, 5, 0.5F, color);
            Draw.rect(g, x, top + WOOD, 5, 0.5F, color);
        }
        Draw.rect(g, CX - w / 2, top, 0.5F, WOOD, color);
        Draw.rect(g, CX + w / 2, top, 0.5F, WOOD, color);
        if (p.held >= 0 && near) board(g, p.boards[p.held], p.handX, y, 1, side == 1);
    }

    /** Red where a pad digs in, dark where nothing holds the limb. */
    private void misfit(GuiGraphics g, int side) {
        for (int i = 0; i < CELLS; i++) {
            int off = p.misfit(side, i);
            if (off == 0) continue;
            float x = CX + (i - CELLS / 2F) * CELL, edge = Y + (side == 0 ? -1 : 1) * (CORE + p.limb[side][i] * LEVEL);
            float h = Math.abs(off) * LEVEL;
            float y = side == 0 == off > 0 ? edge : edge - h;
            Draw.rect(g, x + 1, y, CELL - 2, h, off > 0 ? 0xA0C75F52 : 0x70D2A354);
        }
    }

    private void straps(GuiGraphics g, boolean front) {
        for (int i = 0; i < SplintProcedure.STRAPS; i++) {
            float x = SplintProcedure.strapX(i);
            boolean over = p.strapAtHand() == i;
            float tight = Mth.clamp(p.tension[i] / 9F, 0, 1);
            float top = SplintProcedure.slotY(0) - 6 + tight * 2, bottom = SplintProcedure.slotY(1) + 6 - tight * 2;
            if (!front) {
                Draw.rect(g, x - 5, top + 3, 14, bottom - top, 0x50000000);
                continue;
            }
            Draw.gradientAcross(g, x - 6.5F, top, 6.5F, bottom - top, 0xFF35241A, 0xFF7A563D);
            Draw.gradientAcross(g, x, top, 6.5F, bottom - top, 0xFF7A563D, 0xFF3F2B1F);
            for (int side = -1; side <= 1; side += 2) for (float y = top + 1; y < bottom; y += 3) Draw.rect(g, x + side * 5 - 0.25F, y, 0.5F, 1.5F, 0x90D8B890);
            if (over) Draw.chamferEdge(g, x - 8, top - 2, 16, bottom - top + 4, 1, 1, Cmi.GREEN);
            Props.sprite(g, "buckle", x, Y - 10 + tight * 14, Mth.HALF_PI, 1, Props.WHITE);

            // A spring scale on each strap: the mark in the middle is where it should be.
            needles[i] += (p.tension[i] - p.wanted[i] - needles[i]) * 0.2F;
            float gy = 117;
            Draw.rect(g, x - 14, gy, 28, 9, 0xFF10181B);
            for (int k = -4; k <= 4; k++) Draw.rect(g, x + k * 3 - 0.25F, gy + 1, 0.5F, k == 0 ? 7 : 2.5F, k == 0 ? Cmi.GREEN : 0xFF4C6066);
            float at = Mth.clamp(needles[i] * 1.5F, -13, 13);
            int color = p.tension[i] == p.wanted[i] ? Cmi.GREEN : Cmi.AMBER;
            Draw.rect(g, x + at - 0.75F, gy + 2.5F, 1.5F, 6, color);
        }
    }

    @Override
    protected void tool(GuiGraphics g) {
        boolean near = false;
        for (int side = 0; side < 2; side++) near |= p.seated[side] < 0 && Math.abs(p.handX - CX) < 28 && Math.abs(p.handY - SplintProcedure.slotY(side)) < 18;
        if (p.held >= 0 && !near) board(g, p.boards[p.held], p.handX, p.handY, 0.8F, p.handY > Y);
    }

    @Override
    protected boolean target() {
        if (p.fastening) return p.strapAtHand() >= 0;
        if (p.held >= 0) return Math.abs(p.handX - CX) < 28 && Math.min(Math.abs(p.handY - SplintProcedure.slotY(0)), Math.abs(p.handY - SplintProcedure.slotY(1))) < 18;
        for (int i = 0; i < SplintProcedure.BOARDS; i++) if (Math.abs(p.handX - SplintProcedure.rackX(i)) < 38 && Math.abs(p.handY - SplintProcedure.rackY(i)) < 12) return true;
        return false;
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        if (!p.fastening) {
            int filled = 0;
            for (int side = 0; side < 2; side++) for (int i = 0; i < CELLS; i++) if (p.seated[side] >= 0 && p.misfit(side, i) == 0) filled++;
            readout(g, filled + "/" + 2 * CELLS, text("progress"), x, y, w, Cmi.TEXT);
            float cell = w / CELLS;
            Draw.rect(g, x, y + 24, w, 8, 0xFF7E5B4C);
            for (int side = 0; side < 2; side++) {
                for (int i = 0; i < CELLS; i++) {
                    int color = p.seated[side] < 0 ? 0xFF2A383D : p.misfit(side, i) == 0 ? Cmi.GREEN : p.misfit(side, i) > 0 ? Cmi.RED : Cmi.AMBER;
                    Draw.rect(g, x + i * cell, y + (side == 0 ? 16 : 34), cell - 1, 6, color);
                }
            }
            return;
        }
        readout(g, Integer.toString(p.pulls), text("pulls"), x, y, w, Cmi.TEXT);
        float step = w / SplintProcedure.STRAPS;
        for (int i = 0; i < SplintProcedure.STRAPS; i++) {
            float off = Math.min(9, Math.abs(p.tension[i] - p.wanted[i]));
            Draw.rect(g, x + i * step, y + 14, step - 3, 28, 0xFF222F34);
            float h = 28 * (1 - off / 9);
            Draw.rect(g, x + i * step, y + 42 - h, step - 3, h, off == 0 ? Cmi.GREEN : Cmi.AMBER);
        }
    }

    @Override
    protected String[][] keys() {
        return p.fastening ? new String[][] {{"lmb", "tighten"}, {"rmb", "loosen"}, {"space", "done"}}
                : new String[][] {{"drag", "place"}, {"rmb", "turn"}, {"space", "accept"}};
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case GRIPPED, CLICK -> click(0.8F);
            case SEATED, PLACED -> sound(ModSounds.CLAMP, 0.8F, 0.5F, 0);
            case WRONG -> {
                sound(ModSounds.CLAMP, 0.6F, 0.4F, 0);
                hurt(5);
            }
            case PULLED -> sound(ModSounds.WRAP, 0.8F, 0.5F, 0);
            case TORN -> {
                sound(ModSounds.BONE_CRACK, 1.2F, 0.4F, 0);
                hurt(9);
                jolt(3);
            }
            default -> {}
        }
    }
}
