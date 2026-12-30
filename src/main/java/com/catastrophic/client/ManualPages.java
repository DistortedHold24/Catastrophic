package com.catastrophic.client;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.Dosage;
import com.catastrophic.health.Drug;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Minigame;
import com.catastrophic.health.Physiology;
import com.catastrophic.health.Strain;
import com.catastrophic.health.Treatment;
import com.catastrophic.item.MedicalManualItem;
import com.catastrophic.item.ModItems;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;

/**
 * What stands on the pages of the medical manual. A chapter is a text with marks at the beginning of its lines, broken
 * into blocks that flow from page to page: {@code #} a heading, {@code -} a point, {@code 1.} a step, {@code !} a warning,
 * {@code |a|b} a row of a table, {@code ~A} a letter of the drawing above, {@code @name} a drawing from tools/manual_art.py,
 * {@code >part.chapter} a reference. Everything else is a paragraph.
 */
final class ManualPages {
    static final int WIDTH = 172, HEIGHT = 176;
    static final int INK = 0xFF36291D, PALE = 0xFF8D7B5B, FAINT = 0x50806A44, GREEN = 0xFF24604A, RED = 0xFF96342A;
    private static final float LEADING = 2;
    private static final Pattern CAPITALS = Pattern.compile("^([A-Z][A-Z ]+[A-Z])(?=[^A-Za-z])");

    enum Part {
        INSTRUCTIONS, EQUIPMENT, PROCEDURES, MEDICINES;

        String key() {
            return "manual.catastrophic.part." + name().toLowerCase(Locale.ROOT);
        }

        int chapters() {
            return switch (this) {
                case INSTRUCTIONS -> MedicalManualItem.INSTRUCTIONS.size();
                case EQUIPMENT -> MedicalManualItem.EQUIPMENT.size();
                case PROCEDURES -> MedicalManualItem.PROCEDURES.size();
                case MEDICINES -> MedicalManualItem.MEDICINES.size();
            };
        }

        /** The last part of the chapter's text key. */
        String chapter(int index) {
            return switch (this) {
                case INSTRUCTIONS -> MedicalManualItem.INSTRUCTIONS.get(index);
                case EQUIPMENT -> MedicalManualItem.EQUIPMENT.get(index);
                case PROCEDURES -> MedicalManualItem.PROCEDURES.get(index).name().toLowerCase(Locale.ROOT);
                case MEDICINES -> MedicalManualItem.MEDICINES.get(index).name().toLowerCase(Locale.ROOT);
            };
        }

        /** Experience it takes to get at a chapter. */
        int cost(int index) {
            return this == PROCEDURES || this == MEDICINES ? MedicalManualItem.cost(index, chapters()) : 0;
        }

        private String prefix() {
            return switch (this) {
                case INSTRUCTIONS -> "instructions";
                case EQUIPMENT -> "equipment";
                case PROCEDURES -> "procedure";
                case MEDICINES -> "medicine";
            };
        }
    }

    /** A place in the book. Chapter -1 is the contents of the part, a part of null the title page. */
    record Target(@Nullable Part part, int chapter) {
        static final Target TITLE = new Target(null, 0);

        Component name() {
            if (part == null) return Component.translatable("manual.catastrophic.title");
            if (chapter < 0) return Component.translatable(part.key());
            return switch (part) {
                case MEDICINES -> MedicalManualItem.MEDICINES.get(chapter).label();
                case EQUIPMENT -> item().getDescription();
                default -> Component.translatable("manual.catastrophic." + part.prefix() + "." + part.chapter(chapter));
            };
        }

        private Item item() {
            return BuiltInRegistries.ITEM.get(new ResourceLocation("catastrophic", part.chapter(chapter)));
        }

        private ItemStack icon() {
            if (part == Part.INSTRUCTIONS) return ItemStack.EMPTY;
            if (part != Part.PROCEDURES) return item().getDefaultInstance();
            Minigame game = MedicalManualItem.PROCEDURES.get(chapter);
            if (game == Minigame.INJECT) return ModItems.SYRINGE.get().getDefaultInstance();
            return tools(game).stream().findFirst().map(each -> ModItems.BY_TREATMENT.get(each).get()).orElse(ModItems.VITAL_MONITOR.get()).getDefaultInstance();
        }

        /** "procedure.wrap" or "bleeding", as it stands in the texts. */
        @Nullable
        static Target of(String reference) {
            int dot = reference.indexOf('.');
            String prefix = dot < 0 ? "instructions" : reference.substring(0, dot), chapter = reference.substring(dot + 1);
            for (Part part : Part.values()) {
                if (!part.prefix().equals(prefix)) continue;
                for (int i = 0; i < part.chapters(); i++) if (part.chapter(i).equals(chapter)) return new Target(part, i);
            }
            return null;
        }
    }

    /** Something on a page. It is never cut in two. */
    abstract static class Block {
        final float height;
        /** Must not stand alone at the foot of a page. */
        boolean keep;
        @Nullable
        Target target;

        Block(float height) {
            this.height = height;
        }

        abstract void draw(GuiGraphics g, float x, float y, boolean over);
    }

    record Placed(Block block, float y) {}

    static final class Page {
        final List<Placed> blocks = new ArrayList<>();
        /** 0 where no number stands. */
        int number;
        @Nullable
        Target target;
    }

    record Spread(Page left, Page right, Target target) {}

    private final int experience;
    final List<Spread> spreads = new ArrayList<>();
    /** The spread on which something begins. */
    private final Map<Target, Integer> starts = new HashMap<>();
    int open, sealed;

    ManualPages(int experience) {
        this.experience = experience;
        spreads.add(title());
        starts.put(Target.TITLE, 0);
        for (Part part : Part.values()) {
            add(new Target(part, -1), contents(part), false);
            for (int i = 0; i < part.chapters(); i++) {
                Target target = new Target(part, i);
                boolean shut = shut(target);
                if (part.cost(i) > 0) {
                    sealed++;
                    if (!shut) open++;
                }
                add(target, chapter(target), shut);
            }
        }
    }

    private int numbered = 1;

    /** Chapters begin on a left page. A sealed one keeps its numbers, but only shows that it is there. */
    private void add(Target target, List<Page> pages, boolean shut) {
        if (pages.size() % 2 == 1) pages.add(new Page());
        starts.put(target, spreads.size());
        for (Page page : pages) {
            page.number = ++numbered;
            page.target = target;
        }
        if (shut) {
            int first = pages.get(0).number;
            pages = sealedPages(target);
            for (Page page : pages) {
                page.number = first++;
                page.target = target;
            }
        }
        for (int i = 0; i < pages.size(); i += 2) spreads.add(new Spread(pages.get(i), pages.get(i + 1), target));
    }

    boolean shut(Target target) {
        return target.part != null && target.chapter >= 0 && experience < target.part.cost(target.chapter);
    }

    /** What does not fit on its page, for the showcase: nobody wants to read on the table. */
    List<String> overflowing() {
        List<String> all = new ArrayList<>();
        for (Spread spread : spreads) for (Page page : List.of(spread.left, spread.right)) for (Placed each : page.blocks) {
            if (each.y + each.block.height > HEIGHT + 0.01F) all.add(page.target + ", page " + page.number + ": " + (each.y + each.block.height));
        }
        return all;
    }

    int start(Target target) {
        return starts.getOrDefault(target, 0);
    }

    private int number(Target target) {
        return spreads.get(start(target)).left.number;
    }

    // --- Flowing ---

    private static final class Flow {
        final List<Page> pages = new ArrayList<>(List.of(new Page()));
        /** A drawing with its heading and letters that did not fit any more. The text goes on, and it comes first on the next page. */
        private final List<Block> waiting = new ArrayList<>();
        private float y;

        /** @param with what belongs to the drawing, below it. All of it stays together, as long as one page can hold it */
        void drawing(Block drawing, List<Block> with) {
            Page page = pages.get(pages.size() - 1);
            float need = drawing.height;
            for (Block each : with) need += each.height;
            if (need > HEIGHT) need = drawing.height + (with.isEmpty() ? 0 : with.get(0).height);
            if (y + need <= HEIGHT) {
                put(page, drawing);
                with.forEach(this::add);
                return;
            }
            int from = page.blocks.size();
            while (from > 1 && page.blocks.get(from - 1).block.keep) from--;
            List<Placed> before = page.blocks.subList(from, page.blocks.size());
            for (Placed each : before) {
                y -= each.block.height;
                if (!(each.block instanceof Gap)) waiting.add(each.block);
            }
            before.clear();
            waiting.add(drawing);
            waiting.addAll(with);
        }

        List<Page> done() {
            if (!waiting.isEmpty()) turn();
            return pages;
        }

        private Page turn() {
            pages.add(new Page());
            y = 0;
            List<Block> first = List.copyOf(waiting);
            waiting.clear();
            for (Block each : first) add(each); // They may need more than this page.
            return pages.get(pages.size() - 1);
        }

        void add(Block block) {
            Page page = pages.get(pages.size() - 1);
            if (y + block.height > HEIGHT && !page.blocks.isEmpty()) {
                int from = page.blocks.size();
                while (from > 1 && page.blocks.get(from - 1).block.keep) from--;
                List<Placed> moved = new ArrayList<>(page.blocks.subList(from, page.blocks.size()));
                page.blocks.subList(from, page.blocks.size()).clear();
                page = turn();
                float need = block.height;
                for (Placed each : moved) need += each.block.height;
                if (y + need > HEIGHT && !page.blocks.isEmpty()) page = turn(); // The waiting drawing takes all of it.
                for (Placed each : moved) if (!(page.blocks.isEmpty() && each.block instanceof Gap)) put(page, each.block);
            }
            if (block instanceof Gap && page.blocks.isEmpty()) return;
            put(page, block);
        }

        private void put(Page page, Block block) {
            page.blocks.add(new Placed(block, y));
            y += block.height;
        }

        void gap(float height) {
            add(new Gap(height));
        }
    }

    private static final class Gap extends Block {
        Gap(float height) {
            super(height);
            keep = true;
        }

        @Override
        void draw(GuiGraphics g, float x, float y, boolean over) {}
    }

    private interface Painter {
        void draw(GuiGraphics g, float x, float y, boolean over);
    }

    private static Block block(float height, Painter painter) {
        return new Block(height) {
            @Override
            void draw(GuiGraphics g, float x, float y, boolean over) {
                painter.draw(g, x, y, over);
            }
        };
    }

    private static float line() {
        return Draw.captionHeight() + LEADING;
    }

    /** Words in capitals at the beginning are what a paragraph is about. */
    private static Component styled(String text) {
        Matcher lead = CAPITALS.matcher(text);
        if (!lead.find()) return Component.literal(text);
        MutableComponent all = Component.empty().append(Component.literal(lead.group(1)).withStyle(Style.EMPTY.withColor(RED & 0xFFFFFF)));
        return all.append(text.substring(lead.end()));
    }

    private static List<FormattedCharSequence> split(Component text, float width) {
        return Minecraft.getInstance().font.split(text, (int) (width * 8 / Draw.captionHeight()));
    }

    private static void text(Flow flow, Component text, float indent, int color, @Nullable Painter mark) {
        List<FormattedCharSequence> lines = split(text, WIDTH - indent);
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence line = lines.get(i);
            Painter first = i == 0 ? mark : null;
            Block block = block(line(), (g, x, y, over) -> {
                if (first != null) first.draw(g, x, y, over);
                Draw.caption(g, line, x + indent, y, color);
            });
            block.keep = i == 0 && lines.size() > 1; // No first line alone.
            flow.add(block);
        }
    }

    /** The first letter of a chapter, three lines high. */
    private static void initial(Flow flow, String text) {
        var font = Minecraft.getInstance().font;
        String letter = text.substring(0, 1), rest = text.substring(1);
        float unit = Draw.captionHeight() / 8, room = font.width(letter) * unit * 3 + 3;
        List<String> beside = new ArrayList<>();
        for (int i = 0; i < 3 && !rest.isEmpty(); i++) {
            int cut = font.getSplitter().findLineBreak(rest, (int) ((WIDTH - room) / unit), Style.EMPTY);
            beside.add(rest.substring(0, cut).strip());
            rest = rest.substring(cut).stripLeading();
        }
        flow.add(block(line() * 3, (g, x, y, over) -> {
            Draw.rect(g, x - 1, y - 1.5F, room - 1, line() * 3 - 1, 0x2024604A);
            g.pose().pushPose();
            g.pose().translate(x + 1, y + 0.5F, 0);
            g.pose().scale(unit * 3, unit * 3, 1);
            g.drawString(font, letter, 0, 0, GREEN, false);
            g.pose().popPose();
            for (int i = 0; i < beside.size(); i++) Draw.caption(g, beside.get(i), x + room, y + i * line(), INK);
        }));
        if (!rest.isEmpty()) text(flow, Component.literal(rest), 0, INK, null);
    }

    private static void heading(Flow flow, Component text) {
        flow.gap(4);
        Block block = block(line() + 3, (g, x, y, over) -> {
            Draw.caption(g, text, x, y, GREEN);
            Draw.rect(g, x + Draw.captionWidth(text.getVisualOrderText()) + 3, y + Draw.captionHeight() / 2, WIDTH - 3 - Draw.captionWidth(text.getVisualOrderText()), 0.5F, 0x8024604A);
        });
        block.keep = true;
        flow.add(block);
    }

    private static void warning(Flow flow, String text) {
        List<FormattedCharSequence> lines = split(Component.literal(text), WIDTH - 14);
        float height = lines.size() * line() + 5;
        flow.gap(3);
        flow.add(block(height + 2, (g, x, y, over) -> {
            Draw.rect(g, x, y, WIDTH, height, 0x1C96342A);
            Draw.rect(g, x, y, 2, height, RED);
            Draw.caption(g, "!", x + 5, y + 3, RED);
            for (int i = 0; i < lines.size(); i++) Draw.caption(g, lines.get(i), x + 10, y + 3 + i * line(), RED);
        }));
    }

    private static void row(Flow flow, String text) {
        String[] cells = text.split("\\|", 2);
        List<FormattedCharSequence> left = split(Component.literal(cells[0].strip()), 55), right = split(Component.literal(cells.length > 1 ? cells[1].strip() : ""), WIDTH - 62);
        float height = Math.max(left.size(), right.size()) * line() + 2;
        flow.add(block(height, (g, x, y, over) -> {
            Draw.rect(g, x, y - 1, WIDTH, height - 0.5F, 0x189A7A3C);
            for (int i = 0; i < left.size(); i++) Draw.caption(g, left.get(i), x + 3, y + 0.5F + i * line(), RED);
            for (int i = 0; i < right.size(); i++) Draw.caption(g, right.get(i), x + 60, y + 0.5F + i * line(), INK);
        }));
    }

    /** @param letters what the letters in it stand for */
    private static void figure(Flow flow, String name, List<String> letters) {
        ResourceLocation texture = Draw.texture("manual/" + name);
        int height = height(texture), width = 168;
        flow.gap(2);
        flow.drawing(block(height + 4, (g, x, y, over) -> g.blit(texture, Math.round(x) + 2, Math.round(y), 0, 0, width, height, width, height)), letters.stream().map(ManualPages::legend).toList());
    }

    /** One letter of a drawing on its red square, and what it stands for. */
    private static Block legend(String text) {
        List<FormattedCharSequence> lines = split(Component.literal(text.substring(1).strip()), WIDTH - 12);
        String letter = text.substring(0, 1);
        float square = Math.max(7, Draw.captionHeight() + 1);
        return block(Math.max(square + 1, lines.size() * line() + 2), (g, x, y, over) -> {
            Draw.rect(g, x + 1, y - 0.5F, 7, square, RED);
            Draw.caption(g, letter, x + 4.75F - Draw.captionWidth(letter) / 2, y - 0.5F + (square - Draw.captionHeight()) / 2 + 0.25F, 0xFFF6EFDA);
            for (int i = 0; i < lines.size(); i++) Draw.caption(g, lines.get(i), x + 12, y + 0.5F + i * line(), INK);
        });
    }

    /** How tall a picture is, from the head of its file. */
    private static int height(ResourceLocation texture) {
        try (DataInputStream in = new DataInputStream(Minecraft.getInstance().getResourceManager().open(texture))) {
            in.skipBytes(20);
            return in.readInt();
        } catch (IOException missing) {
            return 0;
        }
    }

    private void reference(Flow flow, String text) {
        Target target = Target.of(text);
        if (target == null) return;
        Component name = Component.translatable("manual.catastrophic.see", target.name());
        Block block = block(line() + 1, (g, x, y, over) -> {
            int color = over ? RED : GREEN;
            Draw.caption(g, name, x + 5, y, color);
            Draw.rect(g, x, y + 1, 1, 1, color);
            Draw.rect(g, x + 1, y + 2, 1, 1, color);
            Draw.rect(g, x, y + 3, 1, 1, color);
            leader(g, x + 7 + Draw.captionWidth(name.getVisualOrderText()), y, Component.translatable("manual.catastrophic.page", number(target)).getString(), color);
        });
        block.target = target;
        flow.add(block);
    }

    /** Dots from here to a page number at the edge. */
    private static void leader(GuiGraphics g, float from, float y, String number, int color) {
        float to = edge - Draw.captionWidth(number);
        for (float at = to - 3; at > from; at -= 3) Draw.rect(g, at, y + Draw.captionHeight() - 1, 0.5F, 0.5F, PALE);
        Draw.caption(g, number, to, y, color);
    }

    /** The right edge of the page that is being drawn. */
    private static float edge;

    static void draw(GuiGraphics g, Page page, float x, float top, float mx, float my) {
        edge = x + WIDTH;
        for (Placed each : page.blocks) each.block.draw(g, x, top + each.y, hits(each, x, top, mx, my));
    }

    @Nullable
    static Target at(Page page, float x, float top, float mx, float my) {
        for (Placed each : page.blocks) if (hits(each, x, top, mx, my)) return each.block.target;
        return null;
    }

    private static boolean hits(Placed each, float x, float top, float mx, float my) {
        return each.block.target != null && mx >= x - 2 && mx < x + WIDTH + 2 && my >= top + each.y - 1 && my < top + each.y + each.block.height - 1;
    }

    private void body(Flow flow, String key) {
        boolean begun = false;
        char before = 0;
        String[] all = Component.translatable(key).getString().split("\n");
        for (int i = 0; i < all.length; i++) {
            String raw = all[i];
            if (raw.isBlank()) continue;
            char mark = raw.charAt(0);
            boolean step = raw.matches("\\d\\. .*");
            char kind = step ? '1' : "#-!|@>".indexOf(mark) >= 0 ? mark : 'p';
            if (before != 0 && before != '#' && kind != '#' && kind != before) flow.gap(kind == '>' ? 5 : 2);
            else if (kind == 'p' && before == 'p') flow.gap(1.5F);
            String text = (kind == 'p' || kind == '1' ? raw : raw.substring(1)).strip();
            switch (kind) {
                case '#' -> heading(flow, Component.literal(text));
                case '-' -> text(flow, Component.literal(text), 7, INK, (g, x, y, over) -> Draw.rect(g, x + 2, y + Draw.captionHeight() / 2 - 1, 1.5F, 1.5F, RED));
                case '1' -> text(flow, Component.literal(raw.substring(3)), 9, INK, (g, x, y, over) -> Draw.caption(g, raw.substring(0, 2), x + 1, y, RED));
                case '!' -> warning(flow, text);
                case '|' -> row(flow, text);
                case '@' -> {
                    List<String> letters = new ArrayList<>();
                    while (i + 1 < all.length && all[i + 1].startsWith("~")) letters.add(all[++i].substring(1));
                    figure(flow, text, letters);
                }
                case '>' -> reference(flow, text);
                default -> {
                    if (!begun && Character.isLetter(mark) && !CAPITALS.matcher(raw).find() && split(Component.literal(raw), WIDTH - 12).size() > 2) initial(flow, raw);
                    else text(flow, styled(raw), 0, INK, null);
                    begun = true;
                }
            }
            before = kind;
        }
    }

    // --- Chapters ---

    private List<Page> chapter(Target target) {
        Flow flow = new Flow();
        head(flow, target.name(), Component.translatable("manual.catastrophic.chapter", target.chapter + 1), INK);
        String key = "manual.catastrophic." + target.part.prefix() + "." + target.part.chapter(target.chapter) + ".text";
        Item item = target.part == Part.EQUIPMENT || target.part == Part.MEDICINES ? target.item() : null;
        Treatment medicine = target.part == Part.MEDICINES ? MedicalManualItem.MEDICINES.get(target.chapter) : null;
        if (item != null) portrait(flow, item, medicine);
        body(flow, key);
        if (medicine != null && medicine != Treatment.TOURNIQUET) blood(flow, medicine);
        if (target.part == Part.PROCEDURES && MedicalManualItem.PROCEDURES.get(target.chapter) != Minigame.INJECT) needed(flow, tools(MedicalManualItem.PROCEDURES.get(target.chapter)));
        if (item != null) recipe(flow, item);
        return flow.done();
    }

    private static void head(Flow flow, Component name, Component above, int color) {
        flow.add(block(24, (g, x, y, over) -> {
            Draw.captionCentered(g, above.getVisualOrderText(), x + WIDTH / 2F, y, PALE);
            var font = Minecraft.getInstance().font;
            float w = font.width(name), scale = Math.min(1, (WIDTH - 4) / w);
            g.pose().pushPose();
            g.pose().translate(x + (WIDTH - w * scale) / 2, y + 7, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, name, 0, 0, color, false);
            g.pose().popPose();
            // Two rules and a diamond.
            Draw.rect(g, x + 20, y + 19, WIDTH - 40, 0.5F, PALE);
            for (int i = -2; i <= 2; i++) Draw.rect(g, x + WIDTH / 2F + i - 0.5F, y + 17.25F + Math.abs(i), 1, 5 - 2 * Math.abs(i) - 1, RED);
        }));
    }

    private static List<Treatment> tools(Minigame game) {
        return java.util.Arrays.stream(Treatment.ALL).filter(each -> each.minigame == game && !each.byHand() && !each.opiate()).toList();
    }

    /** The thing itself, and beside it what one has to know at a glance. */
    private static void portrait(Flow flow, Item item, @Nullable Treatment medicine) {
        ResourceLocation texture = Draw.texture("manual/item/" + BuiltInRegistries.ITEM.getKey(item).getPath());
        List<Component> facts = new ArrayList<>(List.of(Component.translatable(item.getDescriptionId() + ".desc")));
        List<Component> green = new ArrayList<>();
        if (medicine != null) {
            Dosage dosage = Dosage.of(medicine);
            if (dosage != null) green.add(dosage.text());
            Component route = Component.translatable("manual.catastrophic.route." + (medicine.measured() ? medicine == Treatment.LIDOCAINE ? "skin" : "vein" : medicine.minigame == Minigame.TRANSFUSE ? "drip"
                    : dosage == null || dosage.unit().equals("patch") ? "skin" : dosage.unit().equals("breath") ? "breath" : "mouth"));
            Drug drug = drug(medicine);
            facts.add(drug != null && drug.antibiotic() ? Component.translatable("manual.catastrophic.antibiotic").append(", ").append(route) : route);
            if (drug != null) facts.add(Component.translatable("manual.catastrophic.half", minutes(drug.halfLife() / 60)));
        }
        float height = 6;
        for (List<Component> each : List.of(facts, green)) for (Component fact : each) height += split(fact, WIDTH - 60).size() * (Draw.captionHeight() + 1.5F) + 2;
        flow.add(block(Math.max(56, height), (g, x, y, over) -> {
            g.blit(texture, Math.round(x), Math.round(y), 0, 0, 52, 52, 52, 52);
            float at = y + 4;
            for (Component fact : facts) at = Draw.captionBlock(g, fact, x + 60, at, WIDTH - 60, INK) + 2;
            for (Component fact : green) at = Draw.captionBlock(g, fact, x + 60, at, WIDTH - 60, GREEN) + 2;
        }));
    }

    private static String minutes(float value) {
        return value >= 3 || value == (int) value ? Integer.toString(Math.round(value)) : String.format(Locale.ROOT, "%.1f", value);
    }

    /** What a medicine leaves in the blood, found out by giving it to somebody healthy. */
    private static HealthState given(Treatment medicine, int times) {
        HealthState s = new HealthState();
        Dosage dosage = Dosage.of(medicine);
        for (int i = 0; i < times; i++) medicine.apply(s, BodyPart.THORAX, 1, dosage == null ? 1 : medicine.measured() ? dosage.most() : 1, RandomSource.create(3));
        return s;
    }

    private static final Physiology.Surroundings REST = new Physiology.Surroundings(true, 0, 1, false, 0);

    @Nullable
    private static Drug drug(Treatment medicine) {
        if (medicine == Treatment.LIDOCAINE_PATCH || Dosage.of(medicine) == null) return null;
        HealthState s = given(medicine, 1);
        for (int i = 0; i < 4; i++) Physiology.step(s, REST, null);
        return s.taken().stream().map(HealthState.Taken::drug).filter(each -> each != Drug.PSYCHEDELIC).findFirst().orElse(null);
    }

    private static void blood(Flow flow, Treatment medicine) {
        Drug drug = drug(medicine);
        if (drug == null) return;
        if (drug.antibiotic()) spectrum(flow, drug);
        float minutes = Math.max(2, Dosage.of(medicine).minutes() * 1.4F);
        heading(flow, Component.translatable("manual.catastrophic.blood"));
        int w = 150, h = 48;
        float[][] curves = new float[2][];
        Block chart = block(h + 8, (g, x, y, over) -> {
            if (curves[0] == null) for (int k = 0; k < 2; k++) curves[k] = curve(medicine, drug, k == 0 ? 1 : 3, minutes, w);
            float most = drug.limit * 1.25F;
            for (float level : curves[1]) most = Math.max(most, level * 1.05F);
            float limit = y + h - h * drug.limit / most, left = x + 12;
            Draw.Pixels p = Draw.pixels(g);
            p.add(left, y, w, limit - y, 0x2096342A);
            for (int i = 0; i < w; i += 5) p.add(left + i, limit, 3, 0.5F, RED);
            for (int k = 1; k >= 0; k--) {
                float last = y + h;
                for (int i = 0; i < w; i++) {
                    float at = y + h - h * curves[k][i] / most;
                    p.add(left + i, Math.min(at, last), 1, Math.max(1, Math.abs(at - last)), k == 0 ? GREEN : 0xFFB0503F);
                    if (k == 0 && i % 3 == 0) for (float down = at + 2; down < y + h; down += 3) p.add(left + i, down, 0.5F, 0.5F, 0x9024604A);
                    last = at;
                }
            }
            p.add(left - 1, y - 2, 1, h + 3, INK);
            p.add(left - 1, y + h, w + 4, 1, INK);
            for (float minute = 1; minute < minutes; minute++) p.add(left + w * minute / minutes, y + h + 1, 0.5F, minute % 5 == 0 ? 3 : 1.5F, INK);
            p.end();
        });
        chart.keep = true;
        flow.add(chart);
        text(flow, Component.translatable("manual.catastrophic.blood.about", drug == Drug.EPINEPHRINE ? drug.label() : medicine.label(), minutes(minutes)), 0, PALE, null);
    }

    private static float[] curve(Treatment medicine, Drug drug, int times, float minutes, int points) {
        HealthState s = given(medicine, times);
        float[] curve = new float[points];
        int steps = Math.round(minutes * 60 / Physiology.STEP), done = 0;
        for (int i = 0; i < points; i++) {
            for (; done < steps * i / points; done++) Physiology.step(s, REST, null);
            curve[i] = s.drug(drug);
        }
        return curve;
    }

    private static void spectrum(Flow flow, Drug drug) {
        heading(flow, Component.translatable("manual.catastrophic.spectrum"));
        for (Strain strain : Strain.ALL) {
            float share = drug.against(strain);
            Block block = block(line() + 1, (g, x, y, over) -> {
                Draw.caption(g, strain.label(), x + 3, y, share > 0 ? INK : PALE);
                Draw.rect(g, x + 92, y + 0.5F, 78, 3, 0x28806A44);
                Draw.rect(g, x + 92, y + 0.5F, 78 * share, 3, share >= 0.6F ? GREEN : share > 0 ? 0xFFB08A3C : 0);
            });
            block.keep = strain != Strain.ALL[Strain.ALL.length - 1];
            flow.add(block);
        }
        flow.gap(2);
    }

    private void needed(Flow flow, List<Treatment> tools) {
        if (tools.isEmpty()) return;
        heading(flow, Component.translatable("manual.catastrophic.needed"));
        for (Treatment tool : tools) {
            String name = tool.name().toLowerCase(Locale.ROOT);
            Target target = Target.of((MedicalManualItem.MEDICINES.contains(tool) ? "medicine." : "equipment.") + name);
            if (target != null) entry(flow, target);
        }
    }

    /** A line with a picture, a name and a page. Of what is sealed only the price can be read. */
    private void entry(Flow flow, Target target) {
        ItemStack icon = target.icon();
        Component name = target.name();
        boolean shut = shut(target);
        Block block = block(11, (g, x, y, over) -> {
            float at = x + 2, middle = y + (10 - Draw.captionHeight()) / 2;
            if (over) Draw.rect(g, x - 2, y - 0.5F, WIDTH + 4, 10.5F, 0x2024604A);
            if (icon.isEmpty()) {
                String number = (target.chapter + 1) + ".";
                Draw.captionRight(g, number, at + 9, middle, RED);
            } else if (!shut) {
                g.pose().pushPose();
                g.pose().translate(at, y, 0);
                g.pose().scale(0.625F, 0.625F, 1);
                g.renderItem(icon, 0, 0);
                g.pose().popPose();
            }
            at += 14;
            if (shut) {
                for (int i = 0; i < 6; i++) Draw.rect(g, at + i * 8, middle + 1, 4 + (target.chapter * 5 + i * 3) % 4, 2, FAINT);
                leader(g, at + 50, middle, Component.translatable("manual.catastrophic.needs", target.part.cost(target.chapter)).getString(), PALE);
            } else {
                Draw.caption(g, name, at, middle, over ? GREEN : INK);
                leader(g, at + 2 + Draw.captionWidth(name.getVisualOrderText()), middle, Integer.toString(number(target)), over ? GREEN : INK);
            }
        });
        block.target = target;
        flow.add(block);
    }

    private static void recipe(Flow flow, Item item) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        Recipe<?> recipe = level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream().filter(each -> each.getResultItem(level.registryAccess()).is(item)).findFirst().orElse(null);
        if (recipe == null) return;
        heading(flow, Component.translatable("manual.catastrophic.made"));
        List<Ingredient> ingredients = recipe.getIngredients();
        int across = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        ItemStack result = recipe.getResultItem(level.registryAccess());
        Set<String> names = new LinkedHashSet<>();
        for (Ingredient each : ingredients) if (each.getItems().length > 0) names.add(each.getItems()[0].getHoverName().getString());
        Component list = Component.literal(String.join("\n", names));
        float height = Math.max(44, names.size() * (Draw.captionHeight() + 1.5F) + 4);
        flow.add(block(height, (g, x, y, over) -> {
            Draw.Pixels p = Draw.pixels(g);
            for (int i = 0; i < 9; i++) {
                float cx = x + 2 + i % 3 * 14, cy = y + i / 3 * 14;
                p.add(cx, cy, 13, 13, 0xA08D7B5B);
                p.add(cx + 0.5F, cy + 0.5F, 12, 12, 0xFFE9DDBE);
            }
            p.add(x + 48, y + 20, 7, 1, INK);
            for (int i = 0; i < 3; i++) p.add(x + 53 + i, y + 18 + i, 1, 5 - 2 * i, INK);
            p.end();
            for (int i = 0; i < ingredients.size(); i++) {
                ItemStack[] choices = ingredients.get(i).getItems();
                if (choices.length > 0) small(g, choices[(int) (Util.getMillis() / 1200 % choices.length)], x + 3 + i % across * 14, y + 1 + i / across * 14, 11 / 16F);
            }
            small(g, result, x + 60, y + 12, 1);
            if (result.getCount() > 1) Draw.caption(g, "x" + result.getCount(), x + 77, y + 22, INK);
            Draw.captionBlock(g, list, x + 92, y + 1, WIDTH - 92, INK);
        }));
    }

    private static void small(GuiGraphics g, ItemStack stack, float x, float y, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    private List<Page> contents(Part part) {
        Flow flow = new Flow();
        head(flow, Component.translatable(part.key()), Component.translatable("manual.catastrophic.contents"), GREEN);
        for (int i = 0; i < part.chapters(); i++) entry(flow, new Target(part, i));
        return flow.pages;
    }

    private List<Page> sealedPages(Target target) {
        Flow left = new Flow(), right = new Flow();
        head(left, Component.translatable("manual.catastrophic.sealed"), Component.translatable("manual.catastrophic.chapter", target.chapter + 1), PALE);
        for (String line : Component.translatable("manual.catastrophic.sealed.about", experience, target.part.cost(target.chapter)).getString().split("\n")) {
            if (line.isBlank()) left.gap(4);
            else text(left, Component.literal(line), 0, PALE, null);
        }
        right.gap(1);
        right.add(block(36, (g, x, y, over) -> {}));
        figure(right, "seal", List.of());
        return new ArrayList<>(List.of(left.pages.get(0), right.pages.get(0)));
    }

    private Spread title() {
        Flow left = new Flow(), right = new Flow();
        String owner = Minecraft.getInstance().getUser().getName();
        left.add(block(HEIGHT, (g, x, y, over) -> {
            Draw.Pixels p = Draw.pixels(g);
            float bx = x + 22, by = y + 44, w = WIDTH - 44, h = 84; // A label, glued in.
            p.add(bx + 1, by + 1, w, h, 0x30000000);
            p.add(bx, by, w, h, 0xFFF8F1DC);
            for (int i = 0; i < 2; i++) {
                float in = 2 + i * 2;
                p.add(bx + in, by + in, w - 2 * in, 0.5F, GREEN);
                p.add(bx + in, by + h - in, w - 2 * in, 0.5F, GREEN);
                p.add(bx + in, by + in, 0.5F, h - 2 * in, GREEN);
                p.add(bx + w - in, by + in, 0.5F, h - 2 * in, GREEN);
            }
            p.add(bx + 18, by + 32, w - 36, 0.5F, PALE);
            p.end();
            float cx = x + WIDTH / 2F;
            Draw.captionCentered(g, Component.translatable("manual.catastrophic.owner").getVisualOrderText(), cx, by + 11, PALE);
            Draw.text(g, owner, cx - Minecraft.getInstance().font.width(owner) / 2F, by + 22, INK);
            Draw.captionCentered(g, Component.translatable("manual.catastrophic.owner.experience", experience).getVisualOrderText(), cx, by + 38, INK);
            Draw.captionCentered(g, Component.translatable("manual.catastrophic.owner.open", open, sealed).getVisualOrderText(), cx, by + 45, INK);
            float at = by + 58;
            for (FormattedCharSequence line : split(Component.translatable("manual.catastrophic.owner.note"), w - 20)) {
                Draw.captionCentered(g, line, cx, at, PALE);
                at += line();
            }
        }));
        ResourceLocation heart = Draw.texture("manual/frontispiece");
        right.add(block(HEIGHT, (g, x, y, over) -> {
            float cx = x + WIDTH / 2F;
            var font = Minecraft.getInstance().font;
            Component name = Component.translatable("manual.catastrophic.title");
            float scale = Math.min(1.5F, (WIDTH - 8F) / font.width(name));
            g.pose().pushPose();
            g.pose().translate(cx - font.width(name) * scale / 2, y + 8, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, name, 0, 0, GREEN, false);
            g.pose().popPose();
            float at = y + 26;
            for (FormattedCharSequence line : split(Component.translatable("manual.catastrophic.title.sub"), WIDTH - 30)) {
                Draw.captionCentered(g, line, cx, at, INK);
                at += line();
            }
            g.blit(heart, Math.round(x) + 2, Math.round(y) + 44, 0, 0, 168, 112, 168, 112);
            Draw.captionCentered(g, Component.translatable("manual.catastrophic.title.foot").getVisualOrderText(), cx, y + HEIGHT - 8, PALE);
        }));
        return new Spread(left.pages.get(0), right.pages.get(0), Target.TITLE);
    }
}
