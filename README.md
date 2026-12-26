# Realm Helper

A client-side Fabric mod for Minecraft Java 26.4.1. It works on Realms and servers, and nothing is installed there.

![Corner map, day bar and compass](docs/hud.png)

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.4.1.
2. Download `realm-helper-<version>.jar` from this repository's Releases page, and
   [Fabric API](https://modrinth.com/mod/fabric-api) for 26.4.1.
3. Put both files in `.minecraft/mods`, then start the game with the Fabric profile.

Ask Claude also needs [Claude Code](https://code.claude.com) installed and signed in on the same computer.
Everything else works without it. The mod has only been tested on Linux.

## Features

- **K**: opens the separate chat window (search, send, "Save as…", "Saved chats").
- **Z** in a chest, barrel, shulker box or your inventory: sorts whichever one the mouse is over.
- **Sort** button: the same. Shift-click it to sort every time you open that kind of screen.
- **Ask Claude**: `/msg <your own name> <question>`, in the game or the chat window. The answer appears
  in your own chat only. The question is caught before it is sent, so the Realm and other players see
  neither, and nobody else can ask. Each question comes with a temporary screenshot, which Claude opens
  when it needs it. It can also search the web, and remembers the last 6 questions until you close the
  game. It cannot act in the game, run commands or read your files. It uses the `claude` command on this
  computer and counts toward that plan's usage. Questions and answers are saved with your chat.
- **Corner map** (top left): the surface around you, north up. No caves, ores, mobs or other players.
- **Compass bar** (top): directions, your places, and the players the vanilla locator bar shows.
- **Day bar** (under the map): the whole day as a strip with a sun or moon at the current time, the clock, and
  the real minutes left until night or day. Orange text means night is less than a minute away. Shows
  Overworld time in the Nether and End too.
- **M**: names and saves the spot you are standing on, lists your places (hide, delete), and sets the
  map size (small, medium, large, off) and turns the compass and info lines on or off. Saving a name again moves that place.
- **Armor and shield** (right edge): how much life each piece has left, green to red.
- **Mob warning**: a red glow and arrows when a hostile mob within 16 blocks is beside or behind you.
  Only mobs with nothing solid between you count. Endermen and zombified piglins only count when angry.
- **V** (hold): zoom.
- Warns you once when a tool, armour or elytra is about to break.
- When you die, the coordinates are noted in your own chat only and saved as the place "Last death".

Change the keys in Options > Controls > Key Binds > Realm Helper.
Chat is saved in `.minecraft/realm-helper/chat/<realm name>/<date>.txt`.

Places are saved in `.minecraft/realm-helper/places/<realm name>.json`.

## Build

Needs Java 25. `./gradlew build` puts the mod in `build/libs`. In-game tests: `./gradlew runClientGameTest`, or
`scripts/ingame-test.sh` to run them out of sight on Linux with KDE. `install.sh` is a shortcut that expects the
Fabric installer (`fabric-installer.jar`) and Fabric API jars in `install/`.

Not affiliated with Mojang, Microsoft or Anthropic.
