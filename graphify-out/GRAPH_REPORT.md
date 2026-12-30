# Graph Report - Catastrophic  (2026-12-30)

## Corpus Check
- 595 files · ~256,545 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 13 file(s) not represented in the graph (top: (none) 2, .properties 2, .bbmodel 2)

## Summary
- 4182 nodes · 14397 edges · 177 communities (82 shown, 95 thin omitted)
- Extraction: 87% EXTRACTED · 13% INFERRED · 0% AMBIGUOUS · INFERRED: 1823 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `92c06ec6`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- HealthState
- .part
- Treatment
- DiagnoseProcedure
- HealthScreen
- Drug
- gen_assets.py
- Condition
- PerfuseProcedure
- DeathCause
- numpy
- plant_art.py
- env
- math
- Illness
- MinigameScreen
- MedicalEvent
- MonitorSlot.java
- .rect
- Waves
- NeurostimulateProcedure
- ClientEvents.java
- body_art.py
- prop_art.py
- Aphasia
- .alpha
- HealthGameTests.java
- .playUi
- .mark
- Catastrophic
- place
- ManualScreen
- Contagion.java
- Procedure
- BodyPart
- Showcase.java
- place
- sound_art.py
- TreePlant.java
- net.minecraft.server.level.ServerPlayer
- Overview
- DropsTooltip.java
- Sense
- net.minecraft.world.item.ItemStack
- BodyRenderer
- room
- javax.annotation.Nullable
- HealthState
- .steps
- .add
- net.minecraft.client.gui.GuiGraphics
- ExtractProcedure
- WoundLayer.java
- band
- .create
- PerfuseGame
- .play
- Response
- Block
- CultureGame
- SplintProcedure
- SutureProcedure
- Bot
- Cue
- ProsthesisProcedure
- net.minecraft.world.phys.Vec3
- Finding
- Workspace
- .treat
- EpisodeHud
- HealthState
- DefibrillateProcedure
- Perception
- scene_art.py
- .mark
- ManualPages
- Hold
- lathe
- Treatment
- Episode
- MedicalRecord
- .polyline
- .read
- CrisisView
- ExamineProcedure
- WrapProcedure
- Network
- Truth
- Bot.java
- .draw
- Contagion.java
- SplintGame
- render
- Effect
- .entry
- Phase
- .worst
- along_curve
- Overlay
- .begin
- Manual
- AbstractContainerMenu
- Vfx.java
- random
- FakePlayer
- smooth
- .spread
- aed_guide
- .eased
- Kind
- Part
- electrode
- Kind
- Layer
- BodyModel
- syringe_glass
- Perception.java
- Page
- Mirror
- Effect
- Breathe

## God Nodes (most connected - your core abstractions)
1. `HealthState` - 385 edges
2. `Treatment` - 234 edges
3. `BodyPart` - 198 edges
4. `Procedure` - 106 edges
5. `Draw` - 105 edges
6. `HealthGameTests` - 103 edges
7. `room()` - 103 edges
8. `band()` - 95 edges
9. `noise()` - 94 edges
10. `Condition` - 83 edges

## Surprising Connections (you probably didn't know these)
- `Layout (`src/main/java/com/catastrophic`)` --references--> `DeathCause`  [INFERRED]
  CLAUDE.md → src/main/java/com/catastrophic/health/DeathCause.java
- `Layout (`src/main/java/com/catastrophic`)` --references--> `Dosage`  [INFERRED]
  CLAUDE.md → src/main/java/com/catastrophic/health/Dosage.java
- `Layout (`src/main/java/com/catastrophic`)` --references--> `Lobe`  [INFERRED]
  CLAUDE.md → src/main/java/com/catastrophic/health/Lobe.java
- `Layout (`src/main/java/com/catastrophic`)` --references--> `MedicalRecord`  [INFERRED]
  CLAUDE.md → src/main/java/com/catastrophic/health/MedicalRecord.java
- `Adding things` --references--> `DeathCause`  [INFERRED]
  CLAUDE.md → src/main/java/com/catastrophic/health/DeathCause.java

## Import Cycles
- None detected.

## Communities (177 total, 95 thin omitted)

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
Cohesion: 0.10
Nodes (16): ingredient(), save_json(), shape(), write_damage_types(), write_items(), write_recipes(), write_sounds(), paint() (+8 more)

### Community 7 - "Condition"
Cohesion: 0.03
Nodes (63): Condition, ADRENALINE, AIRWAY_BURN, AMNESIA, APHASIA, ARRHYTHMIA, AXONAL_INJURY, BLEEDING (+55 more)

### Community 8 - "PerfuseProcedure"
Cohesion: 0.09
Nodes (7): PerfuseProcedure, Clot, Device, LUNG, PUMP, TRAP, WARMER

### Community 9 - "DeathCause"
Cohesion: 0.09
Nodes (22): DeathCause, BLOOD_LOSS, BRAIN_DEATH, BROKEN_NECK, BURNS, CARDIAC_ARREST, CRUSHED_CHEST, DECAPITATION (+14 more)

### Community 10 - "numpy"
Cohesion: 0.10
Nodes (38): chest(), chunk(), compress(), ear(), face(), frozen(), gullet(), heart() (+30 more)

### Community 11 - "plant_art.py"
Cohesion: 0.10
Nodes (22): write_plants(), box(), button(), caapi(), caapi_climbing(), caapi_hanging(), chacruna(), crossed() (+14 more)

### Community 12 - "env"
Cohesion: 0.07
Nodes (31): aura(), autopilot(), backwards(), blood_rush(), book_open(), breath_behind(), buzzer(), chant() (+23 more)

### Community 13 - "math"
Cohesion: 0.11
Nodes (37): draw_vignette(), axes(), beat(), bleeding(), bone(), breath(), branch(), cover() (+29 more)

### Community 14 - "Illness"
Cohesion: 0.13
Nodes (9): Illness, ASPERGILLOSIS, CHOLERA, INFLUENZA, MALARIA, RABIES, SALMONELLA, TETANUS (+1 more)

### Community 16 - "MedicalEvent"
Cohesion: 0.06
Nodes (33): MedicalEvent, ARTERY_TORN, BONE_BROKEN, CARDIAC_ARREST, CONCUSSED, COUGHED, COUGHED_BLOOD, COUGHED_WATER (+25 more)

### Community 17 - "MonitorSlot.java"
Cohesion: 0.05
Nodes (9): CuriosApi, WristScreens, Curio, Loaded, HealthCapability, MonitorSlot, Wrist, ProcedureOpened (+1 more)

### Community 19 - "Waves"
Cohesion: 0.12
Nodes (6): HudOverlay, Waves, Channel, BREATH, HEART, PULSE

### Community 21 - "ClientEvents.java"
Cohesion: 0.03
Nodes (4): Catastrophic, Registration, Straying, Finds

### Community 22 - "body_art.py"
Cohesion: 0.10
Nodes (26): bandage(), clamp(), faces(), hash_of(), materials(), buckle(), section(), steel() (+18 more)

### Community 23 - "prop_art.py"
Cohesion: 0.10
Nodes (46): along(), bag(), ball(), blend(), box(), buckle(), bumpy(), burr() (+38 more)

### Community 25 - ".alpha"
Cohesion: 0.07
Nodes (6): ExtractGame, ProsthesisGame, ReduceGame, TransfuseGame, TrepanGame, WrapGame

### Community 26 - "HealthGameTests.java"
Cohesion: 0.03
Nodes (25): Dosage, Hardship, Minigame, AED, CULTURE, DEFIBRILLATE, DIAGNOSE, DRAIN (+17 more)

### Community 27 - ".playUi"
Cohesion: 0.07
Nodes (4): SettingsScreen, Row, Speck, Event

### Community 29 - "Catastrophic"
Cohesion: 0.22
Nodes (8): Catastrophic, Commands (operators), Crafting, Developing, Difficulty, Found, not made, Playing, Things worth knowing

### Community 30 - "place"
Cohesion: 0.10
Nodes (23): centrifuge(), clamp(), film(), frost_crackle(), gas(), glass(), ice_crunch(), inhaler() (+15 more)

### Community 36 - "Procedure"
Cohesion: 0.06
Nodes (40): ClientEvents, Air, ModSounds, Stage, ADVISE, ANALYZE, ATTACH, CHARGE (+32 more)

### Community 37 - "BodyPart"
Cohesion: 0.09
Nodes (14): BodyPart, ABDOMEN, HEAD, LEFT_FOOT, LEFT_FOREARM, LEFT_SHIN, LEFT_THIGH, LEFT_UPPER_ARM (+6 more)

### Community 38 - "Showcase.java"
Cohesion: 0.03
Nodes (11): ClientConfig, Journey, AYAHUASCA, DIMETHYLTRYPTAMINE, DRAGONFLY, IBOGAINE, LYSERGIDE, MESCALINE (+3 more)

### Community 39 - "place"
Cohesion: 0.12
Nodes (24): bone_crack(), book_close(), compression(), crackle(), crunch(), decay(), defib_shock(), drive() (+16 more)

### Community 40 - "sound_art.py"
Cohesion: 0.13
Nodes (10): alarm(), defib_ready(), dial(), finish(), flatline(), flick(), monitor_beep(), pipe_stuck() (+2 more)

### Community 41 - "TreePlant.java"
Cohesion: 0.09
Nodes (6): ICuriosItemHandler, Lapse, GroundPlant, ModPlants, TreeFeature, TreePlant

### Community 42 - "net.minecraft.server.level.ServerPlayer"
Cohesion: 0.04
Nodes (13): ProcedureEnded, Contagion, Hands, Records, ServerEvents, Sessions, End, ABANDONED (+5 more)

### Community 43 - "Overview"
Cohesion: 0.20
Nodes (9): Difficulty, Episodes, How it runs, How one thing leads to another, Not in the mod yet, Overview, Surroundings, The body (+1 more)

### Community 44 - "DropsTooltip.java"
Cohesion: 0.18
Nodes (4): Other mods, DropsTooltip, Listener, Registration

### Community 45 - "Sense"
Cohesion: 0.06
Nodes (34): Sense, AURA, BEAT, BLIND, BLUR, DIVE, DRAIN, DROSTE (+26 more)

### Community 48 - "room"
Cohesion: 0.15
Nodes (20): breath_in(), breath_out(), choke(), cough(), gag(), gasp(), groan(), lung_strain() (+12 more)

### Community 49 - "javax.annotation.Nullable"
Cohesion: 0.14
Nodes (9): Face, Organ, HEART, KIDNEYS, LEFT_LUNG, LIVER, RIGHT_LUNG, SPINE (+1 more)

### Community 50 - "HealthState"
Cohesion: 0.11
Nodes (3): Physiology, Forecast, Surroundings

### Community 51 - ".steps"
Cohesion: 0.15
Nodes (3): Showcase, Screen, Step

### Community 52 - ".add"
Cohesion: 0.10
Nodes (4): Pixels, Scatter, View, Sprite

### Community 55 - "WoundLayer.java"
Cohesion: 0.08
Nodes (3): Hearing, WoundLayer, Armor

### Community 56 - "band"
Cohesion: 0.14
Nodes (27): artery_burst(), balance(), band(), blood_spurt(), bubbles(), eye_hit(), footfall(), grains() (+19 more)

### Community 59 - ".play"
Cohesion: 0.22
Nodes (3): SwallowView, Swallow, Catch

### Community 60 - "Response"
Cohesion: 0.10
Nodes (21): Response, BALANCE, BEAT, BREATHE, CATCH, COUGH, DARK, EAT (+13 more)

### Community 61 - "Block"
Cohesion: 0.15
Nodes (6): Block, Block, Gap, Page, Placed, Spread

### Community 64 - "SutureProcedure"
Cohesion: 0.13
Nodes (5): SutureProcedure, Step, IN, OUT, TIGHTEN

### Community 66 - "Cue"
Cohesion: 0.06
Nodes (36): Cue, BEAT, BUBBLE, BURST, CAPTURED, CHARGING, CLAMPED, CLICK (+28 more)

### Community 68 - "net.minecraft.world.phys.Vec3"
Cohesion: 0.08
Nodes (15): History, Series, BLOOD, HEART_RATE, OXYGEN, PRESSURE, TEMPERATURE, Phantoms (+7 more)

### Community 69 - "Finding"
Cohesion: 0.12
Nodes (14): Echo, Finding, DISLOCATION, FRACTURE, HEMATOMA, HEMOTHORAX, INFECTION, INTERNAL_BLEEDING (+6 more)

### Community 70 - "Workspace"
Cohesion: 0.06
Nodes (6): ExamineGame, NeurostimulateGame, SawGame, SurgeryGame, Workspace, Setting

### Community 71 - ".treat"
Cohesion: 0.19
Nodes (4): Work, DONE, LEFT, RUINED

### Community 72 - "EpisodeHud"
Cohesion: 0.10
Nodes (12): Adding things, Catastrophic, Commands, graphify, Layout (`src/main/java/com/catastrophic`), Rules, EpisodeHud, Crisis (+4 more)

### Community 73 - "HealthState"
Cohesion: 0.05
Nodes (5): HealthState, Source, Taken, LimbState, Trauma

### Community 74 - "DefibrillateProcedure"
Cohesion: 0.06
Nodes (9): PadsView, AedProcedure, DefibrillateProcedure, Key, DISARM, GAIN, MODE, SYNC (+1 more)

### Community 76 - "scene_art.py"
Cohesion: 0.10
Nodes (43): canvas(), disc(), over(), panel(), cavity(), chest(), console(), culture() (+35 more)

### Community 78 - "ManualPages"
Cohesion: 0.28
Nodes (3): ManualPages, Flow, Painter

### Community 79 - "Hold"
Cohesion: 0.21
Nodes (5): AirView, CoughView, HoldView, Cough, Hold

### Community 80 - "lathe"
Cohesion: 0.10
Nodes (11): flow(), lathe(), machine_part(), outlined(), pipe(), pipe_way(), rubber_pad(), syringe_front() (+3 more)

### Community 82 - "Episode"
Cohesion: 0.06
Nodes (23): Episode, ANAPHYLAXIS, ANGINA, ARTERIAL_SPURT, Cause, CHOKING, CRAMP, DELIRIUM (+15 more)

### Community 83 - "MedicalRecord"
Cohesion: 0.12
Nodes (12): What the player sees, MedicalRecord, Entry, Kind, CONDITION, CRISIS, EVENT, EXAMINATION (+4 more)

### Community 84 - ".polyline"
Cohesion: 0.10
Nodes (4): DrainGame, IntubateGame, Props, SutureGame

### Community 85 - ".read"
Cohesion: 0.06
Nodes (11): Accessor, JadeRayTraceCallback, JadeTooltipCollectedCallback, ITooltip, IWailaClientRegistration, IWailaPlugin, IElement, WailaPlugin (+3 more)

### Community 87 - "CrisisView"
Cohesion: 0.11
Nodes (13): BloodView, CatchView, EmberView, PinchView, PressView, RiseView, CrisisView, HungerView (+5 more)

### Community 90 - "Network"
Cohesion: 0.14
Nodes (15): Network, Compress, GiveUp, HealthSync, LeaveProcedure, LookAtPanel, OpenManual, OpenProcedure (+7 more)

### Community 91 - "Truth"
Cohesion: 0.19
Nodes (3): TruthView, Senses, Truth

### Community 92 - "Bot.java"
Cohesion: 0.09
Nodes (10): Strain, CLOSTRIDIUM, MUCOR, PSEUDOMONAS, RESISTANT_STAPHYLOCOCCUS, STAPHYLOCOCCUS, STREPTOCOCCUS, VIBRIO (+2 more)

### Community 95 - "Contagion.java"
Cohesion: 0.07
Nodes (8): ISeasonState, SeasonHelper, Seasons, Loaded, Config, Climate, MedicalManualItem, VitalMonitorItem

### Community 97 - "render"
Cohesion: 0.08
Nodes (16): blur(), cloth(), environment(), job(), metal(), noise(), paste(), picture() (+8 more)

### Community 100 - "Phase"
Cohesion: 0.33
Nodes (6): Phase, JUDGING, LEAVING, OVER, PLAYING, WAITING

### Community 102 - "along_curve"
Cohesion: 0.33
Nodes (3): along_curve(), curve(), hose()

### Community 104 - ".begin"
Cohesion: 0.15
Nodes (7): Frame, BUTTON, BUTTON_LIT, GLASS, HEADER, PLATE, WELL

### Community 108 - "random"
Cohesion: 0.14
Nodes (13): ball(), crystal(), drops(), flames(), frame(), glass(), grid(), orb() (+5 more)

### Community 113 - "smooth"
Cohesion: 0.40
Nodes (3): bevel(), lamp(), smooth()

### Community 114 - ".spread"
Cohesion: 0.09
Nodes (10): MuscleView, BalanceView, RubView, StillView, StretchView, Muscle, Balance, Rub (+2 more)

### Community 116 - ".eased"
Cohesion: 0.05
Nodes (4): DrainProcedure, SawProcedure, SurgeryProcedure, TransfuseProcedure

### Community 159 - "Kind"
Cohesion: 0.17
Nodes (12): Kind, BLAST, BLUNT, BURN, ELECTRIC, FALL, FROST, HUNGER (+4 more)

### Community 160 - "Part"
Cohesion: 0.21
Nodes (5): Part, EQUIPMENT, INSTRUCTIONS, MEDICINES, PROCEDURES

### Community 162 - "Kind"
Cohesion: 0.29
Nodes (5): Kind, BACTERIUM, FUNGUS, PARASITE, VIRUS

### Community 163 - "Layer"
Cohesion: 0.33
Nodes (5): Layer, BONES, MUSCLE, ORGANS, SKIN

### Community 164 - "BodyModel"
Cohesion: 0.31
Nodes (3): BodyModel, Group, Quad

### Community 168 - "Perception.java"
Cohesion: 0.06
Nodes (9): Memories, BrainState, Lobe, BRAINSTEM, CEREBELLUM, FRONTAL, OCCIPITAL, PARIETAL (+1 more)

### Community 169 - "Page"
Cohesion: 0.40
Nodes (4): Page, LABS, RECORD, VITALS

### Community 170 - "Mirror"
Cohesion: 0.11
Nodes (8): MindView, DarkView, FocusView, MirrorView, Mind, Dark, Focus, Mirror

### Community 171 - "Effect"
Cohesion: 0.12
Nodes (16): Effect, ARTERY, BLOOD, BONE, COMPRESSION, COUGH, EYE, HEAD (+8 more)

## Knowledge Gaps
- **570 isolated node(s):** `HOLD`, `TUNNEL`, `BLUR`, `TWIN`, `SPLIT` (+565 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1261 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **95 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `HealthState` connect `HealthState` to `HealthState`, `Treatment`, `HealthScreen`, `Condition`, `PerfuseProcedure`, `DeathCause`, `Illness`, `MinigameScreen`, `MedicalEvent`, `MonitorSlot.java`, `Waves`, `NeurostimulateProcedure`, `ClientEvents.java`, `HealthGameTests.java`, `.mark`, `Contagion.java`, `Procedure`, `Showcase.java`, `net.minecraft.server.level.ServerPlayer`, `BodyRenderer`, `HealthState`, `.steps`, `net.minecraft.client.gui.GuiGraphics`, `ExtractProcedure`, `WoundLayer.java`, `SplintProcedure`, `SutureProcedure`, `ProsthesisProcedure`, `net.minecraft.world.phys.Vec3`, `Workspace`, `EpisodeHud`, `DefibrillateProcedure`, `.mark`, `Episode`, `MedicalRecord`, `.read`, `.blood`, `ExamineProcedure`, `WrapProcedure`, `Network`, `Bot.java`, `Contagion.java`, `Effect`, `.worst`, `Manual`, `Vfx.java`, `.eased`, `Perception.java`?**
  _High betweenness centrality (0.127) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `Treatment` (e.g. with `.ceiling()` and `.stimulate()`) actually correct?**
  _`Treatment` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `HOLD`, `TUNNEL`, `BLUR` to the rest of the system?**
  _570 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `HealthState` be split into smaller, more focused modules?**
  _Cohesion score 0.07741046831955922 - nodes in this community are weakly interconnected._
- **Why does `Procedure` connect `Procedure` to `HealthState`, `Treatment`, `DiagnoseProcedure`, `PerfuseProcedure`, `MinigameScreen`, `NeurostimulateProcedure`, `.alpha`, `HealthGameTests.java`, `.playUi`, `.mark`, `BodyPart`, `Showcase.java`, `net.minecraft.server.level.ServerPlayer`, `.steps`, `ExtractProcedure`, `SplintProcedure`, `SutureProcedure`, `Bot`, `Cue`, `ProsthesisProcedure`, `Workspace`, `HealthState`, `DefibrillateProcedure`, `.mark`, `ExamineProcedure`, `WrapProcedure`, `Network`, `Bot.java`, `.eased`?**
  _High betweenness centrality (0.084) - this node is a cross-community bridge._
- **Should `Treatment` be split into smaller, more focused modules?**
  _Cohesion score 0.020202020202020204 - nodes in this community are weakly interconnected._
- **Why does `Treatment` connect `Treatment` to `HealthState`, `HealthScreen`, `PerfuseProcedure`, `Illness`, `MinigameScreen`, `MonitorSlot.java`, `NeurostimulateProcedure`, `ClientEvents.java`, `HealthGameTests.java`, `.mark`, `Procedure`, `Showcase.java`, `net.minecraft.server.level.ServerPlayer`, `net.minecraft.world.item.ItemStack`, `HealthState`, `.steps`, `ExtractProcedure`, `SplintProcedure`, `SutureProcedure`, `ProsthesisProcedure`, `.treat`, `HealthState`, `DefibrillateProcedure`, `.mark`, `.blood`, `ExamineProcedure`, `WrapProcedure`, `Network`, `Bot.java`, `Contagion.java`, `SplintGame`, `Effect`, `.entry`, `Vfx.java`, `.eased`, `Perception.java`?**
  _High betweenness centrality (0.081) - this node is a cross-community bridge._