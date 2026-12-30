"""Writes every generated asset of the mod: textures, models, recipes, tags, damage types, particles, sounds.
Body models are edited in Blockbench: tools/models/*.bbmodel.

Run from the project folder: python tools/gen_assets.py   (needs Pillow, numpy, and ffmpeg on the PATH)
Text lives in lang/en_us.json, which is written by hand.
"""
import json
import math
import re
from pathlib import Path

from PIL import Image

import body_art
import item_art
import manual_art
import model_art
import plant_art
import prop_art
import sound_art
import ui_art

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources"
ASSETS = ROOT / "assets/catastrophic"
DATA = ROOT / "data"


def save_json(path, content):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(content, indent=2) + "\n", encoding="utf8", newline="\n")


# --- Condition icons: 9x9 each, white, tinted by the game. Same order as Condition.java. ---
ICONS = """
bleeding
....#....
....#....
...###...
...###...
..#####..
.#######.
.#######.
.#######.
..#####..
internal_bleeding
.#######.
#.......#
#...#...#
#...#...#
#..###..#
#.#####.#
#..###..#
#.......#
.#######.
blood_loss
....#....
...#.#...
...#.#...
..#...#..
.#.....#.
.#.....#.
.#######.
.#######.
..#####..
hypotension
...###...
...###...
...###...
...###...
...###...
#########
.#######.
...###...
....#....
arrhythmia
.........
.#...#...
.#..##...
#.#.#.#.#
#.#.#.#.#
..##..#.#
...#...#.
.......#.
.........
cardiac_arrest
.##...##.
####.####
####.####
#########
.........
.#######.
..#####..
...###...
....#....
thick_blood
.##...##.
.##...##.
.........
...###...
...###...
...###...
.........
.##...##.
.##...##.
thin_blood
.#.....#.
....#....
.........
..#...#..
.........
.#..#..#.
.........
...#..#..
.#......#
hypoventilation
...#.#...
...#.#...
.##...##.
###...###
#.#...#.#
#.#...#.#
#.#...#.#
###...###
.#.....#.
hypoxia
.###.....
#...#....
#...#....
#...#.##.
#...#...#
.###...#.
......#..
.....###.
.........
hemothorax
...#.#...
...#.#...
.##...##.
#.#...#.#
#.#...#.#
###...###
###...###
###...###
.##...##.
pain
#...#...#
.#..#..#.
..#...#..
....#....
##.###.##
....#....
..#...#..
.#..#..#.
#...#...#
fracture
.#.......
###......
.###.....
...##....
....#.#..
.....##..
......###
.......##
.......#.
dislocation
..###....
.#...#...
.#...#...
..###....
.........
....###..
...#####.
...#####.
....###..
shrapnel
......##.
.....###.
.#..###..
##.###...
.####....
..##..##.
.#...###.
....###..
.....#...
infection
....#....
.#.###.#.
..#####..
.##.#.##.
#########
.##.#.##.
..#####..
.#.###.#.
....#....
sepsis
..#####..
.#######.
.#..#..#.
.#..#..#.
.#######.
..##.##..
..#####..
..#.#.#..
.........
ischemia
.##...##.
.##...##.
#########
#########
.........
#########
#########
.##...##.
.##...##.
drugged
......##.
.....###.
....###.#
...#.##..
..#...#..
.#...#...
.#..#....
#.##.....
#........
withdrawal
..#####..
.#.....#.
#.##.##.#
#.......#
#..###..#
#.#...#.#
#.......#
.#.....#.
..#####..
adrenaline
.....##..
....##...
...##....
..#####..
.....##..
....##...
...##....
..##.....
..#......
shock
...###...
..#...#..
.#..#..#.
#..##...#
#.#####.#
#...##..#
.#..#..#.
..#...#..
...###...
pneumothorax
...#.#...
...#.#...
.##...##.
#.#...###
#.#...###
#.#...###
#.#...###
###...###
.#.....#.
organ_damage
.###.....
#####.##.
########.
########.
.##.###..
..#.##.#.
...##.##.
....#.#..
.....#...
toxicity
...###...
....#....
...#.#...
...#.#...
..#...#..
.#.###.#.
.#######.
#########
.#######.
burns
....#....
...##....
...###.#.
.#.####..
.#######.
.###.###.
.##...##.
.##...##.
..#####..
necrosis
.##.##...
.######..
..##.##..
..#####..
...###...
..##.##..
.###.###.
.##...##.
.........
limb_loss
.###.....
.###.....
.###.....
.#.#.....
.........
.#.#..#.#
.......#.
......#.#
.........
hypothermia
....#....
.#..#..#.
..#.#.#..
...###...
#########
...###...
..#.#.#..
.#..#..#.
....#....
fever
...##....
..#..#...
..#..#.##
..#.##...
..#.##.##
..#.##...
.#.###...
.#####...
..###....
paralysis
..#####..
...###...
.........
..#####..
...###...
......#.#
..###..#.
...#..#.#
.........
concussion
..####...
.######..
######.#.
#####....
.####.#..
..###..#.
...##....
...###...
.........
cranial_pressure
#.......#
.#.###.#.
..#####..
.#######.
.#######.
..#####..
.#.###.#.
#..###..#
.........
amnesia
..#####..
.##...##.
.......#.
......##.
....##...
....#....
.........
....#....
....#....
aphasia
.#######.
#.......#
#.#.#.#.#
#.......#
.#######.
..##.....
.##......
.#.......
.........
seizure
.#.......
#.#...#..
#.#..#.#.
...#.#.#.
...#.#..#
....#....
.........
#.#.#.#.#
.........
cte
.###.###.
#..#.#..#
#.#...#.#
#..#.#..#
.#..#..#.
#..#.#..#
#.#...#.#
.##.#.##.
.........
brain_damage
.###.###.
####.####
###..####
####..###
####.####
.##.####.
.###..##.
..##.##..
.........
torn_artery
#..#.....
.#.#..#..
..###....
#######..
######..#
#######..
..###....
.#.#..#..
#..#.....
nerve_damage
#.....#..
.#...#...
..#.#....
..###...#
..###.##.
..#.#....
....#....
......#..
......#..
frostbite
....#....
.#..#..#.
..#.#.#..
...###...
#########
...###...
..#.#.#..
.#..#..#.
....#....
compartment
#.#####.#
.#.....#.
#..###..#
#.#####.#
#.#####.#
#.#####.#
#..###..#
.#.....#.
#.#####.#
dirty_wound
.........
#..###..#
.##...##.
.#.#...#.
#....#..#
.#.#....#
.##..##..
#..##..#.
.........
delirium
..#####..
.#.....#.
#..###..#
#.#...#.#
#.#.#.#.#
#.#.##..#
#..#...#.
.#..###..
..#......
axonal_injury
#...#...#
.#..#..#.
..#...#..
....#....
##.###.##
....#....
..#...#..
.#..#..#.
#...#...#
skull_leak
..#####..
.#######.
#..###..#
#..###..#
####.####
.###.###.
....#....
...###...
....#....
blindness
#........
.#.###...
..#...#..
.#.#.#.#.
#..##...#
.#...#.#.
..#...#..
...###.#.
........#
deafness
..####..#
.#....##.
#..##.##.
#.#..#..#
#..#.#..#
.#.##..#.
..##..#..
.##..#...
#..##....
airway_burn
..#...#..
..#...#..
..#.#.#..
..#.##.#.
.#.####.#
.#.####.#
.#..##..#
..#....#.
...####..
exhaustion
#####....
...#.....
..#..###.
.#.....#.
#####.#..
.....###.
.##......
..#......
.##......
stress
..#####..
.#.....#.
#.##.##.#
#.......#
#.#...#.#
#...#...#
#..#.#..#
.#.....#.
..#####..
overdose
..#####..
.#######.
#..###..#
#..###..#
####.####
.#######.
..#.#.#..
..#####..
.........
water_in_lungs
....#....
...###...
..#####..
.#######.
.#######.
.........
##..##..#
..##..##.
.........
lung_edema
....#....
.##.#.##.
####.####
#..#.#..#
#..#.#..#
####.####
####.####
.........
.#..#..#.
pneumonia
....#....
.##.#.##.
###.#.###
#.#...###
###...#.#
##.....##
#.##.##.#
####.####
##.....##
sleep_deprivation
..#####..
.#.....#.
#...#...#
#..###..#
#...#...#
.#.....#.
..#####..
#.......#
.##...##.
hyperventilation
.##...##.
#..#.#..#
...#....#
###...##.
.........
.##..###.
#....#...
#..#.#..#
.##...##.
soaked
....#....
...###...
..#####..
.#######.
.#.#####.
.##.####.
..#####..
.........
#.##.##.#
dehydration
....#....
...#.#...
...#.#...
..#...#..
.#.....#.
.#..#..#.
.#.#.#.#.
..#...#..
...###...
hypertension
....#....
...###...
..#.#.#..
....#....
.##.#.##.
#########
#########
.#######.
...###...
illness
#...#...#
.#..#..#.
..#####..
..#.#.#..
###...###
..#.#.#..
..#####..
.#..#..#.
#...#...#
panic
#.......#
.##...##.
.........
.##...##.
.##...##.
.........
...###...
..#...#..
...###...
tolerance
.........
.......##
.......##
....##.##
....##.##
.##.##.##
.##.##.##
.........
#########
"""


def draw_conditions():
    rows = [line for line in ICONS.strip().splitlines()]
    assert len(rows) % 10 == 0, "every icon is a name and 9 rows"
    count = len(rows) // 10
    image = Image.new("RGBA", (count * 9, 9))
    for i in range(count):
        for y, row in enumerate(rows[i * 10 + 1:i * 10 + 10]):
            assert len(row) == 9, (rows[i * 10], y)
            for x, cell in enumerate(row):
                if cell == "#":
                    image.putpixel((i * 9 + x, y), (255, 255, 255, 255))
    order = [rows[i * 10] for i in range(count)]
    (ASSETS / "textures/gui").mkdir(parents=True, exist_ok=True)
    image.save(ASSETS / "textures/gui/conditions.png")
    return order


def draw_vignette():
    size = 128
    image = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            distance = math.hypot(x - 63.5, y - 63.5) / 90
            alpha = max(0.0, min(1.0, (distance - 0.35) / 0.6)) ** 1.6
            image.putpixel((x, y), (255, 255, 255, int(alpha * 255)))
    image.save(ASSETS / "textures/gui/vignette.png")


# --- Recipes ---
WORD = {  # One word for each ingredient, "#" for tags. Everything else is an item of this mod.
    "wool": "#minecraft:wool", "iron": "#forge:ingots/iron", "nugget": "#forge:nuggets/iron", "gold": "#forge:ingots/gold",
    "gold_nugget": "#forge:nuggets/gold", "copper": "#forge:ingots/copper", "diamond": "#forge:gems/diamond", "amethyst": "#forge:gems/amethyst",
    "bottle": "minecraft:glass_bottle", "pane": "minecraft:glass_pane", "glowstone": "minecraft:glowstone_dust", "water": "minecraft:water_bucket",
    "coal": "minecraft:charcoal", "slime": "minecraft:slime_ball", "daisy": "minecraft:oxeye_daisy", "tulip": "minecraft:pink_tulip",
    "lily": "minecraft:lily_of_the_valley", "cocoa": "minecraft:cocoa_beans", "clay": "minecraft:clay_ball", "berries": "minecraft:sweet_berries",
    "iron_block": "minecraft:iron_block", "lavender": "minecraft:lilac", "wormwood": "minecraft:dead_bush",
}
WORD.update({name: "minecraft:" + name for name in (
    "stick string leather sugar honeycomb paper snowball poppy blaze_powder spider_eye fermented_spider_eye bone_meal kelp dried_kelp "
    "brown_mushroom rotten_flesh beef beetroot beetroot_soup azure_bluet dandelion wither_rose nautilus_shell mycelium crimson_fungus "
    "warped_fungus green_dye blue_dye redstone redstone_block ghast_tear ender_pearl egg milk_bucket blue_orchid lily_pad blaze_rod cactus allium sculk warped_wart_block golden_apple vine fern spore_blossom "
    "phantom_membrane nether_wart sunflower rose_bush orange_tulip cornflower glow_lichen mangrove_roots azalea gunpowder prismarine_crystals "
    "scute rabbit_foot lapis_lazuli big_dripleaf hanging_roots torchflower honey_bottle amethyst_shard sugar_cane glow_berries cobweb copper_ingot moss_carpet acacia_leaves magma_cream bowl "
    "pink_tulip pumpkin_seeds jungle_log red_mushroom wheat echo_shard piston").split()})
# What nobody can make, only find: in a chest, or in the wild.
FOUND = {"medical_manual", "chacruna_leaves", "caapi_vine"}
# item: (count, pattern, what the letters are, in the order they first appear). No two share a pattern or a set of ingredients.
RECIPES = {
    "ripped_dressing": (2, ["W ", " W"], "wool"),
    "sterile_dressing": (2, ["G ", " A", "G "], "gauze antiseptic"),
    "splint": (2, ["SRS", "S S", "SRS"], "stick ripped_dressing"),
    "tourniquet": (2, ["LLL", "T T", " S "], "leather string stick"),
    "bruise_kit": (2, ["RRR", "BSB"], "ripped_dressing snowball slime"),
    "antiseptic": (2, [" C ", "HEH", " B "], "coal honeycomb ethanol bottle"),
    "suture": (1, ["NN ", "A N", "TT "], "needle antiseptic string"),
    "opium": (1, ["PPP", " V "], "poppy empty_vial"),
    "epinephrine": (1, ["Z Z", "SVS"], "blaze_powder sugar empty_vial"),
    "naloxone": (1, ["D D", " P ", " V "], "glowstone poppy empty_vial"),
    "streptokinase": (1, ["E ", "FV"], "spider_eye fermented_spider_eye empty_vial"),
    "procoagulant": (1, ["MSM", "SVS"], "bone_meal slime empty_vial"),
    "mannitol": (1, ["KSK", "KVK"], "kelp sugar empty_vial"),
    "amoxicillin": (1, ["M R", " S ", " B "], "mold_culture reagent tablet_binder pill_bottle"),
    "burn_gel": (2, ["K K", "CSC", "KBK"], "kelp snowball slime bottle"),
    "emergency_blanket": (1, ["GPG", "PPP", "GPG"], "gold_nugget paper"),
    "charcoal": (1, ["C ", "CB"], "coal pill_bottle"),
    "surgical_kit": (1, ["LFL", "USD", "LLL"], "leather forceps suture surgical_steel sterile_dressing"),
    "ibuprofen": (1, ["WS", "MW", " B"], "berries tablet_binder bone_meal pill_bottle"),
    "blood_bag": (1, ["LTL", "LMR", "LB "], "leather rubber_tubing beef beetroot bottle"),
    "morphine": (1, ["ORO", " R ", " V "], "opium reagent empty_vial"),
    "ketamine": (1, ["A A", " A ", "SVS"], "azure_bluet sugar empty_vial"),
    "lidocaine": (1, ["C ", " I", "CV"], "cocoa snowball empty_vial"),
    "diazepam": (1, ["D D", "HDH", " V "], "dandelion honeycomb empty_vial"),
    "haloperidol": (1, [" W ", "MMM", " V "], "wither_rose bone_meal empty_vial"),
    "atropine": (1, ["L  ", "SL ", "  V"], "lily sugar empty_vial"),
    "amiodarone": (1, ["K  ", "SKV"], "kelp nautilus_shell empty_vial"),
    "ceftriaxone": (1, ["DDD", " A ", " V "], "glowstone amoxicillin empty_vial"),
    "vancomycin": (1, ["M D", "CDC", "  V"], "mycelium glowstone crimson_fungus empty_vial"),
    "doxycycline": (1, ["GTM", "TBT"], "green_dye tablet_binder mold_culture pill_bottle"),
    "ciprofloxacin": (1, ["FDF", "S S", "FBF"], "warped_fungus blue_dye tablet_binder pill_bottle"),
    "paracetamol": (1, ["OMO", "SPS"], "daisy bone_meal tablet_binder blister_pack"),
    "antihistamine": (1, ["T S", "HHH", " P "], "tulip tablet_binder honeycomb blister_pack"),
    "caffeine": (1, ["CS", "PC"], "cocoa tablet_binder blister_pack"),
    "hemostatic_powder": (2, ["YYY", "M M", "GPG"], "clay bone_meal gauze paper"),
    "ice_pack": (2, ["BBB", "BSB", "PPP"], "snowball slime paper"),
    "eye_wash": (2, ["KMK", "B B"], "kelp bone_meal bottle"),
    "saline": (1, ["LTL", "KWK", "LLL"], "leather rubber_tubing kelp water"),
    "culture_kit": (1, ["S  ", "GUG", "GGG"], "stick pane beetroot_soup"),
    "heart_lung_machine": (1, ["DMD", "TPT", "IRI"], "diamond vital_monitor rubber_tubing piston iron_block redstone_block"),
    "airway_tube": (1, ["TT ", "  T", "S N"], "rubber_tubing slime nugget"),
    "fentanyl": (1, ["GMG", "ME ", " B "], "morphine ghast_tear ender_pearl empty_vial"),
    "propofol": (1, ["ET ", " VE"], "egg milk_bucket empty_vial"),
    "labetalol": (1, ["B L", "LVB"], "blue_orchid lily_pad empty_vial"),
    "norepinephrine": (1, ["RER", " D ", "N N"], "blaze_rod epinephrine reagent nugget"),
    "dexamethasone": (1, ["CS ", "A B"], "cactus sugar allium empty_vial"),
    "meropenem": (1, ["C V", " G ", "R R"], "ceftriaxone vancomycin ghast_tear reagent"),
    "amphotericin": (1, ["SMS", " W ", " V "], "sculk mycelium warped_wart_block empty_vial"),
    "immunoglobulin": (1, ["G  ", "BAN", "  G"], "gold_nugget blood_bag nugget golden_apple"),
    "codeine": (1, ["O", "S", "P"], "opium tablet_binder blister_pack"),
    "aspirin": (1, ["VV", "SP"], "vine tablet_binder blister_pack"),
    "melatonin": (1, ["L L", " P "], "lavender blister_pack"),
    "amphetamine": (1, ["BF ", " RP", "B  "], "blaze_powder fern redstone blister_pack"),
    "oseltamivir": (1, ["AT ", "S A", " B "], "spore_blossom pink_tulip tablet_binder pill_bottle"),
    "albendazole": (1, ["PWP", " S ", "B  "], "pumpkin_seeds wormwood tablet_binder pill_bottle"),
    "quinine": (1, ["J J", "JSJ", " B "], "jungle_log tablet_binder pill_bottle"),
    "rehydration_salts": (2, ["S K", " W "], "sugar dried_kelp water"),
    "psilocybin": (2, ["M ", "MM", " F"], "brown_mushroom red_mushroom"),
    "lysergide": (2, ["E E", "PRP", "E E"], "ergot paper reagent"),
    "mescaline": (2, [" G ", "CMC", " C "], "glowstone cactus magma_cream"),
    "dimethyltryptamine": (1, ["C C", " EP", " R "], "chacruna_leaves ethanol pane reagent"),
    "salvinorin": (2, ["D  ", "DL ", " MD"], "big_dripleaf glow_lichen moss_carpet"),
    "ayahuasca": (1, ["C L", "CWL", " B "], "caapi_vine chacruna_leaves water bowl"),
    "ibogaine": (1, ["HRH", " H ", "N W"], "hanging_roots mangrove_roots nether_wart warped_fungus"),
    "naproxen": (1, ["CC ", " SC", "P  "], "cornflower tablet_binder blister_pack"),
    "ketorolac": (1, ["T T", "I V"], "torchflower ibuprofen empty_vial"),
    "metamizole": (1, ["S  ", "SPS", " V "], "sunflower paracetamol empty_vial"),
    "gabapentin": (1, ["LGL", " S ", "GBG"], "lapis_lazuli glow_berries tablet_binder pill_bottle"),
    "nitrous_oxide": (1, [" C ", "SGS", "SWS"], "copper_ingot surgical_steel gunpowder water"),
    "dexmedetomidine": (1, ["MCM", " V ", "C  "], "phantom_membrane cornflower empty_vial"),
    "sumatriptan": (1, ["OS", "OP", " O"], "orange_tulip tablet_binder blister_pack"),
    "lidocaine_patch": (3, ["GG ", "HLH", "GG "], "gauze honeycomb lidocaine"),
    "salbutamol": (1, [" A", "CA", "SN"], "azalea copper_ingot surgical_steel nugget"),
    "ondansetron": (1, ["RSR", "  P"], "rose_bush tablet_binder blister_pack"),
    "tranexamic_acid": (1, ["W W", " L ", "WVW"], "cobweb lapis_lazuli empty_vial"),
    "nitroglycerin": (2, ["GHG", " G ", " B "], "gunpowder honey_bottle pill_bottle"),
    "furosemide": (1, ["U  ", "UPV", "U  "], "sugar_cane prismarine_crystals empty_vial"),
    "levetiracetam": (1, ["AS ", "AVS"], "amethyst_shard scute empty_vial"),
    "modafinil": (1, ["F  ", "RGP"], "rabbit_foot redstone glowstone blister_pack"),
    "surgical_saw": (1, ["SSS", "NNT"], "surgical_steel nugget stick"),
    "prosthesis": (1, ["LLL", " S ", "SS "], "leather surgical_steel"),
    "syringe": (1, ["  N", " G ", "T  "], "needle pane rubber_tubing"),
    "vital_monitor": (1, ["LCL", "GRG", " E "], "leather circuit_board pane redstone electrode"),
    "forceps": (1, ["S S", " S ", "S S"], "surgical_steel"),
    "joint_wrench": (1, [" S ", " SI", "I  "], "surgical_steel iron"),
    "chest_drain": (1, ["GTG", " N "], "pane rubber_tubing surgical_steel"),
    "defibrillator": (1, ["GCG", "EBE", "SSS"], "gold circuit_board electrode redstone_block surgical_steel"),
    "aed": (1, ["GCG", "PDP", "GIG"], "gold circuit_board sterile_dressing defibrillator iron"),
    "trepan": (1, ["T S", " SS", " D "], "stick surgical_steel diamond"),
    "neurostimulator": (1, ["EAE", "C C", "BSB"], "electrode amethyst copper circuit_board echo_shard"),
    "dragonfly": (2, ["M M", "PRP", " E "], "phantom_membrane paper reagent ethanol"),
    "yopo": (2, ["C C", "AAC", " H "], "cocoa acacia_leaves coal"),
    # What the others are made of
    "surgical_steel": (3, ["IC ", "CIC", " CI"], "iron coal"),
    "needle": (4, [" S", "N "], "surgical_steel nugget"),
    "empty_vial": (4, ["N", "P", "P"], "nugget pane"),
    "tablet_binder": (6, ["MS", "SM"], "bone_meal sugar"),
    "blister_pack": (6, ["NNN", "PPP"], "nugget paper"),
    "pill_bottle": (4, ["C C", "P P", "PPP"], "clay pane"),
    "gauze": (4, ["SWS", "WSW"], "string wool"),
    "rubber_tubing": (4, ["SS ", "K S", " KK"], "slime dried_kelp"),
    "circuit_board": (2, ["NRN", "CPC", "NRN"], "gold_nugget redstone copper paper"),
    "electrode": (3, ["C R", "CHC"], "copper redstone honeycomb"),
    "ethanol": (2, ["SW ", "WBS"], "sugar wheat bottle"),
    "reagent": (3, ["G E", "ER "], "gunpowder ethanol redstone"),
    "mold_culture": (2, ["RM ", "PPP"], "rotten_flesh brown_mushroom pane"),
    "ergot": (2, ["WS", "W ", " W"], "wheat spider_eye"),
}


def shape(pattern):
    """The pattern without its names, the same for its mirror image, because the game takes both."""
    def plain(rows):
        seen = {" ": " "}
        return "/".join("".join(seen.setdefault(c, chr(64 + len(seen))) for c in row) for row in rows)
    return min(plain(pattern), plain([row[::-1] for row in pattern]))


def ingredient(word):
    name = WORD.get(word, "catastrophic:" + word)
    assert word in WORD or word in RECIPES or word in FOUND, word
    return {"tag": name[1:]} if name.startswith("#") else {"item": name}


def write_recipes():
    assert set(RECIPES) == set(item_art.ITEMS) - FOUND, "every item needs a recipe, unless it is found"
    assert len({shape(pattern) for _, pattern, _ in RECIPES.values()}) == len(RECIPES), "two recipes with one pattern"
    assert len({frozenset(words.split()) for _, _, words in RECIPES.values()}) == len(RECIPES), "two recipes with the same ingredients"
    used = [word for _, _, words in RECIPES.values() for word in words.split()]
    for name, (count, pattern, words) in RECIPES.items():
        words = words.split()
        letters = [c for c in dict.fromkeys("".join(pattern)) if c != " "]
        assert len(letters) == len(words), name
        save_json(DATA / f"catastrophic/recipes/{name}.json", {
            "type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
            "key": {letter: ingredient(word) for letter, word in zip(letters, words)},
            "result": {"item": "catastrophic:" + name, "count": count}})
        # The recipe book shows it to whoever finds its least common ingredient.
        rare = ingredient(min(words, key=used.count))
        rare = {"items": [rare["item"]]} if "item" in rare else rare
        save_json(DATA / f"catastrophic/advancements/recipes/{name}.json", {
            "parent": "minecraft:recipes/root",
            "criteria": {"has_ingredient": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [rare]}},
                         "has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {"recipe": "catastrophic:" + name}}},
            "requirements": [["has_ingredient", "has_the_recipe"]],
            "rewards": {"recipes": ["catastrophic:" + name]}})


def write_items():
    item_art.write(ASSETS / "textures/item")
    for name in item_art.ITEMS:
        save_json(ASSETS / f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"catastrophic:item/{name}"}})
    recipes = DATA / "catastrophic/recipes"
    for folder, ending in ((recipes, "json"), (DATA / "catastrophic/advancements/recipes", "json"), (ASSETS / "models/item", "json")):
        for old in folder.glob("*." + ending):
            if old.stem not in item_art.ITEMS or folder != ASSETS / "models/item" and old.stem in FOUND:
                old.unlink()
    write_recipes()
    # With the Curios API, the monitor is a bracelet as well.
    save_json(DATA / "curios/tags/items/bracelet.json", {"values": ["catastrophic:vital_monitor"]})
    save_json(DATA / "catastrophic/curios/entities/player.json", {"entities": ["player"], "slots": ["bracelet"]})


# plant: what it gives, where it grows, in one of how many chunks. Those on trees hang from leaves or grow beside the bark, the others stand on the ground.
WILD = {
    "wild_psilocybe": ("psilocybin", "#minecraft:is_forest #minecraft:is_taiga minecraft:swamp minecraft:mushroom_fields", 12),
    "wild_peyote": ("mescaline", "minecraft:desert #forge:is_desert #minecraft:is_badlands", 10),
    "wild_salvia": ("salvinorin", "#minecraft:is_jungle minecraft:windswept_forest", 10),
    "wild_iboga": ("ibogaine", "#minecraft:is_jungle minecraft:mangrove_swamp", 14),
    "wild_chacruna": ("chacruna_leaves", "#minecraft:is_jungle minecraft:swamp", 8),
    "wild_caapi": ("caapi_vine", "#minecraft:is_jungle", 3),
    "wild_yopo": ("yopo", "#minecraft:is_savanna", 4),
}
ON_TREES = {"wild_caapi", "wild_yopo"}


def write_plants():
    """Everything the game wants to know about a plant that grows in the wild."""
    mod = DATA / "catastrophic"
    plant_art.write(ASSETS / "textures/block")
    models = {**plant_art.models(), **{name: plant_art.crossed(name) for name in plant_art.PICTURES if name.removesuffix("_2") in WILD and name.removesuffix("_2") not in ON_TREES | {"wild_peyote"}}}
    for name, model in models.items():
        save_json(ASSETS / f"models/block/{name}.json", model)
    for old in (ASSETS / "models/block").glob("*.json"):
        if old.stem not in models:
            old.unlink()
    for name, (gives, places, chunks) in WILD.items():
        own, tree = f"catastrophic:{name}", name in ON_TREES
        if tree:
            variants = {f"facing={way},hanging={str(hanging).lower()}": {"model": f"catastrophic:block/{name}" + "_hanging" * hanging, "y": 90 * i}
                        for i, way in enumerate(("north", "east", "south", "west")) for hanging in (False, True)}
        else:  # No two that stand together look the same.
            variants = {"": [{"model": f"catastrophic:block/{name}{second}", "y": turn} for second in ("", "_2") for turn in (0, 90, 180, 270)]}
        save_json(ASSETS / f"blockstates/{name}.json", {"variants": variants})
        save_json(mod / f"loot_tables/blocks/{name}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "conditions": [{"condition": "minecraft:survives_explosion"}], "entries": [
            {"type": "minecraft:item", "name": f"catastrophic:{gives}", "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}]}]}]})
        # Other mods' biomes join through these tags.
        save_json(mod / f"tags/worldgen/biome/has_{name}.json", {"values": [{"id": place, "required": False} if ":" in place and "forge:" in place else place for place in places.split()]})
        state = {"Name": own}
        save_json(mod / f"worldgen/configured_feature/{name}.json", {"type": "catastrophic:on_trees", "config": {"state": {**state, "Properties": {"facing": "north", "hanging": "false"}}}} if tree else
                  {"type": "minecraft:random_patch", "config": {"tries": 10, "xz_spread": 4, "y_spread": 2, "feature": {
                      "feature": {"type": "minecraft:simple_block", "config": {"to_place": {"type": "minecraft:simple_state_provider", "state": state}}},
                      "placement": [{"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}}]}}})
        save_json(mod / f"worldgen/placed_feature/{name}.json", {"feature": own, "placement": [
            {"type": "minecraft:rarity_filter", "chance": chunks}, {"type": "minecraft:in_square"},
            {"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING_NO_LEAVES"}, {"type": "minecraft:biome"}]})
        save_json(mod / f"forge/biome_modifier/{name}.json", {"type": "forge:add_features", "biomes": f"#catastrophic:has_{name}", "features": own, "step": "vegetal_decoration"})


def write_damage_types():
    source = (ROOT.parent / "java/com/catastrophic/health/DeathCause.java").read_text(encoding="utf8")
    causes = re.findall(r"[A-Z_]{4,}", source[source.index("enum DeathCause"):])
    causes = [cause.lower() for cause in causes]
    ids = ["catastrophic:" + cause for cause in causes]
    for cause in causes:
        save_json(DATA / f"catastrophic/damage_type/{cause}.json",
                  {"message_id": "catastrophic." + cause, "scaling": "never", "exhaustion": 0.0})
    save_json(DATA / "catastrophic/tags/damage_type/medical.json", {"values": ids})
    for tag in ("bypasses_armor", "bypasses_shield", "bypasses_effects", "bypasses_resistance", "bypasses_enchantments",
                "bypasses_cooldown", "no_impact"):
        save_json(DATA / f"minecraft/tags/damage_type/{tag}.json", {"values": ids})


def write_sounds():
    takes = sound_art.write(ASSETS / "sounds")
    save_json(ASSETS / "sounds.json", {name: {"subtitle": f"subtitles.catastrophic.{name}", "sounds": [f"catastrophic:{take}" for take in files]}
                                       for name, files in takes.items()})


if __name__ == "__main__":
    print("condition icons:", ", ".join(draw_conditions()))
    draw_vignette()
    body_art.write(ASSETS)
    print("model faces:", model_art.write(ASSETS))
    ui_art.write(ASSETS, save_json)
    print("minigame pictures:", prop_art.write(ASSETS))
    write_items()
    write_plants()
    manual_art.write(ASSETS)
    write_damage_types()
    write_sounds()
