# Power Roulette

A Minecraft **1.21.11 (Fabric)** mod. Type `/roulette start` and every minute the roulette spins: you get either a **super power** that makes the game easier or a **curse** that makes it harder. Each new roll **replaces** the one you had before.

Powers go from *mildly helpful* to *OVERPOWERED*. Curses go from *barely noticeable* to *nearly impossible to survive*. There are **28 super powers and 25 curses**, each with its own animation, and every swap has a big animation too.

## Install

1. Install **Fabric Loader** for 1.21.11 and put **Fabric API** (for 1.21.11) in your `mods` folder.
2. Download `power-roulette-1.0.0.jar` from the [latest release](../../releases/latest) and put it in your `mods` folder.
3. Open a world and type `/roulette start`.

## How a swap works

1. **Countdown:** the HUD flashes *SWAP IN 5!*, big **3... 2... 1...** numbers appear, and glowing rings close in on you.
2. **Shatter:** your current power or curse breaks apart and flies off you. It's gone.
3. **The reel:** a slot-machine reel spins on your screen while colored lights race around you, then it slows down and lands.
4. **Reveal:** *SUPER POWER!* or *CURSED!* in huge letters, with an animation that gets bigger for rarer tiers. OVERPOWERED powers call down lightning, golden wings and pillars of light. Nearly Impossible curses make the screen go dark and red and the world shakes.

Super power or curse is 50/50. Within each side the rarer tiers are less likely: 40% mild or barely, 30% strong or annoying, 20% epic or brutal, 10% overpowered or nearly impossible. You never roll the same thing twice in a row.

## Commands

| Command | What it does |
|---|---|
| `/roulette start` | Start rolling. |
| `/roulette stop` | Stop. You lose what you have. |
| `/roulette status` | What you have and how long until the next swap. |
| `/roulette list` | Every power and curse. |
| `/roulette interval <seconds>` | Time between swaps (10 to 3600, default 60). |
| `/roulette chance <percent>` | Chance of a super power instead of a curse (default 50). |
| `/roulette blockdamage <true/false>` | Whether meteors and explosions can break blocks (default true). |
| `/roulette reroll` | *(cheats)* Spin right now. |
| `/roulette force <id>` | *(cheats)* Spin and land on a power or curse you pick, for testing. |

The roulette keeps going if you quit and come back, and it keeps going after you die (the timer pauses while you're dead).

## Controls

| Key | What it does |
|---|---|
| **R** | Use your power's ability, if it has one (Storm Caller, Blink, Fireball Barrage, Meteor Storm, Black Hole). |
| **Jump in mid-air** | Double jump (Double Jump power). |
| **Double-tap jump** | Fly (Flight and Avatar powers). |

You can change the key in Options > Controls > Power Roulette. The panel in the top-left corner shows what you have, what it does, your ability cooldown and the time until the next swap.

## All powers and curses

### Super powers: Mildly Helpful

| Name | What it does |
|---|---|
| **Swift Feet** | You run faster (Speed I). |
| **Spring Legs** | You jump much higher (Jump Boost II) and take less fall damage. |
| **Cat Eyes** | You can see in the dark (Night Vision). |
| **Quick Hands** | You mine and chop faster (Haste II). |
| **Endless Snack** | You never get hungry. |
| **Feather Fall** | Falling never hurts you. |
| **Merfolk** | Breathe underwater and swim like a dolphin. |
| **Magnet Hands** | Items and XP fly to you from 12 blocks away. |

### Super powers: Strong

| Name | What it does |
|---|---|
| **Regeneration Aura** | You heal fast (Regeneration II). |
| **Iron Skin** | You take much less damage and can't be knocked back. |
| **Berserker** | You hit way harder and move faster (Strength II, Speed I). |
| **Flame Walker** | Fire and lava can't hurt you, and your hits set things on fire. |
| **Double Jump** | Press jump again in mid-air to jump a second time. |
| **Vampire Fangs** | Every hit you land heals you for 40% of the damage. |
| **Spiked Hide** | Anything that hits you takes the damage back, and more. |

### Super powers: Epic

| Name | What it does |
|---|---|
| **Storm Caller** | Call down lightning. Lightning can't hurt you. **[R] Thunder Strike:** lightning hits where you look, and chains to monsters near it. |
| **Blink** | Teleport wherever you look. **[R] Blink:** teleport up to 40 blocks where you look. |
| **Flight** | You can fly! (double-tap jump, like creative) |
| **Giant** | You grow twice as big: more health, reach, damage and speed. |
| **Fireball Barrage** | Shoot exploding fireballs. Explosions can't hurt you. **[R] Fireball Barrage:** shoot 4 fireballs where you look. |
| **Shockwave Fists** | Every punch sends out a shockwave that blasts monsters away. |
| **Phoenix** | If you would die, you burst into flames and come back to life (once). |

### Super powers: OVERPOWERED

| Name | What it does |
|---|---|
| **God Mode** | Nothing can hurt you, and you hit like a truck (Strength III). |
| **Meteor Storm** | Rain meteors from the sky. Explosions can't hurt you. **[R] Meteor Storm:** 8 meteors crash down where you look. |
| **Death Touch** | Anything you hit dies instantly. |
| **Time Stop** | Every mob within 20 blocks of you is frozen in time. |
| **Black Hole** | Open black holes that swallow monsters. **[R] Black Hole:** a black hole where you look pulls in and crushes monsters. |
| **Avatar** | Everything at once: fly, super speed, super strength, tough skin, fast healing. |

### Curses: Barely Noticeable

| Name | What it does |
|---|---|
| **Sluggish** | You walk a little slower (Slowness I). |
| **Soft Hands** | You mine a little slower (Mining Fatigue I). |
| **Hollow Stomach** | You get hungry faster (Hunger I). |
| **Noodle Arms** | Your hits are weaker (Weakness I). |
| **Hiccups** | Every few seconds you hiccup and hop. |
| **Allergies** | You keep sneezing, which pushes you back a bit. |

### Curses: Annoying

| Name | What it does |
|---|---|
| **Butterfingers** | Every so often you drop what you're holding. |
| **Hotbar Shuffle** | Your hotbar gets shuffled every 15 seconds. |
| **Unstable Phase** | Every 15 seconds you teleport somewhere random nearby. |
| **Tiny** | You shrink! Less health, less reach, weaker hits. |
| **Dizzy** | The world spins and you stumble around. |
| **Creeping Dark** | Darkness keeps closing in around you. |
| **Monster Bait** | You glow, and every monster within 40 blocks comes for you. |

### Curses: Brutal

| Name | What it does |
|---|---|
| **Glass Bones** | You take DOUBLE damage from everything. |
| **Cursed Flame** | You're always on fire unless you're in water or rain. |
| **Withering** | The Wither effect never leaves you. |
| **Lightning Magnet** | Lightning keeps striking where you stand. Watch for the warning ring and move! |
| **Heavy** | You can't jump and you walk slowly. Holes become traps. |
| **Unstable Core** | Every 12 seconds you explode. Get away from your stuff! |
| **Sun Allergy** | Like a zombie, you burn in daylight. Stay in the shade! |

### Curses: Nearly Impossible

| Name | What it does |
|---|---|
| **One Heart** | Your max health is ONE heart. |
| **Meteor Hunted** | Meteors keep falling right where you are. Keep running! |
| **The Swarm** | Monsters keep crawling out of the ground around you. |
| **Gravity Collapse** | Gravity keeps flipping: you float up... then fall. |
| **Cursed Cocktail** | Slowness III, Weakness II, Mining Fatigue II, Hunger II and Darkness, all at once. |

## Settings

Saved in `config/powerroulette.json`: `intervalSeconds`, `goodChance`, `curseBlockDamage`, `powerBlockDamage`, `cameraShake`, `particleDensity`.
