# Overview

Catastrophic replaces Minecraft's health with a body. Damage becomes an injury to one of 13 body parts, and a simulation
decides twice a second what that injury leads to. Nothing in it is a hit point: a player dies of something specific. The vanilla hearts still show, but only follow the body as a whole (`HealthState.overall`).

## The body

**Parts.** Head, thorax, abdomen, and upper arm, forearm, thigh, shin and foot on each side. Each part has skin, muscle,
bleeding, burns, infection, dead tissue, fractures, dislocations and embedded fragments. It can be dressed, splinted, tied off or gone.

**Organs.** They sit inside a part and are reached by surgery.

| Organ | Without it |
|---|---|
| Heart | Weak pressure and unstable rhythm. At zero, death at once |
| Lungs (two) | Less air. A tear lets air into the chest, which collapses the lung |
| Liver | Toxins build up, blood stops clotting, drugs last longer |
| Kidneys | Toxins build up |
| Stomach | Food stops helping, and the belly gets infected |
| Spine | The legs stop |
| Brain | Concussion, bleeding and swelling in the skull, torn nerves, a leaking skull base, delirium, memory loss, aphasia, epilepsy, CTE |

**Lobes.** A blow to the head also hurts one or more lobes, and deep injuries leave scars. Each has its own symptoms.

| Lobe | Hurt |
|---|---|
| Frontal | Hands act on their own: hotbar jumps, swings |
| Parietal | Half of the view is missing or breaks into pieces, left and right swap now and then |
| Temporal | Voices, static, lost names |
| Occipital | Colours turn or fade, blind patches, motion becomes a row of stills |
| Cerebellum | The view tilts and swims, aim drifts, hands shake |
| Brainstem | Double vision, tunnel vision, shallow breath |

**Whole-body values.** Water, eyes, hearing, airway, water and fluid in the lungs, energy, time since the last sleep, stress, blood volume, clotting, heart rate and rhythm, blood pressure, breathing, oxygen, temperature, pain,
awareness, shock, toxins, immunity, sepsis, drug levels, opioid dependence, and a short rush of adrenaline that hides pain after a hit.

## How one thing leads to another

- **Open wound:** blood loss, then low pressure, then a starved brain. Left dirty: infection, fever, sepsis.
- **Tourniquet:** stops all bleeding past it. After 4 minutes muscle dies, after 7 dead tissue forms.
- **Dead tissue:** heals up to 30%. Past that it spreads and feeds infection until the limb is sawn off.
- **Burns:** skin that cannot close, infection, shock.
- **Torn lung and open chest:** air collects and squeezes lung and heart. Dress the chest, then drain it.
- **Cold:** blood stops clotting, hands shake, the heart loses its rhythm. Blood loss itself makes a body cold.
- **Shock:** the sum of blood loss, burns, pain, sepsis and cold. It climbs slowly and falls slowly. Warmth helps.
- **Head impacts:** the damage grows faster than the blow. Heavy ones make the brain swell for minutes, tear nerves or crack the skull base. A second
  one before the first has healed can start a bleed that shows nothing for minutes.
- **Arteries:** a deep cut can open one. It soaks through dressings and wants a tourniquet or stitches.
- **Drowning:** once the air is used up, water runs into the lungs, slowly while the throat is locked, fast in someone unconscious. On land it is
  coughed up, or pushed out by compressions. Minutes later the washed out lungs weep (edema), and what was in the water can start pneumonia,
  which feeds fever and sepsis and answers to the antibiotics for water germs.
- **No sleep** (`HealthState.awake`): from 2.25 days heavy eyes, blur and yawns. From 3.5 the eyes fall shut for a second or two (`Physiology.nod`, `HudOverlay.eyelids`), stress, weak immunity. From 5
  delirium, hallucinations and lost memory. From 7 seizures. From 8.5 the heart stumbles, from 9 the brain dies, by day 11 at the latest.
- **Water** (`HealthState.hydration`): leaves with breath, and faster with work, heat, fever, vomiting and blood. Below about half it weakens
  strength, immunity and pressure by degrees, then thickens the blood, then takes the kidneys and the mind. The drops above the hunger bar show it.
- **Blood pressure:** too low starves brain and kidneys and dims the view. Too high (stress, stimulants, too much fluid) brings headaches,
  nosebleeds, and in the end a stroke or a torn heart.
- **Infected wounds:** seven strains (`Strain`), seven drugs. Each strain grows, heats and rots at its own pace and answers to its own drugs. Over
  days it goes from a red edge to fever, moves on to the next part of the body, kills tissue and reaches the blood.
- **Frostbite:** hands and feet freeze first. Deep frost kills tissue, dead tissue gets infected.
- **Illnesses** (`Illness`): eight that take the whole body, from water, raw food, bites, insects, spores, dirt and other players. Each is silent
  first, then runs for days while the body learns to fight it, with its own fever and its own cure.
- **Drugs:** a level in the blood that arrives after its onset, fades with its half-life and does harm past its limit, each in its own way. Injected drugs
  are measured in mL (`Treatment.SYRINGE`), and the dose is whatever the medic drew up. They run from paracetamol to propofol and fentanyl.
  Of what is in the blood the monitor names the treatment it came from, not its family (`HealthState.taken`).
- **Tolerance:** each drug that `Drug.habit` names has a habit from 0 to 100 (`HealthState.habit`). It grows while the drug is in the blood, sinks when it is not, and takes up to
  65 % off every new dose, for journeys off their depth. The ones in `Drug.craved` are missed once they are gone: withdrawal shakes, hurts and weakens, without diazepam it brings
  seizures, without stimulants exhaustion. `drugs.addiction` sets how fast, 0 turns it off.
- **Hearing** (`HealthState.deafness`): slightly muffled, muffled, and from 90 on nothing at all (`client/Hearing`). It is back within about a minute.
- **CTE** grows only with the part of a blow that is hard, and never heals.
- **Psychedelics** (`Journey`) take stress and trauma away for a long time, and the picture for one to nearly three minutes a wave. Nine kinds, each with its own
  pictures. Some come in waves with quiet between them, each deeper than the last, and the sixth is the deepest there is.
  Every journey has a seed (`HealthState.tripSeed`) that decides how many waves it has, how long they are and what is in them. Now and then the legs walk on
  their own, also over edges (`client/Straying`, setting `drugs.psychedelicsWalk`).
  The seed also decides whether a journey brings panic (`HealthState.panicking`, setting `drugs.psychedelicPanic`): a racing heart, shaking hands, arms and legs
  without strength, and panic attacks even on the way. It fades with the drug and ends when none is left in the blood. Diazepam and dexmedetomidine hold it down.
  Dimethyltryptamine does the opposite: few pictures, no panic, and with amphetamine the feeling of being invincible (`HealthState.hubris`). The hearts are full and the pain is
  out of sight, while the body is as hurt and weak as before.
- **Leaving** changes nothing. The whole body is saved with the player, time stands still for it, and `ServerEvents` sends it to the client as soon as they are back. A test fills every
  field and compares, so a new one that is not saved is found.

## Episodes

An episode is a crisis the player fights in the world, without a screen. Each has a grip from 0 to 100 that sinks by
itself. The right response lifts it. Full means it passes, empty means it does its damage. Every one has a cause: an urge builds up while the
cause lasts and starts it when it is full. Low pressure brings faintness, thick blood a stroke, a hurt lobe vertigo. Choking comes from
eating and from nothing else. After one there are minutes of rest, and none starts while the player looks at the health panel or works in a minigame.

There are 20: spurting artery, panic, choking, drowning, nausea, nosebleed, cramp, chest pain, palpitations, seizure aura, migraine,
vertigo, faintness, stroke, allergic shock, low sugar, shivering, phantom pain, delirium, and fading while unconscious.

Each episode is a game of its own (`Response`, rules in `crisis`, pictures in `client/episode`), in a small pixel picture of the place in the body where it happens or in
the world itself: breathe along a line, cough when the throat opens, keep the mouth shut under water while the chest jerks, press on a wandering wound, pull against a cramp, turn against a rolling horizon, bring
a thrown view back, find the one real light, shut the eyes before the flash, mirror a hand that is gone. Friends can play along on the
patient by looking at them, and give compressions to someone without a pulse.

A lost episode is not over: `HealthState.aftermath` keeps its senses alive for minutes.

The game says how an episode feels, never what it is called or what comes after it.

## Difficulty

The world's own difficulty decides how hard the mod is (`Hardship`). Half of it goes into how deep an injury is, half into how fast it runs its course.

| Difficulty | Compared to Normal |
|---|---|
| Peaceful | The mod does nothing. Damage and hearts are vanilla |
| Easy | About a third |
| Normal | 1 |
| Hard | 2 |
| Hardcore | 4 |

Minigame margins follow it too, but less.

The first three days of a world are milder: on Easy they begin at 35% of its difficulty, on Normal at 45%, on Hard at 60%, in Hardcore at 75%. Each
day is harder than the one before, and the fourth has all of it.

- **Food** (`Nutrient`, `item/Nutrition`): sugar is burned by work, protein, iron and vitamin C by days. What each food holds is in the tags `catastrophic:nutrition/...`, how much follows from how filling it is.
  Without sugar the hands shake and the head goes light, without protein nothing heals and strength fades, without iron the blood is not made again, without vitamin C gums bleed and wounds open. `body.nutrition` sets how fast.

## Surroundings

`Climate` reads the place around a player. Biome, time of day, height, depth, shade, rain, water, fire and clothes move the body's temperature, and with Serene Seasons the time of year does too. Wet
clothes cool for a while after the water. The further from comfortable, the faster it goes (`Climate.push`): naked on a snowy plain it is a matter of minutes, in leather it is bearable by day. Whatever works with heat warms (`Climate.warmthOf`, and the block tag `catastrophic:heat_sources` for other mods), except torches. High up, deep underground and in the Nether there is less oxygen in the air: breathing gets faster, and
above a certain height that is no longer enough.

## Ways to die

| At once | Over time |
|---|---|
| Decapitation | Blood loss |
| Crushed skull | Sepsis |
| Broken neck | Shock |
| Crushed chest | Organ failure |
| Heart rupture | Burns |
| Torn apart by a blast | Hypothermia, overheating |
| | Cardiac arrest, suffocation, drowning, overdose, sleeplessness, dehydration, an illness, brain death |

Instant deaths need a very heavy hit, or a heart or chest that is already ruined. `instantDeath` and `dismemberment` in
`serverconfig/catastrophic-server.toml` turn instant deaths and lost limbs in combat off. A single hit of 60 or more half
hearts, the void and `/kill` always kill.

## Treatment

94 treatment items, a syringe, a monitor, a manual, and five things done by hand. Most open a minigame, and its result sets how well the treatment works.
What goes in the mouth (`Treatment.byMouth`) is eaten from the hand like food, without monitor or panel.
A medic who is hurt, tired, cold, drowsy, in withdrawal or brain damaged gets narrower margins in every minigame (`Steadiness`). Injuries of the
arm that holds the tool count most.

| Minigame | Used for | What is hidden |
|---|---|---|
| Wrap | Dressings, tourniquet, bruise kit, burn gel | How fast the cloth can follow. Rushed, it sits badly and works less |
| Inject | Vials, with a syringe | How many mL are right (only the scale on the glass tells how many there are), the air in the barrel, and a vein that only shows on a heartbeat |
| Reduce | Dislocations | Direction and speed of the swing |
| Extract | Fragments | The channel is dark and narrows |
| Suture | Open wounds | Every stitch wants a different tension |
| Defibrillate | Fibrillation, a heart that is too fast or too slow | Where the pads go (it does not say when they are wrong, they burn), the right energy, whether to wait for a beat (SYNC), how much current catches a slow heart (PACE), and when not to shock |
| AED | Fibrillation | Nothing: it speaks, and refuses pads in the wrong place. But nobody may touch the patient while it listens |
| Culture | Naming the germ behind an infection | Which shape in the microscope is which |
| Intubate | A closed throat | The way past the tongue, and that the cords open only with the breath |
| Trepan | Bleeding in the skull | Depth. Dust, sound and torque tell the layers apart |
| Neurostimulate | Brain damage | Every knob moves two things |
| Surgery | Organs, internal bleeding | Vessels must be clamped in the order they spurt |
| Saw | Amputation | In bone the blade only cuts one way, and jams under pressure |
| Splint | Fractures | Which two of six boards fill the limb, and that every strap pulls on its neighbours |
| Drain | Blood or air in the chest | When the tube is through. Water level, air pockets and breath need care at once |
| Prosthesis | Lost limbs | Rings drag each other along. Where the weight falls shows only under load |
| Examine | Finding what cannot be seen | Every kind of injury has its own echo |
| Diagnose | The full-scale examination: the name of every strain and illness. Only for the badly hurt or ill | Balance a centrifuge, lay a line through a graph and read it, count and calculate, compare patterns, all while the chamber warms up. Half of the buttons ruin the sample |
| Transfuse | Blood loss | How fast this patient can take it. Only the reaction shows it |
| Perfuse | A heart that nothing else starts, deep cold, poison | Everything: the way through the pipes, what each unmarked dial moves, the pause between beats, and the order to shut it down |

All of them share one frame, the medical interface: patient, vitals (numbers only with a monitor) and how fit the medic is on
the left, the workspace in the middle, the objective, progress and stages on the right, controls below. No score at the end: the
screen closes on the patient, who shows how it went. How well a splint or prosthesis was fitted (`LimbState.fit`) decides how well the limb works.

The gear in the header, or the mod list, opens the player's own settings: reduced effects, camera movement, sound volume, breathing and heartbeat sounds, Fahrenheit, persistent instructions. The second page has everything that
changes the game, about 50 values from the difficulty to the chance of choking. It belongs to the server (`Config`), which Forge sends to every client that joins and
`Network.sendRules` to everyone when the file changes. It always wins: `players.mayReduceEffects` can even take the players' own reductions away. Only the owner of a single-player world can change it there; a dedicated server has its file.
The mouse cursor always stays the player's own, and no hand is drawn. Everything is drawn in whole pixels on a 244x190 canvas (`Draw.pixelated`), so nothing blurs when it moves.

Walking away after the first cut costs the item and leaves a wound. Bad work does harm of its own, more the worse it was and the riskier the
treatment (`Treatment.malpractice`, `Minigame.risk`).

**Dressings** have a quality in percent, rolled when they are made. It sets how well they cover and how often they can be used, up to 8 times.
**Drugs** come in vials and need a syringe, which wears out. The label says how much at a time and how long to wait (`Dosage`).
**Examining** needs the monitor, and does not always give a clear answer: a weak echo is only probably something, or one of two things.

**The medical manual** (`MedicalManualItem`, `ManualScreen`, `ManualPages`) is a bound book in four parts: instructions and equipment for everybody, and a chapter for each procedure
and each medicine except opiates. It has drawings, diagrams, tables, recipes and curves of blood levels, which come from the simulation itself. A chapter opens once its reader has gained enough experience points in all their lives (`server/Manual`). Spending points or dying
closes nothing. Only `/catastrophic reset manual` does. It says nothing about psychedelics. Nobody starts with it and nobody can craft it: `server/Finds` puts
it into some chests of villages, pillager outposts and woodland mansions.

**Wild plants** (`world/`): what psychedelics are made of in nature grows where it does in the real world, on the ground (`GroundPlant`) or on trees (`TreePlant`),
where it hangs from leaves or grows beside the bark and looks different in each place. They are drawn like vanilla plants, in `tools/plant_art.py`.
**Parts** (`ModItems.PARTS`): what medicine is built from, such as surgical steel, needles, vials and circuit boards.

**Making do** (`item/Improvised`). Ordinary things stand in for medical ones when those are not in the bag. How good they are follows from the thing, its wear, the rain and what else is carried: string for a splint,
a stick to twist a strap. The minigame stays the same, the result is multiplied by it, and dirt comes with it. The tray shows what fits the chosen part. `body.improvisation` sets how good, 0 turns it off. Other mods and packs
can add belts and spirits through the item tags `catastrophic:improvised/belts` and `catastrophic:improvised/spirits`.

**Herbs** (`world/HerbPlant`). Six of them grow wild and can be sown with a sprig of themselves. What is made of them is weaker than a drug, and its strength differs each time (`Treatment.sprig`).

## What the player sees

- **Vital Monitor:** worn in its own slot above the off hand. Without it, treating someone shows only their skin, open wounds and
  what the fingers feel, and there is no trace above the hearts.
- **Health panel (`H`, with a monitor):** live heart, pulse and breath traces, gauges, five-minute charts and drug levels on the left. In the
  middle, the player's own skin as a body that turns, with layers for skin, muscle, bones and organs, and what the
  patient does right now. It never says what comes next. The chosen part and the medical items on the right. Further pages on the left: Labs, with
  more readings, and Record, the log of everything that happened in this life (`MedicalRecord`). It is empty again after death.
- **HUD:** hearts, above them pulse, blood and awareness, an orb for the temperature between hearts and food, drops of water above the food, a small figure with the hurt parts, and condition icons.
- **Vision:** one shader with 33 effects, from tunnel vision and double vision to a frozen picture and a migraine's zigzag. Conditions,
  lobes and episodes each ask for their own mix. Journeys and blur are painted on a canvas of at most a million pixels and laid over the picture, and what is the same for every pixel is
  worked out in the vertex shader, because a full screen of it is more than most graphics cards can do. `-Pshowcase=60_` measures it.
- **World:** wounds, dressings and missing limbs show on players: a limb ends where it was cut, armor and all. A hand that is gone holds nothing, and
  the other one takes over (`server/Hands`). Blood drips, spurts with the pulse and stains the ground, breath
  shows in the cold, dead tissue gives off a haze.
- **Hallucinations** (`Phantoms`): creatures and sounds that only one client knows about, made from vanilla ones. They fall apart when touched.
- **Memory** (`Forgetting`, `Lapse`): names, then pictures of items, friends' names and parts of the HUD are gone for minutes. In a lapse the picture goes dark, the player's
  own legs walk on by themselves (nobody is moved by the server, and never over an edge or into fire), and the server mixes up the bag.
- **Flashbacks** (`Memories`): the client keeps small pictures of what was really on screen, most of them of bad moments, and throws one of them back, blurred and slow, with
  nothing to do about it.
- **Unconscious** the screen is black, all of it, whatever else is drawn.
- **Hearing, aim and speech** suffer with the body.

## How it runs

1. `ServerEvents` takes damage from Minecraft, sets it to zero and gives it to `Trauma`.
2. Every 10 ticks `Physiology.step` advances the body, and the result goes to the player and everyone who can see them.
3. The client draws that state. During an episode it sends its moves twice a second. The server plays the same `Crisis` from them and decides itself
   how well it goes (`server/Crises`). A client cannot send a result, and moves that come faster than time do not count.
4. A minigame is a `Procedure`: rules in fixed steps of 1/60 s that depend only on a seed, the patient and the hand. The client asks for a
   session, the server checks medic, item, reach, patient and part, and answers with the seed. From then on the client plays the procedure to
   draw it and sends the hand movements, and the server plays the same steps. Only the server's copy counts, and when it ends the server
   applies the `Treatment` itself, once. A client cannot send a score, and movements faster than time end the session.

## Other mods

- **Shader packs** (Oculus, Iris): the pictures of a hurt mind are drawn after the shader pack, so both work.
- **JEI** shows every recipe, because they are all ordinary crafting recipes.
- **Jade** (`JadeView`) knows no more than the player: nothing while they are unconscious or blind, no names for what they have forgotten, wrong ones
  while they hallucinate, and only names while their head is not clear. It speaks last, so this counts for add-ons such as **Jade Addons** as well. Only the server can switch this off (`[jade]` in its config).
- **Curios** (`compat/Curio`): the monitor can also be worn as a bracelet.
- **AppleSkin** draws its saturation and hunger preview as always, and the drops blink for the water in the food at hand (`HudOverlay.hydration`). Without it the
  tooltips still show the water (`DropsTooltip`, `item/Hydration`). What a food is made of stands below its hunger preview (`NutrientTooltip`). A forgotten item shows neither, and a bar that is hidden gives nothing away.
- **Serene Seasons** (`compat/Seasons`): the air is up to 6 degrees warmer in midsummer and 10 colder in midwinter, in small steps every day. Tropical places have a hot dry
  and a cool wet season. That reaches everything `Climate.ambient` does: cold, heat, thirst, drying. Flu spreads more in winter, malaria not at all. `body.seasons` sets how much.
- **What Are They Up To** needs nothing: the panel, minigames and the manual are screens like any other to it.
- **PlayerRevive and Cold Sweat** change the same things. Forge refuses to start with them, on purpose, until both are supported.

`src/api` holds the few signatures of Jade, Curios and Serene Seasons this mod calls. They are only there to compile against.

## Not in the mod yet

Radiation.

What single creatures do to a body besides the wound: blast lung, venom, burst eardrums. The place for it is there (`server/Signatures`), and other mods can use it already: a signature is registered for an entity type and called after every wound that creature makes.
