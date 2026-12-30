package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.LimbState;
import com.catastrophic.health.Organ;
import com.catastrophic.health.Treatment;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * A handheld scanner with a dying battery. The echo swells near something worth a look. Held still it is recorded, and
 * then has to be matched with one of four reference traces before the scanner gives it a name.
 */
public final class ExamineProcedure extends Procedure {
    /** Where the screen draws the body: its middle, and units per model pixel. */
    public static final float BODY_X = 58;
    public static final float BODY_Y = 94;
    public static final float BODY_SCALE = 4.5F;
    public static final float CARD_W = 54;
    public static final float CARD_H = 34;
    public static final float RECORD_SECONDS = 0.9F;
    private static final float REACH = 34;

    /** What an echo can be. The order fixes the shape of its trace. */
    public enum Finding {
        NORMAL, HEMATOMA, HEMOTHORAX, PNEUMOTHORAX, INTERNAL_BLEEDING, ORGAN_DAMAGE, FRACTURE, SHRAPNEL, INFECTION, NECROSIS, DISLOCATION, LUNG_FLUID;

        /** What it is easily taken for. */
        private Finding lookalike() {
            return switch (this) {
                case HEMATOMA -> NORMAL;
                case HEMOTHORAX -> LUNG_FLUID;
                case PNEUMOTHORAX, LUNG_FLUID -> HEMOTHORAX;
                case INTERNAL_BLEEDING -> ORGAN_DAMAGE;
                case ORGAN_DAMAGE, NORMAL -> INTERNAL_BLEEDING;
                case FRACTURE -> DISLOCATION;
                case DISLOCATION, SHRAPNEL -> FRACTURE;
                case INFECTION -> NECROSIS;
                case NECROSIS -> INFECTION;
            };
        }

        private String group() {
            return switch (this) {
                case FRACTURE, DISLOCATION, SHRAPNEL -> "hard";
                case HEMOTHORAX, PNEUMOTHORAX, LUNG_FLUID -> "chest";
                case INFECTION, NECROSIS -> "tissue";
                default -> "deep";
            };
        }

        /** The echo at a position from 0 to 1, between -1 and 1. */
        public float trace(float t) {
            float wave = Mth.sin(t * 3 * Mth.TWO_PI);
            return switch (this) {
                case NORMAL -> wave * 0.7F;
                case HEMATOMA -> Mth.clamp(Mth.sin(t * 1.5F * Mth.TWO_PI) * 2.4F, -0.8F, 0.8F);
                case HEMOTHORAX -> 0.9F - 1.8F * (t * 3 - Mth.floor(t * 3));
                case PNEUMOTHORAX -> Mth.sin(t * 13 * Mth.TWO_PI) * 0.4F;
                case INTERNAL_BLEEDING -> wave * (1 - t) + 0.6F * t - 0.3F;
                case ORGAN_DAMAGE -> t < 0.5F ? Math.abs(Mth.sin(t * 4 * Mth.PI)) * 1.5F - 0.6F : -0.6F;
                case FRACTURE -> t < 0.45F ? 0.6F + wave * 0.1F : t < 0.55F ? 0.6F - (t - 0.45F) * 12 : -0.6F + wave * 0.1F;
                case SHRAPNEL -> t * 4 - Mth.floor(t * 4) < 0.14F ? 0.9F : -0.5F;
                case INFECTION -> Mth.sin(t * 7 * Mth.TWO_PI) * t * 0.95F;
                case NECROSIS -> t * 5 - Mth.floor(t * 5) < 0.2F ? -0.5F : 0.05F;
                case LUNG_FLUID -> wave * 0.25F + (t * 11 - Mth.floor(t * 11) < 0.3F ? 0.6F : -0.3F);
                case DISLOCATION -> t < 0.5F ? wave * 0.8F : -wave * 0.35F - 0.4F;
            };
        }
    }

    public static final class Echo {
        public final Finding finding;
        public final BodyPart part;
        private final Organ organ;
        public final float x;
        public final float y;
        public boolean recorded;
        /** Set once the medic has matched it, rightly or not. */
        public boolean judged;
        public boolean named;
        /** How clean the echo is, 0 to 1. What lies deep or has just begun hides in it. */
        private final float clarity;
        /** Which way an uncertain answer leans. */
        private final boolean flip;

        private Echo(Finding finding, BodyPart part, Organ organ, float x, float y, float clarity, boolean flip) {
            this.finding = finding;
            this.part = part;
            this.organ = organ;
            this.x = x;
            this.y = y;
            this.clarity = clarity;
            this.flip = flip;
        }

        private Component name() {
            return organ != null ? Component.translatable("finding.catastrophic.organ", organ.label()) : text(finding.name());
        }

        private static Component text(String key) {
            return Component.translatable("finding.catastrophic." + key.toLowerCase(Locale.ROOT));
        }

        /** What the scanner makes of it: a name, a guess, two names, or no more than where it is. */
        private Component label(boolean self) {
            float clear = clarity + (self ? 0 : 0.2F); // Nobody holds a probe well to their own back.
            Component name = name();
            if (finding == Finding.NORMAL) return clear > 0.45F ? null : Component.translatable("finding.catastrophic.shadow", part.label());
            if (clear > 0.62F) return Component.translatable("finding.catastrophic.line", part.label(), name);
            if (clear > 0.42F) return Component.translatable("finding.catastrophic.probably", part.label(), name);
            if (clear > 0.2F) {
                Component other = text(finding.lookalike().name());
                return Component.translatable("finding.catastrophic.either", part.label(), flip ? name : other, flip ? other : name);
            }
            return Component.translatable("finding.catastrophic.partial", part.label(), text("hint." + finding.group()));
        }
    }

    /** Middles and half sizes of the parts on the body as it is drawn, in model pixels. */
    private static final float[][] PLACES = {
            {0, 2.6F, 3, 3}, {0, 11.5F, 3, 2.5F}, {0, 18.5F, 3, 1.8F},
            {7.3F, 11.2F, 1.2F, 2}, {7.6F, 18.3F, 1.2F, 2}, {-7.3F, 11.2F, 1.2F, 2}, {-7.6F, 18.3F, 1.2F, 2},
            {2.6F, 24.5F, 1, 1.7F}, {2.7F, 30, 1, 1.3F}, {2.8F, 34.5F, 1, 0.8F}, {-2.6F, 24.5F, 1, 1.7F}, {-2.7F, 30, 1, 1.3F}, {-2.8F, 34.5F, 1, 0.8F}};

    public final List<Echo> echoes = new ArrayList<>();
    public final float batterySeconds;
    public float battery;
    /** Strength of the echo under the probe, 0 to 1. */
    public float signal;
    /** Seconds the probe has been held still over an echo. */
    public float recording;
    /** The echo being compared, or null while scanning. */
    public Echo open;
    public final Finding[] cards = new Finding[4];

    ExamineProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        battery = batterySeconds = eased(90);
        look(patient);
        while (echoes.size() > 7) echoes.remove(random.nextInt(echoes.size()));
        int enough = Math.max(4, echoes.size() + 1);
        for (int tries = 0; echoes.size() < enough && tries < 60; tries++) {
            add(Finding.NORMAL, BodyPart.ALL[random.nextInt(BodyPart.ALL.length)], null);
        }
        stages(Math.max(1, echoes.size()));
    }

    /** Everything a hand and an eye would miss. */
    private void look(HealthState s) {
        if (s.brain.hematoma > 2) add(Finding.HEMATOMA, BodyPart.HEAD, null);
        if (s.hemothorax > 4) add(Finding.HEMOTHORAX, BodyPart.THORAX, null);
        if (s.pneumothorax > 4) add(Finding.PNEUMOTHORAX, BodyPart.THORAX, null);
        if (Math.max(s.lungWater, Math.max(s.lungEdema, s.pneumonia)) > 10) add(Finding.LUNG_FLUID, BodyPart.THORAX, null);
        if (s.internalBleed > 0.005F) add(Finding.INTERNAL_BLEEDING, BodyPart.ABDOMEN, null);
        for (Organ organ : Organ.ALL) if (s.organ(organ) < 85) add(Finding.ORGAN_DAMAGE, organ.cavity, organ);
        for (BodyPart each : BodyPart.ALL) {
            LimbState limb = s.limb(each);
            if (limb.severed) continue;
            if (limb.fracture > 0) add(Finding.FRACTURE, each, null);
            if (limb.shrapnel > 0) add(Finding.SHRAPNEL, each, null);
            if (limb.dislocation > 0) add(Finding.DISLOCATION, each, null);
            if (limb.infection > 5) add(Finding.INFECTION, each, null);
            if (limb.necrosis > 3) add(Finding.NECROSIS, each, null);
        }
    }

    private void add(Finding finding, BodyPart at, Organ organ) {
        if (patient.limb(at).severed) return;
        float[] place = PLACES[at.ordinal()];
        for (int tries = 0; tries < 12; tries++) {
            float x = BODY_X + (place[0] + (random.nextFloat() * 2 - 1) * place[2]) * BODY_SCALE;
            float y = BODY_Y + (place[1] - 17.3F + (random.nextFloat() * 2 - 1) * place[3]) * BODY_SCALE;
            boolean free = true;
            for (Echo echo : echoes) free &= Mth.abs(echo.x - x) + Mth.abs(echo.y - y) > 9;
            if (!free) continue;
            echoes.add(new Echo(finding, at, organ, x, y, Mth.clamp(random.nextFloat() * 0.75F + strength(finding, at, organ) * 0.4F, 0, 1), random.nextBoolean()));
            return;
        }
    }

    /** How far gone it is, 0 to 1. Large things are hard to mistake. */
    private float strength(Finding finding, BodyPart at, Organ organ) {
        HealthState s = patient;
        LimbState limb = s.limb(at);
        return Mth.clamp(switch (finding) {
            case NORMAL -> 0.5F;
            case HEMATOMA -> s.brain.hematoma / 40;
            case HEMOTHORAX -> s.hemothorax / 50;
            case PNEUMOTHORAX -> s.pneumothorax / 50;
            case LUNG_FLUID -> Math.max(s.lungWater, Math.max(s.lungEdema, s.pneumonia)) / 60;
            case INTERNAL_BLEEDING -> s.internalBleed / 0.2F;
            case ORGAN_DAMAGE -> (100 - s.organ(organ)) / 70;
            case FRACTURE -> limb.fracture / 80;
            case DISLOCATION -> limb.dislocation / 100;
            case SHRAPNEL -> limb.shrapnel / 3F;
            case INFECTION -> limb.infection / 50;
            case NECROSIS -> limb.necrosis / 50;
        }, 0, 1);
    }

    public static float cardX(int card) {
        return 126 + card % 2 * (CARD_W + 2);
    }

    public static float cardY(int card) {
        return 114 + card / 2 * (CARD_H + 3);
    }

    private Echo nearest() {
        Echo best = null;
        for (Echo echo : echoes) {
            if (!echo.recorded && (best == null || handDistance(echo.x, echo.y) < handDistance(best.x, best.y))) best = echo;
        }
        return best;
    }

    public int left() {
        int left = 0;
        for (Echo echo : echoes) if (!echo.judged) left++;
        return left;
    }

    @Override
    protected void tick() {
        battery -= STEP;
        if (battery <= 0) {
            battery = 0;
            end();
            return;
        }
        if (open != null) {
            signal = 0;
            return;
        }
        Echo near = nearest();
        float distance = near == null ? 999 : handDistance(near.x, near.y);
        signal = Mth.clamp(1 - distance / REACH, 0, 1);
        boolean steady = holding && distance < eased(7) && Math.abs(speedX) + Math.abs(speedY) < eased(60);
        recording = steady ? recording + STEP : Math.max(0, recording - STEP * 1.5F);
        if (recording < RECORD_SECONDS) return;
        recording = 0;
        near.recorded = true;
        open = near;
        letGo();
        cue(Cue.CAPTURED, near.x, near.y);
        deal();
    }

    /** Lays out the right trace among three others. */
    private void deal() {
        int right = random.nextInt(4);
        cards[right] = open.finding;
        for (int i = 0; i < 4; i++) {
            if (i == right) continue;
            boolean taken;
            do {
                cards[i] = Finding.values()[random.nextInt(Finding.values().length)];
                taken = cards[i] == open.finding;
                for (int j = 0; j < i; j++) taken |= cards[j] == cards[i];
            } while (taken);
        }
    }

    public int cardAtHand() {
        for (int i = 0; i < 4; i++) if (handIn(cardX(i), cardY(i), CARD_W, CARD_H)) return i;
        return -1;
    }

    @Override
    protected void press() {
        int card = cardAtHand();
        if (open == null || card < 0) return;
        open.judged = true;
        open.named = cards[card] == open.finding;
        mark(echoes.indexOf(open), open.named ? 1 : 0);
        cue(open.named ? Cue.SEATED : Cue.WRONG);
        open = null;
        if (left() == 0) end();
    }

    private void end() {
        int named = 0;
        for (Echo echo : echoes) if (echo.named) named++;
        finish((float) named / Math.max(1, echoes.size()), 1);
    }

    @Override
    protected void confirm() {
        end();
    }

    @Override
    public boolean committed() {
        return false;
    }

    @Override
    public String objective() {
        return open != null ? "match" : recording > 0 ? "steady" : "scan";
    }

    @Override
    protected String stageName(int stage) {
        return "echo";
    }

    @Override
    public List<Component> findings(boolean self) {
        List<Component> lines = new ArrayList<>();
        for (Echo echo : echoes) {
            if (!echo.judged) continue;
            if (!echo.named) lines.add(Component.translatable("finding.catastrophic.unclear", echo.part.label()));
            else if (echo.label(self) != null) lines.add(echo.label(self));
        }
        if (left() > 0 && !lines.isEmpty()) lines.add(Component.translatable("finding.catastrophic.left", left()));
        if (lines.isEmpty()) lines.add(Component.translatable(left() == 0 ? "finding.catastrophic.nothing" : "finding.catastrophic.unfinished"));
        return lines;
    }
}
