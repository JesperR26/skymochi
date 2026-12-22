# Skymochi

A client mod for Hypixel SkyBlock on **Minecraft 26.2** (Fabric, Java 25). It started as Loadout Swapper 1.1.0 and still does what that mod did, minus the damage optimizer.

## Install

1. Install Fabric Loader 0.20.1 or newer and Fabric API for 26.2. Mod Menu is optional.
2. Remove `loadout-swapper-1.1.0.jar` from your `mods` folder. Skymochi replaces it, and the game refuses to start with both.
3. Put `skymochi-2.0.0.jar` in your `mods` folder.

Your Loadout Swapper settings are copied over the first time you start the game.

## Commands

| Command | What it does |
| --- | --- |
| `/skymochi` | Opens the menu (`/loadoutswapper` still works) |
| `/skymochi tab <name>` | Opens the menu on one page |
| `/skymochi hud` | Move, resize and switch panels on or off |
| `/skymochi reset` | Starts a new session |

The keys for the menu and the waypoints are in Minecraft's own controls screen.

## What is in it

- **Session**: one tracker for profit per hour, kills, drops, XP per hour and time to goal. Diana, dungeons, slayers and mining all feed the same panel.
- **Overdue**: how far you are past the average for a drop, for all your slayer drops.
- **Slayers**: profit per boss and per hour at your own spawn and kill speed.
- **Dungeons**: profit per run and per hour at your own run speed.
- **Mining**: every tick threshold next to your own mining speed, mineshaft tracker, campfire reminders, nucleus route with ordered waypoints, and Bal hits with Terminator, Terror armor and Wither Cloak.
- **Skills**: XP per hour and time to the next level.
- **Pets**: time and cost to level 100, the most profitable pets for each skill, and a warning when the wrong pet is out.
- **Goals**: hours left until you can afford an item.
- **Leaderboards**: networth, collections, skills and more.
- **Crimson Gear**: materials for stars and tiers.
- **Safari**: catch chance, tries until a guaranteed catch, and a checklist.
- **Trophy Fishing**: the best place to fish for the trophies you tick, frogs included.
- **Zoom**: zooms in while you aim Etherwarp.
- **Loadouts and Armor HUD**: the original features.
- **Appearance**: themes, every color, fonts, backgrounds, your own picture, sizes and shapes.

## Good to know

- For slayer and dungeon profit, open the RNG meter once and flip through its pages. The mod reads the odds that are shown there.
- Dungeon profit needs those odds and your own runs, so do a few runs before you trust the number.
- Automaton spots are different in every lobby. The mod remembers the spots where you see one and puts them in an ordered route.
- There is no public leaderboard for times. That page shows your own records.
- The coin fees for Fiery and Infernal gear could not be confirmed. Type them in on the Crimson Gear page if you know them.
- Prices come from the internet. You can switch that off on the Session page, and leaderboards on their own page.

## Build it yourself

You need Java 25.

```
./gradlew build
```

The mod ends up in `build/libs`. `./gradlew runClientGameTest` plays through the features in a real client against a pretend SkyBlock server.

The mod this started from and the list of wishes are in `original`.

## Credits

- Item names, pet and slayer numbers: [NotEnoughUpdates repository](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT)
- Prices: [SkyHelper](https://github.com/SkyHelperBot/Prices)
- Leaderboards: [Elite SkyBlock](https://eliteskyblock.com)
- Golden Dragon levels: [SkyCrypt](https://github.com/SkyCryptWebsite/SkyCrypt)
- Fonts: Fredoka, Inter, JetBrains Mono, Nunito and Poppins (SIL Open Font License 1.1)
