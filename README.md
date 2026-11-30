# Wildbound

Wildbound is a vanilla+ Fabric mod that lets you tame vanilla animals that were never tameable
before. Each companion follows you and gives you a small passive bonus while it's nearby. It adds no
new mobs, blocks or crafting recipes: everything uses items the game already has.

- **Platform:** Minecraft Java Edition · Fabric
- **Minecraft:** 26.4-pre-2 (port branch; re-pin to the 26.4 floor at release) · **Fabric Loader:** 0.20.1+ · **Fabric API** required · **Java:** 25+
- Install on **both server and client**. Riding the sheep or the goat needs the client side;
  everything else runs on the server and works with vanilla clients.

## Taming

Right-click an animal while holding an **amethyst shard**. The shard is used up either way. Hearts
mean the animal is tamed; smoke means try again (a 1-in-3 chance by default).

A tamed companion keeps its name and age, and only obeys its owner. It never despawns, but it
doesn't come back if it dies.

## Companions

| Animal | Bonus | When sitting |
|---|---|---|
| Bat | Night Vision | Hangs from a ceiling or perches on the ground |
| Rabbit | Jump Boost | Stays put |
| Frog | Slow Falling | Stays put |
| Bee | Haste | Lands |
| Panda | Regeneration | Sits |
| Armadillo | Resistance | Rolls into a ball |
| Axolotl | Night Vision | Stays put |
| Turtle | Water Breathing | Stays put |
| Strider | Fire Resistance | Stays put |
| Ocelot | Double XP | Stays put |
| Fox | Collects nearby dropped items for you | Curls up and sleeps |
| Sheep | Rideable, no saddle needed | Can't sit (right-click rides it) |
| Goat *(new in 1.5.0)* | Rideable jousting mount | Can't sit (right-click rides it) |

Bonuses are active while a companion is following you or sitting within 24 blocks. Effects are the
lowest level and show only as a HUD icon, with no particles. A sitting companion keeps its bonus
active, so you can leave a bee at a mine entrance and work nearby without it getting underfoot.

The last four work differently:

- **Ocelot:** doubles the XP you earn while it's nearby. A green sparkle shows when the bonus applies.
- **Fox:** while you chop, mine or harvest, it picks up the drops and sends them to your inventory,
  then comes back to you once the area is clear.
- **Sheep:** steer with the movement keys. Hold jump to charge a leap that clears a two-block ledge.
  It can swim across water while you ride it.
- **Goat:** steers like the sheep but slower, and only steps up single blocks. Instead of leaping, it
  charges: hold jump to fill the bar, then let go to lunge forward and ram the first mob in front of
  it. A fuller charge hits harder. The ram hits any mob except players and tamed animals, and kills
  count as yours. A lowered spear hits harder during the lunge. Taming makes the goat as tough as a
  tamed wolf, and it slowly heals.

Wild mobs ignore your companions, and your companions leave wild prey alone: a tamed fox, ocelot or
axolotl stays with you instead of chasing chickens or fish. The frog is the one exception and still
eats nearby slimes. The goat only rams when you charge it.

More companions are planned.

## Controls

Use an empty hand unless noted otherwise:

- **Right-click:** sit/follow. A sitting companion stays put, and its bonus stays active.
  Right-clicking the sheep or the goat rides it instead.
- **Sneak + right-click:** wander/follow. A wandering companion roams near where you left it but
  gives no bonus.
- **Right-click with a milk bucket:** pause or resume the bonus.

Each command shows a coloured puff (white = sit, purple = wander, gold = follow) and plays the
animal's own sound.

## Bound Cluster

Right-click your companion with an **amethyst cluster** to store it in a **bound cluster**. Use it
for elytra flights, ocean crossings or moving to a new base. Right-click a block to release your
companion: the cluster is used up, and the companion comes out exactly as it went in.

A bound cluster can go in chests and ender chests, and survives logging out. If you lose the
cluster, you lose the companion inside, including by dying while carrying it.

## Configuration

Per-animal settings are in `config/wildbound.json` (created on first launch). For each companion you
can turn taming on or off (companions you already have stay), and set its taming odds, effect level
and wander radius.

## Advancements

Picking up your first amethyst shard earns **Wildbound**, which explains what to do with it. Your
first tame opens **A Growing Menagerie**, with an advancement for each of the thirteen animals. The
challenge **The Wild Knows Your Name** is for taming one of every kind. Three smaller advancements
mark your first wander, first milk pause and first capture.

## Building

```bash
./gradlew build
```

The built jar lands in `build/libs/`. To run a dev client or server:

```bash
./gradlew runClient
./gradlew runServer
```

> Note: this Minecraft version ships de-obfuscated, so the build uses native Mojang names and declares
> **no** `mappings` in `build.gradle` (Loom rejects `officialMojangMappings()` here).

## Project docs

- `docs/design.md` — living design document: architecture, mechanics, and design decisions, kept in sync with what's built.
- `docs/refinements.md` — open polish backlog.
- `CLAUDE.md` — working conventions for contributors/agents.

## License

Released under the [MIT License](LICENSE). Learn from it, fork it, ship it.
