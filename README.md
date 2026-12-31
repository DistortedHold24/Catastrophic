# Catastrophic

A medical overhaul for Minecraft 1.20.1 (Forge 47.x). The hearts only show how the body is doing. Every hit becomes an injury to one of 13 body
parts, and a simulated body decides what happens next. There are 21 ways to die, from a crushed skull to a neglected
infection. Crises are fought in real time, and a hurt brain changes what its owner sees. `Overview.md` describes all systems.

Works with AppleSkin, Create, Curios API, Embeddium, Jade, Jade Addons, JEI, Oculus or Iris, Serene Seasons and What Are They Up To. Does not start together with PlayerRevive or Cold Sweat: both change the same
things, and are blocked until they are supported.

Needs [Lodestone](https://www.curseforge.com/minecraft/mc-mods/lodestone) 1.20.1-1.6.4 or later.

Found a bug or have an idea? [Open an issue](https://github.com/DistortedHold24/Catastrophic/issues/new/choose).

Inspired by *Casualties: Unknown* by Orsoniks. Code, text, art and sounds are original.

## Playing

| Input | Action |
|---|---|
| `H` | Open your health panel. Needs a Vital Monitor in the slot above the off hand |
| Eat a tablet or anything else that goes in the mouth, like food | It works, without a monitor or a screen. Capsules, vials and syringes need the panel |
| Use any other medical item | First aid on yourself. Without a monitor there are no numbers and no look inside |
| Use a medical item on a player, or sneak and use them with a monitor on | The same for them |
| `R`, the mouse, the arrow keys, as the hint says | Fight the crisis you are in, or help the player you look at |
| `R` twice a second, looking at someone without a pulse, or unconscious with water in the lungs | Chest compressions |
| Drag an item onto a body part | Treat it, usually through a minigame |
| Examine, below the body | Search the patient for hidden injuries. Needs a Vital Monitor, and is not always sure |
| Full-scale exam, below the body | Find out which germ or illness it is. Only offered to the badly hurt or ill, and easy to ruin |
| Crouch and use an empty hand on water | Drink. Things live in it |
| Use the Medical Manual, if you find one | Read. Chapters open with the experience you have ever gained, and stay open. Turn pages at the corners, with the arrow keys or the wheel. Right click goes back to the contents |
| Labs, Record | More readings, and the log of everything that happened to you in this life |
| `Esc` in a minigame | Leave. After the first cut it asks first |
| Drag inside the body view | Turn the body |
| Click a body part | Feel what is wrong with it |
| Hold right click on a bleeding part | Press on the wound |
| Move the mouse along a chart | Read it out |
| Skin, Muscle, Bones, Organs | Look deeper |
| Hold jump while unconscious | Let go (die) |

Hover status icons in the panel to read what is wrong and what helps. A medic in pain, in withdrawal or with brain
damage has shaking hands in every minigame.

The gear in a minigame, or Config in the mod list, opens your own settings: reduced effects, camera movement, sound volume, breathing and
heartbeat sounds, Fahrenheit and persistent instructions. Its page "World" has 50 values that change the game itself: difficulty, first days, bleeding, thirst, infections, crises,
choking, psychedelics, Jade and more. They belong to whoever runs the world and always win. Changes in the file of a running server reach everyone at once.
With `mayReduceEffects` off, nobody on that server can turn the effects, camera movement, breathing or heartbeat down for themselves.

### Difficulty

The mod follows the difficulty of the world.

| Difficulty | The mod |
|---|---|
| Peaceful | Off. Everything is vanilla |
| Easy | Forgiving, about a third of Normal |
| Normal | As it is meant |
| Hard | Twice as hard as Normal |
| Hardcore | Twice as hard as Hard |

The first three days are milder, most of all on Easy. From day 4 it is the full difficulty.

### Things worth knowing

- A concussion fades with rest. A second head impact before it does can cause a brain bleed.
- A brain bleed shows no symptoms for the first minutes. Mannitol buys time, a trepan cures it.
- CTE adds up over many hard blows to the head and never heals. Helmets halve head trauma.
- Ears ring after a blow or a blast: slightly muffled, muffled, or nothing at all. They come back within about a minute. Going fully deaf takes a blast that nearly kills.
- Nothing tells you what will happen next. Watch the patient, not only the numbers.
- Where a brain is hurt decides how: the back of the head takes colour and motion, the side one half of the world.
- A crisis ends well or badly depending on what you do in it. Some can only be ended with an item, or with food.
- Bee stings can close a throat. Epinephrine opens it.
- Flicker, tilt and distortion follow the vanilla "Distortion Effects" setting.
- An infection that reaches the blood kills. So does dead tissue that is left on.
- A collapsed lung needs a dressing on the chest first, then a chest drain.
- Walking away from a treatment after the first cut leaves a wound.
- Fibrillation needs a defibrillator. A stopped heart needs epinephrine, and compressions until it arrives.
- The automated defibrillator listens, talks and decides. The manual one does what you tell it, also to a healthy heart.
- Drugs in vials need a syringe. It is drawn up in mL, up to 10. The label says how much and how often. A few mL are a dose, all of them are an overdose, and it takes time to arrive.
- Dressings have a quality in percent. A good one covers better and lasts up to eight uses, a hurried one wastes itself.
- Bad treatment hurts, and the riskier the treatment the more it does.
- Thin air on high mountains and bad air deep down make you breathe faster. Cold, heat and wet clothes reach the body too: naked in the snow is dangerous within minutes, leather makes it bearable. Anything that works with heat warms: fire, furnaces, smokers, brewing stands, lava, lanterns. Torches do not. Shade and what you wear help too.
- A heart that nothing restarts can be carried by a heart-lung machine, if someone can run it.
- No antibiotic kills everything. A culture kit shows what a germ looks like. Some look alike, and only the full-scale examination tells them apart.
- The orb between hearts and food is your temperature. Grey is fine, ice is cold, fire is hot. Everybody can feel it. The number takes a monitor.
- With Serene Seasons, winter is about 10 degrees colder and summer 6 warmer. Dress for it. Coughs go round in winter, mosquitoes do not.
- Drink. The drops in the tooltip of food and drink show how much water is in it, brown ones that it is dry. Running, fighting, heat and fever take water, and a dry body is weak, open to every germ, and in the end dead.
- Eat more than one thing. Food holds sugar, protein, iron and vitamin C, and its tooltip shows which. Bread alone ends in bleeding gums and wounds that stay open, a long fight on an empty body in shaking hands.
- The right thing is not at hand? A belt, a stick and string, wool, honey or a torch stand in for it. Choose the hurt part in the panel, or crouch and use the thing itself. It is worse than the real thing, how much depends on what it is, how worn and wet it is, and what else you carry.
- Raw meat, open water, bites, swamps at night and other people's coughs can make you ill. It starts days later.
- An infected wound that nobody treats spreads and rots. Frostbite rots as well.
- A hand that is gone holds nothing. The other one takes over.
- Defibrillator pads go below the right collarbone and below the left armpit. The automated one tells you when they do not. The manual one does not.
- Psychedelics take a weight off the mind. Until then you cannot see where you are going, and your legs may go without you, also over an edge. Somebody should be with you.
- A journey can turn into panic. Heart, hands and legs feel it for as long as anything is left in the blood. Diazepam helps, and so do calm nerves beforehand.
- No two journeys are alike, not even with the same thing. Dragonfly and yopo go further than all others.
- A quiet minute after a psychedelic does not have to be the end of it. Some come back up to five times, each time further away.
- Dimethyltryptamine is the odd one out. It shows little and promises everything. Amphetamine lies the same way. Do not believe your hearts.
- Bodies get used to drugs. The same dose does less each time, and some are missed badly when they are gone. Only going without makes up for it, and then the old dose is too much.
- Leaving the game stops nothing. You come back to the body you left.
- Not every painkiller is an opioid. The others do not stop the breath, but stomach, kidneys, liver and heart have limits too.
- The Rx list of the monitor names what was really given.
- Lost crises linger. So do delirium and lost memory, and neither tells you what is real.
- Two nights can be skipped. From the third day it shows, from the ninth it kills. Before that the eyes fall shut for a second now and then. One night in a bed pays back about five days, coffee none.
- Coming out of the water alive is not the end of it. Washed out lungs fill up again later, and may get infected. Mannitol or a breathing tube helps.
- Someone who drowned and lies there unconscious needs compressions, even with a pulse.
- An injured memory loses names, then faces, then minutes.

### Found, not made

- The Medical Manual cannot be crafted and nobody is born with it. It lies in some chests of villages, pillager outposts and woodland mansions. Most have none.
- What grows by itself grows wild: mushrooms, cacti, vines, leaves and seeds, on the ground, below leaves and beside the bark of trees, each where it does in the real world. Synthetic drugs
  have to be made.

- Six herbs grow wild and can be planted: yarrow, calendula, chamomile, meadowsweet, comfrey and thyme. Any earth will do, a watered field is faster. Poultices, salves, teas and syrup from them are weaker
  than what a laboratory makes, and no two are equally strong. They only grow in chunks that are new.

### Crafting

Medicine is built from its own parts: surgical steel, needles, empty vials, tablet binder, blister packs, pill bottles, gauze, tubing, circuit boards,
electrodes, batteries, lenses, buckles, waxed thread, beeswax, tea bags, dropper bottles, a mortar and pestle, ethanol, reagent, mold and ergot.

Every item has its own recipe, with a pattern and a set of ingredients no other one shares. The recipe book shows each one as soon as you
carry its rarest ingredient.

### Commands (operators)

- `/catastrophic heal <player>`
- `/catastrophic inflict <player> <condition> [part]`. Also takes a crisis (`migraine`, `panic`), a brain injury (`occipital_injury`, `brain_swelling`), an illness (`malaria`) or an infected
  wound (`infected_vibrio`)
- `/catastrophic reset manual <player>`: closes every chapter of the manual again

Settings per world: `serverconfig/catastrophic-server.toml`. Settings per player: `config/catastrophic-client.toml`.

## Developing

Needs JDK 17.

| Command | Does |
|---|---|
| `./gradlew build` | Builds `build/libs/catastrophic-<version>.jar` (the one without `-unobfuscated` is the one to install) |
| `./gradlew runClient` | Starts the game with the mod |
| `./gradlew runGameTestServer` | Runs the tests |
| `./gradlew runClient -Pshowcase` | Opens every screen, saves screenshots to `run/showcase/screenshots`, quits |

## License

Catastrophic is free software under the GNU Lesser General Public License, version 3 only (`LGPL-3.0-only`): see [COPYING.LESSER](COPYING.LESSER) and the
[COPYING](COPYING) it builds on. It covers the code, the art and the sounds. A mod that only works together with Catastrophic may have any license.
