# Graph Report - Catastrophic  (2026-12-30)

## Corpus Check
- 595 files · ~260,017 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 13 file(s) not represented in the graph (top: (none) 2, .properties 2, .bbmodel 2)

## Summary
- 4229 nodes · 14579 edges · 180 communities (84 shown, 96 thin omitted)
- Extraction: 87% EXTRACTED · 13% INFERRED · 0% AMBIGUOUS · INFERRED: 1859 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `d769203b`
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
- Network.java
- MedicalEvent
- MonitorSlot.java
- Bot.java
- Waves
- NeurostimulateProcedure
- ClientEvents.java
- body_art.py
- prop_art.py
- Forgetting
- .alpha
- HealthGameTests.java
- .playUi
- .mark
- Catastrophic
- sound_art.py
- ManualScreen
- Contagion.java
- Procedure
- BodyPart
- Showcase.java
- place
- .tick
- TreePlant.java
- net.minecraft.server.level.ServerPlayer
- Overview
- DropsTooltip.java
- Sense
- net.minecraft.world.entity.player.Player
- BodyRenderer
- room
- javax.annotation.Nullable
- HealthState
- EpisodeHud
- .add
- net.minecraft.client.gui.GuiGraphics
- .eased
- WoundLayer.java
- band
- .create
- PerfuseGame
- Vitals
- IWailaClientRegistration
- Block
- CultureGame
- SplintProcedure
- SutureProcedure
- Bot
- Cue
- ProsthesisProcedure
- .steps
- Finding
- MinigameScreen
- Work
- EpisodeHud
- .limb
- DefibrillateProcedure
- Perception
- scene_art.py
- net.minecraft.world.item.Item
- ManualPages
- Hold
- lathe
- Treatment
- Episode
- MedicalRecord
- .polyline
- .read
- .blood
- Rise
- ExamineProcedure
- WrapProcedure
- Network
- Truth
- CultureProcedure
- SutureGame
- ServerEvents.java
- TreeFeature.java
- render
- .registerProcedures
- .entry
- Phase
- write
- along_curve
- Overlay
- Frame
- net.minecraftforge.eventbus.api.SubscribeEvent
- Catch
- Vfx.java
- random
- Finds
- smooth
- CrisisView
- aed_guide
- SurgeryProcedure
- Kind
- Part
- electrode
- Kind
- Layer
- BodyModel
- syringe_glass
- Perception.java
- Lapse
- Mirror
- Effect
- Loading
- Breathe
- branch

## God Nodes (most connected - your core abstractions)
1. `HealthState` - 399 edges
2. `Treatment` - 234 edges
3. `BodyPart` - 198 edges
4. `HealthGameTests` - 109 edges
5. `Procedure` - 106 edges
6. `Draw` - 105 edges
7. `room()` - 103 edges
8. `band()` - 95 edges
9. `noise()` - 94 edges
10. `Condition` - 86 edges

## Surprising Connections (you probably didn't know these)
- `Layout (`src/main/java/com/catastrophic`)` --references--> `MedicalRecord`  [INFERRED]
  CLAUDE.md → src/main/java/com/catastrophic/health/MedicalRecord.java
- `What the player sees` --references--> `MedicalRecord`  [INFERRED]
  Overview.md → src/main/java/com/catastrophic/health/MedicalRecord.java
- `Layout (`src/main/java/com/catastrophic`)` --references--> `DeathCause`  [INFERRED]
  CLAUDE.md → src/main/java/com/catastrophic/health/DeathCause.java
- `Layout (`src/main/java/com/catastrophic`)` --references--> `Dosage`  [INFERRED]
  CLAUDE.md → src/main/java/com/catastrophic/health/Dosage.java
- `Layout (`src/main/java/com/catastrophic`)` --references--> `Lobe`  [INFERRED]
  CLAUDE.md → src/main/java/com/catastrophic/health/Lobe.java

## Import Cycles
- None detected.

## Communities (180 total, 96 thin omitted)

### Community 2 - "Treatment"
Cohesion: 0.02
Nodes (98): Treatment, AED, AIRWAY_TUBE, ALBENDAZOLE, AMIODARONE, AMOXICILLIN, AMPHETAMINE, AMPHOTERICIN (+90 more)

### Community 3 - "DiagnoseProcedure"
Cohesion: 0.09
Nodes (11): DiagnoseProcedure, Button, BYPASS, DEGAUSS, FLUSH, PURGE, RUN, STERILIZE (+3 more)

### Community 5 - "Drug"
Cohesion: 0.04
Nodes (45): Drug, ALBENDAZOLE, AMIODARONE, AMOXICILLIN, AMPHETAMINE, AMPHOTERICIN, ANALGESIC, ANTIHISTAMINE (+37 more)

### Community 6 - "gen_assets.py"
Cohesion: 0.10
Nodes (16): draw_vignette(), ingredient(), save_json(), shape(), write_damage_types(), write_items(), write_recipes(), write_sounds() (+8 more)

### Community 7 - "Condition"
Cohesion: 0.03
Nodes (64): Condition, ADRENALINE, AIRWAY_BURN, AMNESIA, APHASIA, ARRHYTHMIA, AXONAL_INJURY, BLEEDING (+56 more)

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
Cohesion: 0.08
Nodes (27): alarm(), aura(), backwards(), blood_rush(), chant(), defib_ready(), endless(), env() (+19 more)

### Community 13 - "math"
Cohesion: 0.14
Nodes (30): axes(), beat(), bleeding(), bone(), breath(), crises(), days(), doses() (+22 more)

### Community 14 - "Illness"
Cohesion: 0.13
Nodes (9): Illness, ASPERGILLOSIS, CHOLERA, INFLUENZA, MALARIA, RABIES, SALMONELLA, TETANUS (+1 more)

### Community 15 - "Network.java"
Cohesion: 0.05
Nodes (22): Minigame, AED, CULTURE, DEFIBRILLATE, DIAGNOSE, DRAIN, EXAMINE, EXTRACT (+14 more)

### Community 16 - "MedicalEvent"
Cohesion: 0.06
Nodes (33): MedicalEvent, ARTERY_TORN, BONE_BROKEN, CARDIAC_ARREST, CONCUSSED, COUGHED, COUGHED_BLOOD, COUGHED_WATER (+25 more)

### Community 17 - "MonitorSlot.java"
Cohesion: 0.06
Nodes (6): CuriosApi, Curio, Loaded, HealthCapability, MonitorSlot, Wrist

### Community 18 - "Bot.java"
Cohesion: 0.07
Nodes (3): ReduceProcedure, TransfuseProcedure, TrepanProcedure

### Community 22 - "body_art.py"
Cohesion: 0.09
Nodes (26): bandage(), clamp(), faces(), hash_of(), materials(), buckle(), section(), steel() (+18 more)

### Community 23 - "prop_art.py"
Cohesion: 0.10
Nodes (46): along(), bag(), ball(), blend(), box(), buckle(), bumpy(), burr() (+38 more)

### Community 25 - ".alpha"
Cohesion: 0.05
Nodes (9): AedGame, DefibrillateGame, ExtractGame, ProsthesisGame, ReduceGame, SawGame, SurgeryGame, TransfuseGame (+1 more)

### Community 26 - "HealthGameTests.java"
Cohesion: 0.03
Nodes (11): FakePlayer, Strain, CLOSTRIDIUM, MUCOR, PSEUDOMONAS, RESISTANT_STAPHYLOCOCCUS, STAPHYLOCOCCUS, STREPTOCOCCUS (+3 more)

### Community 27 - ".playUi"
Cohesion: 0.05
Nodes (12): History, Series, BLOOD, HEART_RATE, OXYGEN, PRESSURE, TEMPERATURE, Memories (+4 more)

### Community 28 - ".mark"
Cohesion: 0.10
Nodes (3): InjectProcedure, Bubble, IntubateProcedure

### Community 29 - "Catastrophic"
Cohesion: 0.22
Nodes (8): Catastrophic, Commands (operators), Crafting, Developing, Difficulty, Found, not made, Playing, Things worth knowing

### Community 30 - "sound_art.py"
Cohesion: 0.08
Nodes (26): centrifuge(), clamp(), click(), crackle(), defib_shock(), dial(), film(), finish() (+18 more)

### Community 33 - "Contagion.java"
Cohesion: 0.10
Nodes (5): ISeasonState, SeasonHelper, Seasons, Loaded, Hydration

### Community 36 - "Procedure"
Cohesion: 0.05
Nodes (42): ClientEvents, Air, Blood, Muscle, ModSounds, Stage, ADVISE, ANALYZE (+34 more)

### Community 37 - "BodyPart"
Cohesion: 0.09
Nodes (14): BodyPart, ABDOMEN, HEAD, LEFT_FOOT, LEFT_FOREARM, LEFT_SHIN, LEFT_THIGH, LEFT_UPPER_ARM (+6 more)

### Community 39 - "place"
Cohesion: 0.11
Nodes (35): artery_burst(), autopilot(), blood_spurt(), bone_crack(), book_close(), bubbles(), compression(), crunch() (+27 more)

### Community 42 - "net.minecraft.server.level.ServerPlayer"
Cohesion: 0.06
Nodes (13): Compress, ProcedureEnded, Contagion, Fight, Hands, Records, End, ABANDONED (+5 more)

### Community 43 - "Overview"
Cohesion: 0.13
Nodes (10): Difficulty, Episodes, How it runs, Not in the mod yet, Other mods, Overview, Surroundings, The body (+2 more)

### Community 44 - "DropsTooltip.java"
Cohesion: 0.21
Nodes (3): DropsTooltip, Listener, Registration

### Community 45 - "Sense"
Cohesion: 0.06
Nodes (34): Sense, AURA, BEAT, BLIND, BLUR, DIVE, DRAIN, DROSTE (+26 more)

### Community 46 - "net.minecraft.world.entity.player.Player"
Cohesion: 0.09
Nodes (6): AbstractContainerMenu, MedicalItem, MedicalManualItem, ToolItem, VitalMonitorItem, Manual

### Community 48 - "room"
Cohesion: 0.13
Nodes (28): breath_behind(), breath_in(), breath_out(), choke(), cough(), flash_out(), gag(), gas() (+20 more)

### Community 49 - "javax.annotation.Nullable"
Cohesion: 0.20
Nodes (8): Organ, HEART, KIDNEYS, LEFT_LUNG, LIVER, RIGHT_LUNG, SPINE, STOMACH

### Community 50 - "HealthState"
Cohesion: 0.05
Nodes (11): Adding things, How one thing leads to another, HealthState, Source, Taken, LimbState, Physiology, Forecast (+3 more)

### Community 52 - ".add"
Cohesion: 0.08
Nodes (4): Pixels, Scatter, View, Sprite

### Community 53 - "net.minecraft.client.gui.GuiGraphics"
Cohesion: 0.07
Nodes (3): Draw, Cmi, DiagnoseGame

### Community 55 - "WoundLayer.java"
Cohesion: 0.06
Nodes (4): Registration, Hearing, WoundLayer, Armor

### Community 56 - "band"
Cohesion: 0.13
Nodes (20): balance(), band(), book_open(), buzzer(), defib_charge(), drill(), footfall(), frost_crackle() (+12 more)

### Community 57 - ".create"
Cohesion: 0.12
Nodes (4): DarkView, Dark, Balance, Still

### Community 59 - "Vitals"
Cohesion: 0.17
Nodes (5): EmberView, Ember, Senses, Vitals, Respond

### Community 60 - "IWailaClientRegistration"
Cohesion: 0.21
Nodes (4): IWailaClientRegistration, IWailaPlugin, WailaPlugin, JadePlugin

### Community 61 - "Block"
Cohesion: 0.20
Nodes (4): Block, Block, Gap, Painter

### Community 62 - "CultureGame"
Cohesion: 0.15
Nodes (3): CultureGame, Dots, InjectGame

### Community 64 - "SutureProcedure"
Cohesion: 0.15
Nodes (5): SutureProcedure, Step, IN, OUT, TIGHTEN

### Community 66 - "Cue"
Cohesion: 0.06
Nodes (36): Cue, BEAT, BUBBLE, BURST, CAPTURED, CHARGING, CLAMPED, CLICK (+28 more)

### Community 68 - ".steps"
Cohesion: 0.06
Nodes (15): Page, LABS, RECORD, VITALS, Phantoms, Habit, APPROACH, HISS (+7 more)

### Community 69 - "Finding"
Cohesion: 0.12
Nodes (14): Echo, Finding, DISLOCATION, FRACTURE, HEMATOMA, HEMOTHORAX, INFECTION, INTERNAL_BLEEDING (+6 more)

### Community 70 - "MinigameScreen"
Cohesion: 0.04
Nodes (10): ExamineGame, MinigameScreen, NeurostimulateGame, Workspace, Setting, Waves, Channel, BREATH (+2 more)

### Community 71 - "Work"
Cohesion: 0.50
Nodes (4): Work, DONE, LEFT, RUINED

### Community 72 - "EpisodeHud"
Cohesion: 0.13
Nodes (7): Catastrophic, Commands, graphify, Layout (`src/main/java/com/catastrophic`), Rules, Crisis, Moves

### Community 74 - "DefibrillateProcedure"
Cohesion: 0.06
Nodes (9): PadsView, AedProcedure, DefibrillateProcedure, Key, DISARM, GAIN, MODE, SYNC (+1 more)

### Community 76 - "scene_art.py"
Cohesion: 0.10
Nodes (43): canvas(), disc(), over(), panel(), cavity(), chest(), console(), culture() (+35 more)

### Community 77 - "net.minecraft.world.item.Item"
Cohesion: 0.25
Nodes (3): ICuriosItemHandler, GroundPlant, ModPlants

### Community 79 - "Hold"
Cohesion: 0.16
Nodes (7): AirView, CoughView, HoldView, SwallowView, Cough, Hold, Swallow

### Community 80 - "lathe"
Cohesion: 0.10
Nodes (11): flow(), lathe(), machine_part(), outlined(), pipe(), pipe_way(), rubber_pad(), syringe_front() (+3 more)

### Community 82 - "Episode"
Cohesion: 0.05
Nodes (44): Episode, ANAPHYLAXIS, ANGINA, ARTERIAL_SPURT, Cause, CHOKING, CRAMP, DELIRIUM (+36 more)

### Community 83 - "MedicalRecord"
Cohesion: 0.14
Nodes (12): What the player sees, MedicalRecord, Entry, Kind, CONDITION, CRISIS, EVENT, EXAMINATION (+4 more)

### Community 84 - ".polyline"
Cohesion: 0.09
Nodes (4): DrainGame, IntubateGame, Props, WrapGame

### Community 85 - ".read"
Cohesion: 0.14
Nodes (6): Accessor, JadeRayTraceCallback, JadeTooltipCollectedCallback, ITooltip, IElement, JadeView

### Community 86 - ".blood"
Cohesion: 0.15
Nodes (3): ManualPages, Placed, Dosage

### Community 87 - "Rise"
Cohesion: 0.16
Nodes (7): BloodView, PinchView, PressView, RiseView, Pinch, Press, Rise

### Community 90 - "Network"
Cohesion: 0.20
Nodes (10): Network, GiveUp, HealthSync, LookAtPanel, OpenManual, PressWound, ShowEffect, Sip (+2 more)

### Community 95 - "ServerEvents.java"
Cohesion: 0.04
Nodes (13): Straying, Config, Hardship, Journey, AYAHUASCA, DIMETHYLTRYPTAMINE, DRAGONFLY, IBOGAINE (+5 more)

### Community 97 - "render"
Cohesion: 0.08
Nodes (16): blur(), cloth(), environment(), job(), metal(), noise(), paste(), picture() (+8 more)

### Community 98 - ".registerProcedures"
Cohesion: 0.24
Nodes (7): LeaveProcedure, OpenProcedure, ProcedureInput, ProcedureOpened, ProcedureVitals, ReadRecord, Input

### Community 99 - ".entry"
Cohesion: 0.28
Nodes (3): Page, Spread, Target

### Community 100 - "Phase"
Cohesion: 0.33
Nodes (6): Phase, JUDGING, LEAVING, OVER, PLAYING, WAITING

### Community 101 - "write"
Cohesion: 0.22
Nodes (5): cover(), engrave(), paper(), procedure(), write()

### Community 102 - "along_curve"
Cohesion: 0.33
Nodes (3): along_curve(), curve(), hose()

### Community 104 - "Frame"
Cohesion: 0.25
Nodes (7): Frame, BUTTON, BUTTON_LIT, GLASS, HEADER, PLATE, WELL

### Community 105 - "net.minecraftforge.eventbus.api.SubscribeEvent"
Cohesion: 0.04
Nodes (3): WristScreens, CatastrophicCommand, ServerEvents

### Community 108 - "random"
Cohesion: 0.15
Nodes (13): ball(), crystal(), drops(), flames(), frame(), glass(), grid(), orb() (+5 more)

### Community 113 - "smooth"
Cohesion: 0.40
Nodes (3): bevel(), lamp(), smooth()

### Community 114 - "CrisisView"
Cohesion: 0.14
Nodes (10): CrisisView, MuscleView, BalanceView, HungerView, RubView, StillView, StretchView, Hunger (+2 more)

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

### Community 168 - "Perception.java"
Cohesion: 0.07
Nodes (8): Mind, Lobe, BRAINSTEM, CEREBELLUM, FRONTAL, OCCIPITAL, PARIETAL, TEMPORAL

### Community 170 - "Mirror"
Cohesion: 0.18
Nodes (5): MindView, FocusView, MirrorView, Focus, Mirror

### Community 171 - "Effect"
Cohesion: 0.13
Nodes (15): Effect, ARTERY, BLOOD, BONE, COMPRESSION, COUGH, EYE, HEAD (+7 more)

## Knowledge Gaps
- **571 isolated node(s):** `VITALS`, `LABS`, `RECORD`, `HOLD`, `TUNNEL` (+566 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1266 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **96 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `HealthState` connect `HealthState` to `HealthState`, `.part`, `Treatment`, `DiagnoseProcedure`, `HealthScreen`, `Condition`, `PerfuseProcedure`, `DeathCause`, `Illness`, `Network.java`, `MedicalEvent`, `MonitorSlot.java`, `Bot.java`, `Waves`, `NeurostimulateProcedure`, `ClientEvents.java`, `HealthGameTests.java`, `.playUi`, `.mark`, `Contagion.java`, `Procedure`, `BodyPart`, `Showcase.java`, `.tick`, `net.minecraft.server.level.ServerPlayer`, `BodyRenderer`, `EpisodeHud`, `.eased`, `WoundLayer.java`, `SplintProcedure`, `SutureProcedure`, `ProsthesisProcedure`, `.steps`, `MinigameScreen`, `.limb`, `DefibrillateProcedure`, `Episode`, `MedicalRecord`, `.read`, `.blood`, `WrapProcedure`, `ServerEvents.java`, `net.minecraftforge.eventbus.api.SubscribeEvent`, `Vfx.java`, `SurgeryProcedure`, `Perception.java`?**
  _High betweenness centrality (0.160) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `Treatment` (e.g. with `.ceiling()` and `.stimulate()`) actually correct?**
  _`Treatment` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `VITALS`, `LABS`, `RECORD` to the rest of the system?**
  _571 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `HealthState` be split into smaller, more focused modules?**
  _Cohesion score 0.06555217831813577 - nodes in this community are weakly interconnected._
- **Why does `Procedure` connect `Procedure` to `HealthState`, `Treatment`, `DiagnoseProcedure`, `PerfuseProcedure`, `Network.java`, `Bot.java`, `NeurostimulateProcedure`, `.alpha`, `HealthGameTests.java`, `.playUi`, `.mark`, `BodyPart`, `Showcase.java`, `net.minecraft.server.level.ServerPlayer`, `HealthState`, `.eased`, `SplintProcedure`, `SutureProcedure`, `Bot`, `Cue`, `ProsthesisProcedure`, `.steps`, `MinigameScreen`, `.limb`, `DefibrillateProcedure`, `ExamineProcedure`, `WrapProcedure`, `CultureProcedure`, `.registerProcedures`, `SurgeryProcedure`?**
  _High betweenness centrality (0.086) - this node is a cross-community bridge._
- **Should `Treatment` be split into smaller, more focused modules?**
  _Cohesion score 0.019279393173198482 - nodes in this community are weakly interconnected._
- **Why does `Treatment` connect `Treatment` to `HealthState`, `DiagnoseProcedure`, `HealthScreen`, `PerfuseProcedure`, `Illness`, `Network.java`, `Bot.java`, `NeurostimulateProcedure`, `ClientEvents.java`, `HealthGameTests.java`, `.mark`, `Procedure`, `Showcase.java`, `.tick`, `net.minecraft.server.level.ServerPlayer`, `net.minecraft.world.entity.player.Player`, `HealthState`, `.eased`, `CultureGame`, `SplintProcedure`, `SutureProcedure`, `ProsthesisProcedure`, `.steps`, `MinigameScreen`, `.limb`, `DefibrillateProcedure`, `.blood`, `WrapProcedure`, `Network`, `.registerProcedures`, `.entry`, `Vfx.java`, `SurgeryProcedure`?**
  _High betweenness centrality (0.080) - this node is a cross-community bridge._