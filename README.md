# SkyMochi

A client mod for Hypixel SkyBlock on **Minecraft 26.2** (Fabric, Java 25). It started as Loadout Swapper 1.1.0 and still does what that mod did, minus the damage optimizer.

## Install

1. Install Fabric Loader 0.20.1 or newer and Fabric API for 26.2. Mod Menu is optional.
2. Remove `loadout-swapper-1.1.0.jar` from your `mods` folder. SkyMochi replaces it, and the game refuses to start with both.
3. Put `skymochi-2.1.0.jar` in your `mods` folder.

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

The menu is sorted into groups, and every long list is a dropdown you can type in.

**Overview**
- **Session**: one tracker for profit per hour, kills, drops, XP per hour and time to goal. Diana, dungeons, slayers and mining all feed the same panel.
- **Goals**: hours left until you can afford an item.

**Combat**
- **Slayers**: profit per boss and per hour. The boss follows your quest, and your own speed is measured while you play.
- **Overdue**: how far you are past the average for a drop. Magic Find is read again for every kill, or you type it in.
- **Dungeons**: pick a floor and see which RNG meter item earns the most per run. Chest keys and Kismet Feathers are counted by themselves.
- **Crimson Gear**: every material for stars and tiers, essence, teeth, pearls and coins included.

**Gathering**
- **Mining**: every tick threshold next to your own mining speed, mineshaft tracker, campfire reminders, nucleus route with ordered waypoints, and Bal hits with Terminator, Terror armor and Wither Cloak.
- **Trophy Fishing**: the best place to fish for what you still miss, with waypoints. Catches come from Odger's menu, from chat and from SkyHanni if you use it.
- **Safari**: catch chance, tries until a guaranteed catch, and a checklist.

**Progress**
- **Skills**: XP per hour and time to the next level.
- **Pets**: calculate one pet with its rarity and levels, or list the most profitable ones. Warns when the wrong pet is out.
- **Leaderboards**: networth, collections, skills and more, with your own spot and a search for players.

**Gear and Look**
- **Loadouts and Armor HUD**: the original features.
- **Zoom**: zooms in while you aim Etherwarp.
- **HUD & Alerts**: every panel in one place.
- **Appearance**: themes, every color, fonts, sizes, shapes and your own picture as background.

**Cosmetics**
- **Capes**: 56 designs with cloth physics, many of them moving, the black portal among them.
- **Name**: another name, colors, fades and symbols above your head, in the player list and in chat.
- **Player Model**: size, big heads, 12 hats, 6 kinds of wings, upside down and spinning.
- **Sharing**: other players with SkyMochi see what you wear. Nobody else does, and your hitbox stays the same.

## Good to know

- The RNG meter odds are built in. Opening `/rng` once is optional and replaces them with the odds the game shows you.
- Profit per hour appears after your first run or boss, because the mod measures your own speed first.
- Automaton spots are different in every lobby. The mod remembers the spots where you see one and puts them in an ordered route.
- There is no public leaderboard for times. That page shows your own records.
- Leaderboards are off until you switch them on, because Elite SkyBlock asks public projects for permission first.
- Cosmetics are only shared once the [sharing server](cosmetics-server/README.md) runs. Until then you see your own.
- Prices come from the internet. You can switch that off on the Session page.

## Build it yourself

You need Java 25.

```
./gradlew build
```

The mod ends up in `build/libs`. `./gradlew runClientGameTest` plays through the features in a real client against a pretend SkyBlock server.

The mod this started from and both lists of wishes are in `original`.

## Credits

- Item names, pet and slayer numbers: [NotEnoughUpdates repository](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT)
- Prestige fees: [SkyHanni repository](https://github.com/hannibal002/SkyHanni-REPO)
- Prices: [SkyHelper](https://github.com/SkyHelperBot/Prices)
- Leaderboards: [Elite SkyBlock](https://eliteskyblock.com)
- Golden Dragon levels: [SkyCrypt](https://github.com/SkyCryptWebsite/SkyCrypt)
- Fonts: Fredoka, Inter, JetBrains Mono, Nunito and Poppins (SIL Open Font License 1.1)
