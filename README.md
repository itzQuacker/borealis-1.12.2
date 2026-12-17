# Borealis 1.12.2

Borealis is a client for Eaglercraft 1.12.2 that runs in the browser as a single offline HTML file.
It has a ClickGUI with modules, a HUD, settings, and a singleplayer speedrun bot.

![Borealis home screen](docs/screenshots/home.png)

## Screenshots

The Borealis menu opens with Right Shift in game.

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/combat.png" alt="Combat modules" width="420"><br><sub>Combat modules</sub></td>
    <td align="center"><img src="docs/screenshots/movement.png" alt="Movement modules" width="420"><br><sub>Movement modules</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/player.png" alt="Player modules" width="420"><br><sub>Player modules</sub></td>
    <td align="center"><img src="docs/screenshots/render.png" alt="Render modules" width="420"><br><sub>Render modules</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/bagel-smp.png" alt="Bagel SMP modules" width="420"><br><sub>Bagel SMP modules</sub></td>
    <td align="center"><img src="docs/screenshots/misc.png" alt="Misc modules" width="420"><br><sub>Misc modules</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/menu.png" alt="Menu settings" width="420"><br><sub>Menu settings</sub></td>
    <td align="center"><img src="docs/screenshots/theme.png" alt="Theme" width="420"><br><sub>Theme</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/configs.png" alt="Configs" width="420"><br><sub>Configs</sub></td>
    <td align="center"><img src="docs/screenshots/socials.png" alt="Socials (friends)" width="420"><br><sub>Socials (friends)</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/keybinds.png" alt="Keybinds" width="420"><br><sub>Keybinds</sub></td>
  </tr>
</table>

## Building

Needs Java 17 and Python 3. The full steps are in [BUILDING_BOREALIS.md](BUILDING_BOREALIS.md).

```
./gradlew generateJavascript
python3 tools/build_epk.py
python3 tools/make_offline.py javascript/OfflineDownloadTemplate.txt javascript/classes.js javascript/assets.epk dist/Borealis_1.12.2_Offline.html
```

The offline HTML files are build outputs, so they are not stored in this repo. Run the steps above to make them.

## Where things are

- `src/main/java/borealis/` - Borealis: modules, ClickGUI, HUD, settings, utilities
- `src/main/java/borealis/client/speedrun/` - the speedrun bot
- `src/game/java/net/minecraft/` - the game (1.12.2), with the Borealis hooks and the
  1.13-1.21.11 backports (`net/minecraft/backport/`)
- `src/main/java/net/lax1dude/eaglercraft/` - the Eaglercraft runtime
- `desktopRuntime/resources/` - game assets
- `tools/` - asset and pack converters and the build helpers
- `dist/` - texture packs and the built HTML files (not committed)

## Licenses

See [LICENSE](LICENSE), [COPYING](COPYING) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
