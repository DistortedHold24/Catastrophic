package com.catastrophic.gametest;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.LimbState;
import com.catastrophic.health.Organ;
import com.catastrophic.health.Trauma;
import com.catastrophic.health.Treatment;
import com.catastrophic.procedure.AedProcedure;
import com.catastrophic.procedure.CultureProcedure;
import com.catastrophic.procedure.DefibrillateProcedure;
import com.catastrophic.procedure.DiagnoseProcedure;
import com.catastrophic.procedure.DrainProcedure;
import com.catastrophic.procedure.ExamineProcedure;
import com.catastrophic.procedure.ExtractProcedure;
import com.catastrophic.procedure.InjectProcedure;
import com.catastrophic.procedure.IntubateProcedure;
import com.catastrophic.procedure.NeurostimulateProcedure;
import com.catastrophic.procedure.Pads;
import com.catastrophic.procedure.PerfuseProcedure;
import com.catastrophic.procedure.Procedure;
import com.catastrophic.procedure.ProsthesisProcedure;
import com.catastrophic.procedure.ReduceProcedure;
import com.catastrophic.procedure.SawProcedure;
import com.catastrophic.procedure.SplintProcedure;
import com.catastrophic.procedure.SurgeryProcedure;
import com.catastrophic.procedure.SutureProcedure;
import com.catastrophic.procedure.TransfuseProcedure;
import com.catastrophic.procedure.TrepanProcedure;
import com.catastrophic.procedure.WrapProcedure;
import net.minecraft.util.Mth;

/** Plays minigames as a practised medic would, from what a procedure lets a screen see. Proves that each can be won. */
final class Bot {
    /** Where the hand should be and what it should press. */
    record Move(float x, float y, boolean main, boolean second, boolean confirm, int wheel) {}

    /** Gives a body what this treatment is for, and names the part. */
    static BodyPart prepare(HealthState s, Treatment treatment) {
        BodyPart part = switch (treatment) {
            case DEFIBRILLATOR, AED, CHEST_DRAIN, EXAMINE, FULL_EXAMINATION, HEART_LUNG_MACHINE -> BodyPart.THORAX;
            case TREPAN, NEUROSTIMULATOR, AIRWAY_TUBE -> BodyPart.HEAD;
            case SURGICAL_KIT -> BodyPart.ABDOMEN;
            case SPLINT, SURGICAL_SAW, PROSTHESIS -> BodyPart.LEFT_SHIN;
            case BLOOD_BAG, SALINE -> BodyPart.LEFT_FOREARM;
            default -> BodyPart.LEFT_THIGH;
        };
        LimbState limb = s.limb(part);
        switch (treatment) {
            case RIPPED_DRESSING, STERILE_DRESSING, SUTURE -> {
                limb.bleed = 0.2F;
                limb.skin = 45;
            }
            case BRUISE_KIT -> limb.muscle = 40;
            case BURN_GEL -> limb.burn = 50;
            case SPLINT -> limb.fracture = 60;
            case FORCEPS -> {
                limb.shrapnel = 2;
                limb.skin = 60;
            }
            case JOINT_WRENCH, BARE_HANDS -> limb.dislocation = 100;
            case DEFIBRILLATOR, AED -> s.fibrillation = 20;
            case HEART_LUNG_MACHINE -> {
                s.arrested = true;
                s.temperature = 28;
                s.toxins = 60;
            }
            case CULTURE_KIT -> {
                limb.infection = 40;
                limb.strain = com.catastrophic.health.Strain.PSEUDOMONAS;
            }
            case CHEST_DRAIN -> s.hemothorax = 45;
            case TREPAN -> s.brain.hematoma = 20;
            case NEUROSTIMULATOR -> s.brain.concussion = 30;
            case SURGICAL_KIT -> {
                s.internalBleed = 0.1F;
                s.setOrgan(Organ.LIVER, 60);
            }
            case SURGICAL_SAW -> limb.necrosis = 90;
            case PROSTHESIS -> {
                Trauma.sever(s, part, 0);
                s.limb(part).bleed = 0;
                s.limb(part).skin = 100;
            }
            case BLOOD_BAG, SALINE -> s.blood = 3.9F;
            case FULL_EXAMINATION -> {
                s.setIllness(com.catastrophic.health.Illness.MALARIA, 85);
                s.limb(BodyPart.LEFT_SHIN).infection = 80;
                s.limb(BodyPart.LEFT_SHIN).skin = 40;
                s.limb(BodyPart.LEFT_SHIN).strain = com.catastrophic.health.Strain.VIBRIO;
            }
            case EXAMINE -> {
                s.brain.hematoma = 15;
                s.hemothorax = 20;
                s.limb(BodyPart.LEFT_SHIN).fracture = 50;
                s.limb(BodyPart.RIGHT_THIGH).shrapnel = 1;
            }
            default -> {}
        }
        return part;
    }

    private final Procedure p;
    private float x = Procedure.W / 2F;
    private float y = Procedure.H - 20;
    private boolean main;
    private boolean second;
    private boolean confirm;
    private int wheel;
    private float lastTime;
    private float lastWheel;
    private float seconds;
    /** Free for each game: an angle, a height, a timer. */
    private float state;
    private int phase;
    private int[] plan;

    Bot(Procedure procedure) {
        p = procedure;
    }

    Move next() {
        seconds = p.time - lastTime;
        lastTime = p.time;
        main = second = confirm = false;
        wheel = 0;
        if (p instanceof SutureProcedure game) suture(game);
        else if (p instanceof WrapProcedure game) wrap(game);
        else if (p instanceof InjectProcedure game) inject(game);
        else if (p instanceof ReduceProcedure game) reduce(game);
        else if (p instanceof ExtractProcedure game) extract(game);
        else if (p instanceof DefibrillateProcedure game) defibrillate(game);
        else if (p instanceof TrepanProcedure game) trepan(game);
        else if (p instanceof NeurostimulateProcedure game) neurostimulate(game);
        else if (p instanceof SurgeryProcedure game) surgery(game);
        else if (p instanceof SawProcedure game) saw(game);
        else if (p instanceof SplintProcedure game) splint(game);
        else if (p instanceof DrainProcedure game) drain(game);
        else if (p instanceof ProsthesisProcedure game) prosthesis(game);
        else if (p instanceof ExamineProcedure game) examine(game);
        else if (p instanceof DiagnoseProcedure game) diagnose(game);
        else if (p instanceof TransfuseProcedure game) transfuse(game);
        else if (p instanceof AedProcedure game) aed(game);
        else if (p instanceof CultureProcedure game) culture(game);
        else if (p instanceof IntubateProcedure game) intubate(game);
        else if (p instanceof PerfuseProcedure game) perfuse(game);
        return new Move(x, y, main, second, confirm, wheel);
    }

    /** True half of the time, for clicks. */
    private boolean pulse() {
        return p.time % 0.24F < 0.12F;
    }

    private boolean near(float distance) {
        return Mth.abs(p.handX - x) + Mth.abs(p.handY - y) < distance;
    }

    private void go(float toX, float toY) {
        x = toX;
        y = toY;
    }

    private void scroll(int notches) {
        if (p.time - lastWheel < 0.08F) return;
        lastWheel = p.time;
        wheel = notches;
    }

    private void suture(SutureProcedure game) {
        if (game.at == SutureProcedure.Step.TIGHTEN) {
            main = p.holding ? game.tension < game.mark - 0.02F : pulse();
            return;
        }
        go(SutureProcedure.stitchX(game.stitch), game.targetY());
        main = near(2.5F) && pulse();
    }

    private void wrap(WrapProcedure game) {
        state += seconds * game.limit * 0.7F;
        go(WrapProcedure.CX + Mth.cos(state) * WrapProcedure.TRACK, WrapProcedure.CY + Mth.sin(state) * WrapProcedure.TRACK);
        main = p.time > 0.6F;
    }

    private static final float DOSE = 3;

    private void inject(InjectProcedure game) {
        float ml = InjectProcedure.BARREL / Treatment.SYRINGE;
        switch (game.stage) {
            case DRAW -> {
                go(InjectProcedure.BARREL_X, InjectProcedure.BARREL_TOP + ml * Math.min(DOSE, game.drawn + 0.8F));
                main = p.holding || near(4) && pulse();
                confirm = game.drawn > DOSE - 0.05F && pulse();
            }
            case AIR -> {
                if (game.bubbles.isEmpty()) {
                    confirm = pulse();
                    return;
                }
                var bubble = game.bubbles.get(0);
                go(InjectProcedure.BARREL_X + bubble.x, game.bubbleY(bubble));
                main = near(2) && pulse();
            }
            case VEIN -> {
                go(game.vein(100), 100);
                main = near(2) && pulse();
            }
            case PUSH -> {
                go(InjectProcedure.BARREL_X, InjectProcedure.stopperY(game.drawn - Math.min(game.drawn, game.dose + 0.7F)) + 0.5F); // A little further: the mouse only knows whole pixels.
                main = p.holding || near(4) && pulse();
            }
        }
    }

    /** Peels both pads and carries them to their places. @return whether they are on */
    private boolean pads(Pads pads) {
        float[][] places = {{47, 58}, {108, 116}};
        for (int i = 0; i < 2; i++) {
            if (pads.stuck[i]) continue;
            if (pads.held == i) {
                go(places[i][0], places[i][1]);
                main = !near(1);
            } else {
                go(pads.x[i], pads.y[i]);
                main = near(2) && pulse();
            }
            return false;
        }
        return true;
    }

    private void aed(AedProcedure game) {
        switch (game.stage) {
            case OFF -> {
                go(AedProcedure.POWER_X, AedProcedure.POWER_Y);
                main = near(3) && pulse();
            }
            case ATTACH -> {
                if (pads(game.pads)) go(200, 60);
            }
            case PRESS -> {
                go(AedProcedure.SHOCK_X, AedProcedure.SHOCK_Y);
                main = near(3) && pulse();
            }
            default -> go(200, 60);
        }
    }

    private void culture(CultureProcedure game) {
        switch (game.stage) {
            case SMEAR -> {
                main = p.holding || pulse();
                for (int i = 0; i < game.smeared.length; i++) {
                    int row = i / CultureProcedure.COLUMNS, column = i % CultureProcedure.COLUMNS;
                    int cell = row * CultureProcedure.COLUMNS + (row % 2 == 0 ? column : CultureProcedure.COLUMNS - 1 - column);
                    if (game.smeared[cell]) continue;
                    float toX = CultureProcedure.SLIDE_X + (cell % CultureProcedure.COLUMNS + 0.5F) * CultureProcedure.CELL, toY = CultureProcedure.SLIDE_Y + (row + 0.5F) * CultureProcedure.CELL;
                    float dx = toX - x, dy = toY - y, far = Math.max(1, Mth.sqrt(dx * dx + dy * dy)), step = Math.min(far, 240 * seconds);
                    go(x + dx / far * step, y + dy / far * step);
                    return;
                }
            }
            case FOCUS -> {
                if (phase == 0) phase = game.focus < 0.5F ? 1 : -1;
                if (game.blur() > 0) scroll(phase);
            }
            case NAME -> {
                for (int i = 0; i < game.cards.length; i++) if (game.cards[i] == game.strain) go(CultureProcedure.CARD_X + 30, game.cardY(i) + 20);
                main = near(3) && pulse();
            }
        }
    }

    /** Reads the same as a player: weights, the line, the colonies and the bands. */
    private void diagnose(DiagnoseProcedure game) {
        if (game.dirty) {
            push(DiagnoseProcedure.Button.FLUSH);
            return;
        }
        if (game.heat > 0.8F || state > 0) {
            state = game.heat > 0.3F ? 1 : 0;
            push(DiagnoseProcedure.Button.VENT);
            main = near(3);
            return;
        }
        switch (game.stage) {
            case SPIN -> {
                int best = 0;
                for (int set = 1; set < 1 << DiagnoseProcedure.TUBES; set++) {
                    float mass = 0;
                    for (int i = 0; i < DiagnoseProcedure.TUBES; i++) if ((set & 1 << i) != 0) mass += game.tubes[i] + game.tare;
                    if (Math.abs(mass - game.sampleMass) < 0.01F) best = set;
                }
                for (int i = 0; i < DiagnoseProcedure.TUBES; i++) {
                    if (game.loaded[i] == ((best & 1 << i) != 0)) continue;
                    go(DiagnoseProcedure.tubeX(i), DiagnoseProcedure.tubeY(i));
                    main = near(3) && pulse();
                    return;
                }
                if (game.spinning <= 0) push(DiagnoseProcedure.Button.RUN);
            }
            case LINE -> {
                float mean = 0, slope = 0;
                for (int i = 0; i < 5; i++) mean += game.standards[i] / 5;
                for (int i = 0; i < 5; i++) slope += (i * 2 - 4) * (game.standards[i] - mean) / 40;
                float left = mean - slope * 5, right = mean + slope * 5;
                boolean low = Math.abs(game.left - left) > 0.02F;
                if (low || Math.abs(game.right - right) > 0.02F) {
                    go(DiagnoseProcedure.GRAPH_X + (low ? 4 : DiagnoseProcedure.GRAPH_W - 4), DiagnoseProcedure.GRAPH_Y + DiagnoseProcedure.GRAPH_H * (1 - (low ? left : right) / DiagnoseProcedure.GRAPH_A));
                    main = near(3) && pulse();
                    return;
                }
                enter(game, String.format(java.util.Locale.ROOT, "%.1f", (game.absorbance - left) / slope));
            }
            case COUNT -> enter(game, game.count + "E" + (game.dilution + 1));
            case GEL -> {
                if (!game.fixed) {
                    push(DiagnoseProcedure.Button.VOLTAGE);
                    main = near(3) && game.front < DiagnoseProcedure.FRONT;
                    return;
                }
                for (int i = 0; i < DiagnoseProcedure.GERMS; i++) {
                    if (game.marked[i] == ((game.bands(i) & ~game.bands(-1)) == 0)) continue;
                    go(DiagnoseProcedure.REFS_X + (i % 3 + 0.5F) * DiagnoseProcedure.REF_W, DiagnoseProcedure.REFS_Y + (i / 3 + 0.5F) * DiagnoseProcedure.REF_H);
                    main = near(3) && pulse();
                    return;
                }
                push(DiagnoseProcedure.Button.RUN);
            }
        }
    }

    private void push(DiagnoseProcedure.Button button) {
        go(DiagnoseProcedure.BUTTONS_X + (button.ordinal() % 4 + 0.5F) * DiagnoseProcedure.BUTTON_W, DiagnoseProcedure.BUTTONS_Y + (button.ordinal() / 4 + 0.5F) * DiagnoseProcedure.BUTTON_H);
        main = near(3) && pulse();
    }

    private void enter(DiagnoseProcedure game, String text) {
        int key = DiagnoseProcedure.KEYS.indexOf(game.entry.equals(text) ? '=' : text.startsWith(game.entry) ? text.charAt(game.entry.length()) : 'C');
        go(DiagnoseProcedure.KEYS_X + (key % 4 + 0.5F) * DiagnoseProcedure.KEY_W, DiagnoseProcedure.KEYS_Y + (key / 4 + 0.5F) * DiagnoseProcedure.KEY_H);
        main = near(3) && pulse();
    }

    private void perfuse(PerfuseProcedure game) {
        switch (game.stage) {
            case LINES -> {
                if (plan == null) plan = pipes(game);
                for (int cell = 0; cell < plan.length; cell++) {
                    if (plan[cell] == 0 || game.pipes[cell] == plan[cell]) continue;
                    go(PerfuseProcedure.cellX(cell), PerfuseProcedure.cellY(cell));
                    main = near(3) && pulse();
                    return;
                }
                confirm = pulse();
            }
            case CLOSE -> {
                for (int i = game.route.size() - 1; i >= 0; i--) {
                    PerfuseProcedure.Device device = game.devices[game.route.get(i)];
                    if (device == null || game.shut[device.ordinal()]) continue;
                    go(PerfuseProcedure.cellX(game.route.get(i)), PerfuseProcedure.cellY(game.route.get(i)));
                    main = near(3) && pulse();
                    return;
                }
            }
            default -> {
                // Clots first, then whatever dial does the most good, then the stroke.
                for (PerfuseProcedure.Clot clot : game.clots) {
                    if (clot.at < game.route.size() * 0.4F) continue;
                    int cell = game.route.get(Math.min(game.route.size() - 1, (int) clot.at));
                    go(PerfuseProcedure.cellX(cell), PerfuseProcedure.cellY(cell));
                    main = near(8) && pulse();
                    return;
                }
                int best = -1;
                float most = 0.03F;
                for (int knob = 0; knob < PerfuseProcedure.COUNT; knob++) {
                    float good = 0;
                    for (int column = 0; column < PerfuseProcedure.COUNT; column++) good += game.pull(column, knob) * (game.wanted[column] - game.columns[column]);
                    if (Math.abs(good) <= Math.abs(most)) continue;
                    best = knob;
                    most = good;
                }
                if (best >= 0) {
                    go(PerfuseProcedure.knobX(best), PerfuseProcedure.KNOB_Y);
                    if (near(6)) scroll(most > 0 ? 1 : -1);
                } else if (game.stage == PerfuseProcedure.Stage.TAKE_OVER) {
                    go(PerfuseProcedure.PAD_X, PerfuseProcedure.PAD_Y);
                    main = near(3) && game.balanced() && game.phase > 0.5F && game.phase < 0.6F;
                }
            }
        }
    }

    /** How the pipes have to lie: tries every way from the vein and keeps the first that takes in all devices. */
    private static int[] pipes(PerfuseProcedure game) {
        int[] plan = new int[game.pipes.length];
        lay(game, plan, game.entry * PerfuseProcedure.COLUMNS, PerfuseProcedure.LEFT, 0);
        return plan;
    }

    private static boolean lay(PerfuseProcedure game, int[] plan, int cell, int from, int met) {
        int columns = PerfuseProcedure.COLUMNS, x = cell % columns, y = cell / columns;
        boolean bent = game.pipes[cell] % 5 != 0;
        for (int out = PerfuseProcedure.UP; out <= PerfuseProcedure.LEFT; out <<= 1) {
            int pipe = from | out;
            if (out == from || bent == (pipe % 5 == 0) || game.devices[cell] != null && pipe != game.pipes[cell]) continue;
            int now = met + (game.devices[cell] == null ? 0 : 1);
            plan[cell] = pipe;
            if (x == columns - 1 && y == game.exit && out == PerfuseProcedure.RIGHT && now == PerfuseProcedure.COUNT) return true;
            int toX = x + (out == PerfuseProcedure.RIGHT ? 1 : out == PerfuseProcedure.LEFT ? -1 : 0), toY = y + (out == PerfuseProcedure.DOWN ? 1 : out == PerfuseProcedure.UP ? -1 : 0);
            if (toX >= 0 && toY >= 0 && toX < columns && toY < PerfuseProcedure.ROWS && plan[toY * columns + toX] == 0
                    && lay(game, plan, toY * columns + toX, out >= PerfuseProcedure.DOWN ? out >> 2 : out << 2, now)) return true;
        }
        plan[cell] = 0;
        return false;
    }

    private void intubate(IntubateProcedure game) {
        switch (game.stage) {
            case LIFT -> {
                go(60, 150 - 0.78F * 90);
                main = game.lift < 0.76F && (p.holding || pulse());
            }
            case PASS -> {
                go(IntubateProcedure.wayX(game.depth), IntubateProcedure.wayY(game.depth));
                boolean waits = game.depth > IntubateProcedure.FORK - 0.02F && game.depth < IntubateProcedure.FORK && game.open() < 0.7F;
                main = !waits && (p.holding || pulse());
            }
            case CUFF -> main = game.pressure < 0.66F && (p.holding || pulse());
        }
    }

    private void reduce(ReduceProcedure game) {
        float off = Math.max(1, game.off());
        float inX = -game.boneX / off, inY = -game.boneY / off;
        float boneX = ReduceProcedure.CX + game.boneX, boneY = ReduceProcedure.CY + game.boneY;
        if (phase == 0) {
            go(boneX - inX * 42, boneY - inY * 42);
            if (near(3) && game.rest <= 0) phase = 1;
            return;
        }
        main = true;
        float speed = Mth.clamp(off / 0.035F, 300, 800);
        go(x + inX * speed * seconds, y + inY * speed * seconds);
        if (game.rest > 0 || (p.handX - boneX) * inX + (p.handY - boneY) * inY > 25) phase = 0;
    }

    private void extract(ExtractProcedure game) {
        if (!game.entered) {
            state = 24;
            go(game.center(ExtractProcedure.ENTRY), state);
            return;
        }
        boolean deep = p.handY > game.fragmentY - 2;
        if (!game.gripping && !deep) state = Math.min(game.fragmentY, state + 45 * seconds);
        if (game.gripping) state = Math.max(20, state - 45 * seconds);
        go(game.center(state), state);
        main = game.gripping || deep && pulse();
    }

    private void defibrillate(DefibrillateProcedure game) {
        if (!game.connected) {
            confirm = pads(game.pads) && pulse();
            return;
        }
        float needed = (40 + p.patient.fibrillation * 1.5F) / (0.55F + 0.45F * game.contact);
        go(DefibrillateProcedure.CHARGE_X + 20, DefibrillateProcedure.BUTTON_Y + 12);
        if (game.ready) confirm = p.beat < 0.3F && pulse();
        else if (game.charging || game.shocked >= 0) return;
        else if (Math.abs(game.power - needed) > 2.6F) scroll(game.power < needed ? 1 : -1);
        else main = near(6) && pulse();
    }

    private void trepan(TrepanProcedure game) {
        if (game.heat > 0.75F) phase = 1;
        if (game.heat < 0.25F) phase = 0;
        second = phase == 1;
        main = phase == 0 && game.layer() < 4;
        confirm = game.layer() == 4 && pulse();
    }

    private void neurostimulate(NeurostimulateProcedure game) {
        for (int i = 0; i < 4; i++) {
            float off = game.wanted[i] - game.knobs[i];
            if (Math.abs(off) < 0.015F) continue;
            go(NeurostimulateProcedure.knobX(i), NeurostimulateProcedure.KNOB_Y);
            if (near(8)) scroll(Mth.clamp(Math.round(off / 0.02F), -4, 4));
            return;
        }
    }

    private void surgery(SurgeryProcedure game) {
        if (game.doomed >= 0) return;
        int next = 0;
        while (next < game.clamped.length - 1 && game.clamped[next]) next++;
        if (next != phase) state = 0;
        phase = next;
        go(game.vessels[next][0], game.vessels[next][1]);
        if (near(3)) state += seconds;
        second = state < 1;
        main = state > 1.2F && near(3) && pulse();
    }

    private void saw(SawProcedure game) {
        state += seconds * 1.7F;
        float wave = Math.abs(state % 2 - 1) * 2 - 1;
        go(SawProcedure.CX + wave * 75, game.blade + (game.inBone() ? 22 : 30));
        main = p.time > 0.5F;
    }

    private void splint(SplintProcedure game) {
        if (game.fastening) {
            int[] left = new int[4];
            for (int i = 0; i < 4; i++) left[i] = game.wanted[i] - game.tension[i];
            for (int code = 1; code < 625; code++) {
                int[] s = {code % 5, code / 5 % 5, code / 25 % 5, code / 125};
                boolean fits = true;
                for (int i = 0; i < 4; i++) fits &= 3 * s[i] - (i > 0 ? s[i - 1] : 0) - (i < 3 ? s[i + 1] : 0) == left[i];
                if (!fits) continue;
                int strap = 0;
                while (s[strap] == 0) strap++;
                go(SplintProcedure.strapX(strap), SplintProcedure.LIMB_Y);
                main = near(6) && pulse();
                return;
            }
            return;
        }
        int side = game.seated[0] < 0 ? 0 : 1;
        if (game.held >= 0) {
            boolean right = game.matches(game.held, side);
            go(SplintProcedure.CX, SplintProcedure.slotY(side));
            second = !right && pulse();
            main = !right || !near(1.5F);
            return;
        }
        for (int board = 0; board < SplintProcedure.BOARDS; board++) {
            if (game.seated[0] == board) continue;
            boolean straight = true, turned = true;
            for (int i = 0; i < SplintProcedure.CELLS; i++) {
                straight &= game.boards[board][i] == game.ideal(side)[i];
                turned &= game.boards[board][SplintProcedure.CELLS - 1 - i] == game.ideal(side)[i];
            }
            if (!straight && !turned) continue;
            go(SplintProcedure.rackX(board), SplintProcedure.rackY(board));
            main = near(4) && pulse();
            return;
        }
    }

    private void drain(DrainProcedure game) {
        switch (game.stage) {
            case INSERT -> {
                go(70, 70);
                main = !game.inhaling() && game.breath < 0.97F && !game.through();
            }
            case DRAIN -> {
                go(DrainProcedure.BUTTON_X + 20, DrainProcedure.BUTTON_Y + 16);
                if (Math.abs(game.column) > 0.05F) {
                    if (p.time - lastWheel > 0.3F) scroll(game.column > 0 ? -1 : 1);
                }
                main = game.pocket > 0.66F && game.pocket < 0.8F;
            }
            case CLAMP -> {
                go(DrainProcedure.BUTTON_X + 20, DrainProcedure.BUTTON_Y + 16);
                main = near(6) && game.inhaled() < 0.12F && pulse();
            }
        }
    }

    private void prosthesis(ProsthesisProcedure game) {
        if (!game.loading) {
            int best = 999, ring = -1, step = 0;
            for (int c = -12; c <= 12; c++) {
                int a = shortest(-game.rings[0] - 2 * c), b = shortest(-game.rings[1] - a);
                if (Math.floorMod(game.rings[2] + c - b, ProsthesisProcedure.NOTCHES) != 0) continue;
                int total = Math.abs(a) + Math.abs(b) + Math.abs(c);
                if (total == 0) return;
                if (total >= best) continue;
                best = total;
                ring = a != 0 ? 0 : b != 0 ? 1 : 2;
                step = Integer.signum(a != 0 ? a : b != 0 ? b : c);
            }
            if (ring < 0) return;
            go(ProsthesisProcedure.CX + ProsthesisProcedure.RADII[ring], ProsthesisProcedure.CY);
            if (near(3)) scroll(step);
            return;
        }
        // A screw moves the load away from itself by about six units. Try the best single turn until none helps.
        float now = Mth.sqrt(Mth.square(game.loadX()) + Mth.square(game.loadY()));
        float best = now - 1.5F;
        int screw = -1, step = 0;
        for (int i = 0; i < 3; i++) {
            for (int way = -1; way <= 1; way += 2) {
                float a = 120 * i * Mth.DEG_TO_RAD;
                float then = Mth.sqrt(Mth.square(game.loadX() + way * 6 * Mth.sin(a)) + Mth.square(game.loadY() - way * 6 * Mth.cos(a)));
                if (then >= best || Math.abs(game.screws[i] + way) > ProsthesisProcedure.MOST_TURNS) continue;
                best = then;
                screw = i;
                step = way;
            }
        }
        if (screw >= 0 && phase == 0) {
            go(ProsthesisProcedure.screwX(screw), ProsthesisProcedure.screwY(screw));
            if (near(3) && game.weight <= 0) scroll(step);
            return;
        }
        phase = 1;
        second = true;
        confirm = game.loaded() && pulse();
    }

    private static int shortest(int steps) {
        steps = Math.floorMod(steps, ProsthesisProcedure.NOTCHES);
        return steps > ProsthesisProcedure.NOTCHES / 2 ? steps - ProsthesisProcedure.NOTCHES : steps;
    }

    private void examine(ExamineProcedure game) {
        if (game.open != null) {
            for (int i = 0; i < 4; i++) {
                if (game.cards[i] != game.open.finding) continue;
                go(ExamineProcedure.cardX(i) + 20, ExamineProcedure.cardY(i) + 16);
                main = near(6) && pulse();
            }
            return;
        }
        for (ExamineProcedure.Echo echo : game.echoes) {
            if (echo.recorded) continue;
            go(echo.x, echo.y);
            main = near(3) && (p.holding || pulse());
            return;
        }
    }

    private void transfuse(TransfuseProcedure game) {
        float wanted = game.reaction > 0.35F ? 0.2F : 0.45F;
        if (Math.abs(game.flow - wanted) > 0.04F) scroll(game.flow < wanted ? 1 : -1);
        if (game.warmth < 0.42F) phase = 1;
        if (game.warmth > 0.62F) phase = 0;
        second = phase == 1;
        for (float[] bubble : game.bubbles) {
            float[] at = TransfuseProcedure.along(bubble[0]);
            go(at[0], at[1]);
            main = near(6) && pulse();
            return;
        }
    }
}
