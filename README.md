# SkyMochi

A client mod for Hypixel SkyBlock on **Minecraft 26.2** (Fabric, Java 25). It started as Loadout Swapper 1.1.0 and still does what that mod did, minus the damage optimizer.

## Install

1. Install Fabric Loader 0.20.1 or newer and Fabric API for 26.2. Mod Menu is optional.
2. Remove `loadout-swapper-1.1.0.jar` from your `mods` folder. SkyMochi replaces it, and the game refuses to start with both.
3. Download the `.jar` of the [newest release](https://github.com/JesperR26/skymochi/releases/latest) and put it in your `mods` folder.

When there is a newer version, SkyMochi says so on the title screen, or on your screen and in chat if you are already playing. It shows what is new and has a download button.

Your Loadout Swapper settings are copied over the first time you start the game.

## Commands

| Command | What it does |
| --- | --- |
| `/skymochi` | Opens the menu (`/loadoutswapper` still works) |
| `/skymochi tab <name>` | Opens the menu on one page |
| `/skymochi hud` | Move, resize and switch panels on or off |
| `/skymochi reset` | Starts a new session |
| `/skymochi hand <name>` | Picks a ready-made hand, or one you kept |
| `/skymochi hide` | Hides other players, or shows them again |
| `/skymochi rule [player]` | Makes a rule for a player, or for whoever you look at |
| `/skymochi share [part]` | Copies your hand, sizes and camera as a code |
| `/skymochi paste` | Shows what is in the code you copied, to try it |
| `/skymochi undo` | Goes back to before the last hand, code or reset |

The keys for the menu, the waypoints, the music, hiding players and your own hand are in Minecraft's own controls screen.

## What is in it

Type anywhere in the menu to search every setting. Sections fold, a changed setting gets a small arrow that puts it back, and every long list is a dropdown you can type in.

**Overview**
- **Home**: what is tracked now, the panels on your screen, and what the mod still needs to see once.
- **Session**: one tracker for profit per hour, kills, drops, XP per hour and time to goal. Diana, dungeons, slayers and mining all feed the same panel.
- **Goals**: hours left until you can afford an item.

**Combat**
- **Slayers**: profit per boss and per hour. The boss follows your quest. Your speed, other loot, meter XP and what you really pay for quests, failed ones too, are measured while you play.
- **Overdue**: how far you are past the average for a drop. Magic Find is read again for every kill, or you type it in.
- **RNG meters**: your profit or loss per hour behind every item, on the pages, on the HUD and beside the meter menu in the game, with how long the item takes from now. Works for slayers, dungeons and the nucleus. Meters without runs show what 1,000 XP is worth.
- **Dungeons**: pick a floor and see which RNG meter item earns the most per run. Chest keys and Kismet Feathers are counted by themselves.
- **Crimson Gear**: every material for stars and tiers, essence, teeth, pearls and coins included.

**Mining**
- **Tick Speed**: the tick thresholds next to your own mining speed. The panel only shows on mining islands.
- **Mineshafts**: a tracker and campfire reminders.
- **Nucleus**: a route with ordered waypoints.
- **Bal**: hits with Terminator, Terror armor and Wither Cloak.

**Fishing & Safari**
- **Trophy Fishing**: the best place to fish for what you still miss, with waypoints. Catches come from Odger's menu, from chat and from SkyHanni if you use it.
- **Safari**: catch chance, tries until a guaranteed catch, and a checklist.

**Progress**
- **Skills**: XP per hour and time to the next level.
- **Pets**: calculate one pet with its rarity and levels, or list the most profitable ones. Warns when the wrong pet is out.
- **Leaderboards**: networth, collections, skills and more, with your own spot and a search for players.

**Gear, World and Look**
- **Loadouts and Armor HUD**: the original features. Choose the two loadouts by their place in the menu; they can have any name.
- **Held Item**: change the size, place and rotation of what you hold, in first person and in F5. Start from five ready-made hands and keep your own. One item, a kind of items (all swords) or everything with a word in its name can have its own look on top of that, and so can your other hand and your empty hand. The menu makes room while you drag a slider, so you see the item change.
- **Swing**: slower or faster, stronger or weaker in every direction, as a swing or a stab, with or without Haste, and what a second click does. Switch it off, for shortbows only if you like. Block with your sword like in 1.8, also while you hit.
- **Camera**: Etherwarp zooms in while you aim. In F5 you choose how far away the camera is (hold Alt and scroll), which views you get and when there is a crosshair.
- **Sizes**: how big you, other players, NPCs, monsters, neutral mobs, animals, bosses, armor stands and dropped items look to you. Bosses, NPCs and player-shaped mobs on SkyBlock are recognized by themselves, and floating names move along with their mob. Dropped items can lie on the ground.
- **Rules**: one player, your party, a kind of mob or everything with a word in its name gets its own size, an outline, or disappears. Look at someone and click Add.
- **Name Tags**: size, background, shadow, through walls or not, your own in F5, and names that stay readable from far away.
- **Hide Players**: everyone or only who is close, gone or see-through, on the islands you choose. Your party and the players you name stay.
- **Screen Effects**: less fire, pumpkin, powder snow, water, portal and spyglass, and the size, time and place of the totem.
- **Share**: all of this as one line of text. Someone else sees what is in it, picks parts, tries it and can go back.
- **HUD & Alerts**: every panel in one place.
- **Appearance**: themes, every color, fonts, sizes, shapes, seven background pictures or one of your own.

**Music**
- **Spotify or YouTube Music**: the song that is on with its cover, the time and the lyrics line by line. Go back, pause and skip with keys you choose (the left, down and right arrow at first). Choose the app at the top of the Music Player page. It follows what plays on the same Windows PC, so there is no login and you don't need Premium.
- **YouTube Music** works in your browser and as an app. A browser doesn't say which tab plays, so a video in another tab can show up too. Install YouTube Music as an app from the menu of Chrome or Edge to prevent that.
- **Any look you like**: ten ready-made ones, from a blurred cover with a soft glow to a spinning record, a poster, a small island or big karaoke lines. Change every part of them (layout, sizes, colors, background, borders, glow, cover shape, progress bar, fonts, lyrics) and see it at once on the page. Keep as many of your own as you like.
- **Your own Spotify key** (optional): with it the player also follows and steers what plays on your phone or another device, and it works on Mac and Linux. Spotify only gives keys to people with Premium. The Music Player page shows the four steps.

**Cosmetics**
- **Capes**: 57 designs with cloth physics, many of them moving, the black portal among them. Or your own picture: click the plus or drop a file on the menu, then zoom and move it.
- **Name**: another name with up to 12 colors, 8 kinds of movement, a color per letter, bold and other styles, a shadow color and symbols. There are 16 ready-made looks, and you choose where it shows.
- **Player Model**: size, big heads, 12 hats, 6 kinds of wings, upside down and spinning.
- **Sharing**: other players with SkyMochi see what you wear. Nobody else does, and your hitbox stays the same.

## Good to know

- The RNG meter odds are built in. Opening `/rng` once is optional and tells the mod which item you selected and how full the meter is.
- Profit per hour appears after your first run or boss, because the mod measures your own speed first.
- Automaton spots are different in every lobby. The mod remembers the spots where you see one and puts them in an ordered route.
- There is no public leaderboard for times. That page shows your own records.
- Leaderboards are off until you switch them on, because Elite SkyBlock asks public projects for permission first.
- Cosmetics are only shared once the [sharing server](cosmetics-server/README.md) runs. Until then you see your own.
- Your own capes are stored in `config/skymochi/capes`. Other players only see one after the owner of the sharing server approves it.
- Lyrics come from [LRCLIB](https://lrclib.net). It gets the title, artist, album and length of the song, and nothing about you. You can switch lyrics off on the Music Player page.
- With your own Spotify key you log in on Spotify's site in your browser, so the mod never sees your password. What Spotify gives back is stored on your PC in `config/skymochi/spotify.json`. Don't share that file. The key falls under Spotify's developer terms.
- Sizes, hands and hidden players are only how it looks to you. Hitboxes and what you can reach stay the same.
- On Hypixel the World pages hold back by themselves, so nobody gets an edge: the camera stays within 4 blocks, players get no outline, and mobs only while you can see them. In Dungeons players can only get smaller. In minigames everyone but you stays normal.
- If you also have the mod Scale Me, take it out of your `mods` folder. Both change the same things, so sizes would count twice.
- Your party is read from chat. If you were in one before you started the game, type `/party list` once.
- Prices come from the internet. You can switch that off on the Session page.
- To know about updates, the mod asks GitHub for the newest release when the game starts and then once an hour. You can switch that off on the HUD & Alerts page.

## Build it yourself

You need Java 25.

```
./gradlew build
```

The mod ends up in `build/libs`. `./gradlew runClientGameTest` plays through the features in a real client against a pretend SkyBlock server.

The mod this started from and both lists of wishes are in `original`.

### Release a version

1. Change `version` in `gradle.properties`.
2. Say what is new in `CHANGELOG.md`, under a line with that version.
3. Merge it. GitHub then builds the mod and makes the [release](https://github.com/JesperR26/skymochi/releases) with the jar by itself, and everyone with an older version gets the note in their game.

## Credits

- Item names, pet and slayer numbers: [NotEnoughUpdates repository](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT)
- Prestige fees: [SkyHanni repository](https://github.com/hannibal002/SkyHanni-REPO)
- Lyrics: [LRCLIB](https://lrclib.net)
- Prices: [SkyHelper](https://github.com/SkyHelperBot/Prices)
- Leaderboards: [Elite SkyBlock](https://eliteskyblock.com)
- Golden Dragon levels: [SkyCrypt](https://github.com/SkyCryptWebsite/SkyCrypt)
- Fonts: Fredoka, Inter, JetBrains Mono, Nunito and Poppins (SIL Open Font License 1.1)
