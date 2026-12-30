# Graph Report - Catastrophic  (2026-12-30)

## Corpus Check
- 589 files · ~247,336 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 13 file(s) not represented in the graph (top: (none) 2, .properties 2, .bbmodel 2)

## Summary
- 4125 nodes · 14256 edges · 182 communities (81 shown, 101 thin omitted)
- Extraction: 87% EXTRACTED · 13% INFERRED · 0% AMBIGUOUS · INFERRED: 1792 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- HealthState
- BodyRenderer
- Treatment
- DiagnoseProcedure
- HealthScreen
- Drug
- gen_assets.py
- Condition
- PerfuseProcedure
- DeathCause
- numpy
- CatastrophicCommand
- env
- math
- Illness
- MinigameScreen
- MedicalEvent
- MonitorSlot.java
- net.minecraft.server.level.ServerPlayer
- .alpha
- NeurostimulateProcedure
- Vfx.java
- body_art.py
- prop_art.py
- .limb
- .disc
- Lapse
- .playUi
- Bot.java
- Catastrophic
- place
- ManualScreen
- Forgetting
- Procedure
- .draw
- HealthGameTests.java
- place
- Minigame
- net.minecraft.world.item.Item
- net.minecraftforge.eventbus.api.SubscribeEvent
- Overview
- DropsTooltip.java
- Sense
- net.minecraft.world.item.ItemStack
- .mix
- room
- .load
- HealthState
- Perception.java
- .add
- net.minecraft.client.gui.GuiGraphics
- .eased
- WoundLayer.java
- band
- ServerEvents
- .play
- Response
- ManualPages
- AedProcedure
- SplintProcedure
- SutureProcedure
- Bot
- Cue
- ProsthesisProcedure
- net.minecraft.world.phys.Vec3
- Finding
- Workspace
- .treatment
- EpisodeHud
- BodyPart
- DefibrillateProcedure
- Perception
- scene_art.py
- .mark
- ManualPages
- Hold
- lathe
- write
- Episode
- MedicalRecord
- Draw
- .read
- Vitals
- ExamineProcedure
- WrapProcedure
- Network
- Truth
- Bot.java
- .finish
- ICuriosItemHandler
- Contagion.java
- Breathe
- render
- IWailaClientRegistration
- Journey
- Adding things
- Gap
- sound_art.py
- IntubateGame
- RecordPage
- Manual
- Crisis
- TrunkFeature.java
- random
- .perhaps
- smooth
- .create
- .draw
- DrainProcedure
- Kind
- Part
- Aphasia
- Kind
- Layer
- BodyModel
- .play
- along_curve
- net.minecraft.world.phys.HitResult
- .tick
- Page
- Mirror
- Effect
- DrainGame
- FakePlayer
- Moves
- aed_guide
- electrode
- syringe_glass
- level

## God Nodes (most connected - your core abstractions)
1. `HealthState` - 381 edges
2. `Treatment` - 234 edges
3. `BodyPart` - 198 edges
4. `Procedure` - 106 edges
5. `Draw` - 105 edges
6. `room()` - 103 edges
7. `HealthGameTests` - 102 edges
8. `band()` - 95 edges
9. `noise()` - 94 edges
10. `Condition` - 81 edges

## Surprising Connections (you probably didn't know these)
- `Layout (`src/main/java/com/catastrophic`)` --references--> `Dosage`  [INFERRED]
  CLAUDE.md → src/main/java/com/catastrophic/health/Dosage.java
- `Treatment` --references--> `Dosage`  [INFERRED]
  Overview.md → src/main/java/com/catastrophic/health/Dosage.java
- `Layout (`src/main/java/com/catastrophic`)` --references--> `DeathCause`  [INFERRED]
  CLAUDE.md → src/main/java/com/catastrophic/health/DeathCause.java
- `Layout (`src/main/java/com/catastrophic`)` --references--> `Lobe`  [INFERRED]
  CLAUDE.md → src/main/java/com/catastrophic/health/Lobe.java
- `Layout (`src/main/java/com/catastrophic`)` --references--> `MedicalRecord`  [INFERRED]
  CLAUDE.md → src/main/java/com/catastrophic/health/MedicalRecord.java

## Import Cycles
- None detected.

## Communities (182 total, 101 thin omitted)

### Community 1 - "BodyRenderer"
Cohesion: 0.16
Nodes (4): BodyRenderer, Face, Overlay, Shape

### Community 2 - "Treatment"
Cohesion: 0.02
Nodes (96): Treatment, AED, AIRWAY_TUBE, ALBENDAZOLE, AMIODARONE, AMOXICILLIN, AMPHETAMINE, AMPHOTERICIN (+88 more)

### Community 3 - "DiagnoseProcedure"
Cohesion: 0.09
Nodes (10): DiagnoseProcedure, Button, BYPASS, DEGAUSS, FLUSH, PURGE, RUN, STERILIZE (+2 more)

### Community 5 - "Drug"
Cohesion: 0.04
Nodes (45): Drug, ALBENDAZOLE, AMIODARONE, AMOXICILLIN, AMPHETAMINE, AMPHOTERICIN, ANALGESIC, ANTIHISTAMINE (+37 more)

### Community 6 - "gen_assets.py"
Cohesion: 0.09
Nodes (18): draw_vignette(), ingredient(), save_json(), shape(), write_damage_types(), write_items(), write_plants(), write_recipes() (+10 more)

### Community 7 - "Condition"
Cohesion: 0.03
Nodes (62): Condition, ADRENALINE, AIRWAY_BURN, AMNESIA, APHASIA, ARRHYTHMIA, AXONAL_INJURY, BLEEDING (+54 more)

### Community 8 - "PerfuseProcedure"
Cohesion: 0.08
Nodes (8): PerfuseGame, PerfuseProcedure, Clot, Device, LUNG, PUMP, TRAP, WARMER

### Community 9 - "DeathCause"
Cohesion: 0.09
Nodes (22): DeathCause, BLOOD_LOSS, BRAIN_DEATH, BROKEN_NECK, BURNS, CARDIAC_ARREST, CRUSHED_CHEST, DECAPITATION (+14 more)

### Community 10 - "numpy"
Cohesion: 0.10
Nodes (38): chest(), chunk(), compress(), ear(), face(), frozen(), gullet(), heart() (+30 more)

### Community 12 - "env"
Cohesion: 0.07
Nodes (31): aura(), autopilot(), backwards(), blood_rush(), book_open(), breath_behind(), buzzer(), chant() (+23 more)

### Community 13 - "math"
Cohesion: 0.15
Nodes (30): axes(), beat(), bleeding(), bone(), breath(), branch(), crises(), days() (+22 more)

### Community 14 - "Illness"
Cohesion: 0.14
Nodes (9): Illness, ASPERGILLOSIS, CHOLERA, INFLUENZA, MALARIA, RABIES, SALMONELLA, TETANUS (+1 more)

### Community 15 - "MinigameScreen"
Cohesion: 0.06
Nodes (10): MinigameScreen, Phase, JUDGING, LEAVING, OVER, PLAYING, WAITING, Showcase (+2 more)

### Community 16 - "MedicalEvent"
Cohesion: 0.06
Nodes (33): MedicalEvent, ARTERY_TORN, BONE_BROKEN, CARDIAC_ARREST, CONCUSSED, COUGHED, COUGHED_BLOOD, COUGHED_WATER (+25 more)

### Community 17 - "MonitorSlot.java"
Cohesion: 0.07
Nodes (6): CuriosApi, Curio, Loaded, HealthCapability, MonitorSlot, Wrist

### Community 18 - "net.minecraft.server.level.ServerPlayer"
Cohesion: 0.10
Nodes (11): Crises, Fight, Hands, Sessions, End, ABANDONED, CANCELLED, DONE (+3 more)

### Community 19 - ".alpha"
Cohesion: 0.09
Nodes (6): HudOverlay, Waves, Channel, BREATH, HEART, PULSE

### Community 21 - "Vfx.java"
Cohesion: 0.05
Nodes (5): Catastrophic, ModItems, ModParticles, Finds, ModPlants

### Community 22 - "body_art.py"
Cohesion: 0.10
Nodes (26): bandage(), clamp(), faces(), hash_of(), materials(), buckle(), section(), steel() (+18 more)

### Community 23 - "prop_art.py"
Cohesion: 0.10
Nodes (46): along(), bag(), ball(), blend(), box(), buckle(), bumpy(), burr() (+38 more)

### Community 25 - ".disc"
Cohesion: 0.06
Nodes (8): CultureGame, Dots, ExtractGame, ProsthesisGame, ReduceGame, SawGame, TransfuseGame, TrepanGame

### Community 27 - ".playUi"
Cohesion: 0.08
Nodes (5): Memories, SettingsScreen, Row, Speck, Event

### Community 28 - "Bot.java"
Cohesion: 0.07
Nodes (3): IntubateProcedure, SawProcedure, SurgeryProcedure

### Community 29 - "Catastrophic"
Cohesion: 0.22
Nodes (8): Catastrophic, Commands (operators), Crafting, Developing, Difficulty, Found, not made, Playing, Things worth knowing

### Community 30 - "place"
Cohesion: 0.10
Nodes (23): centrifuge(), clamp(), film(), frost_crackle(), gas(), glass(), ice_crunch(), inhaler() (+15 more)

### Community 36 - "Procedure"
Cohesion: 0.05
Nodes (40): ClientEvents, Air, ModSounds, Stage, ADVISE, ANALYZE, ATTACH, CHARGE (+32 more)

### Community 38 - "HealthGameTests.java"
Cohesion: 0.03
Nodes (10): Dosage, Hardship, LimbState, Lobe, BRAINSTEM, CEREBELLUM, FRONTAL, OCCIPITAL (+2 more)

### Community 39 - "place"
Cohesion: 0.12
Nodes (24): bone_crack(), book_close(), compression(), crackle(), crunch(), decay(), defib_shock(), drive() (+16 more)

### Community 40 - "Minigame"
Cohesion: 0.09
Nodes (22): Minigame, AED, CULTURE, DEFIBRILLATE, DIAGNOSE, DRAIN, EXAMINE, EXTRACT (+14 more)

### Community 43 - "Overview"
Cohesion: 0.15
Nodes (11): Difficulty, Episodes, How it runs, How one thing leads to another, Not in the mod yet, Overview, Surroundings, The body (+3 more)

### Community 44 - "DropsTooltip.java"
Cohesion: 0.10
Nodes (5): Other mods, DropsTooltip, Listener, Registration, Hydration

### Community 45 - "Sense"
Cohesion: 0.06
Nodes (34): Sense, AURA, BEAT, BLIND, BLUR, DIVE, DRAIN, DROSTE (+26 more)

### Community 46 - "net.minecraft.world.item.ItemStack"
Cohesion: 0.10
Nodes (6): AbstractContainerMenu, Climate, MedicalItem, MedicalManualItem, ToolItem, VitalMonitorItem

### Community 48 - "room"
Cohesion: 0.15
Nodes (20): breath_in(), breath_out(), choke(), cough(), gag(), gasp(), groan(), lung_strain() (+12 more)

### Community 49 - ".load"
Cohesion: 0.10
Nodes (4): Source, Taken, Steadiness, Trouble

### Community 50 - "HealthState"
Cohesion: 0.13
Nodes (3): Physiology, Forecast, Surroundings

### Community 52 - ".add"
Cohesion: 0.07
Nodes (20): Pixels, BloodView, CatchView, EmberView, Scatter, PinchView, PressView, RiseView (+12 more)

### Community 54 - ".eased"
Cohesion: 0.06
Nodes (3): ExtractProcedure, ReduceProcedure, TransfuseProcedure

### Community 55 - "WoundLayer.java"
Cohesion: 0.07
Nodes (3): Hearing, WoundLayer, Armor

### Community 56 - "band"
Cohesion: 0.14
Nodes (27): artery_burst(), balance(), band(), blood_spurt(), bubbles(), eye_hit(), footfall(), grains() (+19 more)

### Community 59 - ".play"
Cohesion: 0.21
Nodes (3): Blood, Catch, Ember

### Community 60 - "Response"
Cohesion: 0.10
Nodes (21): Response, BALANCE, BEAT, BREATHE, CATCH, COUGH, DARK, EAT (+13 more)

### Community 61 - "ManualPages"
Cohesion: 0.19
Nodes (5): ManualPages, Page, Placed, Spread, Target

### Community 62 - "AedProcedure"
Cohesion: 0.11
Nodes (3): PadsView, AedProcedure, Pads

### Community 64 - "SutureProcedure"
Cohesion: 0.13
Nodes (5): SutureProcedure, Step, IN, OUT, TIGHTEN

### Community 66 - "Cue"
Cohesion: 0.06
Nodes (36): Cue, BEAT, BUBBLE, BURST, CAPTURED, CHARGING, CLAMPED, CLICK (+28 more)

### Community 68 - "net.minecraft.world.phys.Vec3"
Cohesion: 0.06
Nodes (16): History, Series, BLOOD, HEART_RATE, OXYGEN, PRESSURE, TEMPERATURE, Phantoms (+8 more)

### Community 69 - "Finding"
Cohesion: 0.07
Nodes (22): Organ, HEART, KIDNEYS, LEFT_LUNG, LIVER, RIGHT_LUNG, SPINE, STOMACH (+14 more)

### Community 70 - "Workspace"
Cohesion: 0.08
Nodes (4): InjectGame, NeurostimulateGame, Workspace, Setting

### Community 71 - ".treatment"
Cohesion: 0.19
Nodes (5): Work, DONE, LEFT, RUINED, Records

### Community 73 - "BodyPart"
Cohesion: 0.09
Nodes (14): BodyPart, ABDOMEN, HEAD, LEFT_FOOT, LEFT_FOREARM, LEFT_SHIN, LEFT_THIGH, LEFT_UPPER_ARM (+6 more)

### Community 74 - "DefibrillateProcedure"
Cohesion: 0.11
Nodes (6): DefibrillateProcedure, Key, DISARM, GAIN, MODE, SYNC

### Community 76 - "scene_art.py"
Cohesion: 0.10
Nodes (43): canvas(), disc(), over(), panel(), cavity(), chest(), console(), culture() (+35 more)

### Community 78 - "ManualPages"
Cohesion: 0.20
Nodes (4): Block, Block, Flow, Painter

### Community 79 - "Hold"
Cohesion: 0.24
Nodes (5): AirView, CoughView, HoldView, Cough, Hold

### Community 80 - "lathe"
Cohesion: 0.10
Nodes (11): flow(), lathe(), machine_part(), outlined(), pipe(), pipe_way(), rubber_pad(), syringe_front() (+3 more)

### Community 81 - "write"
Cohesion: 0.22
Nodes (5): cover(), engrave(), paper(), procedure(), write()

### Community 82 - "Episode"
Cohesion: 0.08
Nodes (23): Episode, ANAPHYLAXIS, ANGINA, ARTERIAL_SPURT, Cause, CHOKING, CRAMP, DELIRIUM (+15 more)

### Community 83 - "MedicalRecord"
Cohesion: 0.13
Nodes (11): What the player sees, MedicalRecord, Entry, Kind, CONDITION, CRISIS, EVENT, EXAMINATION (+3 more)

### Community 84 - "Draw"
Cohesion: 0.07
Nodes (10): Draw, Frame, BUTTON, BUTTON_LIT, GLASS, HEADER, PLATE, WELL (+2 more)

### Community 85 - ".read"
Cohesion: 0.18
Nodes (5): Accessor, JadeTooltipCollectedCallback, ITooltip, IElement, JadeView

### Community 87 - "Vitals"
Cohesion: 0.14
Nodes (7): Pinch, Press, Senses, Vitals, Rub, Stretch, Respond

### Community 90 - "Network"
Cohesion: 0.12
Nodes (19): Network, Compress, GiveUp, HealthSync, LeaveProcedure, LookAtPanel, OpenManual, OpenProcedure (+11 more)

### Community 92 - "Bot.java"
Cohesion: 0.09
Nodes (10): Strain, CLOSTRIDIUM, MUCOR, PSEUDOMONAS, RESISTANT_STAPHYLOCOCCUS, STAPHYLOCOCCUS, STREPTOCOCCUS, VIBRIO (+2 more)

### Community 95 - "Contagion.java"
Cohesion: 0.05
Nodes (6): ISeasonState, SeasonHelper, Seasons, Loaded, Config, Mind

### Community 97 - "render"
Cohesion: 0.08
Nodes (16): blur(), cloth(), environment(), job(), metal(), noise(), paste(), picture() (+8 more)

### Community 98 - "IWailaClientRegistration"
Cohesion: 0.21
Nodes (4): IWailaClientRegistration, IWailaPlugin, WailaPlugin, JadePlugin

### Community 99 - "Journey"
Cohesion: 0.11
Nodes (12): Journey, AYAHUASCA, DIMETHYLTRYPTAMINE, DRAGONFLY, IBOGAINE, LYSERGIDE, MESCALINE, PSILOCYBIN (+4 more)

### Community 102 - "sound_art.py"
Cohesion: 0.13
Nodes (10): alarm(), defib_ready(), dial(), finish(), flatline(), flick(), monitor_beep(), pipe_stuck() (+2 more)

### Community 106 - "Crisis"
Cohesion: 0.23
Nodes (6): Catastrophic, Commands, graphify, Layout (`src/main/java/com/catastrophic`), Rules, Crisis

### Community 108 - "random"
Cohesion: 0.21
Nodes (8): drops(), frame(), grid(), orb(), orbs(), puff(), shift(), write()

### Community 113 - "smooth"
Cohesion: 0.40
Nodes (3): bevel(), lamp(), smooth()

### Community 114 - ".create"
Cohesion: 0.08
Nodes (6): Rise, Dark, Muscle, Balance, Hunger, Still

### Community 159 - "Kind"
Cohesion: 0.17
Nodes (12): Kind, BLAST, BLUNT, BURN, ELECTRIC, FALL, FROST, HUNGER (+4 more)

### Community 160 - "Part"
Cohesion: 0.22
Nodes (5): Part, EQUIPMENT, INSTRUCTIONS, MEDICINES, PROCEDURES

### Community 162 - "Kind"
Cohesion: 0.29
Nodes (5): Kind, BACTERIUM, FUNGUS, PARASITE, VIRUS

### Community 163 - "Layer"
Cohesion: 0.33
Nodes (5): Layer, BONES, MUSCLE, ORGANS, SKIN

### Community 164 - "BodyModel"
Cohesion: 0.53
Nodes (3): BodyModel, Group, Quad

### Community 166 - "along_curve"
Cohesion: 0.33
Nodes (3): along_curve(), curve(), hose()

### Community 169 - "Page"
Cohesion: 0.40
Nodes (4): Page, LABS, RECORD, VITALS

### Community 171 - "Effect"
Cohesion: 0.12
Nodes (16): Effect, ARTERY, BLOOD, BONE, COMPRESSION, COUGH, EYE, HEAD (+8 more)

## Knowledge Gaps
- **569 isolated node(s):** `INSTRUCTIONS`, `EQUIPMENT`, `PROCEDURES`, `MEDICINES`, `HOLD` (+564 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1245 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **101 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `HealthState` connect `.limb` to `HealthState`, `BodyRenderer`, `Treatment`, `HealthScreen`, `Drug`, `Condition`, `PerfuseProcedure`, `DeathCause`, `CatastrophicCommand`, `Illness`, `MinigameScreen`, `MedicalEvent`, `MonitorSlot.java`, `net.minecraft.server.level.ServerPlayer`, `.alpha`, `NeurostimulateProcedure`, `Vfx.java`, `.playUi`, `Bot.java`, `Procedure`, `HealthGameTests.java`, `net.minecraftforge.eventbus.api.SubscribeEvent`, `.load`, `HealthState`, `Perception.java`, `net.minecraft.client.gui.GuiGraphics`, `.eased`, `WoundLayer.java`, `ServerEvents`, `.everyProcedureCanBeWonOnTheServer`, `AedProcedure`, `SplintProcedure`, `SutureProcedure`, `ProsthesisProcedure`, `net.minecraft.world.phys.Vec3`, `.treatment`, `EpisodeHud`, `BodyPart`, `DefibrillateProcedure`, `Episode`, `MedicalRecord`, `.read`, `.blood`, `WrapProcedure`, `Network`, `Bot.java`, `.finish`, `Contagion.java`, `Journey`, `Adding things`, `.perhaps`, `.draw`, `DrainProcedure`, `.tick`?**
  _High betweenness centrality (0.149) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `Treatment` (e.g. with `.ceiling()` and `.stimulate()`) actually correct?**
  _`Treatment` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INSTRUCTIONS`, `EQUIPMENT`, `PROCEDURES` to the rest of the system?**
  _569 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `HealthState` be split into smaller, more focused modules?**
  _Cohesion score 0.08871287128712871 - nodes in this community are weakly interconnected._
- **Why does `Procedure` connect `Procedure` to `HealthState`, `Treatment`, `DiagnoseProcedure`, `PerfuseProcedure`, `MinigameScreen`, `net.minecraft.server.level.ServerPlayer`, `NeurostimulateProcedure`, `.limb`, `.playUi`, `Bot.java`, `.draw`, `HealthGameTests.java`, `.eased`, `.everyProcedureCanBeWonOnTheServer`, `AedProcedure`, `SplintProcedure`, `SutureProcedure`, `Bot`, `Cue`, `ProsthesisProcedure`, `Workspace`, `BodyPart`, `DefibrillateProcedure`, `.mark`, `ExamineProcedure`, `WrapProcedure`, `Network`, `Bot.java`, `.finish`, `DrainProcedure`?**
  _High betweenness centrality (0.099) - this node is a cross-community bridge._
- **Should `Treatment` be split into smaller, more focused modules?**
  _Cohesion score 0.019801980198019802 - nodes in this community are weakly interconnected._
- **Why does `Treatment` connect `Treatment` to `HealthState`, `HealthScreen`, `PerfuseProcedure`, `CatastrophicCommand`, `Illness`, `MinigameScreen`, `net.minecraft.server.level.ServerPlayer`, `NeurostimulateProcedure`, `Vfx.java`, `.limb`, `Bot.java`, `Procedure`, `HealthGameTests.java`, `Minigame`, `net.minecraft.world.item.ItemStack`, `HealthState`, `.eased`, `.everyProcedureCanBeWonOnTheServer`, `ManualPages`, `AedProcedure`, `SplintProcedure`, `SutureProcedure`, `ProsthesisProcedure`, `Workspace`, `.treatment`, `DefibrillateProcedure`, `ManualPages`, `.blood`, `WrapProcedure`, `Network`, `Bot.java`, `.finish`, `Journey`, `DrainProcedure`, `.tick`?**
  _High betweenness centrality (0.060) - this node is a cross-community bridge._