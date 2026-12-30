# Catastrophic

Minecraft 1.20.1 mod (Forge 47.x, Java 17, official Mojang mappings) that replaces health with a simulated body.
`Overview.md` explains what the mod does and how the systems hang together. `README.md` is for players.

## Commands

| Command | Does |
|---|---|
| `./gradlew build` | Builds the jar. Install the one without `-unobfuscated` |
| `./gradlew runGameTestServer` | Runs the tests in `gametest/HealthGameTests` |
| `./gradlew runClient -Pshowcase` | Opens every screen, saves pictures to `run/showcase/screenshots`, quits |
| `./gradlew build runGameTestServer runClient -Pshowcase --continue` | All of it in parallel, about six minutes |
| `./gradlew runClient -Pshowcase=12_,game_suture` | Only pictures whose name starts with one of these, faster |
| `./gradlew runClient -Pshowcase=play_` | A bot plays every minigame to its end through screen, mouse and network |
| `./gradlew runClient -Pshowcase=60_` | Measures what each journey and a concussion cost the graphics card at 2560x1440, in the log |
| `-PshowcaseRun=other` | Runs the showcase in `run/other`, so that several can run side by side |
| `python tools/gen_assets.py` | Regenerates textures, models, recipes, damage types, tags and sounds (needs Pillow, numpy and ffmpeg) |

After a change to a screen or minigame, run the showcase and look at the pictures.

## Layout (`src/main/java/com/catastrophic`)

- `health/`: the simulation. Knows nothing about networking, rendering or events; `Physiology.Surroundings.of` is the
  one place that reads the world. `HealthState` is the body, `Physiology.step` moves it 0.5 s on, `Trauma` turns damage
  into injuries, `Treatment` is what a medic can do, `Condition` is what the UI lists, `DeathCause` how it ends.
  `Strain` is what grows in a wound, `Illness` what takes the whole body. `Episode` is a crisis the player fights with a `Response`, `Lobe` the parts of the brain. `Journey` is a psychedelic. `Hardship` turns the world's difficulty into numbers (0 on
  Peaceful: the mod is off), `Climate` the place into warmth, wetness and air, `Dosage` is what a label says, `MedicalRecord` the log of one life.
- `crisis/`: the rules of every crisis, one `Crisis` per `Response`, by theme in `Air`, `Blood`, `Muscle` and `Mind`. Played by client and server alike.
- `procedure/`: the rules of every minigame, one `Procedure` each, without pictures.
- `server/ServerEvents`: damage in, consequences out (movement, chat, death, totems). `server/Sessions`: minigames in progress.
  `server/Crises`: plays crises again from the client's moves. `server/Records`: writes the medical record. `server/Contagion`: what is eaten, drunk, breathed in and bitten.
  `server/Hands`: hands that are gone. `server/Manual`: experience for the medical manual, in the player's persisted data.
- `network/Network`: full state sync every 10 ticks, treatment requests, minigame sessions. The server validates item, reach and body part, and
  plays every minigame and crisis itself from the player's movements. A request that is refused gets an answer if the client waits for one.
- `item/MedicalItem`: every treatment, with quality and uses of dressings. `item/ToolItem`: the syringe, which vials need.
- `item/MonitorSlot`: the slot above the off hand, added to the vanilla inventory menu. `client/WristScreens` draws it.
- `item/Hydration`: the water in food and drink. `client/DropsTooltip` shows it. `ModItems.PARTS`: what is only there to craft with.
- `world/`: wild plants (`ModPlants`, `GroundPlant`, `TreePlant`, `TreeFeature`). `server/Finds`: the manual in chests.
- `item/MedicalManualItem`: the chapters and what they cost. `client/ManualScreen`: the book, its cover and tabs. `client/ManualPages`: lays the text of a chapter out on pages.
- `compat/` and `client/JadeView`: Jade, Curios and Serene Seasons, only loaded if they are there. `src/api/`: their signatures, written by hand, to compile against. Not in the jar.
- `client/Perception` and `shaders/core/perception.*`: what a hurt brain does to the picture. `client/EpisodeHud`: measures the moves in a crisis and frames its picture.
  `client/episode/`: one `CrisisView` per crisis, on a 136x48 canvas. `client/RecordPage`: the medical record in the health panel.
  `client/Phantoms`: hallucinations. `client/Forgetting` and `server/Lapse`: memory loss. `client/Straying`: legs on a journey. `client/Memories`: captured frames for flashbacks.
  `client/Vfx`: Lodestone particles. `client/Hearing`: muffled sound.
- `client/Draw`: palette and every shape, in whole pixels (`Draw.pixels`). `client/BodyRenderer`: the body as separate limbs in four layers, `client/BodyModel` its skeleton and organs.
  `client/Waves`: live monitor traces. `client/History`: five-minute charts. `client/WoundLayer`: wounds and lost limbs on players in the world, and armor that knows about them.
- `client/minigame/`: `MinigameScreen` is the frame around every minigame (panels, input), `Workspace` the picture in the middle with one
  subclass per `Minigame`, `Cmi` the palette and small parts, `Props` the sprites.
- `Config`: everything that changes the game, set by the server. `ClientConfig`: only looks and sound. Both are edited in `client/minigame/SettingsScreen`, which finds the values of `Config` by itself.
- `gametest/`: tests, showcase, and `Bot`, which plays every minigame in both. Left out of the jar.

## Adding things

- **Item or treatment:** a constant in `Treatment`, then texture and recipe (`RECIPES`, own pattern and own ingredients) in `tools/gen_assets.py`, then text in
  `en_us.json`. The item registers itself.
- **Strain or illness:** a constant in `Strain` or `Illness`, what works against it (`Treatment` or `Illness.medicine`), bands in `DiagnoseProcedure.BANDS`, where it comes from (`Physiology` or
  `server/Contagion`), text under `strain.catastrophic.` or `illness.catastrophic.`, a line in the manual.
- **Part to craft with:** a name in `ModItems.PARTS`, texture and recipe in `tools/`, text. What is found instead of crafted goes into `FOUND`.
- **Setting:** a line in `Config` with a comment, which is its explanation on the screen, and its name under `config.catastrophic.<section>.<key>`.
- **Chapter of the manual:** treatments, items and minigames go into the lists in `MedicalManualItem` (not opiates), text under `manual.catastrophic.<part>.<chapter>.text`. Lines start with
  `# ` heading, `- ` point, `1. ` step, `! ` warning, `|a|b` table, `@name` drawing, `~A ` legend of the drawing, `>part.chapter` reference. Drawings in `tools/manual_art.py`, from pictures in `tools/figures`.
- **Psychedelic:** a constant in `Journey` with length, waves, rest and depths, its look in `Perception.journey`, a treatment and a drug. Not in the manual. A natural one also gets a plant in
  `ModPlants`, its pictures and model in `tools/plant_art.py` (in the style of vanilla plants, two looks each) and its biomes in `gen_assets.py` (`WILD`, `ON_TREES`).
- **Condition:** a constant in `Condition`, a 9x9 icon at the same position in `CONDITIONS` in `gen_assets.py`, text.
- **Cause of death:** a constant in `DeathCause` and a rule in `HealthState.deathCause()`, then run `gen_assets.py`. Text:
  `cause.catastrophic.*` and `death.attack.catastrophic.*` with and without `.player`.
- **Episode:** a constant in `Episode` with its response, pull, chance and both endings, text with `.won` and `.lost`, looks in `Perception`,
  text under `response.catastrophic.<name>`. A new `Response` needs a `Crisis` with its case in `Crisis.create`, a `CrisisView` with its case in `CrisisView.create`, pictures in `tools/episode_art.py`.
- **Vision effect:** a `Sense` in `Perception`, a uniform in both `perception.json` and `perception.fsh`.
- **Sound:** a constant in `ModSounds`, a recipe in `tools/sound_art.py`, a subtitle. Lines of the AED are recordings in `tools/voice`, made by `speak.ps1`.
- **Drug:** a constant in `Drug` with half-life, limit and onset, what it does and what too much of it does in `Physiology`, text. In `Drug.habit` if the body gets used to it, in `Drug.craved` if it misses it.
- **Particle:** a sprite in `tools/ui_art.py`, a type in `ModParticles`, its provider in `Vfx`.
- **Skeleton or organs:** edit `tools/models/*.bbmodel` in Blockbench, then run `gen_assets.py`. Group names are the enum names.
- **Minigame:** a constant in `Minigame`, a `Procedure` with its case in `Procedure.create`, a `Workspace` with its case in `Workspace.create`, text under
  `procedure.catastrophic.<name>`, a player in `Bot`, an entry in `Showcase`. Pictures in `tools/prop_art.py` and `tools/scene_art.py`.
- **New field in `HealthState` or `LimbState`:** add it to `save` and `load`, and give bodies saved without it a healthy default.

Tests fail if text, recipes or damage types are missing.

## Rules

- Generated files (textures, models, recipes and their advancements, damage types, damage tags, sounds) are changed in `tools/`, never by hand.
  `en_us.json` is written by hand.
- `Physiology.step` with `random == null` must stay free of chance, because `forecast` relies on it to name the cause when a player gives up.
- A `Procedure` may use only its input, its seed and `patient`. No clock, no other random, no `Math.sin`: client and server must get the same result.
- The same goes for a `Crisis`: only its moves, vitals and `random`, and that one from `begin` on, never in a constructor. A `CrisisView` only looks, and has its own `random`.
- After a change to `perception.*`, measure it with `-Pshowcase=60_`. No picture should cost more than 3 ms on a GTX 1060. What is the same for every pixel goes into `perception.vsh`.
- What only looks good (particles, blood level, animation) belongs in the `Workspace`, not in the `Procedure`.
- Minigames never change the system cursor and draw no hand. The cursor is the hand.
- Draw on `Draw.pixelated` canvases in whole pixels. Item textures are 16x16.
- Nothing in `ClientConfig` may make the game easier. Difficulty belongs to the world and the server's `Config`.
- Classes in `client/` may only be reached through `DistExecutor` or `Dist.CLIENT` subscribers. A dedicated server has to start.
- Keep the older `new ResourceLocation(ns, path)` and static `FMLJavaModLoadingContext.get()`: early 47.x has nothing newer.
- Camera sway and screen shake are multiplied by the vanilla `screenEffectScale` accessibility setting.
- Never tell the player what will happen or when. Text describes what is felt or seen now.
- The blend mode in `perception.json` must stay the vanilla one. Any other leaks into the vignette and turns the screen black.
- Players' capabilities have no invalidation listener: `PlayerEvent.Clone` still reads the old player.
- Vanilla members without access are found by their shape, not their name, so that they work in the released jar.
- Minigames end without score or grade, and readings (such as mL) stand on the instrument, not in the panel.
- Cryptic minigames are intended. Hints stay short and do not explain the trick.
- Inspired by *Casualties: Unknown*, but no text or assets from it. No red cross emblem, it is protected; the dressing uses green.
- A shortcut with a known limit gets a comment: `shortcut: <limit>, <when to upgrade>`.

## graphify

This project has a knowledge graph at graphify-out/ with god nodes, community structure, and cross-file relationships.

Rules:
- When graphify-out/graph.json exists, use the graph before your first grep, search or source-file read for a codebase question, and put this rule in every subagent prompt that explores code. For a precise structural lookup, run a terse `file:line` command — `graphify def NAME`, `graphify callers NAME` / `graphify callees NAME` (add `--depth 3` for callers of callers), `graphify chain FROM TO`, `graphify importers FILE`, `graphify tests NAME`, or `graphify outline FILE`; `callers` already cross-checks with rg, so do not grep again to confirm. Use `graphify query "<question>"` for a broad question about how a feature spans files. Read raw files only for the lines these commands point to. Use `graphify path "<A>" "<B>"` for relationships and `graphify explain "<concept>"` for focused concepts. When the answer is under a Markdown heading, `graphify section "<heading>"` prints that section's text, so the .md need not be opened. These return a scoped subgraph, usually much smaller than GRAPH_REPORT.md or raw grep output.
- If graphify-out/wiki/index.md exists, use it for broad navigation instead of raw source browsing.
- Read graphify-out/GRAPH_REPORT.md only for broad architecture review or when query/path/explain do not surface enough context.
- After modifying code, run `graphify update .` to keep the graph current (AST-only, no API cost).
- A committed graphify-out/graph.json is rewritten whole on every build, so a large diff to it in a pull request is expected. Do not flag it as churn or suggest skipping the graph rebuild or its hooks.
