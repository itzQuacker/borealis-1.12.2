# Building Borealis 1.12.2

Needs Java 17 and Python 3.

1. Compile the game to JavaScript (writes `javascript/classes.js`):

   ```
   ./gradlew generateJavascript
   ```

2. Build the assets file with the modern textures built in (writes `javascript/assets.epk`,
   using `dist/Modern_Textures_1.12.2.zip` as the overlay):

   ```
   python3 tools/build_epk.py
   ```

3. Make the single-file offline HTML:

   ```
   python3 tools/make_offline.py javascript/OfflineDownloadTemplate.txt javascript/classes.js javascript/assets.epk dist/Borealis_1.12.2_Offline.html
   ```

   The other two editions use the same files with a variant flag:

   ```
   VARIANT=classic PAGE_TITLE="Borealis Classic 1.12.2" python3 tools/make_offline.py javascript/OfflineDownloadTemplate.txt javascript/classes.js javascript/assets.epk dist/Borealis_Classic_1.12.2_Offline.html
   VARIANT=vanilla PAGE_TITLE="Eaglercraft 1.12.2" python3 tools/make_offline.py javascript/OfflineDownloadTemplate.txt javascript/classes.js javascript/assets.epk dist/Eaglercraft_1.12.2_No_Borealis_Offline.html
   ```

Where things are:

- `src/main/java/borealis/` - Borealis: modules, ClickGUI, HUD, settings, utilities
- `src/game/java/net/minecraft/` - the game (1.12.2), with the Borealis hooks and the
  1.13-1.21.11 backports (`net/minecraft/backport/`)
- `src/main/java/net/lax1dude/eaglercraft/` - the Eaglercraft runtime (profile screen, skins, capes...)
- `src/wasm-gc-teavm/js/` and `src/teavm/` - the browser side
- `desktopRuntime/resources/` - game assets
- `tools/` - asset/pack converters and the build helpers above
