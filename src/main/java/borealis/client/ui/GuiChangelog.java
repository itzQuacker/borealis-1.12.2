package borealis.client.ui;

import java.util.ArrayList;
import java.util.List;

import borealis.client.Borealis;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.gui.GuiScreen;

/** "What's new": what changed in each Borealis version. */
public class GuiChangelog extends GuiScreen {

	/** Newest first: version, then its lines. */
	private static final String[][] LOG = {
			{ "v1.42.3", "SpeedrunBot says what it's exploring for: \"exploring, looking for trees\", \"... animals to eat\", \"... iron ore\" and so on, where it used to say only \"exploring\"",
					"SpeedrunBot looks for food, trees, sheep, endermen and a spot for the portal on the surface: out of a cave or mine first, then over the ground instead of tunnelling through hills, and it leaves animals that are underground alone",
					"SpeedrunBot crawls long tunnels when that's faster (slow rock like deepslate, or a weak pickaxe): it gets down under a trapdoor it hangs and shuts, or with a water bucket, and then mines one block a step instead of two",
					"SpeedrunBot makes two trapdoors after the stone tools when it has wood to spare" },
			{ "v1.42.2", "Fixed SpeedrunBot walking far away for iron when there was some close by: the Modern world type puts ores at the modern game's heights (iron mostly at y 64 to 136, and high in mountains), but the bot only looked for iron below y 80, so it skipped the iron right under it",
					"SpeedrunBot looks for diamonds up to y 80 (Modern worlds have them up there) instead of only below y 16, and for trees, gravel, water and lava at any height",
					"SpeedrunBot looking for the sea in a Modern world heads for its sea level (y 127), not y 63, which is underground there",
					"SpeedrunBot making a new world after a bad spawn makes the same kind as the one you were in (a Modern world stays Modern; it always made a Default one)",
					"SpeedrunBot on its way to an ore switches to one at most half as far when it comes across one",
					"Fixed SpeedrunBot opening and closing the crafting table or furnace over and over: low on health or food, it closed the window to eat, then didn't eat (no food, or not hungry enough), and the stage opened it again the same tick",
					"SpeedrunBot makes planks and sticks in the crafting table when it's open instead of closing it for the inventory grid, keeps it open for the next thing to make, and a recipe that couldn't go in counts as failed instead of done (it opened the table again for it straight away)",
					"SpeedrunBot looks for food first thing when it has none and is getting hungry: animals out to 64 blocks, else it explores for them a minute at a time (it used to carry on with no food unless an animal happened to be close, and only checked after the stone pickaxe)",
					"SpeedrunBot chasing an animal or mob that it isn't getting closer to (it in a hole the bot dug, the animal on the edge above) finds a way right up to it instead of jumping in place",
					"SpeedrunBot leaves a spot it reached by the route's measure but can't mine from (half a block short) instead of standing there",
					"SpeedrunBot block searches go through the nearest chunks first and stop early, and a search that found nothing isn't repeated every tick" },
			{ "v1.42.1", "Fixed SpeedrunBot not mining down (it could lose 20 minutes): since 1.42.0 the gold and coal checks, which run every tick, stopped the block it was digging and started it over, so the block under its feet never broke. Digging down for diamonds now goes steadily (in a test: from y 130 to diamonds at y 14 in under 4 minutes, where before it was still near the surface after 9)",
					"When the server puts back a block it thought was mined too fast (it lags behind), the bot now waits for it and mines a bit slower for a while, instead of digging into it again and again. A block it can't break in 10 seconds is left out of its routes after that. It also fills its bucket with water before it digs down for diamonds, so it doesn't climb all the way back up for water for the portal",
					"Fixed SpeedrunBot standing for minutes on \"crafting furnace\" (or any table recipe): with planks of two kinds (2 oak and 3 birch) it couldn't make a crafting table, because a recipe had to come from one stack, and it didn't make more planks because it had 5. Recipes take from every stack now. When it really can't craft where it is, it moves somewhere else for a few seconds instead of a step every 2 seconds. A pillar it got stuck on is left out of its next routes (it kept planning the same one), and it never plans to pillar up out of water. If a tool goes missing from its inventory and is lying on the ground nearby, it goes straight back for it (a test lost the diamond pickaxe this way under lag). It no longer flips between \"hunting\" and its stage every few ticks (going nowhere) when the only animal near is in water",
					"Fixed SpeedrunBot losing minutes on dropped items: since 1.42.0 it wasn't allowed to dig to get to one, so an item in a hole or under a ledge had it walking back and forth for 6 seconds before it gave up, for item after item. It digs through a block or two again when that's the way, still stops a block away instead of standing on it, and leaves an item that's more than a few steps of work away at once. It no longer stops for an item that's already coming to it (in reach, or under it while it digs down), and leaves cobblestone and dirt lying when it has 64 blocks already",
					"New \"Show path\" setting (on): the way the bot plans to go is drawn on the ground, green to walk, yellow where it digs through, blue where it bridges or pillars, red for a drop, with a box and what it's doing where it's headed. The HUD shows where that is and how far",
					"SpeedrunBot digs down properly: looking for diamonds or cave lava (down at y 11) it used to walk around on the surface above them, because getting there only counted sideways. Its route finder also knows now that each block of digging down takes time, so a deep goal (diamonds, the stronghold) gets one straight route down instead of short hops with stops",
					"It smelts only the iron it needs, not every raw iron from a whole vein (20 at 10 seconds each was almost 2 minutes at the furnace), and only the gold the boots need",
					"Fixes: healing at a bastion it no longer sets off for the warped forest and turns back; it eats there instead. A splash fire resistance potion is thrown once, straight up, instead of all of them one after another (a drinkable one comes first). \"(the rest of the vein)\" no longer shows while it mines a stone in the way" },
			{ "v1.42.0", "SpeedrunBot mines one tree at a time: after a log it takes the logs touching it (the rest of that tree) before walking to another tree, even a nearer one",
					"It mines out the whole ore vein, not just the few the stage needed: every block of the same ore touching what it already broke, within 8 blocks, while its pickaxe can break it (a minute at most per vein)",
					"Picking up dropped items (iron, coal, stone...) never digs into the ground any more. It walks close enough to pick them up (a block away is enough) and skips an item it can't walk to",
					"Bastion remnants now generate in the nether (not in basalt deltas): a blackstone keep on the lava sea or in the netherrack, two floors joined by a stair, piglins inside, chests with gold, obsidian, crying obsidian, iron, string and food, and a treasure chest on gold blocks. /speedrun bastion finds the nearest",
					"SpeedrunBot gets its nether pearls from a bastion or a warped forest. New \"Nether pearls\" setting: Nearest (the closer one), Bastion or Warped forest; also .speedrun pearls nearest|bastion|warped. At a bastion it loots the chests, mines the gold blocks with an iron pickaxe and turns them into ingots, then takes the gold to the piglins and trades. If one runs out before it has enough pearls it tries the other",
					"Piglin bartering uses the 1.16.1 table speedruns are played on: ender pearls 20 in 423 (4 to 8 of them) and fire resistance potions, where 1.16.5's halved the pearls. SpeedrunBot throws gold to every piglin around at once instead of one every 8 seconds, takes the gold in hand a tick before throwing (it once threw its pickaxe), and leaves the thrown gold on the ground alone",
					"While it wears gold armor it no longer attacks piglins (they're peaceful then, and it trades with them), and it never starts a fight with a zombie pigman (the whole pack joins in); it only fights one that just hit it. When healthy it takes drops of up to 7 blocks where there's no other way down (4 damage at most, never below 12 health)",
					"Fixed SpeedrunBot getting stuck for minutes at a crafting table: it clicked the grid the moment the window opened, before the server had sent what's in it, so the server refused every click and nothing was made. It now waits a quarter of a second first (and at furnaces). Chests that don't open get two more tries from closer" },
			{ "v1.41.0", "SpeedrunBot bridges over lava: it drops a block into the lava under the next spot and walks across sneaking, where going round would take longer. With a fire resistance potion (piglins trade them) it drinks it first, or when it falls in or is burning badly in the nether",
					"Warped forests in the nether now fill up with endermen like in 1.16 (on warped nylium near you, up to 10 around). SpeedrunBot asks where the nearest one is (/speedrun warped) and hunts endermen there for its pearls from a 2-block pillar (an enderman can't reach up there, a sword can reach it, and it stares one in the eyes to make it come): before the fortress when the forest is nearer, otherwise after the blaze rods. It gives up after 4 minutes or when the forest is over 400 blocks off, and gets the rest in the overworld at night",
					"Nether strats: piglin trades for gold (pearls, obsidian, fire resistance), fire resistance before lava, lava bridging, hoglins for food when it runs out, the nearer of fortress and warped forest first, and the nether shortcut to the stronghold",
					"SpeedrunBot checks its spawn first like a runner on random seeds (/speedrun spawn): village, temple, lava for a portal, how far the fortress is in the nether, the biome. A bad spawn (fortress over 220 nether blocks off, no village or lava near, an ocean) gets a new world with a random seed, up to \"Most new worlds\" (10). It only does that at the very start with nothing in its bag, and only deletes worlds it made itself (speedrunbot-N), never yours. Turn \"New world on a bad spawn\" off to play the world you're in",
					"With a village near the spawn it goes there first: it opens the chests and takes iron, gold, diamonds, obsidian, food, tools and armor, harvests ripe crops and bakes bread, then gets on with the run (3 minutes at most)",
					"It kills the village iron golem for its 3 to 5 iron like a runner: it pillars 3 blocks up next to it, out of its reach, and hits it from the top" },
			{ "v1.40.1", "SpeedrunBot no longer gets stuck swinging at the block under its feet. Picking up items stopped its digging every tick, so the block started breaking over and over and never broke; it now keeps digging until it's gone",
					"SpeedrunBot steps off ledges up to 3 blocks high instead of only 2 (3 blocks does no fall damage), so it digs down a lot less",
					"SpeedrunBot sprint-jumps on any straight flat run of 4 blocks or more and doesn't turn back mid-jump. New \"Sprint-jump\" setting (on); off it only sprints" },
			{ "v1.40.0", "SpeedrunBot bed bombs the dragon: it makes beds (shears from 2 iron, wool from sheep, 3 planks a bed; \"Beds for the dragon\" sets how many, 6 by default) and keeps 2 more obsidian than the portal needs",
					"In the End it digs a pit beside the exit portal: obsidian where the bed goes, the pit two deep next to it. It waits away from the portal while the dragon flies, and when it sits on the portal drops into the pit, roofs it with end stone (the dragon can't fly through that) and sets off beds by its head, one every half second. The obsidian between the bed and the pit takes the blast",
					"SpeedrunBot works out the way to the stronghold: over land, or back through the nether where it's 8 times shorter, mining the obsidian of the portal it came through and building a new one near the stronghold. It prints both distances and times and takes the faster",
					"Also: water bucket clutch on long falls (not in the nether), sprint-jumping on long straight stretches, gold boots from gold it finds on the way and spare gold thrown to piglins for trades, and it stops eating when the server says it's full",
					"Still work in progress. Seen working in tests: beds going off by the dragon's head for 40-50 damage each while the bot takes 0-1, the route sum, the nether trip and the new portal by the stronghold being built and lit. Not seen yet: a dragon kill (it flies off after 50 damage a landing and crystals heal it) or a full run start to finish" },
			{ "v1.39.0", "New SpeedrunBot (Misc): plays a survival world for you from nothing to the ender dragon. Wood, stone, iron, diamonds, a nether portal made from a lava pool, blaze rods at a fortress, pearls from endermen, eyes of ender, the stronghold, then the dragon",
					"It knows the seed: the fortress and stronghold come from your world, and with \"Knows the world\" it sees ores and lava in loaded chunks. Timer, splits and what it's doing show on the left of the screen",
					"Singleplayer only. .speedrun start, stop, status or reset. Holding a movement key pauses it",
					"Work in progress: each stage was tested on its own, but it hasn't killed the dragon yet. It hits the dragon, dodges its breath and heals, but the end crystals heal the dragon back, so long fights usually end with it being thrown off" },
			{ "v1.38.2", "You can change your in-game username again (Edit Profile) while signed in. Each account remembers its own in-game name; the account name you sign in with, and that friends add you by, stays the same" },
			{ "v1.38.1", "Lunge: new \"Lunge by\" setting. Server modes make a jab at nothing also send a hit on a stand-in target (a made-up one nobody has, or a mob or player too far away to be hurt), the same as jabbing someone, so the server does the lunge instead of your client. Try both on your server; anticheats may flag it" },
			{ "v1.38.0", "AutoJumpReset really jumps now: it used to wait a tick, when the hit had already thrown you in the air, so it almost never fired. It now jumps in the same tick the hit arrives",
					"AutoJumpReset: \"Only when it helps\" (on) only jumps while you sprint at the one hitting you, since a sprint jump when hit from behind adds to the knockback. The label counts the jumps",
					"Scaffold only uses solid full blocks (no torches, flowers, sand, gravel, chests or TNT) and never opens chests, doors or crafting tables it builds against",
					"Scaffold: takes blocks from your inventory when the hotbar runs out, shows how many blocks you have under the crosshair, and Edge safety stops you at edges like crouching (when out of blocks, or always)",
					"KillAura leaves your team and bots alone (Teams and AntiBot), not just friends, and skips hits the server would drop: through walls, or past 6 blocks after your ping",
					"KillAura: Sort (closest, lowest health, nearest crosshair), Stay on target, Not while using items (no hits while eating or blocking, like vanilla) and Weapon only" },
			{ "v1.37.0", "Reach: \"Only hits that count\" (on). Past normal reach an enemy is only targeted when the server would take the hit: 6 blocks feet to feet, 3 through walls, and where they'll be after your ping. No more swings the server ignores",
					"Reach: \"Show distance\" puts a number under the crosshair, green for normal reach, yellow for extra reach that counts, red when it's too far",
					"Reach: blocks the server wouldn't let you break (over 6 blocks from your eyes) aren't started" },
			{ "v1.36.0", "Backtrack counts your ping: it only holds an enemy while a hit sent now would still count when it reaches the server (6 blocks, 3 through walls), so on servers you don't swing at copies that can't be hit",
					"Backtrack Delay: Auto (new default) takes half your ping off the delay, so enemies don't look extra laggy on far servers. Fixed keeps the slider as it is",
					"Backtrack lets go with a quick glide instead of a jump, and holds head turns too so heads don't turn ahead of bodies",
					"The real position box shows if a hit would count right now: green without Backtrack, yellow thanks to it, red not at all" },
			{ "v1.35.1", "Backtrack only holds back the enemy you're fighting (hit in the last 3 seconds or aimed at), so everyone else looks normal. \"Everyone near\" brings back the old way",
					"Backtrack follows the server's own hit check: 6 blocks, or 3 when your enemy's real spot is behind a wall, so the copy you see is only kept while a hit would really count",
					"Backtrack lets go when even the copy you see is out of your reach, and when someone hits you (so you see where everyone really is)" },
			{ "v1.35.0", "Add friends by just typing their name. No code to share any more. If they're offline they get the request the next time they're on Borealis (it waits up to a week)",
					"A new Friends screen laid out like a chat app: a sidebar with Friends, the Feed, groups and direct messages with their faces, and your profile card at the bottom (status, notifications, sign out)",
					"The Friends home has Online, All (with search), Pending (accept, ignore or cancel) and Add Friend, which also lists everyone signed in to Borealis right now with + Add and Message",
					"Friends see the face of your skin, and requests you ignore stop coming back" },
			{ "v1.34.2", "The sign in box always comes before the menu when the game opens (Borealis now loads before the first screen, and a plain menu is swapped out at once)",
					"The sign in box shows the version in its corner" },
			{ "v1.34.1", "The Borealis home screen (your skin card and the corner buttons) is back as the home screen. The Minecraft style one is still in ClickGUI > Title screen",
					"The sign in box now comes first when the game opens, so your password works the first time (the home screen used to show before it)" },
			{ "v1.34.0", "Replays now work like the replay mod on Java: an overlay at the top while watching with play / pause, a speed slider (0.1x to 8x), the replay's timeline with event markers, and a second timeline for the camera path. T frees the mouse to click it",
					"Camera paths have position keyframes (I) and time keyframes (O) on their own timeline: drag them, double click to edit (position, look, roll, time, interpolator), right click to jump to one. Watching someone makes spectator keyframes. Catmull-Rom, Cubic or Linear curves, undo / redo (Ctrl+Z / Ctrl+Y)",
					"Render camera paths frame by frame: MP4 (H.264) or WebM (VP9) at any size up to 4K and beyond, 24 to 240 fps, your own bitrate, name tags on or off and a chroma key sky. Every frame is drawn, so the video never stutters. It goes into Clips and downloads",
					"Event markers (M while recording or watching), replay pictures (taken by itself, or N), the Player Overview (B: watch or hide players), camera roll (J / L, K resets), ambient lighting (Z), a path preview in the world (H), keyframe presets (X), clear (C) and sync (V). The mouse wheel sets the camera speed; right click a player to watch them",
					"The Replay Viewer: pictures, type to search, double click to watch, Rename, Delete, Export and Import (.bcreplay files), and a gear for the settings. A \"Replay name\" box comes up when you leave a recorded world",
					"The Replay Editor: split a replay, or cut parts out of it, at the cursor or at markers. The world stays right after a cut, and the original is kept",
					"New settings: camera (Classic or Vanilla-ish), default interpolator, path preview, keyframe timeline length, remember hidden players, chat while watching, marker key, auto picture, rename box, and the render settings" },
			{ "v1.33.0", "Options is tidier: Replays, Recording & Clips and Screenshots are small icon squares in the corner next to Accessibility Settings (hover one to see its name), and Shaders moved into Video Settings",
					"The Replays page: turn recording on, what gets recorded, how many to keep, and new watching settings (skip length, start speed, camera start, hide mod HUD, timeline, key hints, loop at the end)",
					"Record Screen and Clips are now one recorder, Recording & Clips (in Options). F8, the Start Recording button and .clip all record the same way with the same settings",
					"Lots of new recording settings: custom bitrate, 24/30/60 fps, resolution (Full, 1080p, 720p, 480p), video codec (H.264, VP9, VP8, AV1), game volume, your microphone with its own volume, audio quality",
					"Also: a pause key (F7; paused parts are left out), a countdown before it starts, auto-record when you join, stop when you leave, hide HUD or chat while recording, start/stop sound, popups, download when saved, file names with the world's name, and how many clips to keep",
					"Instant replay can be up to 2 minutes long and has its own quality setting" },
			{ "v1.32.0", "Replays (Misc > Replays, off until you turn it on): records every world you join, then lets you watch it again from the Replays button on the title screen (or .replays)",
					"Watching a replay: fly anywhere with a free camera, pause (P), skip 5 seconds (Left / Right), change speed from 0.25x to 8x (Up / Down) and drag the timeline in the Esc menu",
					"Click a player to watch through their eyes; sneak to fly again",
					"Camera paths: press K to add keyframes, then Play path glides the camera between them. Render path to clip records it into your Clips tab with the HUD hidden",
					"A replay keeps what your game was sent: players, their skins, blocks, chat and sounds. Recording starts when you join a world; .replays stop ends it early" },
			{ "v1.31.1", "Resolution stays full: the game always draws every pixel of your screen (FPSBoost > Resolution only goes lower if you pick 75% or 50%)" },
			{ "v1.31.0", "Better recording: clips are sharper (the bitrate now follows your screen size: up to about 10 Mbit/s at 1080p 60 fps on High, more on Ultra), 60 fps by default, and 192 kbit/s game sound",
					"Clips save as MP4 when your browser can (plays on phones, Discord and in video editors), or WebM (Misc > Clips > File type). WebM clips now have their length written in, so you can skip through them in any player",
					"Instant replay (Misc > Clips): keeps recording in the background while you're in a world. Press F9 to save what just happened (at least the last 30 seconds, length in the settings)",
					"Record Screen (Options) uses the new recorder too: game sound, your Clips quality, no length limit. It goes into the Clips tab and downloads when you stop",
					"FPS: no more screen tearing (the game now hands each frame to the browser in step with your screen)",
					"FPS: new FPSBoost > Resolution: Full (the default, every pixel of your screen), or 75% / 50% if your computer is very slow. It never lowers by itself",
					"FPS: when vsync is switched off because the game can't keep up, it now stays off instead of flipping back every time you look at the sky (each flip was a stutter)" },
			{ "v1.30.0", "Accounts: you sign in when the game starts (or make an account). Your name, friend code, friends, chats and feed belong to your account; accounts are kept in this browser behind a password. Sign out from the Friends panel or with .logout",
					"Chat with anyone signed in: the Friends panel has an Online now list of everyone playing Borealis. Click someone to message them without being friends (Add friend from the chat). Turn off Messages from anyone or Show me in Online now in the Friends settings",
					"Pictures, clips and configs no longer expire: everything you send or get is kept in your browser, and if one expired on the relay before you saw it, the sender's game sends it again (when they're online)",
					"Wardrobe: the Profile button opens your characters side by side. Flip through them with the arrows, wear one, Edit character (the skin and cape editor), delete one, or tap + for a new one. Featured capes and skins along the bottom go straight on. Your in-game name is your account's",
					"New UI sounds (Client > UI sounds: Borealis): a soft click, a blip when you switch a mod on or off, a whoosh when the mods menu opens and a chime for messages",
					"CreamyKeys (Misc): creamy mechanical keyboard sounds while you type, with Creamy, Thocky or Clacky switches",
					"Spear Lunge on servers: the push now comes after the hit (a sprint-hit used to cut it to 60%), and any item with Lunge counts, even a renamed spear" },
			{ "v1.29.0", "Clips: press F8 in game to start recording (with the game's sound) and F8 again to stop. A REC badge shows while recording (it isn't in the clip). Settings in Misc > Clips: record key, max length, quality, 60 fps, game sound",
					"Your clips are in the gallery's new Clips tab (.clips): watch them, download them (.webm), send them to a friend or post them",
					"Feed: a new Feed at the top of the Friends panel (Y) where you post to all your friends: write something, add a picture (Pic) or a clip (Clip), press Post. Friends' posts show up there with their pictures and clips; Like posts, delete your own. .feed opens it",
					"Send clips in any chat with the new Clip button; click a clip to watch it over the game (Esc closes it)",
					"Post from the gallery: the Post button on a picture or clip opens the Feed with it attached" },
			{ "v1.28.1", "Every Combat setting has a real description now (what it does, what the numbers mean), under its name and in the hover box",
					"The Higgsfield picture icons are always on; the Picture icons switch is gone",
					"Send configs to friends: in the Friends panel (Y) press Config in a chat and pick one of your configs. Your friend gets a config card: Add saves it to their configs, then Load switches to it. Works in group chats too. The relay keeps the file for a few hours, so add it soon",
					"Configs only hold module settings now: your friends, chats and other personal data are never saved into, shared with or loaded from a config (older configs are cleaned when you share or load them), and loading a config never turns your Friends panel off",
					"Fixed: buttons on chat cards in the Friends panel (Join on server invites, tapping a picture to zoom) didn't respond to clicks" },
			{ "v1.28.0", "Module settings look like a settings sheet: every setting sits on one card with its name and, underneath, a line saying what it does. Turn the lines off with Menu > Setting descriptions",
					"Mode settings are dropdowns now: click to open the list and pick one (right-click still steps back one)" },
			{ "v1.27.9", "New menu layout: the sidebar has MODULES (each category with how many modules it has) and GENERAL: Menu, Theme, Configs, Socials and Keybinds. The title shows the category in your accent colour with how many modules are enabled",
					"Configs page: name a config and Save as new; each config has Load, Save (overwrite with your current settings), Key, Share (downloads it so friends can Import it) and Delete (click twice). Import config adds a config file someone shared; Backup everything / Load backup are here too",
					"Quick config switcher in the top-right corner of the menu: click it and pick a config to switch to it straight away",
					"Config hotkeys: on the Configs page click Key on a config and press a key or mouse button; pressing it in game loads that config (Backspace or right-click clears it). The config you're on is remembered",
					"Module settings page: a Back button and a card with the module, what it does and its on/off switch at the top; the title stays on the category (\"Combat Modules\")",
					"Fixed: the Bots button in the menu didn't open the bot menu (buttons that open a screen now open over the menu)",
					"PearlHang and DiagonalPearlHang (Movement): press their key to throw a pearl up and then a wind charge at your feet so the burst launches you up after it. Diagonal throws the pearl up at an angle the way you look and the charge just behind you, so you go up and forwards. Silent aim keeps your camera still; both need a pearl and a wind charge in your hotbar or offhand" },
			{ "v1.27.8", "KBDisplace: Chance % setting (1-100): how often a hit gets displaced; the rest are plain hits" },
			{ "v1.27.7", "FastEat module: eats in a few ticks instead of 1.6 seconds on 1.8 servers (most Eaglercraft servers) by sending extra movement packets while you eat; does nothing on 1.9+ servers or in singleplayer, which count eating by server ticks; anticheats usually notice it. Settings: extra packets per tick, golden apples only, potions and milk too",
					"CobwebPlacer (auto cobweb): aims where a moving player is about to be, and refills cobwebs from your inventory when your hotbar runs out. Set Trigger to Auto for it to web enemies by itself",
					"AutoCobweb module: webs the nearest enemy by itself (no key), with Silent aim (only the server sees you turn, your camera stays still) and a same-tick swap so your hand never visibly changes; aims where they're going, skips anyone already webbed, refills from your inventory" },
			{ "v1.27.6", "KBDisplace: Silent aim setting: the turn only goes to the server for the hit (then straight back) and your camera stays still" },
			{ "v1.27.5", "KBDisplace module: flicks your camera just before a sprint or Knockback hit so they fly where you choose: Left, Right, or Off the edge (towards the nearest drop near them). Max flick angle, flick back (Smooth, Instant or Stay). Only the extra knockback (sprinting, Knockback enchant) follows your facing; the base push is always straight away from you",
					"AutoPlay: blocks their swing with the shield and hits back while they recharge; doesn't swing while they're still invulnerable; eats golden apples when they've been knocked away (or when very low)" },
			{ "v1.27.4", "FPS: no more 30 FPS cap. Vsync (on by default, and SmoothFPS's Match monitor) waits for the next screen refresh, so a frame just a bit slower than 60 FPS dropped you to exactly 30. Now when vsync holds you under 55 FPS it switches itself off and you get everything your computer can draw; it comes back only when the game can do 75+ without it. Nothing caps you under 60 any more, menus included (DynamicFPS still lowers it when the tab is unfocused, hidden or idle)" },
			{ "v1.27.3", "AutoMace silent aim: while falling you don't need your crosshair on them. On click: a click that misses slams the best target in reach; Auto hit: it slams by itself. Only targets inside the Silent aim FOV and in plain sight (not through walls); you're turned toward them on the server's side just before the hit while your camera stays put. Settings: Silent aim, Silent aim FOV" },
			{ "v1.27.2", "Spear Lunge is exactly Java Edition 1.21.11's (its lunge.json): 0.458 per level along where you look with the up/down part removed, no hop; not while riding, gliding or in water; 1 durability and 1 hunger per level. The Lunge module (spear Lunge on servers) is on by default" },
			{ "v1.27.1", "AutoPlay fights smarter: shield up while your swing recharges and down just in time for the hit, so the bots' hits mostly land on the shield; never swings into a raised shield (strafes round it instead); crit jumps timed so you're falling as the swing finishes charging. Crits default to Always, golden apple at 10 HP",
					"SpearLunge module: Lunge with spears on servers is pushed by your client, which anticheats pull back. It's off by default now; turn it on for servers without an anticheat. Singleplayer Lunge works either way",
					"Bot menu: Build arena here makes a PvP arena where you stand (25x25 stone brick floor with lights, walls with glass so nobody falls off) and puts you in it; then Start fight" },
			{ "v1.27.0", "Bot menu (.bots, or the Bots module): sword PvP practice in your own singleplayer world. Pick how many bots (1-5), their skill (Easy, Normal, Hard) and kit (full PvP, sword, axe), and whether you get the same kit; Start fight puts them in front of you, Next round heals and re-kits everyone and puts them back. Works without cheats in your own world",
					"AutoPlay: plays sword PvP for you against those bots: aims, runs in, strafes, W-taps, times hits to your swing, jumps for crits, blocks with a shield and eats golden apples when low, respawns and starts the next round by itself. Wins, losses and streaks are kept in the menu. Singleplayer only" },
			{ "v1.26.3", "Spear Lunge works like 1.21.11: a jab with a Lunge spear hops you about a quarter block and throws you 0.458 blocks/tick per level the way you're looking (farthest looking level), so you fly forward a few blocks instead of stopping after one (on the ground the push used to be eaten by friction straight away). Works at 6 hunger (it needed 7). In singleplayer it costs 1 hunger per level and 1 durability like the real one" },
			{ "v1.26.2", "AnchorMacro is fast: place, charge, wall and blow up all happen in the same tick by default (the step delays are 0 now; they were 1 tick each). It no longer waits for the server to confirm the explosion before you can do the next anchor: that's checked in the background and clicked again if the server missed it. Anchors you place while it's busy are done straight after, and only clicks on the anchor it's working on are held back",
					"AnchorMacro Safe mode walls the anchor when it's below you too (the usual case: on the ground in front of you): the block goes on top of it and it's set off from the far side. Before, it only walled anchors level with you and blew the rest up with no wall" },
			{ "v1.26.1", "AnchorMacro on servers: catches every anchor you place (holding right-click, or your last anchor, used to be missed); your own right-clicks are held back while it works (a held right-click clicked glowstone or your totem on the anchor out of order, leaving ghost blocks or real glowstone); Shroomlight (it shows up as glowstone) isn't used to charge any more; tells you if glowstone in your offhand stops the anchor going off",
					"AnchorMacro: Say what happened in chat: after each anchor it says each step (placed > charged > wall > clicked with...) and whether it went off, so you can see what a server is blocking" },
			{ "v1.26.0", "New Edit Profile screen: a big 3D preview that walks, follows your mouse and turns when you drag it; every skin and cape as a picture grid; upload your own skins (64x64 or old 64x32, Classic or Slim arms) and capes, right-click one of yours to remove it; random name button. 6 more capes (Common, Enderman, Java Edition, Minecon 2013 alt, Mojang Staff, Moon) that other players see too",
					"AutoMace stun slams are reliable: the mace slam goes out straight after the axe hit, before your movement (it used to come after, so if that movement landed you the server reset your fall and the slam did nothing). Reach is measured from your eyes to their hitbox like the game. New: Stun slam: say what happened in chat",
					"TriggerBot timed crits: waits for more than 90% charge (what the server needs for a crit); while falling it waits for the charge if that finishes before you land; Jump for crits jumps early so the fall starts as your swing finishes charging, and not under a ceiling" },
			{ "v1.25.0", "Shader Packs: add your own OptiFine shader packs (the .zip files made for OptiFine 1.8) in Options > Shaders > Shader Packs. Pick a pack's .zip, choose it from the list and press Done; switch packs or turn them off any time, or delete ones you don't want",
					"Packs are translated to run in the browser: their gbuffers, shadow, deferred, composite and final programs, extra colour buffers, block.properties, shaders.properties and noise textures. If part of a pack can't be translated it's skipped and the screen tells you which part",
					"Tested with XorDev's Default, DOF, Vaporwave and Ominous packs. Big packs made for powerful PCs (SEUS, BSL, Sildur's...) may load but run slowly or look different in the browser; PBR Shaders turn shader packs off and the other way round" },
			{ "v1.24.0", "PBR shaders complete: realistic water (waves, reflections of the land and sky, refraction), reflections on glass and wet surfaces, coloured shadows through stained glass and water, light shafts and bloom; glowing spider and enderman eyes; lightning lit properly",
					"Shader performance: PBR Render Scale (draw the shaders at 50-100% size and scale up), Auto Scale (lowers the scale by itself to keep 40+ FPS), Reflection Updates (refresh reflections every 2nd or 3rd frame while you stand still) and PBR Quality presets (Low, Medium, High, Ultra) in Options > Shaders",
					"Spear animations: held low like a lance while charging and a straight jab when you attack, in first and third person (charging a spear no longer blocks hits like a shield). Spyglass raised to the eye, goat horn to the mouth, brush brushing",
					"Wavy capes with real physics: a cape on springs that streams back when you run, swings when you stop or turn and flutters faster the faster you go. Works on all players' capes, not just Borealis ones (Cosmetics > Wavy capes on all players)",
					"Fixed the hole in the water surface above kelp, seagrass and sea pickles (they now hold real water)" },
			{ "v1.23.0", "Real shaders: the EaglercraftX PBR shader pack (lax1dude's High Performance PBR) now runs in 1.12. Turn it on in Options > Shaders > PBR Shaders: real sun shadows from blocks and mobs, an atmospheric sky, sun-lit water you can see through, ambient occlusion, HDR exposure and waving grass and leaves, plus light shafts, bloom and lens flares in its settings",
					"Torches and other glowing items light up the world around you while held (Dynamic Lights)",
					"Needs a computer with a graphics card (WebGL 2); colour presets in Options > Shaders still work with or without it",
					"Not yet in this version: realistic water waves/reflections and coloured shadows through stained glass" },
			{ "v1.22.2", "Fixed the spear charge: holding right-click while sprinting or riding now really charges and hits (it never ran before), you keep your speed while charging, and the hit strength follows your real speed" },
			{ "v1.22.1", "Shaders (Options > Shaders): Vibrant, Cinematic, Warm Sunset, Cool Night, Dreamy, Retro and Noir, with strength, bloom, vignette and sharpen sliders. Screenshots and Shaders buttons side by side in Options",
					"Fixed Modern worlds in the browser: biomes, terrain and chunks now always line up (the noise wasn't the same from one piece to the next), so oceans are real oceans again with kelp forests, seagrass and sea pickles on sand, gravel and clay floors. Make a new Modern world: ones made with v1.22.0 won't join up with new chunks",
					"Fixed trail ruins sticking out of hills and trees: they follow the real ground and stay buried",
					"Fixed lying flat (swimming pose) while sitting in a boat" },
			{ "v1.22.0", "Modern world generation (new worlds default to the Modern (1.21) world type): continents and oceans, mountain ranges with jagged peaks, plateaus, windswept hills and river valleys from the 1.18+ climate noise, and the modern biome layout",
					"Heights are the modern game's moved up by 64 so everything fits in 1.12: sea level is y 127 and deepslate runs from the bottom to y 64-72 (65 to 73 layers, like -64 to 0-8). The very tallest peaks are squeezed a little to stay under y 255",
					"Noise caves: cheese caverns, spaghetti tunnels, noodle caves and cave entrances, with aquifers (caves under the sea and near rivers are flooded, some deep caves have their own water table, lava at the very bottom)",
					"New biomes: meadow, grove, snowy slopes, jagged / frozen / stony peaks, warm / lukewarm / cold oceans (and deep ones), plus real mangrove swamp, cherry grove, pale garden and bamboo jungle biomes. /locatebiome finds all of them",
					"Ores at modern heights (iron high in mountains, diamonds deep), deepslate ores in the deepslate layer, emeralds in mountain biomes, goats on the peaks",
					"1.21.9 copper golem statues: a fully oxidized copper golem turns into a statue; right-click with an empty hand to change its pose, use an axe to bring it back to life",
					"1.21.11: the Lunge enchantment for spears (jab forward; only where this game runs the world), zombie horsemen (zombies riding zombie horses with iron spears)",
					"Settings screens like 1.21.11: Options, Music & Sounds (UI volume, music frequency, now-playing toast), Controls (toggle sneak / sprint / attack / use, sprint window, operator items tab), Chat (text background opacity, line spacing, chat delay, save unsent chats), Accessibility (distortion, FOV effects, damage tilt, glint speed and strength, darkness pulsing, notification time, high contrast block outlines, hide sky flashes / splash texts, panorama speed), Video (preset, preferences, vignette) and Resource Packs with a search box",
					"Debug Console, Record Screen and Screenshots buttons in Options (recordings download as .webm; Screenshots opens the gallery)" },
			{ "v1.21.2", "1.21.2 bundles in 17 colours: they hold a stack's worth of mixed items. Right-click items with a bundle (or a bundle with items) to put them in, right-click an empty slot to take the last item out, use it in your hand to tip everything out; the tooltip lists what's inside",
					"Copper chests only pair up with the same copper chest" },
			{ "v1.21.1", "1.21.6 Chase the Skies: happy ghasts. Put a harness (16 colours) on one and up to four players can ride on top; the first rider steers where they look, jump to rise. Dried ghast blocks (in the nether, or crafted) rehydrate next to water into ghastlings that follow snowballs and grow up. Music discs Tears and Lava Chicken",
					"1.21.9 The Copper Age: copper golems (carved pumpkin on a copper block) carry items from copper chests to chests that already hold them; copper chests, lanterns, bars, chains and torches that oxidize (honeycomb waxes, axes scrape); shelves for every wood that show three items; copper tools, armour, nuggets and horse armour",
					"1.21.11 Mounts of Mayhem: spears in seven materials (hold right-click while sprinting or riding to charge like a lance), nautiluses you tame with pufferfish and ride underwater with a saddle (and nautilus armour), zombie nautiluses ridden by drowned, camel husks ridden by husks and parched desert skeletons with Weakness arrows, netherite horse armour" },
			{ "v1.21.0", "1.21.4 The Garden Awakens: pale gardens grow in roofed forests (new chunks) with pale oak trees hung with pale moss, pale moss on the ground and eyeblossoms that open at night",
					"Creaking hearts sit in some pale oak trunks; at night they wake and send out a creaking that only moves while nobody looks at it and can't be hurt while its heart stands (hitting it grows resin on the trunk). Break the heart to destroy it",
					"New blocks and items: the pale oak wood set with signs, hanging signs, boat and chest boat, pale moss block and carpet, pale hanging moss, creaking heart, resin clumps, resin block, resin bricks (stairs, slab, wall, chiseled) and resin brick",
					"1.21.5 Spring to Life: warm and cold cows, pigs and chickens spawn in hot and cold biomes (with blue and brown eggs that hatch them), leaf litter, bushes, firefly bushes with fireflies at night, wildflowers, cactus flowers and short / tall dry grass",
					"New command /locatebiome <biome> (also finds pale_garden and cherry_grove)" },
			{ "v1.20.4", "Bots for PvP practice (like the HeRoBot mod), in singleplayer: /playerspawn <name> [at x y z] [facing ...] [in survival] spawns a bot player; /player <name> attack|use|jump|swing|drop|swapHands [once|continuous|interval N], move forward|backward|left|right, look ..., sneak, sprint, hotbar N, stop, kill, disconnect, copycat",
					"Bots take damage and knockback, fall, eat, use items and respawn. Borealis extras: /player <name> kit pvp gives a diamond kit, /player <name> fight [player] [easy|normal|hard] makes it fight you (chases, strafes, crits, blocks with a shield, eats golden apples)",
					"Three downloads: Borealis (modern menus), Borealis Classic (the original Borealis menus) and Eaglercraft without Borealis (just the game with the backported 1.13-1.21 content)" },
			{ "v1.20.3", "New 1.21-style title screen: Minecraft logo over the panorama, Singleplayer, Multiplayer, Borealis Mods, Profile / Language / Accessibility icons, Options and Friends (ClickGUI > Title screen switches back to the Borealis menu)",
					"Video Settings in 1.21 sections (Display, Quality & Performance) with new options: Biome Blend, Entity Distance, Weather Effect Radius, See-Through Leaves and Reduce FPS when AFK",
					"New Accessibility screen: subtitles, auto-jump, chat text size and opacity, brightness, FOV",
					"Chat suggestions now work for command arguments too (/gamemode shows survival, creative, adventure, spectator; /tp shows players) and stay correct when the server is slow" },
			{ "v1.20.2", "Modern menus: buttons, sliders and text boxes use the 1.21 look (white outline on hover, white text), and scrolling lists like Video Settings drop the dirt bars for thin separator lines (ClickGUI > Modern menus)",
					"Chat suggestions: typing a /command shows a list of matching commands and arguments above the chat box; Up/Down to pick, Tab to fill in, Esc to hide (ClickGUI > Chat suggestions)",
					"Chat preview: messages with &-colour codes show how they will look before you send them",
					"Chat history: chat and your last 100 sent messages (Up arrow) are kept when you leave a server and after reloading, with an Earlier chat divider (ClickGUI > Keep chat history)" },
			{ "v1.20.1", "Cherry groves are now round patches in plains and mountains with no oak or birch trees mixed in, packed with full dome-shaped pink canopies and hanging petals (no more flat blobs with holes on top), and they stay off snowy peaks",
					"Seagrass and kelp in shallow water no longer show up as lighter teal squares from a distance" },
			{ "v1.20.0", "1.21 Tricky Trials: trial chambers buried around y 20 in about half of all regions, built from tuff and copper, with trial spawners (beat their wave for rewards and trial keys; they rest for 30 minutes), vaults and ominous vaults you open with trial keys (each player gets the loot once), decorated pots and chests",
					"The breeze (leaps about, shoots wind charges, projectiles bounce off it) and the bogged (a mossy swamp skeleton with poison arrows; shear it for mushrooms)",
					"The mace (made from a heavy core and a breeze rod): fall onto something for a smash attack that hits harder the further you fell and cancels your fall damage, with the Density, Breach and Wind Burst enchantments. Wind charges: throw one at your feet to launch yourself; they also open doors and flip levers",
					"Bad Omen now comes from ominous bottles (raid captains drop them); in trial chambers it turns into Trial Omen and makes the spawners ominous: more mobs with gear and better loot. New effects and potions: Wind Charged, Weaving, Oozing, Infested",
					"The crafter (put a recipe in, give it a redstone pulse to craft), tuff stairs, slabs, walls, polished tuff, tuff bricks and chiseled tuff, and chiseled copper, copper grates, copper bulbs (a pulse toggles them), copper doors and copper trapdoors in every oxidation stage (waxable)",
					"Music discs Creator, Creator (Music Box) and Precipice" },
			{ "v1.19.0", "Fixed: swimming into a wall, a boat or anything else no longer stops your swim, on servers too",
					"Fixed: the glowing ESP outline around an enchanted item someone holds now follows the item's shape instead of a big square",
					"1.20 smithing table: put in a smithing template, then gear and a material. The netherite upgrade template turns diamond gear into netherite (the crafting grid version now needs the template too). 18 armour trims in 11 material colours show on worn armour and in the tooltip",
					"Smithing templates are found in chests: nether fortresses (netherite upgrade, rib, snout), desert temples (dune), jungle temples (wild), mansions (vex), strongholds (eye), end cities (spire), dungeons (sentry, coast), trail ruins (wayfinder, raiser, shaper, host), ancient cities; elder guardians drop tide. Copy a template with 7 diamonds and its block",
					"1.20.5: armadillos in savannas and badlands (they roll up when you run at them, drop scutes, and give one when brushed). Wolf armour from 6 scutes: put it on your tamed wolf to soak up damage, dye it, repair it with scutes, cut it off with shears",
					"Nine wolf variants (pale, ashen, black, chestnut, rusty, snowy, spotted, striped, woods) depending on the biome, and wolves now also live in savannas, badlands, jungles and snowy places" },
			{ "v1.18.0", "1.20 Trails & Tales: cherry groves (in some hills, forests and plains) with cherry trees, pink petals and falling blossoms, and the full cherry wood set; the bamboo wood set, bamboo mosaic, the bamboo raft and raft with chest",
					"Signs for crimson, warped, mangrove, cherry and bamboo, and hanging signs for every wood (under a block on chains, or on a bracket against a wall). Signs can be dyed, made to glow with a glow ink sac (an ink sac undoes it), waxed with honeycomb, and edited again by using them",
					"Archaeology: brush suspicious sand and gravel (under desert wells and temples, on the sea floor, and in buried trail ruins in taiga, jungle and forest) to find 23 kinds of pottery sherds, sniffer eggs and more; craft sherds and bricks into decorated pots (they hold a stack of items)",
					"Sniffers hatch from sniffer eggs and dig up torchflower seeds and pitcher pods; torchflowers and pitcher plants grow from them. Camels in deserts: two riders, and they dash instead of jumping",
					"Chiseled bookshelf (6 book slots, comparator reads the last slot used), calibrated sculk sensor, piglin heads (charged creepers), music disc Relic, smithing templates (armour trims come next)",
					"Fixed: one bad recipe file no longer turns off all crafting" },
			{ "v1.17.0", "1.19 The Wild Update: mangrove swamps (about half of all swamps) with mud and mangrove trees standing on arching roots, the full mangrove wood set, mangrove roots, mud, packed mud and mud bricks (use a water bottle on dirt to make mud)",
					"Frogs (temperate, warm and cold, by where they grew up) that eat small slimes and turn small magma cubes into froglights; breed them with slimeballs and they lay frogspawn that hatches tadpoles (catch them in a bucket)",
					"Allays: give one an item and it collects every matching item nearby and brings it to you, or to a note block you played. Allays dance to jukeboxes, and a dancing allay given an amethyst shard duplicates",
					"The deep dark: some regions get sculk over their cave floors with sculk sensors, sculk shriekers and catalysts (mobs you kill near a catalyst spread sculk instead of dropping experience)",
					"Shriekers warn you and give you Darkness; the fourth warning summons the Warden: 500 health, finds you by sound (sneak!), hits for 30, breaks shields, and fires a sonic boom through walls. It digs back into the ground when it's quiet",
					"Ancient cities at the bottom of deep dark regions: a huge dark cavern with a reinforced deepslate portal, huts with loot (echo shards, Swift Sneak books, disc fragments) and shriekers everywhere",
					"Boats with chests (every wood), the mangrove boat, recovery compass (points to where you last died), goat horns (goats ramming a hard block drop one), music disc 5 from 9 disc fragments, echo shards, the Swift Sneak enchantment and the Darkness effect",
					"Fixed: breaking a log or leaves next to azalea leaves crashed the game; crimson and warped fence gates showed as missing models" },
			{ "v1.16.1", "1.17 mobs: axolotls in lush caves (they fight drowned and fish with you, play dead when hurt, catch them in a water bucket, breed with a bucket of tropical fish), goats in the mountains (they jump high, ram mobs and players, and can be milked), glow squids deep underwater",
					"Buckets of cod, salmon, pufferfish and tropical fish: right click a fish with a water bucket to catch it, then put it back anywhere",
					"Glow item frames: craft an item frame with a glow ink sac; whatever you put in it shines in the dark",
					"Fixed: the black square you could see in the water's surface from underwater above kelp and seagrass" },
			{ "v1.16.0", "Oceans: boats no longer sink into the water where seagrass or kelp reaches the surface",
					"Brighter, clearer water like 1.13+: light only fades 1 level per block of water, and the underwater fog is a lighter blue that clears up the longer you stay under. Your existing worlds are relit once, the first time each chunk loads",
					"1.17 Caves & Cliffs: deepslate below y 16 (cobbled, polished, bricks, tiles with stairs, slabs and walls), deepslate ores, tuff, calcite, smooth basalt",
					"Copper: ore, raw copper, ingots and blocks that slowly turn green. Wax them with honeycomb, scrape them with an axe; cut copper with stairs and slabs; lightning rods attract lightning",
					"Amethyst geodes with budding amethyst that grows crystals; amethyst shards, tinted glass and the spyglass (hold right click to zoom)",
					"Dripstone caves (stalactites fall when you break their support, stalagmites hurt to land on), lush caves (moss, azaleas, glow berries on cave vines, spore blossoms, dripleaves you can stand on until they tip), glow lichen",
					"Powder snow (you sink and freeze, leather boots let you walk on it, scoop it up with a bucket), candles in 17 colours (stack up to 4, light with flint and steel, put one on a cake), the sculk sensor, the light block, raw iron/gold/copper (iron and gold ore now drop raw ore), infested deepslate",
					"Fixed: an axe now strips crimson and warped stems and hyphae" },
			{ "v1.15.0", "Crossbows: hold to pull back, let go to load (an arrow, or a firework rocket from your off hand), then click to shoot. Quick Charge, Multishot and Piercing enchantments, and the 1.14 aiming and loading poses",
					"Firework rockets shot from a crossbow fly straight and burst on what they hit; Piercing arrows go through several mobs and straight through shields",
					"Pillagers now carry crossbows: they pull back, take aim and shoot",
					"Bamboo: groves on podzol in jungles; plant it on grass, dirt, sand or gravel and it grows up to 16 blocks tall (bone meal speeds it up). 2 bamboo make a stick, and it burns as fuel. Pandas now eat and breed with bamboo",
					"Raids: kill a patrol captain (the pillager with the banner) to get Bad Omen, then walk into a village. Waves of pillagers, vindicators, witches, evokers and ravagers attack (3/5/7 waves on easy/normal/hard), with a raid bar at the top of the screen. Win and you get Hero of the Village: villagers sell to you for less",
					"Shields: a ravager that hits your raised shield is stunned, then roars and knocks back everything nearby. Blocking arrows, axes knocking your shield out and the blocking pose were all tested and work",
					"Cats now really move into villages (they never spawned before), jungle bamboo no longer gets stuck behind ferns, and pillager patrols count days on the day clock",
					"HUD elements at the top of the screen (like the compass) move down out of the way of boss bars" },
			{ "v1.14.0", "Basalt deltas look like 1.16 now: shallow lava pools with magma rims all over the ground, clusters of tall basalt columns (some hanging from the ceiling), no soul sand or gravel",
					"Each nether biome has its own fog colour (grey-purple deltas, red crimson forests, dark purple warped forests, teal soul sand valleys), and ash drifts through the basalt deltas; this works on servers too",
					"New ocean mobs: turtles on warm beaches (breed them with seagrass; babies drop scutes when they grow up, 5 scutes make a turtle shell that lets you breathe longer under water), pufferfish that puff up and poison you, and tropical fish in many colours",
					"Foxes in taigas (white ones in snowy taigas): they sleep in the day, hunt chickens and rabbits at night and breed with sweet berries",
					"Pandas in jungles, with all 7 personalities. There's no bamboo yet, so they take sugar cane",
					"Cats move into villages: 11 coats, tame them with raw fish, and dye a tamed cat's collar",
					"Pillager patrols from day 5 (led by a captain with the ominous banner; they use bows because there are no crossbows yet), ravagers, and the wandering trader, who visits with two llamas, sells rare blocks for emeralds and leaves after 2 days",
					"Nether: hoglins in crimson forests (scared of warped fungus; they turn into zoglins outside the nether), zoglins, and striders that walk on the lava sea. Saddle a strider and steer it with a warped fungus on a stick" },
			{ "v1.13.0", "Fixed: cobblestone stairs showed as purple and black blocks (the new 1.14 stone stairs had taken their name); the client now refuses any new block that reuses a 1.12 name",
					"Fixed: water around plants at the top of the water (seagrass, kelp, sea pickles in shallow water) no longer sticks up as see-through boxes",
					"Better nether: crimson and warped forests, soul sand valleys and basalt deltas now follow natural borders instead of chunk edges, and basalt deltas are basalt and blackstone all the way through",
					"New mobs (singleplayer and worlds you host): drowned in oceans and rivers, phantoms (they come for players who haven't slept in 3 days; drop phantom membrane, which repairs elytra), dolphins, cod and salmon",
					"Bees, beehives and bee nests (on trees in plains and flower forests): bees carry nectar home and fill the hive with honey; shears give honeycomb, a glass bottle gives honey (a campfire underneath keeps the bees calm)",
					"Piglins in the nether: friendly if you wear gold; give them a gold ingot and they trade you something; they turn into zombie pigmen in the overworld, and zombie pigmen now look like 1.16 zombified piglins" },
			{ "v1.12.0", "Fixed: your hand disappeared in first person while swimming",
					"Fixed: worlds made before the 1.13 update now grow kelp, seagrass and sea pickles too (each old ocean chunk gets them once, the first time it loads), and rivers have seagrass",
					"1.14 (singleplayer and worlds you host): lanterns, campfires (shovel puts them out), sweet berry bushes in taigas, cornflowers, lilies of the valley, wither roses, barrels, smokers and blast furnaces (twice as fast), smooth stone, smithing / fletching / cartography tables, 13 new stairs",
					"1.15: honey blocks (sticky: slow, low jumps, slide down the sides, soft landings, pistons pull them), honeycomb blocks, honey bottles (cure poison), honeycomb",
					"1.16: the nether now has crimson and warped forests with huge fungi, soul sand valleys and basalt deltas in new nether chunks; ancient debris, netherite scrap and ingots, netherite tools and armour (upgrade diamond gear with a netherite ingot in the crafting grid, enchantments kept; netherite never burns); crimson and warped wood sets with fences and gates; blackstone, basalt, soul soil, soul torches, lanterns and campfires, shroomlight, crying obsidian, chains, target blocks, lodestone, quartz bricks",
					"Netherite pickaxes can mine obsidian (1.12 only allowed exactly diamond level)" },
			{ "v1.11.0", "Swimming now feels right in first person: your view drops to swim height while you swim, on servers too (only the camera moves; your real hitbox stays what the server expects), and every eye-height change (sneak, swim, crawl) glides instead of snapping",
					"1.13 blocks (singleplayer and worlds you host): stripped logs, wood and stripped wood for every tree (strip with an axe), trapdoors, buttons and pressure plates for every wood, blue ice, prismarine stairs, dried kelp (block and snack)",
					"1.13 oceans: kelp forests, seagrass meadows, tall seagrass and glowing sea pickles in new ocean chunks. They sit in water like real 1.13 plants: you swim through them, they never wash away, and breaking one leaves water" },
			{ "v1.10.0", "Swimming (from 1.13): sprint under water to swim flat, steer up and down with where you look, and squeeze through 1-block gaps. Crawling (from 1.14): no room to stand, like under a closed trapdoor, and you crawl. Full physics in singleplayer and worlds you host; on servers you see the pose only, so you never rubber-band",
					"Backport groundwork: room for 3,000+ new blocks and items with fixed ids, with vanilla servers and old worlds unchanged" },
			{ "v1.9.1", "OffhandKey (Player, on by default): like modern Minecraft, hover any item in your inventory and press your swap-hands key (F) to swap it with your offhand" },
			{ "v1.9.0", "Cosmetics other Borealis players can see: anyone using Borealis on the same server sees your cape, wings, halo, hat and pet, and you see theirs (Cosmetics > Share settings to turn either off)",
					"Wavy capes: Borealis capes ripple as you move (Cosmetics > Cape: wavy, with a wave strength slider)",
					"A Borealis logo in the menu, on the home screen and as the browser tab icon",
					"New EnchantGlow (Render): your own colour and speed for the enchantment shimmer on items and armour, and a soft glow behind enchanted items in your hotbar and inventories. Allowed on Tierfall",
					"More colour settings: chunk borders, storage ESP (each container), light levels, nametags (background, name, edges), HitboxView lines and death waypoints",
					"Much better FPS in crowded lobbies: only the nearest players are drawn (friends always are), only the nearest get nametags, far players skip armour, capes and cosmetics, and off-screen nametags are skipped (FPSBoost > Crowds settings)" },
			{ "v1.8.0", "Menu themes (Client settings > Menu theme): Midnight, Ocean, Sakura, Forest, Ember, Amethyst and Black",
					"HUD styles (HUD > HUD style): Glass, Solid, Outline or Clear, and a new Ping graph",
					"More cosmetics: Galaxy and Flame capes, Butterfly wings, Cat ears, Witch hat and Headphones, and pets (Orb, Cube buddy, Mini ghast)",
					"AutoJumpReset is allowed on Tierfall" },
			{ "v1.7.1", "New HitboxView (Render > ESP & tags): a nicer F3+B with hitboxes in your own colour, optional fill, eye line and look direction; hidden behind walls and allowed on Tierfall" },
			{ "v1.7.0", "New Cosmetics (Render > Effects): capes (Solid, Aurora, Stripes), Angel or Dragon wings that flap, a halo, and hats (Top hat, Crown, Party hat, Horns), all in your own colour from the colour wheel. Only you see them",
					"Nametags and Cosmetics are allowed on Tierfall" },
			{ "v1.6.2", "FullBright and FreeLook are allowed on Tierfall" },
			{ "v1.6.1", "On Tierfall only looks-only mods run (HUD, crosshair, animations, hit colour, zoom...), plus toggle sprint / sneak and the FPS savers; Combat, Bagel SMP and every other mod pause there and come back on when you leave",
					"Tierfall pinned at the top of the server list (play.tierfall.net)" },
			{ "v1.6.0", "Colour wheel for every colour setting: pick Custom in ESP, Tracers, Block outline, Crosshair, Trajectories, HitColor, module list, Jump circles, Target, Trails, Trader and Spawner finder, then click the colour swatch",
					"Animate any custom colour: Gradient between two colours you pick, Pulse (breathes brighter and darker) or Rainbow, with a speed slider",
					"HitColor's red / green / blue sliders are replaced by the colour wheel" },
			{ "v1.5.1", "Smoother elytra flying: while you glide, new chunks load in the background instead of freezing the game for a moment",
					"Fix: the inventory's potion effect boxes and recipe book button were missing with the built-in modern textures" },
			{ "v1.5.0", "Elytra works like normal 1.12 again: the early glide and early rocket boost from v1.4.9 made servers pull you back, so they are gone (AutoElytra's fix stays)" },
			{ "v1.4.9", "Elytra: gliding starts the moment you press jump in the air, and firework boosts start the moment you use the rocket, instead of a ping later (no more laggy, rubber-banding flight)",
					"Fix: AutoElytra only accepted broken elytras (it never equipped a working one)",
					"Anchor Macro: charging and setting off now go straight to the server, so no more ghost glowstone blocks (which also broke Safe mode's wall), and it works while you crouch" },
			{ "v1.4.8", "Every shield break is a stun: ShieldBreaker follows up any shield that breaks near you, AutoMace slams it while you fall, both with a chance % setting",
					"ShieldView shows stunned players with a red outline and a countdown",
					"AutoMace: stun slam also when unsure (they hold a shield and face you), so it no longer misses when the server doesn't say they're blocking",
					"AutoMace: uses the Wind Burst mace first, breach swap on armoured players, and turns you toward the target server-side" },
			{ "v1.4.7", "Shield detection fixed for servers that don't always send the \"using item\" info: a blocked hit, the shield block sound or a hit that doesn't hurt a shield holder now counts as blocking",
					"An axe-broken shield (break signal or sound) counts as down for 5 seconds, so nothing tries to stun it again",
					"ShieldView, ShieldBreaker, AutoMace stun slam and TriggerBot all use the same detection; .shieldinfo shows what your client sees" },
			{ "v1.4.6", "AutoMace stun slam: waits until the shield really blocks so the axe always stuns it, can slam in the same tick, skips it if you'd land first",
					"AutoMace: choose what you hold after the hit (what you had, sword or mace), and stun shields even without a mace" },
			{ "v1.4.5", "TriggerBot: waits until the target can take damage again so no swings are wasted, skips raised shields unless you can axe them",
					"TriggerBot: Players / Mobs / Animals switches, respects AntiBot, Teams and Friends, pauses while you eat or use items, optional hold-to-attack" },
			{ "v1.4.4", "ESP: new Glowing style (now the default): the spectral-arrow outline that hugs their shape, visible through walls",
					"TargetRenderer: new Glowing style that outlines who you're fighting the same way",
					"Fix: mobs and players with the Glowing effect (spectral arrows, /effect glowing) now really glow; Eaglercraft drew nothing for them" },
			{ "v1.4.3", "ShieldBreaker rewritten: waits until a raised shield really blocks (5 ticks) so the axe hit always disables it, Auto finds the nearest blocking player by itself, then bursts follow-up hits",
					"TargetRenderer: new Halo, Orbit and Spirit styles, colour choices, smooth fade in and out, red flash on hits",
					"ESP: new Glow style, fades far-away enemies, smoother health bar with the number when low",
					"Trails: glowing ribbon look. JumpCircles: soft glowing ripple. Nametags: coloured edge and a health bar track" },
			{ "v1.4.2", "TriggerBot crit timing: waits for the falling part of your jump so the hit is a critical",
					"TriggerBot \"Jump for crits\" jumps for you when the target is lined up, and stops your sprint for the hit (1.12 never crits a sprinting hit)" },
			{ "v1.4.1", "New CPS counter on the HUD: left and right clicks per second, a bar that fills as you click faster, and your best",
					"New Combo counter on the HUD: counts hits that really land, pops on every hit, ends when you're hit or after a pause, shows your best combo",
					"Both can be moved in Edit HUD and turned off in the HUD settings" },
			{ "v1.4.0", "New CommandShortcuts (Bagel SMP): press K for a menu of buttons for /ah, /sell, /home, /kit and more; edit them right in the menu",
					"New AfkGuard (Bagel SMP): while you're AFK it sounds an alarm if you take damage, get hungry or a player comes near, and can leave the server for you" },
			{ "v1.3.9", "Every category is split into sections now, not just Combat",
					"Movement: Moving, Flying & falling, Bridging. Player: Clicking, Inventory, Shortcuts",
					"Render: HUD & menu, ESP & tags, Camera, World, Effects. Bagel SMP: Money & spawners, Finding bases, Building & mining",
					"Misc: Friends & chat, Server, Performance, Tools. New Higgsfield icons for the sections" },
			{ "v1.3.8", "Combat is split into sections: Fighting, Crystal & Anchor, Defense and Utility (tabs in Modern, foldable groups in Window and Panels)",
					"New Higgsfield icons for every module that didn't have one, and for the Combat sections; picture icons are now on by default",
					"Backtrack: each enemy is held separately, only while it helps you, and let go once the server wouldn't take the hit",
					"Backtrack: the real-position box is filled, glides smoothly, marks eye height and turns green / yellow / red with reach" },
			{ "v1.3.7", "New Backtrack: enemies near you stay where they were a moment longer, with a box where they really are",
					"New PearlFollow: when an enemy pearls away, your pearl is thrown to where theirs lands",
					"Reach, Hitboxes, SwapHit, AutoShield, CobwebPlacer and FakeLag tested against a stand-in player" },
			{ "v1.3.6", "30 new modules, ideas taken from Prestige's feature list (all written fresh for 1.12)",
					"Combat: Criticals, KeepSprint, Reach, Hitboxes, AntiBot, Teams, AutoShield, SwapHit, CobwebPlacer, ObbyCrystal, CrystalOptimizer",
					"Movement: FastBridge, Parkour, AutoJumpReset, AntiWeb, AutoElytra, Freecam, FakeLag",
					"Player: AutoClicker, RightClicker, Refill, KeyPearl, MiddleClickFriend",
					"Render: Animations, TotemAnimation (with a pop counter), TargetRenderer, JumpCircles, Trails",
					"Misc: AutoText chat macros (.autotext), AntiResourcePack" },
			{ "v1.3.5", "New SeedCracker (Bagel SMP): finds a server's world seed from where its temples, witch huts, igloos and villages are",
					"The seed it finds goes straight to Xray for ore prediction", "Xray moved to Bagel SMP",
					"Xray on servers: spots anti-xray fake ores, and re-checks blocks around you every 1.5 s so revealed ores show up fast" },
			{ "v1.3.4", "Xray finds netherite: ancient debris reaches 1.12 as obsidian, so lone Nether obsidian (not portals) is shown in violet" },
			{ "v1.3.3", "New Xray: highlights ores, and predicts hidden ones from the world seed (.seed <number>)",
					"Xray checks its predictions against ores you can see and fixes chunks that don't match",
					"Xray view: hides every other block", "AutoTotem Legit mode: inventory clicks or hotbar swap, with human pauses",
					"Fix: AutoTotem Doublehand no longer locks your hotbar slot",
					"Fix: menus opened from chat (.gallery, .profiles...) no longer keep the mouse locked",
					"Fix: colour picker hex code could crash in the browser" },
			{ "v1.3.2", "Anchor Macro: steps with 0 delay run in the same tick (instant)",
					"Anchor Macro: double / triple anchors, retry when a blast doesn't register",
					"Anchor Macro: hotkey can pick the best spot next to the enemy; new Auto trigger",
					"Anchor Macro: won't blow up if it would kill you, refills the hotbar, no Nether mistakes",
					"Click sound on every click in Borealis screens", "Culling and FPS Boost are built in now (no longer in the menu)" },
			{ "v1.3.1", "Smoother on high refresh rate screens: SmoothFPS paces one frame per screen refresh",
					"Precise game clock: no more micro-stutter at high FPS", "Menus run at full FPS instead of 30",
					"Optional frame time graph (SmoothFPS) with 1% low", "Much faster Tracers: one draw for all lines, nearest-N limit",
					"LightLevels scans a bit at a time, so it no longer hitches" },
			{ "v1.3.0", "Friends: group chats, server invites with a Join button, and Join to hop onto a friend's server",
					"Friends: status text, emoji picker, reactions (right-click a message) and \"typing...\"",
					"Friends: green box and star on friends in game; combat mods leave them alone",
					"HUD: TPS and session time, kills / deaths / streak, item cooldown bars",
					"HUD: target's armour and items, low durability warning with a red flash",
					"New: Trajectories, BlockOutline (with break progress), Crosshair, ItemPhysics",
					"New: HitParticles, ChunkBorders, LightLevels, Ambience (time and weather)",
					"New: AutoTool, ChestTools (Steal, Dump, Sort buttons), Screenshots gallery",
					"Schematic builder: missing blocks shown in their own colours",
					"Config profiles screen, quick module search (J), tooltips on every setting",
					"New menu backgrounds, menu click sounds and menu music choice" },
			{ "v1.2.0", "Friends panel with friend codes, chat, pictures and join alerts",
					"Click-to-bind hotkeys (keys and mouse buttons)", "Anchor Macro hotkey and timing settings",
					"More settings for many modules", "Picture menu backgrounds and Higgsfield icons" },
	};

	private final GuiScreen parent;
	private float scroll, contentH;

	public GuiChangelog(GuiScreen parent) {
		this.parent = parent;
		Borealis.instance.extra.put("news.seen", Borealis.VERSION);
	}

	/** True when this version's notes haven't been opened yet. */
	public static boolean unseen() {
		return Borealis.instance != null && !Borealis.VERSION.equals(Borealis.instance.extra.get("news.seen"));
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		if (mc.world == null) Aurora.render(width, height);
		Render2D.rect(0, 0, width, height, 0x99000000);
		float w = Math.min(380, width - 30), h = height - 40, x = width / 2F - w / 2, y = 20;
		Render2D.shadow(x, y, w, h, 8, 90);
		Render2D.roundedRect(x, y, w, h, 8, Theme.PANEL);
		Render2D.textBig("What's new", x + 14, y + 11, 1.2F, Theme.TEXT);
		Render2D.textScaled("Borealis " + Borealis.VERSION, x + 14, y + 27, 0.7F, Theme.TEXT_DIM);
		boolean hb = mx >= x + w - 54 && mx <= x + w - 12 && my >= y + 10 && my <= y + 24;
		Render2D.roundedRect(x + w - 54, y + 10, 42, 14, 4, hb ? Theme.CARD_HOVER : Theme.CARD);
		Render2D.textScaled("Close", x + w - 44, y + 13.5F, 0.8F, Theme.TEXT);
		float top = y + 40, bottom = y + h - 8;
		Render2D.rect(x + 12, top - 2, w - 24, 1, Theme.BORDER);
		float yy = top + 4 - scroll;
		for (String[] v : LOG) {
			if (yy > top - 14 && yy < bottom) {
				Render2D.roundedRect(x + 14, yy, Render2D.widthF(v[0]) * 0.8F + 10, 12, 4, Theme.accent());
				Render2D.textScaled(v[0], x + 19, yy + 2.5F, 0.8F, 0xFFFFFFFF);
			}
			yy += 17;
			for (int i = 1; i < v.length; i++) {
				List<String> lines = wrap(v[i], w - 50);
				for (int l = 0; l < lines.size(); l++) {
					if (yy > top - 8 && yy < bottom - 8) {
						if (l == 0) Render2D.circle(x + 22, yy + 3.5F, 1.6F, Theme.accent());
						Render2D.textScaled(lines.get(l), x + 28, yy, 0.78F, Theme.TEXT);
					}
					yy += 9;
				}
				yy += 2;
			}
			yy += 8;
		}
		contentH = yy + scroll - top;
		Render2D.rect(x + 2, y + 30, w - 4, 8, Theme.PANEL);
	}

	private static List<String> wrap(String text, float max) {
		List<String> out = new ArrayList<String>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			String test = line.length() == 0 ? word : line + " " + word;
			if (Render2D.widthF(test) * 0.78F > max && line.length() > 0) {
				out.add(line.toString());
				line.setLength(0);
				line.append(word);
			} else {
				line.setLength(0);
				line.append(test);
			}
		}
		if (line.length() > 0) out.add(line.toString());
		return out;
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) {
		float w = Math.min(380, width - 30), x = width / 2F - w / 2;
		if (mx >= x + w - 54 && mx <= x + w - 12 && my >= 30 && my <= 44 || mx < x || mx > x + w) mc.displayGuiScreen(parent);
	}

	@Override
	protected void keyTyped(char c, int key) {
		if (key == 1) mc.displayGuiScreen(parent);
	}

	@Override
	public void handleMouseInput() throws java.io.IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0) scroll = Math.max(0, Math.min(Math.max(0, contentH - (height - 100)), scroll - (wheel > 0 ? 20 : -20)));
	}
}
