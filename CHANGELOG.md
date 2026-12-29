# Changelog

## 0.4.37 — 2026-12-29

- Fix: with Profet's Timber or Snappy Blocks, falling trees and breaking blocks no longer turn nearly black next to the lantern at night or in caves. They keep the lantern's light while they move.
- Fix, Minecraft 26.3 on Fabric: with Sodium Extra installed, the lantern lights the ground smoothly again. Before, it dropped back to the older, heavier way of lighting.
- Fix, NeoForge 1.21.1: in packs with many on-screen overlays from other mods, the settings screen no longer shows only a blurred game.

## 0.4.34 — 2026-12-23

- Fix: with Create, cogs and shafts follow the lantern's light. Before, they could stay lit after you walked away, or stay dark while you stood next to them.
- Minecraft 26.3 is updated again, on Fabric, NeoForge and Forge. It gets every fix since 0.4.22: smooth light that comes back by itself after a hitch, a lit character and hand next to other light mods, no more black block-breaking particles near the lantern, and a B key that works with Curios.
- Fix, Minecraft 26.3: with "Smooth light" off, or without the mod on a server that has it, the lantern's light could go out for a moment when you landed from a jump or stepped off a ladder.

## 0.4.33 — 2026-12-22

- Now for Minecraft 26.4.1 on Fabric, NeoForge and Forge. Nothing else changed since 0.4.32.

## 0.4.32 — 2026-12-22

- Fix: block-breaking particles that slip into a wall, floor or ceiling near the lantern are no longer black.
- Less work for your processor: the graphics card now draws the lantern's light on Minecraft 26.4, 1.21.1 and 1.20.1, with Sodium, Embeddium or neither (before, only on 26.4 Fabric with Sodium). Walking with a lantern no longer makes the game rebuild the chunks around you, and the light moves every frame. With a shader pack on, the light works as before.
- With Sodium and Embeddium, grass, flowers and leaves no longer look nearly black from the side facing away from the lantern. A wall's far side now gets some light too, as it always did without them.

## 0.4.30 — 2026-12-12

- Fix: with Curios installed, the B key did nothing. It now puts a lantern from your hand or inventory into the Curios belt slot and takes it off again.
- Fix: with "No item needed" on, taking your own lantern out of the Curios slot gave you a free one on the belt at once, so it looked copied. It now stays off until you hang one again.

## 0.4.29 — 2026-12-11

- Fix: with some other mods installed, the lantern lit the world but left your character (third person) and your hand and held item (first person) dark.

## 0.4.28 — 2026-12-10

- Fix: after a short hitch in the game (for example while the window was minimised), the lantern could switch to light that jumps from block to block and stay that way until you restarted. It now goes back to smooth light by itself.
- Fix: with "Smooth light" off, the worn lantern's light no longer hops from block to block as the lantern swings (GitHub #77). It follows you closely and a little ahead, so it is there when you arrive.
- The "Light updates" setting is gone: smooth light always updates 20 times a second.

## 0.4.23 — 2026-12-08

- New: Minecraft 26.4, on Fabric and NeoForge. On Fabric with Sodium and no shader pack the light is drawn by the graphics card, as on 26.3.

## 0.4.22 — 2026-12-08

- Performance: the lantern's smooth light does much less work while you move (about a third of before when walking, a quarter when sprinting). It now updates 20 times a second by default; "Light updates" in the settings goes back up to 60.
- Performance, 26.3 Fabric with Sodium and no shader pack: the light is now drawn by the graphics card. It costs next to nothing and moves every frame.

## 0.4.20 — 2026-12-08

- New: a key to put the lantern out and light it again. It has no key until you pick one. The unlit lantern is made from your resource pack's own lantern.
- New: both lantern keys are in the mod's settings screen and have their own "Traveler's Lantern" group in Controls.
- New: a lantern size setting, 50% to 200%.
- Fixed: with Colorful Lighting (Sodium/Embeddium edition, 1.20.1), the lantern's light came out red and disappeared near torches.
- Fixed: the lantern was invisible on the belt with resource packs that leave the lantern's block shape empty (1.21.1 and 1.20.1).
- Fixed: light shown by the server went out in a ladder shaft walled in on all sides.
- If another mod keeps blocks from picking up the lantern's light, the game now switches to simple light blocks by itself.

## 0.4.13 — 2026-12-07

- Fixed: turning the camera while standing still made the lantern swing hard (a quick look round, also with Epic Fight). The lantern now goes round with your body and only sways a little, settling in about half a second. Walking, stopping and jumping swing as before.
- Fixed: on a server, the lantern's light went out while you stood in or climbed a ladder or vines, and flickered away in tight caves, flowing water and similar spots (for players whose game shows the light from the server). It now finds a free spot beside or above you.

## 0.4.11 — 2026-12-05

- Fixed: with Sodium Dynamic Lights also installed, the block you were mining with Snappy Blocks turned almost black at night. The lantern now lights it, and other single things such as block crumbs, with that mod too.

## 0.4.10 — 2026-12-05

- Fixed: with Snappy Blocks, the floor and walls around the block you were mining turned darker while the lantern was on your belt.

## 0.4.9 — 2026-12-05

- Fixed: with Snappy Blocks (shake or wobble mining style), the block you were mining turned black in the lantern's light. It is now lit like the blocks around it.

## 0.4.8 — 2026-12-05

- Fixed: the game no longer asks you to report other mods' crashes as Traveler's Lantern bugs (shared settings screen updated).

## 0.4.7 — 2026-12-04

- Fixed: with Epic Fight (its own player model), the lantern fell behind your feet when you crouched. It now stays on the hip and follows the body. Minecraft 1.21.1 NeoForge and 1.20.1 Forge.
- Fixed: picking a Quick setup button (Default, Quiet or Faster) switched "No item needed" off and "Show lantern" back on. Quick setup now leaves both as you set them.
- New: with "No item needed" on, if your lantern stays off because you took it off earlier, a short message when you join the world says which key hangs it again. It also tells you if something else is worn on the belt.
- Fixed: the lantern jumping around on your hip when another mod draws your own body again, for example to show it in first person.
- Fixed: with Sodium or Embeddium, the light on a wall flickered when the lantern swung into that wall.
- Fixed: next to a single block (nothing on top of it) the lantern kept being thrown onto the block and pulled back, so its light flickered for as long as you stood there.

## 0.4.3 — 2026-12-02

- New: French translation. The shared buttons of the settings screen (Done, Cancel, Report bug) are still English.
- Fixed: after taking the free lantern off with the key, switching "No item needed" off and on again did not give it back.

## 0.4.2 — 2026-12-02

- Fixed: a crash on the world loading screen when another mod asks for a translation with no key (seen with Temperature Bands on NeoForge 1.21.1).

## 0.4.1 — 2026-12-01

- Fixed: with Embeddium (1.20.1 and 1.21.1) the lantern lit players and mobs but no blocks.
- Fixed: the same with Sodium on Fabric 1.20.1 and on Fabric 1.21.x.

## 0.4.0 — 2026-11-30

- New: "No item needed" (`freeLantern`, off by default). Everyone has a lantern on their belt without crafting or carrying one. It never turns into an item, and the key still takes it off and puts it back. Hold a soul or copper lantern while hanging to wear that one instead. In your own world use the settings screen; on a server set it in the server's config or with `/travelerslantern free true`.
- New: "Show lantern" (`showLantern`, on by default). Off hides belt lanterns on your screen while their light stays, for mods that animate the player's body their own way.

## 0.3.0 — 2026-11-28

- New: Curios support (NeoForge on 26.3, 26.2, 26.1.2, 1.21.11 and 1.21.1; Forge and NeoForge on 1.20.1). Wear any lantern in the Curios belt slot: it swings and lights up as before, others see it, the slot's eye toggle hides the model while the light stays, and Curios handles it when you die. Curios is optional.
- With Curios on the server the B key does nothing (a message says once where the lantern goes). A lantern already on your belt moves into the Curios slot, or back to your inventory if the slot is taken.
- Without Curios, on other loaders and on servers without the mod, you wear the lantern with the key as before.
- On a server with Curios, update the server and its players together: an older client does not see lanterns worn in the Curios slot.
- Fixed: the lantern no longer jumps about when you walk close to a wall or through a one-block-wide tunnel.

## 0.2.22 — 2026-11-28

- New settings screen, the one shared by Profet's mods: grouped options with descriptions, search, Quick setup presets (Default, Quiet, Faster), reset per option and in-game bug reports. Open it from Mod Menu (Fabric, Quilt), the mod list (NeoForge, Forge) or the golem button in the game menu.
- Live previews in that screen on Minecraft 26.3: point at an option and a player in your own skin walks with the lantern, showing which hip it hangs on, the clinks (with their sound at your volume), the light, softer light in daylight and smooth light.

## 0.2.20 — 2026-11-23

- New: Minecraft 1.21.11 and 26.1.2 on Fabric, Quilt, NeoForge and Forge.
- The swing is smoother. Sneaking, jumping, quick turns and body-animation packs used to throw the lantern across in a single frame; the lantern now moves with a sudden pose change and its drawn swing eases to the simulation (never faster than about 600 degrees a second).
- New: a settings screen (Mod Menu on Fabric and Quilt, the mod list on NeoForge and Forge) with clink sounds on/off, clink volume (0 is silent), hip side, lantern light, smooth light, light updates per second and softer daylight light. `clinkVolume` (0 to 100) is also in `config/travelers_lantern.json`.
- Shader packs with Iris get a colour for the held lantern light: amber for a lantern, blue for a soul lantern, green for the copper lanterns (packs that read it, or colour by item such as Complementary). Other players' lanterns light as before.

## 0.2.19 — 2026-11-15

- Minecraft 1.21.1 Forge gets 0.2.18's full-strength daylight light. It was held back by a problem in our test setup, not in the mod: nothing changes for players.

## 0.2.18 — 2026-11-15

- The lantern now shines at full strength in daylight too. It used to dim itself under open sky, so it seemed to work only in shade, caves or at night. The old behaviour is still there as `softInDaylight` in `config/travelers_lantern.json` (off by default; this also resets the old `adaptiveLight` setting).

## 0.2.17 — 2026-11-10

- Fixed the lantern's light skipping the tops of ledges, blocks and floors above the lantern's height with Sodium: they now light up like everything else around you.

## 0.2.16 — 2026-11-10

- New: Minecraft 1.21.1 on NeoForge and Forge, and Minecraft 1.20.1 on Fabric, Quilt, Forge and NeoForge. The lantern, the swing, the smooth light and Sodium support work as on newer versions. On 1.20.1 other players see your lantern when the server has the mod.
- Fixed dark corners next to blocks popping on and off around the lantern's light without Sodium (the lantern no longer lights the inside of solid blocks).

## 0.2.15 — 2026-11-09

- Fixed a crash with Sodium 0.9.3 beta 2 and newer (Sodium renamed the quad accessors the lantern light reads).

## 0.2.14 — 2026-10-14

- Fixed a crash on Minecraft 26.2 when Sodium is installed.
