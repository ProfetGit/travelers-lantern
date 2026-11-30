![Traveler's Lantern](https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/banner.webp)

<p align="center">
<a href="https://github.com/ProfetGit"><img src="https://raw.githubusercontent.com/ProfetGit/assets/main/buttons/github.webp" alt="GitHub" width="23.96%"></a>
<a href="https://ko-fi.com/profetgit"><img src="https://raw.githubusercontent.com/ProfetGit/assets/main/buttons/kofi.webp" alt="Ko-fi" width="23.96%"></a>
</p>

**Your light, hands free.** Hang a lantern on your belt with one key. It lights your way wherever you walk, swings as you move, and leaves both hands free for your pickaxe, sword or shield. For Minecraft 26.3, 26.2, 26.1.2, 1.21.11, 1.21.1 and 1.20.1 on Fabric, Quilt, NeoForge and Forge. It works on your client alone on any server, and with the mod on the server too, everyone sees each other's lanterns.

<p align="center">
<img src="https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/clips/hook.webp" alt="Press B: the lantern goes from your hand to your belt" width="49%">
<img src="https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/clips/walk.webp" alt="The lantern swings as you walk and jump, and the light moves with you" width="49%">
<img src="https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/clips/cave.webp" alt="Both hands free in a dark cave, the light comes along" width="49%">
</p>

<p align="center">
<img src="https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/clips/compare.webp" alt="Vanilla vs Traveler's Lantern on the same night walk, shaders off" width="88%">
</p>

![Features](https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/desc/title-features.webp)

- **Hands-free light.** Press B and the lantern goes from your hand to your belt. Press B again to take it back.
- **It really swings.** The lantern hangs from your hip and swings as you walk, sprint, jump and turn, and gives a quiet clink when it knocks against your leg.
- **Smooth moving light.** The light glides along with the lantern instead of jumping a block at a time, and eases over steps and ledges. No other light mod needed.
- **Softer in daylight, if you like.** Turn it on for a gentle glow at noon or in a lit room and full strength at night and underground. Off by default: always full strength.
- **No item needed (optional).** Give everyone a belt lantern without crafting one.
- **Hide the model (optional).** Keep the light without drawing the lantern, for mods that animate your body their own way.
- **Every lantern.** Lanterns, soul lanterns (a dimmer light), copper lanterns and lanterns from other mods.
- **Curios belt slot.** With Curios installed, wear your lantern in its belt slot instead of using a key.
- **Works on any server.** On a server without the mod, only you see your lantern. With the mod on the server, everyone sees everyone's lanterns and light, and even players without the mod get the light.

![How to use](https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/desc/title-how-to-use.webp)

Carry a lantern and press **B**. The one in your hand goes on your belt first, otherwise one from your inventory. Press **B** again to take it off. Change the key in Controls.

On a server without the mod the lantern stays an ordinary item in your inventory, and your belt just shows it. On a server with the mod (and in singleplayer) it moves into the belt slot, so it's kept when you log out and drops like any item when you die (with `keepInventory` on, you keep it).

**Don't want to carry an item?** Turn on **No item needed** (`freeLantern`, off by default): everyone has a lantern on their belt without crafting one. It never turns into an item, and B still takes it off and puts it back. Hold a soul or copper lantern while hanging to wear that one instead. In your own world use the settings screen. On a server, set it in the server's config or run `/travelerslantern free true` as an operator; the server needs the mod.

**With [Curios](https://www.curseforge.com/minecraft/mc-mods/curios)** (NeoForge on 26.3, 26.2, 26.1.2, 1.21.11 and 1.21.1; Forge and NeoForge on 1.20.1), on a server that has both mods and in singleplayer, put your lantern in the Curios **belt** slot. The B key does nothing there, so it's free for other mods. A lantern you were already wearing moves into the slot. Hide the lantern with the slot's eye toggle (it still lights your way), and Curios decides whether you keep it when you die. Without Curios, or on a server without Traveler's Lantern, B works as described above.

![Settings](https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/desc/title-settings.webp)

The settings are in a screen (the golem button in the game menu, Mod Menu on Fabric and Quilt, or the mod list on NeoForge and Forge) and in `config/travelers_lantern.json`: `clinks` and `clinkVolume` (0 to 100; 0 mutes the lantern on your belt), `softInDaylight` (off by default: on, the light is softer in bright places), `smoothLight` (off: the light moves a block at a time, which is lighter on slow computers), `lightUpdatesPerSecond` (20 to 60), `clientLight` (the lantern lights things at all), `leftSide` (which hip), `showLantern` (off: belt lanterns are hidden on your screen and their light stays), `freeLantern` (no item needed, see above). On Minecraft 26.3 each option shows a live preview, with your own skin. On a server, operators can use `/travelerslantern light [true|false]` to turn the light off or on for players who don't have the mod.

![Compatibility](https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/desc/title-compatibility.webp)

- Works with Sodium, and with Iris shaders: shader packs see the belt lantern as a held light, with its own colour (amber, blue for a soul lantern, green for copper lanterns) for packs that use it.
- Works with Fresh Animations and its player animations: the lantern follows the animated hips.
- Curios is optional. The mod gives players a belt slot if no other mod has.
- Client and server are both optional: a client with the mod can join any server, and a client without it can join a server that has it.

![Installation](https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/desc/title-installation.webp)

Put the jar for your loader in your `mods` folder: Fabric, Quilt, NeoForge or Forge, for your Minecraft version (26.3, 26.2, 26.1.2, 1.21.11, 1.21.1 or 1.20.1; Quilt uses the Fabric jar). No other mods needed. Before removing it from a server, take your lantern off (press B), or it waits in the hidden belt slot until the mod is back. Before removing Curios, take your lantern out of its belt slot.

![Good to know](https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/desc/title-good-to-know.webp)

- The light shines through walls, as with other moving-light mods.
- Curios has one belt slot unless a modpack adds more, so the lantern shares it with other belts.
- Another mod that also draws a lantern worn in the Curios belt slot will show a second one.
- A soul lantern gives less light than a normal one, just like the blocks.

![More from Profet](https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/desc/title-more-from-profet.webp)

<!-- promo:start -->
<p align="center">
<a href="https://www.curseforge.com/minecraft/mc-mods/tidy-pockets"><img src="https://raw.githubusercontent.com/ProfetGit/assets/main/promo/tidy-pockets.webp" alt="Tidy Pockets: One click. All sorted. Client side." width="49%"></a>
<a href="https://www.curseforge.com/minecraft/mc-mods/having-a-blast"><img src="https://raw.githubusercontent.com/ProfetGit/assets/main/promo/having-a-blast.webp" alt="Having a Blast: One boom. Bouncy blocks. Client or server." width="49%"></a>
<a href="https://www.curseforge.com/minecraft/mc-mods/far-out-zoom"><img src="https://raw.githubusercontent.com/ProfetGit/assets/main/promo/far-out-zoom.webp" alt="Far Out Zoom: The horizon, up close. Client side." width="49%"></a>
<a href="https://github.com/ProfetGit/overreacting-mobs"><img src="https://raw.githubusercontent.com/ProfetGit/assets/main/promo/overreacting-mobs.webp" alt="Overreacting Mobs: One hit. Big drama. Client side." width="49%"></a>
</p>
<!-- promo:end -->

![Support](https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/desc/title-support.webp)

Traveler's Lantern is free. If it lights your way, a coffee helps fund the next update.

[![Support me on Ko-fi](https://raw.githubusercontent.com/ProfetGit/assets/main/kofi-banner.webp)](https://ko-fi.com/profetgit)

Want your own server to play on with friends? My BisectHosting affiliate link gives you 25% off the first month, and I get a small commission.

[![Get 25% off your first month at BisectHosting](https://raw.githubusercontent.com/ProfetGit/assets/main/bisecthosting-banner.webp)](https://url-shortener.curseforge.com/Pp2BN)

![License](https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/desc/title-license.webp)

All rights reserved, with permissions: you can use it anywhere, include it in modpacks with credit, and show it in videos. Full terms: [LICENSE](https://github.com/ProfetGit/travelers-lantern/blob/main/LICENSE).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

![](https://raw.githubusercontent.com/ProfetGit/travelers-lantern/main/docs/desc/divider.webp)
