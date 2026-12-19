**[한국어](#한국어)** 설명은 아래에 있습니다.

# Notice

In this repository I've applied a number of changes to make the Figura mod behave the way I need it to
(integration with and control from a game server for producing video content for broadcast, replay compatibility, and so on).

Because of that, this Figura mod includes features that break the existing rules of the Figura community.
For example:
- A `netlock` command, added to keep avatars fixed in place while watching replays.
- A feature that lets you put any local avatar you choose on other players.

So please don't casually use this mod, or redistribute and share it.
It's meant for people who can analyze and understand the code — please use it or refer to it only if that's you.

---

# MCmod_Figura_quadaFork

> An **AI-assisted fork** of [Figura](https://github.com/FiguraMC/Figura) for Minecraft **1.21.8 (Fabric)**.
> It brings the Figura 0.1.6 features to 1.21.8 and adds an **FSB (Figura Server Backend) client** — the server you are
> connected to relays avatars — along with replay support, client-side selectors, per-part glow, **server-owned states** (`server_data`)
> and a **single-player local mode** that checks those states, signals and pings without a server.

> ⚠ **This is an unofficial fork** and is not affiliated with FiguraMC. Most changes were written with an AI coding
> assistant (Claude Code) and checked by the maintainer in real use. Before reporting a problem to upstream Figura,
> please make sure it is not caused by this fork.

## At a glance

| Item | Value |
|---|---|
| Minecraft | 1.21.8 |
| Loader | Fabric only (the Forge and NeoForge modules are excluded from the build) |
| Java | 21 |
| Mod version | `0.1.6.18` — the fourth number after upstream 0.1.6 is this fork's own release number (see 11) |
| Based on | A 1.21.8 port of Figura 0.1.5, plus the Figura 0.1.6 (MC 1.21.4) features ported over |
| Companion server plugin | [MCplugin_FiguraFSB_quadaFork](https://github.com/kwangsoo-assemble/MCplugin_FiguraFSB_quadaFork) — **not wire-compatible with the official FSB** |
| Companion state & signal plugin | [MCplugin_FiguraController](https://github.com/kwangsoo-assemble/MCplugin_FiguraController) — server-owned states and signals (see 15) |
| Minecraft 26.4.1 | `main` is the 26.4.1 build (see "26.4.1 build (main)" below) · the 1.21.8 build is on the [`1.21.8`](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/tree/1.21.8) branch |

## Changes from upstream

Compared against upstream branch `1.21.8` at [`19195ab`](https://github.com/FiguraMC/Figura/commit/19195ab98ae71f76957fdaf95156781daad728ca).
The **Code** paths under each item are relative to `common/src/main/java/org/figuramc/figura/`, except those starting
with `fabric/` or `server-common/`, which are relative to the repository root. **(new)** marks files that upstream does not have.

### 1. Figura 0.1.6 features ported

Features added on upstream branch `0.1.6-dev/1.21.4` (MC 1.21.4) are carried over to 1.21.8.

- Updated settings and language entries
- Lua quality-of-life — the vector `__div` metamethod is static, clearer operator error messages
- `PermissivePath` — an OS-independent path implementation for resolving script and resource paths inside avatars
- Badge system
- **Rewritten Blockbench parser** (`BlockbenchParser2`) — V4 and V5 formats, lazily compiled keyframes
- Small upstream fixes that came along — the sign of the 2×2 matrix inverse, the environment argument of Lua `load()`,
  sizes shown in KiB, the error message for malformed links, Blockbench export format 4.10, and clearing a player's
  avatar when they join so it is fetched fresh
- 1.21.8 API changes — NBT getters returning `Optional` (`getXxxOr`), `ResourceLocation.fromNamespaceAndPath`,
  and the common `Minecraft.disconnect(Screen, boolean)` entry point

Code: `parsers/BlockbenchParser2.java` and 5 more new files in `parsers/` (the old `BlockbenchModel` and
`BlockbenchModelParser` are removed) · `animation/Keyframe.java` · `utils/PermissivePath.java` (new) ·
`commands/BadgeCommand.java` (new) · `lua/LuaTypeManager.java` · `math/` · `mixin/PlayerSocialManagerMixin.java` (new)

### 2. FSB (Figura Server Backend) client

Instead of the official cloud, **the server you are connected to relays avatar uploads, downloads and pings**.
The implementation from the official Figura repository's 1.20.6 branch (the diff against `35d1b591`, the last commit
before FSB) is ported to 1.21.8.

- Choosing where to upload — `Destination` (`BACKEND`, `FSB`, `BOTH`, `FSB_OR_BACKEND`)
- Upload and delete menus in the Wardrobe — **two choices: Main Cloud or FSB** (0.1.6.4). On a server with FSB the Main Cloud
  entry is greyed out; elsewhere (single-player, replays, servers without FSB) the FSB entry is. Hover a greyed entry to see why.
  "Both" was removed (template-based avatars quickly hit the Main Cloud size limit; `Destination.BOTH` stays for the SillyPlugin command)
- FSB connection state in the status bar, and an FSB checkbox in the server edit screen
- Lua — the `server_packets` global (avatar scripts and server plugins exchange packets), plus
  `client:fsbConnected()`, `client:pingRateLimit()` and `client:pingSizeLimit()`
- The `server-common/` module — the shared FSB protocol. It is **the same source** as the companion server plugin

Code: `backend2/FSB.java` · `server/` · `lua/api/ServerPacketsAPI.java` (all new) · `backend2/NetworkStuff.java` ·
`gui/screens/WardrobeScreen.java` · `gui/widgets/StatusWidget.java` · `mixin/gui/EditServerScreenMixin.java` (new) ·
`mixin/ServerDataMixin.java` (new) · `lua/api/ClientAPI.java` · `fabric/…/backend2/` (new) · `server-common/` (new)

### 3. Server packets for other players' avatars (protocol change)

`CustomFSBPacket` gains an `avatarOwner` UUID. Upstream only lets the host (your own avatar) use `server_packets`;
now **other players' avatar scripts** can exchange packets with the server too.

- ⚠ Because of this change the fork is **not wire-compatible** with the official FSB server or client. Use it together
  with the companion server plugin.
- The server decides whether to allow it — server setting `allowNonHostPackets` (off by default).

Code: `server-common/…/packets/CustomFSBPacket.java` · `lua/api/ServerPacketsAPI.java` ·
`server/packets/handlers/s2c/S2CCustomFSBPacketHandler.java`

### 4. Flashback replay support

While watching a [Flashback](https://modrinth.com/mod/flashback) replay, recorded FSB server packets are still
delivered to avatars.

- An optional dependency attached through reflection. Everything works without Flashback.
- Server packets are handled when `connected() || isInReplay()`.

Code: `compat/FlashbackCompat.java` (new) · `backend2/FSB.java` · `server/packets/handlers/s2c/ConnectedPacketHandler.java`

### 5. FSB avatar distribution fixes

- The origin of an avatar hash is passed explicitly as an `AvatarSource` enum. Previously an FSB hash could be looked
  up on the official cloud and the answer cached under the FSB hash name, which **brought old avatars back**.
- The cache is split by origin (official cache file names are unchanged, so existing caches are kept).
- Two missing `return`s in `FSB.acceptDataChunk` are fixed.
- Added a receiver for the `s2c/stream/init` packet the server sends ahead of every avatar stream. Upstream had no receiver
  for it, so every avatar download logged an `Unknown custom packet payload` warning (delivery was never affected — the new
  receiver only accepts the packet).

Code: `avatar/AvatarSource.java` (new) · `avatar/UserData.java` · `avatar/local/CacheAvatarLoader.java` ·
`backend2/NetworkStuff.java` · `backend2/FSB.java` · `server/packets/handlers/s2c/S2CInitializeAvatarStreamPacketHandler.java` (new) ·
`server/packets/handlers/s2c/Handlers.java`

### 6. Per-part vanilla glow (outline)

- Model part Lua methods `setGlow(bool)` and `setGlowColor(r, g, b)`, with getters `getGlow()` and `getGlowColor()` —
  `nil` follows the parent, a value overrides it (values are not multiplied together).
- `setGlow(false)` also keeps that part out of the entity glow outline (Glowing effect, team glow) (0.1.6.12 — see 23).
- Vanilla armor and items attached to a glowing part glow with it.
- The held item is drawn at the avatar's item pivot — not only on third-person body parts but also on first-person world-parent parts,
  `FirstPerson` parts (18) and HUD parts (0.1.6.8). When drawn at a first-person pivot, the vanilla first-person held item is not drawn.
  A HUD pivot draws the item like an inventory slot and leaves the vanilla first-person held item as is. First-person armor is not supported yet.

![Per-part glow example](docs/images/part_glow.webp)

*Each part can have its own glow color (red, blue), and vanilla items held by a part glow in that part's color.*

Code: `model/FiguraModelPart.java` · `model/PartCustomization.java` · `model/rendering/` · `utils/RenderUtils.java` ·
`avatar/Avatar.java` · `mixin/render/` (level renderer, layer and held-item mixins) · `fabric/…/mixin/fabric/` (armor and level renderer mixins)

### 7. First-person rendering fixes

- Fixed `partToWorldMatrix()` freezing in first person for skull parts inside item displays, item frames and
  dropped items.
- In first person, hidden parts skip matrix calculation — the same behavior as third person.

Code: `avatar/Avatar.java` · `fabric/…/mixin/fabric/LevelRendererMixinFabric.java` · `model/rendering/ImmediateAvatarRenderer.java` ·
`model/rendering/texture/RenderTypes.java`

### 8. New commands — `nonhost_load`, `nonhost_unload`, `netlock`

Put a local avatar on another player and keep it there — for cases like recording replays, where **someone else's
avatar has to stay fixed on your side**.

- `/figura nonhost_load <target> <path>` — puts a local avatar on the target and **pins** it. Cloud, FSB and websocket
  events can no longer overwrite it.
- `/figura nonhost_unload <target|all>` — removes the pin.
- `/figura netlock on|off|status` — stops loading avatars from the network entirely.
- Pins and the lock are released when you leave the world (or the replay).
- `<target>` accepts **client-side selectors** — `@s @p @r @a @e @n` with
  `[type, name, team, gamemode, distance, x, y, z, dx, dy, dz, x_rotation, y_rotation, limit, sort]`.
  Vanilla selectors are server-only and do not work in singleplayer or replays, so they are resolved from what the
  client knows (world entities, the tab list, synced teams). Conditions the client cannot know (`tag`, `scores`,
  `nbt`, …) produce an **error** instead of an empty result.
- Public API — `AvatarManager.loadLocalAvatarFor`, `unpinAvatar`, `isPinned`, `getPinnedAvatars`,
  `setNetworkLocked`, `isNetworkLocked`, `acceptsNetworkAvatar` and more.
- Hot-reload watching of local avatars now applies to the host's avatar only.

Code: `commands/NonhostLoadCommand.java` · `commands/NetlockCommand.java` · `commands/TargetArgumentType.java` ·
`utils/selector/` (all new) · `avatar/AvatarManager.java` · the network entry points that respect pins
(`avatar/UserData.java`, `backend2/`) · `mixin/MinecraftMixin.java` · `avatar/local/LocalAvatarLoader.java`

### 9. New command — `/figura reload all`

The same as the "Reload all" button in the permissions screen. It is also available as a command so that servers or
scripts can ask the client to reload.

Code: `commands/ReloadCommand.java`

### 10. UI

- The FSB connection state is shown with the same icon and color (green `+`) as the official cloud connection.

Code: `gui/widgets/StatusWidget.java`

### 11. Version number

To avoid confusion with the official 0.1.6, the version adds a **fourth number** after the upstream version — `0.1.6.18`
(jar: `figura-0.1.6.18+1.21.8-fabric-mc.jar`). The fourth number is this fork's own release number. Up to the third release it was a
SemVer pre-release tag (`0.1.6-but-ai-edited.3`).

- The wardrobe, F3 and `client:getFiguraVersion()` show all four numbers.
- **Comparisons** with upstream, backend and avatar versions use 0.1.6 without the fourth number — otherwise `0.1.6.8` is higher than
  `0.1.6` and official 0.1.6 avatars would look outdated.
- `Version` reads, compares and prints the fourth number **only when it is present** — upstream-style versions (`0.1.5`) stay as they are.
  Older forks and the official Figura read `0.1.6.8` as an invalid version and skip the comparison (avatars still show).
- Fabric Loader accepts a fourth number, so other mods' `figura >=0.1.6` requirements are met.
- The version inside the jar (what the mod list shows) looks like `0.1.6.50+26.4.1` — unlike upstream, no git hash (`-741b6afa`) is appended (26.4.1 build, from `0.1.6.50`). The fourth number goes up with every change, so the hash is not needed.

Code: root `gradle.properties` · `utils/Version.java` · `FiguraMod.java` (`COMPARE_VERSION`) · `avatar/Avatar.java` · `backend2/NetworkStuff.java` ·
`gui/screens/WardrobeScreen.java`

### 12. Mob (CEM) avatars — leak fix, new commands `/figura cem build` and `status`, full vanilla hiding, name tag hiding

Figura puts `assets/figura/cem/<ns>/<type>.nbt` from a resource pack on **every mob of that type** as an avatar (CEM).

- **Leak fix** — avatars of mobs that died or went away were never released and kept running tick and render events. The 1.21.8 client
  returns `null` for a removed entity, but the cleanup only checked `isRemoved()`. `null` now counts as gone too, and `clean()` is called
  (a mob that leaves tracking range is dropped as well, and recreated when it comes back).
- **`/figura cem build <folder>`** — compiles local avatar folders into CEM avatars. Meant for making several avatars, one per mob type, in one go.
  - `<folder>` is relative to the local avatar folder, like `/figura load`. If it has a `cem.json`, that folder is built;
    otherwise every direct subfolder that has one.
  - `cem.json` is `{"entity": "minecraft:husk"}` — one mob type or a list. If two folders name the same type with the same name condition, nothing is built.
  - **Name condition** (0.1.6.15) — with `"name": "kraken"` in `cem.json`, the avatar is applied **only to mobs with that custom name**.
    Mobs of the same type with no name or another name render as vanilla, without the avatar. This keeps it apart when someone else
    uses the same type (interaction, display, …) for something else. The name is stored as `cemName` at the top of the compiled NBT
    and compared character for character with the custom name (`getCustomName` — the type name and translated name are not used).
    A name added later takes effect on the next render. ⚠ Once applied, the avatar stays even if the name is removed or changed
    (it is dropped when the mob is removed or leaves tracking range).
  - **One avatar per name** (0.1.6.16) — the same mob type can have several avatars, one per name condition (for example two item displays named `kraken` and `octo_corpse`).
    A mob gets the avatar whose name condition equals its custom name, otherwise the type's avatar without a name condition (one per type).
    An avatar with a name condition is written as `<type>.<name part>.nbt` — the name as is if it only uses resource path characters (`a-z 0-9 _ -`), otherwise replaced and a hash appended.
    For the same type and name, `<type>.<name part>.nbt` wins over `<type>.nbt` (an old file built with 0.1.6.15 can stay for old jars).
    ⚠ Old jars (0.1.6.15 and earlier) cannot match `<type>.<name part>.nbt` to any type and do not apply that avatar.
  - Output goes to `figura/cem_out/<ns>/<type>.nbt` (`<type>.<name part>.nbt` with a name condition) — copy it as-is under a resource pack's `assets/figura/cem/` (it never writes to a resource pack itself).
  - The written file is read back and **applied right away** — mob avatars of that type are recreated on the next render. A resource reload (F3+T) goes back to the resource pack version.
- **`/figura cem status`** — how many mob avatars are running right now, per type. Mob avatars load when first rendered and do not show up in F3, so this is how to see how many mobs actually have one.
- **Full vanilla hiding** — when a mob avatar calls `vanilla_model.ALL:setVisible(false)`, the vanilla body and **every layer** (armor, held items,
  outer clothing, head blocks, profession outfits) are not drawn. Upstream only hid the parts of humanoid models, so non-humanoid mobs such as
  villagers kept their whole body, and the drowned, stray and bogged outer clothing (layers with their own models) stayed visible too.
  Shadow, name tag and avatar parts (including the red tint when hurt) are unchanged. Player avatars are not affected.
- **Mob name tag hiding** — `nameplate.ENTITY:setVisible(false)` now works for mob avatars (upstream only checked it for players). Useful when a
  mob's custom name selects its variant and that name should not show.

Code: `avatar/AvatarManager.java` (CEM cleanup, per-type `clearCEMAvatars`) · `commands/CemCommand.java` (new) ·
`avatar/local/LocalAvatarLoader.java` (the compile inside `loadAvatar` moved out to `compileAvatarFolder`, the background queue `async` made public — same behavior) ·
`mixin/render/renderers/LivingEntityRendererMixin.java` (vanilla body and layers) · `mixin/render/renderers/EntityRendererMixin.java` (name tag)

### 13. Text task and name tag outlines

- Fixed `setOutline(true)` outlines on text tasks (`TextTask`) and name tags **not showing**. In 1.21.8 `Font` uses the alpha of the
  color it is given as is (older versions turned alpha 0 into opaque), and the outline color was passed on as the RGB from
  `setOutlineColor` (alpha 0), so the shader discarded it.
- Also fixed `setOpacity` being **ignored** on text tasks with an outline — the body color was fixed to opaque white.
- On translucent text the outline **fades faster than the text** — outline alpha = text alpha ^ 8. The outline is drawn as 8 copies
  of the text shifted by one step **under** the text, so as is, the inside of translucent glyphs would turn muddy with the outline color.
  The outline therefore only shows when the text is nearly opaque (with the vanilla shader, there is no outline at an opacity of 0.75 or less).
- See-through (`setSeeThrough(true)`) text draws its body only once, so it does not get denser from being drawn twice.

Code: `model/rendertasks/TextTask.java` · `mixin/render/renderers/EntityRendererMixin.java`

### 14. `entity:getVariable` and `world.avatarVars()` — read-only views instead of copies

These two APIs read the values other avatars publish with `avatar:store(key, value)` ("avatar variables").

- Both used to make a **recursive deep copy** of the other avatar's whole store on every call. They now return a **read-only view**
  that wraps the store without copying.
  - `entity:getVariable(key)` wraps just that slot (the whole store when no key is given); `world.avatarVars()` gives one view per avatar
  - nested tables are wrapped lazily, when read — reading one key from a store of 100,000 values: original slots read 118,007 → 2,
    allocation 3.1 MB → 1.3 KB, 1.2 ms → 73 ns (offline measurement)
- Writes (`t.x = 1`, `rawset`, `table.insert`, `setmetatable`, …) raise `table is read-only`.
- ⚠ It is a **live view**, not a snapshot: if you keep it, later changes by that avatar show through. Fetch it again after that avatar reloads.
  If the owner removes keys while you iterate it with `pairs`, `next` may raise an error.
- Bonus: the old copy overflowed the stack on cyclic tables (`a.b.a == a`). The view does not.
- Public API signatures are unchanged, so add-ons do not need to be rebuilt.

Code: `lua/ReadOnlyLuaView.java` (new) · `lua/api/entity/EntityAPI.java` · `lua/api/world/WorldAPI.java`

### 15. `server_data` — server-owned states and signals (companion: FiguraController)

The companion server plugin [MCplugin_FiguraController](https://github.com/kwangsoo-assemble/MCplugin_FiguraController) (Paper / Purpur 1.21.8, MIT) attaches states to players, mobs and a global scope.
**The core receives them and keeps them in a client-wide store outside avatars**, and every avatar — player avatars and mob (CEM) avatars alike —
reads them through the Lua global `server_data`.

- Transport: a single FSB server packet named `figuracontroller:v1` (`id` = the name's `hashCode()`); the body is a binary op stream (name dictionary,
  subject, SET, UNSET, FULL, DROP, SIGNAL, RESET). The core intercepts it **before avatars**, so nothing is lost while an avatar is not loaded yet,
  and values survive avatar reloads and mob avatars being recreated.
- The server decides who receives what — player and mob states go only to clients that are tracking the subject (and are dropped when they stop
  tracking it); global states go to everyone.
- Lua `server_data` (read-only — only the server writes; call methods with a colon `:`):
  - `server_data:get(name)`, `server_data:get(entity|uuid, name)` — the subject's own value, falling back to the **global value** · `getGlobal(name)` ·
    `getAll([entity|uuid])`
  - returned tables are **read-only** (writing raises an error); `getAll` returns a new table on every call
  - `watch(entity|uuid)`, `unwatch(…)` — also receive events for another subject (its current values arrive once as `initial` right away)
  - `send(name, data)` — a signal to the server; host player avatar only (an error from mob or other players' avatars), `false` when FSB is not connected
- Events — `server_data.STATE_CHANGED:register(fn[, name])`, or assign `function server_data.STATE_CHANGED(...)` (assignment registers too;
  names are case-insensitive, like `events`):
  - `STATE_CHANGED(name, new, old, subject, initial)` — **on the next tick, only when old ≠ new**; when an avatar loads, the current values arrive
    once with `initial = true`; `subject` is a UUID (`nil` for global)
  - `SIGNAL(name, data, subject)` — one-shot; a global signal reaches every avatar on the client
  - a global change reaches only the avatars that have no own value for that name (the ones showing the global value)
- On connect the core sends HELLO (protocol version); the server sends everything once and then only changes — there is no periodic full resend.
- **Flashback** — the whole store is written into every recording snapshot, so rewinding and skipping ahead restore the state of that moment.
- On servers without the plugin it does nothing.

Code: `serverdata/` (new) · `lua/api/ServerDataAPI.java` (new) · `mixin/compat/FlashbackRecorderMixin.java` (new) ·
`server/packets/handlers/s2c/S2CCustomFSBPacketHandler.java` (interception) · codec `kr/asmbl/figuracontroller/protocol/` (new — the original lives in the
plugin repository; the same files are copied here)

### 16. Single-player local mode — states, signals and pings without a server

Single-player has no FiguraController or FSB server, so `server_data` stays empty, and with `sync_pings` on, pings do not run until the avatar is uploaded and the ping has made a round trip through the cloud.
To check avatars quickly in single-player without joining a server, the core plays that part **only while an integrated server is running on this PC**.

- When it is on — you are the host of the integrated server (single-player, or the host of a LAN world), it is not a Flashback replay, and FSB is not connected.
  **It is off when you join a multiplayer server, in replays and for LAN guests, and then the original code runs unchanged.**
- `/fc` — the same shape as the FiguraController server's `/fc`: `state get|set|unset|clear` · `signal` · `status` · `local quiet [on|off]`
  - Targets are only you (`@s`, your name, your UUID) and `global` — no mobs
  - Values are read the way the server reads them ("strict JSON gives that value, anything else stays a plain string"), and arguments are split on spaces like the server — a command typed in single-player works as-is on the server
  - `--expire <ticks>` is emulated (it pauses while the game is paused) · `--private`, `--transient`, `--to` and `--dry-run` are accepted and ignored · there are no presets
  - It is a client command, but **usable only while the mode is on** — otherwise it is an "unknown command" and Fabric passes it on to the server's `/fc` (it does not hide the server command or its suggestions in multiplayer)
  - Commands an avatar types with `host:sendChatCommand("/fc …")` are handled too (when Figura's "chat messages" setting is on)
  - Success replies (set, unset, clear, signal) are printed in grey — `/fc local quiet on` turns them off **together with** the avatar-signal printout (queries and errors still show; it comes back on after a restart). On the server, `/fc` success replies are off by default (`commandFeedback`)
- States and signals are turned into **the same protocol bodies** the server sends and put into the store → events, `old` and `initial` arrive through the same path as with a server. Everything is cleared when you leave the world (nothing is saved)
- `server_data:send` — there is no server to receive it, so it is printed to chat as `[싱글 fc] 신호 ← name data` and returns `true` (turn it off with `/fc local quiet on`)
- Pings — run **on the spot**, with no upload and no cloud round trip (even right after a file-save reload). Limits are counted the same way as the FSB server (a fixed 20-tick window), with the constants in `PingLimiter`
  (currently 64 pings and 131,072 B — the maintainer's server FSB config, not the FSB defaults of 32 and 1,024); over the limit, the same error toast as the server appears and the ping is dropped. `client.pingRateLimit()` and `client.pingSizeLimit()` return these values too
- Single-player recordings (Flashback) do not contain changes, signals or pings — check replay-related behaviour on a server

Code: `serverdata/LocalServerData.java` · `serverdata/LocalBodies.java` · `serverdata/LocalValueParse.java` (a copy of FiguraController `core/ValueParse`) ·
`serverdata/PingLimiter.java` · `serverdata/LocalArgs.java` · `commands/LocalFcCommand.java` (all new) · `serverdata/ServerDataStore.java` · `avatar/AvatarManager.java` ·
`lua/api/ping/PingFunction.java` · `backend2/NetworkStuff.java` · `fabric/src/main/java/org/figuramc/figura/commands/fabric/FiguraCommandsFabric.java` (`/fc` registration)

### 17. Wardrobe for other players, data pins, compile-once (0.1.6.5)

- **Right-click another player with a debug stick** (in the 26.4.1 build: look at them and press the popup key) to open a wardrobe for them — pick one of your local avatars to put on that player and pin it
  (the screen version of `/figura nonhost_load`). Works in replays (Flashback's Replay Viewer), single-player, multiplayer and FSB servers.
  - No top tabs and none of the upload/delete parts of your own wardrobe. The change is **only on your screen**.
  - "Unselect" removes the pin — in a replay the avatar from the recording comes back ([MCmod_FiguraFlashback](https://github.com/kwangsoo-assemble/MCmod_FiguraFlashback)), otherwise the player's own avatar.
  - No interaction packet is sent. Right-clicking blocks, air or non-player entities stays vanilla.
- **Data pins** — `AvatarManager.pinAvatarData(UUID, CompoundTag)` and `getPinSource(UUID)` (`NONE`, `PATH`, `DATA`).
  A path pin (by hand, `nonhost_load`, the wardrobe above) always wins. Whatever clears the avatar, the same data comes back.
- **Avatar load listener** — `AvatarManager.addAvatarLoadListener((UUID, CompoundTag) -> …)`, called on the client tick thread whenever an avatar
  finishes loading (network, local or data pin).
- **Compile once per folder** — while a folder's fingerprint (file paths, modification times, sizes) stays the same, a copy of the compiled avatar is
  handed out, so putting one avatar on many players or seeking a replay does not compile it again. Saving a file recompiles it.

Code: `gui/screens/NonhostWardrobeScreen.java` (new) · `gui/widgets/lists/AvatarList.java` (`Picker`) · `gui/widgets/avatar/AvatarWidget.java` ·
`mixin/MinecraftMixin.java` (`startUseItem`) · `avatar/AvatarManager.java` · `avatar/UserData.java` · `avatar/local/LocalAvatarLoader.java`

### 18. New parent type `FirstPerson` — vanilla's first-person hand pass (0.1.6.6)

- A group whose name starts with `FirstPerson` (aliases `FIRST_PERSON`, `FIRSTPERSON` — upper case only), or a part switched with
  `part:setParentType("FirstPerson")` in Lua, is drawn **in the same pass as vanilla's first-person hands**.
- **The coordinate space is camera space** — units are pixels (1/16 block) · +X right · +Y up · −Z forward (Blockbench's north is the view direction) · the origin is the eye.
- Like vanilla hands it gets **hurt and walking bob** (following the "View Bobbing" option) and the **delayed look sway**. It does not get vanilla's
  per-arm transforms (equip height, swing) — motion is up to the avatar's animations.
- It is drawn with the hand depth, so it does not sink into walls or the floor. Shader packs (Iris) pick it up as a hand and light and shadow it like vanilla hands.
- It shows when vanilla hands show — your own first-person view · GUI visible · not spectating · not sleeping. The field of view is the hand pass's own (FOV setting and sprinting do not change it).
- No new Lua API. Hide the vanilla arms and held items with the existing `renderer:setRenderLeftArm`, `setRenderRightArm`, `vanilla_model.LEFT_ITEM`, `RIGHT_ITEM`.
  The Lua `render` event (context `FIRST_PERSON`) runs before drawing.
- Faces are sorted within one render type. Translucent volumes that cut into each other, or into a translucent held item, lose some faces
  (same as vanilla hands — 1.21.8, or OIT off). In the 26.4.1 build with Improved Transparency (OIT) on, the hand pass is drawn with OIT too and blends correctly (no shader pack).
  Under Iris shader packs, translucency behind translucency loses more.
- ⚠ **Cores older than this release (official Figura included) do not know this parent name and draw those parts as normal body parts** — on other
  players' screens the first-person parts stick to the body. Use it only once every client that sees the avatar has this release.

Code: `model/ParentType.java` · `model/rendering/PartFilterScheme.java` · `avatar/Avatar.java` (`firstPersonPartsRender`) ·
`mixin/render/renderers/ItemInHandRendererMixin.java`

### 19. HUD part levels — `part:setHudLevel(level)` (0.1.6.9)

- Give a HUD parent part a vanilla GUI group name, e.g. `part:setHudLevel("CHAT")`, and it is drawn **right above that group and below the next one**.
  `part:getHudLevel()` returns the value set on that part (`nil` when unset). `nil` follows the parent; with no ancestor set it is `BOTTOM`
  (where HUD parts always were — below every GUI element).
- Levels (bottom to top) — `BOTTOM` · `CAMERA_OVERLAY` · `CROSSHAIR` · `HOTBAR` · `STATUS_BARS` (armor · hearts · food · air · mount health) · `EXPERIENCE` ·
  `ITEM_NAME` · `EFFECTS` · `BOSS_BAR` · `SLEEP` · `DEBUG` · `SCOREBOARD` · `ACTIONBAR` · `TITLE` · `CHAT` (closed chat) · `PLAYER_LIST` · `SUBTITLES` ·
  `SCREEN_BACKGROUND` (screen blur · inventory panel) · `CHAT_FOCUSED` (chat messages in the open chat screen) · `SCREEN` (screen contents) · `SCREEN_CARRIED` (item carried by the mouse) · `TOOLTIP` (tooltips of every screen — chat hover text included) · `TOP` (above everything, toasts included).
  The `HudLevels` list in the docs has the same order.
- Chat has two levels — while the chat screen is open, vanilla skips the HUD chat and draws the chat inside the chat screen.
  Above the closed chat is `CHAT`; above the open chat (below the input box and command suggestions) is `CHAT_FOCUSED`.
  In other screens `CHAT_FOCUSED` sits right above the background, and with no screen open above the whole HUD. Switch between them from Lua with `host:isChatOpen()`.
- However many GUI layers a group stacks (hearts, armor and air bubbles add more), and even with chat text, the part stays **above it** — the vanilla 1.21.6+ GUI
  places an element "one layer above the highest overlapping one" instead of using a z number, so the part goes in as one screen-sized picture right after that group is submitted.
- Each level is drawn into its own screen-sized texture (only the levels used that frame). The visible z range of the parts is −10000 to +10000 (GUI pixels).
- When vanilla skips a group (F1, spectator, no screen open), the parts are still drawn at the next point — they do not disappear.
- ⚠ Lua render functions of parent parts (`preRender` · `midRender` · `postRender`) run once for every level used below them.
- ⚠ Elements other mods insert between vanilla HUD groups sit above or below the parts depending on where those mods insert them.

Code: `model/HudLevel.java` (new) · `model/FiguraModelPart.java` (`setHudLevel` · `getHudLevel`) · `model/rendering/AvatarRenderer.java` (`prepareHudLevels`) ·
`model/rendering/ImmediateAvatarRenderer.java` (level filter) · `gui/FiguraHudLayers.java` · `gui/FiguraHudRenderer.java` · `gui/FiguraHudRenderState.java` (new) ·
`mixin/gui/GuiHudLevelMixin.java` · `ScreenHudLevelMixin.java` · `ContainerScreenHudLevelMixin.java` · `ChatScreenHudLevelMixin.java` (new) · `mixin/render/GameRendererMixin.java`

### 20. Drawn size of a text task — `TextTask:getTextWidth()` · `getTextHeight()` (0.1.6.9)

- Returns the width and height of the text a text task **is drawing now**, in GUI pixels (before the task scale) — after wrapping by the max width (`setWidth`) and after badges and emojis are put in.
- `getWidth()` is the wrap width **setting**, so it cannot size a box to the text — use these to fit a box or background to the text.
- Height = lines × 9 + (lines − 1) × 1. Both are 0 when there is no text.
- Same calculation as `client.getTextDimensions(text, maxWidth, wrap)`, without parsing the text again (it is the cache the renderer uses).

Code: `model/rendertasks/TextTask.java` (`getTextWidth` · `getTextHeight`)

### 21. Cheaper Lua execution — a lighter debug library (0.1.6.10)

- Just by being loaded, the LuaJ debug library records the call state (with a synchronized lock) on every Lua instruction. The instruction limit, error line numbers and stack tracebacks read that record. Even with no hook set, this was about half of the Lua time.
- The subclass `FiguraDebugLib` keeps the current frame from the call and return events, and on each instruction only writes the instruction position (`pc`) into that frame. Lua runs about 36 – 39% faster for every avatar (measured offline — one frame of a mob avatar 0.385 → 0.246 ms).
- Error file:line, stack tracebacks, `error(msg, 2)`, the instruction limit, blocking a `pcall` escape after the limit, periodic hooks (SillyPlugin's execution time limit), line / call / return hooks and coroutines give the same output as upstream (24 comparisons — no difference).
- To turn it off: the JVM argument `-Dfigura.stockDebugLib=true` uses the upstream `DebugLib` (no rebuild needed). `latest.log` gets one line saying which one is loaded (`Lua debug library: …`).
- The debug library is not removed altogether — without it an endless loop is never stopped.

Code: `common/src/main/java/org/luaj/vm2/lib/FiguraDebugLib.java` (new — it lives in the LuaJ package to use LuaJ's package-private fields) · `lua/FiguraLuaRuntime.java`

### 22. Title of the open screen — `host:getScreenTitle()` (0.1.6.11)

- Returns the title of the screen that is open now, as **plain text** (`Component.getString()`). For a chest it is that chest's name (a `CustomName` set with an anvil or a command). `nil` when not the host or when no screen is open.
- The name of a chest, trapped chest or barrel does not reach the client in the block entity NBT (its update tag is empty). The only place the client gets the name is the title of the "open screen" packet, so together with `getScreen()` (class name) and `getScreenSlotCount()` this tells which chest was opened.

Code: `lua/api/HostAPI.java` (`getScreenTitle`)

### 23. Leaving parts out of entity glow — `setGlow(false)` (0.1.6.12)

- For an entity with the Glowing effect or team glow, vanilla wraps the buffer that draws the entity in an outline buffer. The fork draws world-parent (`WORLD`) parts with the same buffer while drawing that entity, so objects placed in the world got the outline too.
- Now a part with `setGlow(false)` (including a `false` inherited from a parent) is drawn into the inner buffer, before the wrapping, so it gets no outline.
- `true` and `nil` are unchanged. World parts still follow entity glow by default, and `setGlow(true)` can turn it on per part.
- Each part is judged by the one value it inherits. A part given `setGlow(true)` under a `false` parent glows again, along with the parts below it.
- The target buffer and render type batching are the same (the inner buffer is vanilla's real buffer). On older versions `false` only means "do not add" (no errors).

Code: `mixin/render/OutlineBufferSourceAccessor.java` (new) · `model/rendering/ImmediateAvatarRenderer.java` (the "no outline" slots of `VertexBuffer`)

### 24. Screen position of a part in the first-person hand pass — `ModelPart:getFirstPersonScreenPos()` (0.1.6.13)

- `FirstPerson` parent parts are drawn in vanilla's first-person hand pass — with that pass's hurt tilt, walking bob and view sway, so they sway like the vanilla hand. That pass is not in world space, so `partToWorldMatrix()` does not change there.
- This returns where the part's pivot was drawn in that pass, in **GUI pixels** from the screen center (+x right, +y down) — the same units as `renderer:setCrosshairOffset`. It uses the same projection as the hand pass (`getFov(…, false)`).
- `nil` when the part was not drawn in the last first-person hand pass (third person, hidden, another parent type), that pass is over 0.1 s old, or the point is behind the camera.
- `post_render` (context `FIRST_PERSON`) runs where the hand pass ends — read it there and the same frame's GUI (the crosshair, say) can use it.
- Fixed in the 26.4.1 build in `0.1.6.36` — on 26.4.1 it returned `nil` even for drawn parts (the saved hand-pass matrix was turned 180° around Y from camera space, so every point counted as behind the camera). With the fix, a crosshair put on the pivot follows the hurt tilt and walking bob.

Code: `model/FiguraModelPart.java` (`savedFirstPersonMat` · `getFirstPersonScreenPos`) · `model/rendering/ImmediateAvatarRenderer.java` (records in the FIRST_PERSON pass) · `avatar/Avatar.java` (`fpRenderStamp` · `fpProjection`)

### 25. Small rigid body groups (ragdolls) in Java — the `physics` global (0.1.6.14)

- Computes a few bodies joined by joints, such as a ragdoll, in Java — much lighter than physics written in avatar Lua, and block collision is read directly without creating Lua objects.
- `physics:newWorld(table)` returns a world handle — bodies (half size · mass · position · rotation), joints (a point joint plus a cone and twist range) and pairs that never collide are given as tables. `physics.VERSION` tells the feature version.
- Handle: `step()` (one tick) · `setVelocity` · `getVelocity` (blocks per tick) · `getBodyPos` · `getBodyRot` · `getState` · `setState` (root position + a quaternion per body — the shape to send to other screens and rebuild there) · muscles (`captureMuscleTargets` · `setMuscle` — hold briefly, then go limp) · a grab spring (`setGrab` · `clearGrab`) · sleeping (`isAsleep` · `wake`) · `isHealthy` (false after the world rolled back a bad step) · start-pose tidying right after `newWorld` (`clampToLimits` — folds every joint into its range · `ignoreStartOverlaps` — turns off collision between body pairs that start inside each other until they separate).
- The solver is sequential impulses with substeps and soft constraints (stiffness as Hz · damping ratio) — stable even for limbs with small inertia. A step with non-finite values or excessive speed is rolled back (no exception is thrown to Lua).
- It charges avatar instructions for «bodies × substeps» (the same way as `Avatar.punish`).

Code: `lua/api/physics/` (`PhysicsAPI` · `PhysicsWorldAPI` · `LevelBoxSource`) · `lua/api/physics/solver/` (a solver with no Minecraft dependency — offline tests live in the harness, `projects/template_promotions/tests/ragdoll_physics/`)

### 26. End portal with shaders on · hidden hand item pivots (0.1.6.17)

- **End portal with shaders on** — with an Iris shader pack on, parts with the `END_PORTAL` or `END_GATEWAY` render type came out as a black silhouette (Iris does not know Figura's render types and draws them with a default pipeline).
  They are now drawn with a copy of the vanilla end portal pipeline (`figura_iris_portal`), and the block entity ID is set to the end portal block's ID only while that part's vertices are written —
  so the shader pack draws them in the same branch as a real end portal block (`blockID == 252` in BSL-style `gbuffers_block`). Shaders off and no Iris look as before.
  - ⚠ `IrisApi.assignPipeline(…, BLOCK)` falls back to `MOVING_BLOCK` because the vertex format differs — `IrisPipelines.copyPipeline(END_PORTAL, …)` gives both the main and the shadow pass (as of Iris 1.9.6).
  - If a shader pack makes the star pattern jump on tilted faces, draw it from the UV in the pack (the harness shader pack fork's `DrawEndPortalSurface`) — this mod only supplies the block ID.
- **Hidden hand item pivots** — `renderer:setHiddenItemPivotsHideVanilla(bool)` (default `false` = original Figura). When on, a hidden hand item pivot (itself or a parent `setVisible(false)`)
  also counts as "drawn by a pivot", so the vanilla held item is not drawn. When off it is as before — if no pivot draws, the vanilla held item shows.
  Use it so an item does not float in the hand of a staff member whose avatar is hidden.

Code: `compat/IrisCompat.java` · `compat/IrisPortal.java` (class boundary for when Iris is absent) · `model/rendering/texture/RenderTypes.java` · `model/rendering/ImmediateAvatarRenderer.java` ·
`model/rendering/AvatarRenderer.java` · `avatar/Avatar.java` (`pivotPartRender`) · `lua/api/RendererAPI.java`

### 27. Server state changed while the entity was unloaded — held, then delivered once (0.1.6.18)

- On a viewer's client, `server_data` state changes that arrived while the avatar owner's entity was unloaded (a far teleport, out of tracking range) fired no `STATE_CHANGED` and were dropped —
  and `ENTITY_INIT` does not run again when the entity comes back, so an avatar that changes its look from events stayed in the old look on that client only.
- Those changes are now held per avatar and delivered **once** after the entity is back, as "first value → current value". Nothing is delivered if the value ends up the same.
  - A name whose global value changed is delivered on the tick the entity returns; a name whose own value (or a `watch`ed subject's) was touched is delivered 3 ticks later —
    so the value is not seen as briefly missing while the server sends "drop, then the full set" when tracking starts again.
  - As a result the `nil → value` event that used to fire every time a player came back into view is gone (no change, no event).
  - `SIGNAL` is still dropped — a one-shot effect that happened while the entity was away is over.
    Changes before `ENTITY_INIT` (while the avatar is first loading) are also still dropped; the initial values are given at `ENTITY_INIT`.
- Stored values (`server_data:get`, `getAll`) were always current — only the events changed.

Code: `serverdata/HeldChanges.java` (new) · `serverdata/ServerDataStore.java` (`flushEvents`)

Registration of the new mixins, commands and Lua APIs, and their doc strings, live in `figura-common.mixins.json`,
`commands/FiguraCommands.java`, `lua/FiguraAPIManager.java`, `lua/docs/` and `assets/figura/lang/en_us.json`.

## 26.4.1 build (main)

Since 2026-12-18, `main` is the Minecraft **26.4.1** build. The 1.21.8 build moved to the [`1.21.8`](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/tree/1.21.8) branch.
This README is kept identical on both branches (`main` and `1.21.8`). Outside this section it describes the 1.21.8 build; this section lists what differs on 26.4.1.
26.3 is not supported — the port first went to 26.3; that branch was moved to 26.4.1, and then the 26.3 branch was deleted (the old `+26.3` releases are still there).

| Item | Value |
|---|---|
| Minecraft | 26.4.1 (Fabric) |
| Java | 25 |
| Mod version | `0.1.6.50+26.4.1` — the fourth number is the 26.4.1 build's own release number (counted separately from the 1.21.8 build) |
| Based on | The `26.3` branch of [NoFigura](https://github.com/Stranik2504/NoFigura) (a 26.x port of Figura · up to `ce0017d2` · its Vulkan rendering included), with this fork's changes applied on top |
| Companion plugins | `main` of both plugin repositories (Paper / Purpur 26.4.1) — FiguraFSB `0.1.6.2+26.4.1` · FiguraController `0.2.3+26.4.1` |
| Release | `v0.1.6.50+26.4.1` — "Latest" on `main` · 1.21.8 releases use tags without a suffix |

- **Included** — everything the 1.21.8 build has up to 0.1.6.18:
  the FSB client (connect, upload, download, pings) · server packets for other players' avatars · `server_data` · single-player local mode ·
  the fourth version number · data pins · the folder compile cache · receiving Flashback packets · the new commands (8, 9, 12) · the `FirstPerson` parent type (18) · holding server state changes while the entity is unloaded (27) ·
  per-part glow, attached armor and held items included, also in first person (6) · the first-person rendering fixes (7) · the render tweaks, full vanilla hiding, name tag hiding, the name condition and per-name avatars for mob (CEM) avatars (12) ·
  the Wardrobe screen for other players (17) · hand item pivots in first person and on the HUD · HUD part levels (19) · drawn size of a text task (20) · the lighter debug library (21) · title of the open screen (22) ·
  leaving parts out of entity glow (23) · screen position of a part in the first-person hand pass (24) · small rigid body groups `physics` (25) · end portal with shaders on · hidden hand item pivots (26).
  The two upload choices in the Wardrobe from the 1.21.8 build are not here — see "No official cloud connection" below.
- **Differences from the 1.21.8 build**
  - Chat, error and docs text written by this fork uses plain punctuation (`,` `.` `:` `...` `->`) instead of the em dash, middle dot, ellipsis and arrow characters (`0.1.6.37+26.4`).
  - HUD part levels follow the order in which 26.4.1 collects its GUI, so three things moved:
    inside the hotbar group the order is health → experience → hotbar → item name · the F3 debug screen is collected after screens and toasts ·
    subtitles come last. The full order, bottom to top:
    `BOTTOM · CAMERA_OVERLAY · CROSSHAIR · STATUS_BARS · EXPERIENCE · HOTBAR · ITEM_NAME · EFFECTS · BOSS_BAR · SLEEP · SCOREBOARD · ACTIONBAR · TITLE · CHAT · PLAYER_LIST · SCREEN_BACKGROUND · CHAT_FOCUSED · SCREEN · SCREEN_CARRIED · TOOLTIP · DEBUG · SUBTITLES · TOP`.
    The level names are the same as in the 1.21.8 build, and the visible z range is −10000 to +10000.
  - With [VanillaHUD](https://modrinth.com/mod/vanillahud) installed (`0.1.6.17+26.4`): VanillaHUD draws the elements it takes over (health, hotbar, experience, …) again after vanilla's HUD,
    so the levels of those elements are held back and put in right after that. Parts stay above the moved elements.
    The cost: those levels are also above the vanilla elements VanillaHUD leaves alone, such as the chat lines.
    Without VanillaHUD nothing changes.
  - `setGlow(false)` is rebuilt on the 26.x glow (parts are sent again in the outline stage) — it behaves the same.
- **Only on 26.4.1 — restructuring for filming (`0.1.6.18` – `0.1.6.21`)** — the picture on screen stays the same; drawing other players' avatars costs less. Not in the 1.21.8 build.
  - **Measuring tool** (`0.1.6.18`) — `/figura perf [seconds]` (1 – 120, default 10) collects, per avatar, the time spent in tick, world render Lua, render Lua, part traversal and vertex writing, and the counts of drawn parts, faces and skips.
    The result goes to `figura/perf/perf_<time>.txt` and the log, with one line in chat. `/figura perf size` lists faces, parts and textures per loaded avatar.
    From `0.1.6.39` there are three more columns — animation apply (ms/frame) · queued events (pings etc. · ms/s and count/s) · main-thread allocation (KB/frame · vertex writing excluded).
    Figura's sections in vanilla's profiler (F3 + L) are now behind the setting `profiler_sections` (off by default) — left on, they cost an open/close per part.
  - **Permissions removed** (`0.1.6.19`) — every avatar always runs at MAX. There is no permissions screen, no trust buttons in the popup menu and no saved permissions file.
    `avatar:getPermissionLevel()` always returns `"MAX"`. The permission getters in Lua (`getMax…`, `canRenderOffscreen`, …) keep their names and return the MAX values.
    The "Reload all" button of section 9 went away with the permissions screen — use the command `/figura reload all`.
  - **Avatar radius culling** (`0.1.6.20`) — instead of the old "render offscreen" (at MAX it drew avatars behind you and behind walls too), an entity with an avatar is drawn only while a sphere around its model (farthest vertex × 2, at least 2 blocks) touches the view.
    Distance and Sodium occlusion still do not hide it (far avatars do not disappear). The Iris shadow pass checks its own shadow view, so shadows of avatars off screen stay.
    `renderer:setCullRadius(blocks | nil | false)` — nil = automatic · false = always draw. `renderer:getCullRadius()` returns the value in use.
    Avatars with a visible WORLD part are never culled (hidden or empty WORLD parts — no faces and no render tasks — do not count, and WORLD · HUD parts are left out of the radius · 0.1.6.41). Turning the setting `avatar_culling` (on by default) off draws everything as before.
    Avatars whose scripts move parts far away (tens of blocks with `setPos`) should set `setCullRadius(n)` or `false`.
  - **Part boxes, view checks and auto culling** (`0.1.6.21`) — `part:getBounds()` (rest-pose box in the part's pixel coordinates) · `setBounds(min, max | nil)` · `getWorldBounds()` (enlarged 1.5× and moved by the last world matrix).
    `isInView([margin 0.5])` · `isOccluded()` (true only when surely hidden by opaque full blocks · glass, slabs and leaves do not hide · false beyond 64 blocks).
    `setAutoCull(bool)` (off by default) — when on, the main pass skips the group (its vertices, tasks, children and part Lua) in frames where its box is out of view. `getAutoCull()` · `isCulled()`.
    The shadow pass, first person, HUD, portraits and skulls are never auto culled. A hidden part's matrix freezes, so ask a visible parent group.
  - Measured (test avatars, shaders off): an avatar behind you (24,000 faces) 7.24 → 0.63 ms per frame · auto culling with half of the groups out of view, Figura time 3.17 → 1.36 ms.
- **Only on 26.4.1 — avatar content fingerprint** (`0.1.6.23` · `0.1.6.24`) — `avatar:getContentHash()` (SHA-256 · 64 lower-case hex characters) · `avatar:getContentSize()` (bytes).
    The same avatar gives the same values whoever uploaded it and whichever folder it was loaded from — use them to check whether everyone is wearing the same avatar.
    They are measured over the bytes written out without compression, with the metadata's name, version, authors, id and uploader UUID left out and the keys sorted by name (the rules are in the header comment of `utils/AvatarFingerprint.java`).
    `avatar:getSize()` is still the compressed size (it changes with the uploader, the version and the folder name).
- **Only on 26.4.1 — no official cloud connection** (`0.1.6.25`) — the companion server plugin (FSB) is the only way avatars are sent and received and pings are carried. Nothing connects to the official Figura cloud.
    - The Wardrobe's upload and delete buttons are enabled only while connected to an FSB server, and pressing upload sends straight to the server, with no menu.
      An upload started some other way (add-ons, other mods) is not sent when there is no FSB — it shows "Not uploaded: this server has no Server Cloud" instead.
    - ⚠ Where there is no FSB (single player, replays, servers without FSB) **other players' avatars are not shown**, and pings run only on your own screen. Your own avatar still shows, locally.
    - Removed along with it: downloading emojis and translation files (emojis are empty and text is in English) · the Wardrobe notice (motd) · the "new version available" link · special badges and `/figura badge` · `/figura backend2` ·
      the settings `Figura Cloud IP`, `Update Channel`, `Cloud Connection Toasts`, `Local Assets` and `Redownload Assets`.
    - The fourth slot of the status bar (cloud) shows whether you are connected to an FSB server. The avatar version warning compares only with this mod's version (the fourth number of the uploader's version is dropped · `0.1.6.22`).
    - The Wardrobe has no Help tab either — there are two tabs, Wardrobe and Settings.
- **Only on 26.4.1 — the popup key opens the wardrobe for other players** (`0.1.6.26`) — look at another player and press the popup key (setting `Player Wardrobe`, the same key as before) to open the wardrobe for that player (17).
    - The popup menu (Cancel · Reload Avatar) is no longer opened. Pressing the key while not looking at another player does nothing.
    - Right-clicking a player with a debug stick no longer opens the wardrobe — the debug stick is vanilla again.
    - The wardrobe has a **Reload from Server** button: it removes the pin and loads the player's own avatar again (in a replay, the recorded one). If nothing was pinned, it just reloads their avatar — the job of the old popup "Reload Avatar".
- **Only on 26.4.1 — body control and skins (the SillyPlugin features we use, moved into the core)** (`0.1.6.27`) — no SillyPlugin needed. The names are SillyPlugin's, on `host:` and `client:` instead of `silly:`. There is no cheat setting and no server opt-out check.
    - Host only (does nothing when someone else's avatar calls it): `host:setVelocity(vec)` · `setPos(vec, [packet only])` · `setRot(vec2)` · `setGravity` · `setFriction(bool | number)` · `setFly` · `setCanFly` · `setNoclip` · `setEntityCollisions` · `setSwimAllowed` · `setBindPressed("key.jump", bool)` · `setHandBobScale(scale, [ticks])` · `setHandSwayScale`.
      `nil` restores vanilla for the body states. When the avatar is removed or its script stops, everything is vanilla again.
    - Display on the avatar's own entity (on every client that sees it): `host:setBoundingBoxScale(n | w, h)` (0.05 to 16 · the eye height and the server hitbox stay vanilla) · mob (CEM) avatars use `user:setBoundingBoxScale` · `host:setSprintParticles(bool)` · `host:setBodyRot(n)`.
      Reading: `host:getDeltaMovement()` · `getHandBobScale()` · `getHandSwayScale()`.
    - `client:getSkin(name | UUID | player)` → the skin texture id (give it to `setPrimaryTexture("RESOURCE", id)`) · `client:getSkinModel(…)` → `"SLIM"` or `"WIDE"`.
      Players who are not in the tab list return `nil` while they are fetched, and the value on a later call. `nil` if not found.
    - Unlike SillyPlugin: no `silly` global, no `setVel` alias, no skin callback (it registered an avatar texture), and the block slipperiness override only applies on the client thread.
- **Only on 26.4.1 — HUD post effect layer** (`0.1.6.28`) — `renderer:setHudPostEffect(id | nil)` runs a post effect (`post_effect/<id>.json`, namespace defaults to `minecraft`) above the HUD and below screens (the inventory panel, the open chat, the menu blur). Only the camera owner's avatar runs it, like `setPostEffect`.
    - It sits in one place — where vanilla runs the menu blur. When the menu blur is on in the same frame, this effect runs first and the blur comes after it. Toasts, F3, subtitles and HUD part levels from `SCREEN_BACKGROUND` up are drawn above it. The effect may only use the `minecraft:main` target.
    - `renderer:setHudPostUniform(name, value)` changes a uniform every frame until changed: the `name` of an entry in the effect's `uniforms` (every pass with that name changes) · a number, `vec2` / `vec3` / `vec4` or `matrix4x4` · `nil` goes back to the value in the file · values are cleared when a different effect is set.
    - Test effect in the jar: `figura:hud_test_wave` (wave distortion · uniform `Progress` 0 to 1). The vanilla `minecraft:blur` works too (uniform `Radius`).
    - With OneConfig and VanillaHUD, the HUD elements they draw again (hearts, hotbar and so on) are below the effect too (`0.1.6.29`).
- **Only on 26.4.1 — input blocking, forced sneaking and a camera type lock** (`0.1.6.30`) — keys are not blocked; the input of the tick is overridden instead. The input sent to the server changes too, so other players see the same thing.
  Host only · `nil` restores vanilla · not applied in spectator mode or while viewing through another entity. When the avatar is removed or its script stops, everything is released.
    - Blocking: `host:setMovementAllowed(bool)` · `setSprintAllowed` (double-tap forward included) · `setSneakAllowed` (the sneak key still fires key events) · `setJumpAllowed` (auto-jump included) ·
      `setGlideAllowed` (opening the elytra) · `setHotbarAllowed` (number keys and the scroll wheel — slots set by the server still apply) · `setOffhandSwapAllowed` (the swap-offhand key).
    - Forcing: `host:setForcedSneak(bool)` — the server sees the sneak too · not applied while riding, because sneaking dismounts.
    - Camera: `host:setForcedCameraType("FIRST_PERSON" | "THIRD_PERSON_BACK" | "THIRD_PERSON_FRONT" | nil)` locks it (the perspective key does nothing) · `nil` unlocks it and restores the camera type from before the lock ·
      `host:setCameraType(…)` changes it once without locking (a lock wins while it is on) · `host:getCameraType()`.
    - Fix: in the Figura keybind screen, an unbound key no longer shows a conflict with every other unbound vanilla, mod or avatar key (on 26.4.1 the unbound key number is 0, not -1).
- **Only on 26.4.1 — avatar keybinds in the vanilla Controls screen** (`0.1.6.31`) — if the fourth argument of `keybinds:newKeybind(name, key, gui, vanillaCategory)` is a string, the keybind also shows in Options › Controls › Key Binds under that category, with its Lua name.
  Your own avatar only · one key (changing it in either screen changes the Figura keybind, saved on the avatar side) · not written to `options.txt` · removed when the avatar is unloaded · `keybind:getVanillaCategory()`.
    - The vanilla name comes from the category and keybind name (`figura.<hash>.<hash>`), so Key Filter hide/lock and KeyBindProfiles profiles carry over when the avatar is loaded again · Key Filter "disable" does not affect Figura keybinds.
- **Only on 26.4.1 — camera effect scales · turning off body effects** (`0.1.6.32`)
    - Scales (host only · `(scale, [ticks])` · `nil` is 1 · with ticks it eases over that time): `host:setCameraBobScale` (camera bobbing while walking) · `setHurtShakeScale` (tilt when hurt) · `setFovEffectScale` (sprint · speed · underwater FOV effects).
      Getters: `getCameraBobScale()` · `getHurtShakeScale()` · `getFovEffectScale()`.
    - Own body, shown on every client: `host:setWaterEffects(bool)` (water splash · drowning bubbles · their sounds) · `host:setStepSounds(bool)` (step · landing · swim sounds) · `nil` is on.
      The footstep engine mod (block_custom_rules) follows `setStepSounds` from 3.2.2 (with older versions, steps out of water still come from that mod).
- **Only on 26.4.1 — reading attributes · overrides · name tag distance** (`0.1.6.33`)
    - Read: `entity:getAttribute(id)` — the value the server sent (no override) · `minecraft:` may be omitted · `nil` if not a living entity · an unknown id is an error.
    - Override (host only · your own entity on your own client): `host:setAttributeOverride(id, value | nil)` · `host:getAttributeOverride(id)` — the server value stays, so the server may correct movement that disagrees (for prediction and effects).
      Only attributes read through `LivingEntity.getAttributeValue` are affected (`gravity` · `friction_modifier` · `air_drag_modifier` · `bounciness` …) · ones read directly, such as `scale`, are not.
      A `camera_distance` override also wins while riding (vanilla uses the larger of your distance and the vehicle's).
    - Own body, shown on every client: `host:setNameTagDistance(distance, belowNameDistance)` — how far the name tag and the line below it (scoreboard) can be seen · 0 hides them · a `nil` slot uses the vanilla attribute · no arguments resets both.
- **Only on 26.4.1 — turning off pushing · forced prone** (`0.1.6.34`)
    - Own body, shown on every client (`nil` is vanilla): `host:setPushable(bool)` — when false, the entity neither pushes nor gets pushed (players · mobs · mannequins).
    - Host only: `host:setForcedProne(bool)` — puts your own body in the swimming pose (on land you crawl and fit through 1-block gaps · in water you swim without sprinting) · ignored while riding, sleeping or spectating.
      Other players see the pose the server sets, so set the player's pose on the server too (for example CommandHelper `set_entity_pose(uuid, 'SWIMMING', true)`).
- **Only on 26.4.1 — reading the vanilla pose · driving vehicles** (`0.1.6.35`)
    - Read: `entity:getVanillaPose()` — the vanilla third-person part rotations of a player or mannequin (`head` · `body` · `leftArm` · `rightArm` · `leftLeg` · `rightLeg` · degrees · same signs as `vanilla_model` `getOriginRot`) · cached for the tick · `nil` for other entities.
      Calling it inside a render event does not disturb the body being drawn (the model pose is put back afterwards).
    - Host only: `host:setVehicleVelocity(v)` · `host:setVehiclePos(v)` · `host:setVehicleRot(v)` — only the vehicle you control (boats · horses · pigs …) · `false` otherwise.
      Boats and horses recompute their velocity every tick, so call it every tick · the server moves the vehicle back if it moves more than 10 blocks in one tick · vehicles that follow the rider's look, such as horses, overwrite the rotation on the next tick.
- **Only on 26.4.1 — pose blending and leg solving in Java, the `kinematics` global** (`0.1.6.42` – `0.1.6.44`) — takes the heavy per-tick and per-frame math of many-legged mob avatars out of avatar Lua. Made for the octopus mob · deciding which leg moves, when and where, stays in Lua.
    - `kinematics:newPose(slots)` — a list of part slots (`rot` · `pos` · `scale`) whose values are read from two Lua tables. `pose:lerp(a, b, t)` blends them by t and writes only the slots that moved more than their `eps` · `pose:invalidate()` makes the next one write all.
    - `kinematics:newLegs(settings)` — the octopus leg solver. The leg state stays in the avatar's Lua tables, bound once with `legs:bind(tables)`.
      Each tick: `legs:begin(...)`, then per leg `legs:anchored` (planted) · `legs:travel` (stepping, after Lua wrote the target) · `legs:air` · `legs:tentacle`.
      Height cache read straight from the blocks: `ground` · `groundT` · `clearSpot` · `refresh` · `clear`. Check mode: `snap` · `check` · `checkFree` · `checkStats` solve the same input in Java and compare with the Lua solver.
    - Instructions are charged for the work done, about a quarter of what the Lua version cost (one leg solve 370 · one height lookup 12 · one pose slot 4).
    - `kinematics.VERSION` is `3`.
    - Measured (octopus test mobs on bumpy ground, shaders off): 10 mobs — tick 0.549 → 0.175 ms per mob · render 40.1 → 27.5 µs per mob and frame · FPS 192 → 205 · 20 mobs — tick 0.471 → 0.186 ms · FPS 83 → 132.
      The results equal the Lua solver bit for bit — offline tests live in the harness, `projects/mc_repositories/tests/leg_java/`.
    Code: `lua/api/kinematics/` (`KinematicsAPI` · `PoseAPI` · `LegsAPI` · `LegsLua` · `LevelGround`) · `lua/api/kinematics/solver/` (`PoseBuffer` · `LegSolver` — no Minecraft or LuaJ dependency)
- **Only on 26.4.1 — furniture on display entities** (`0.1.6.45`) — for a mob (CEM) avatar on `item_display` · `block_display` · `text_display`:
    - WORLD parts are auto-culled unless the script calls `setAutoCull` on that part (`setAutoCull(false)` turns it off) — furniture behind you costs almost nothing.
    - Parts without `setLight` all take the entity's light (the light at the display's position, or its `brightness` NBT) — one light for the whole piece, and it follows torches and day and night.
      ⚠ If the display's position is inside a solid block, that light is 0 and the furniture is dark — the same rule vanilla displays follow. Put the entity in an air block or give it `brightness`.
    - Other avatars (players, living mobs) are unchanged.
    - Measured (40 test furniture pieces, shaders on): behind you 0.958 → 0.042 ms/frame · in view 0.920 → 0.878 ms/frame. The rest in view is vertex writing.
- **Only on 26.4.1 — Blockbench animations of avatars you cannot see** (`0.1.6.46`) — an avatar that was not drawn in the last 2 frames only advances its animation time (loops and code keyframes still run) and skips blending the channels.
    - When it is drawn again, the channels are blended right before that draw, so the first frame already has the right pose.
    - ⚠ While an avatar is not drawn, script reads of animated part values (such as `getAnimPos`) see no animation.
- **Only on 26.4.1 — avatar texture names are reused** (`0.1.6.47`) — a freed texture name goes back to a pool, so reloading avatars no longer grows the game's render type tables.
    - Texture names are `figura:avatar_tex/<number>` (they used to carry the owner and a random id).
- **Also installs on 26.4.1** (`0.1.6.49`) — the accepted game version is widened from `26.4.1` alone to `~26.4` (26.4.x). The code is unchanged.
- **Only on 26.4.1 — fixes taken from the NoFigura 26.4.1 port** (`0.1.6.48`) — HUD text with no depth and HUD glow with no culling work again on 26.4.1, fullbright parts with a `_CULL` render type are fullbright, and `host:screenshot` · atlas textures are filled and uploaded once the GPU read is done.
- **Fixed while moving to 26.x** — HUD parts not being drawn · a crash in the cape stage when an avatar is put on a mannequin (`0.1.6.39`) · text task backgrounds and outlines now drawn with vanilla's text feature ·
  the game crashing on render types such as `CUTOUT` when Improved Transparency (OIT) is on · a crash with the `LINES` render type ·
  `GLINT2` and `SOLID` now look the way they do on 1.21.8 · `SOLID` under Iris shader packs · a crash when quitting the game ·
  text backgrounds, text shadows and the far side of parts being cut off on the HUD and in portraits (projection depth range) ·
  translucent parts on the HUD being sorted in the wrong order with OIT on · World-parented parts (props included) not being drawn in first person ·
  first-person arm parts barely rotating (radians passed as degrees) ·
  translucency sorting being off in the first-person hand pass with OIT on (vanilla translucent held items included) ·
  the first-person hand pass now uses OIT too — translucent parts that cut into each other, or into a held stained glass, blend correctly
  (vanilla's hand pass has no OIT · only without a shader pack · runs only when translucent hand parts are present — measured about 0.08 ms per frame) ·
  the blending render types Figura defines itself (`BLURRY`, `CUTOUT_EMISSIVE_SOLID`) losing translucency sorting with OIT on (they now have vanilla OIT counterparts) ·
  glint (`GLINT`, `GLINT2`, `TEXTURED_GLINT`) not showing over a translucent base with OIT on
  (an additive OIT counterpart — translucency in front still dims it · no measurable frame cost).
- **Known issues** — the maintainer has not fully checked this branch in game yet ·
  with OIT on, glint lands on every overlapping translucent face, not just the front one, so it is brighter than with OIT off ·
  a part whose primary render type is a glint (no base underneath) shows only with OIT on (not with OIT off or on 1.21.8) — these two were seen on 26.3 and have not been checked again on 26.4.1 ·
  `END_PORTAL`, `END_GATEWAY` and `TEXTURED_PORTAL` come out black under Iris shader packs ·
  SillyPlugin and FiguraSVC have no 26.4.1 builds yet.
- **Building** — JDK 25 · `./gradlew :fabric:build` → `fabric/build/libs/figura-0.1.6.49+26.4.1-fabric-mc.jar`.

## Building

JDK 21 is required (newer JDKs do not work with this Gradle version).

```
./gradlew :fabric:build
```

Output: `fabric/build/libs/figura-0.1.6.18+1.21.8-fabric-mc.jar`

Build setup changes: `settings.gradle` (Fabric and `server-common` only) · `gradle.properties` (version 0.1.6.18) · `build.gradle` ·
`common/build.gradle` · `fabric/build.gradle` · `fabric.mod.json`

## Related projects

- [MCplugin_FiguraFSB_quadaFork](https://github.com/kwangsoo-assemble/MCplugin_FiguraFSB_quadaFork) —
  the companion server plugin (Paper / Purpur 1.21.8). It holds the original of `server-common/`.
- [MCplugin_FiguraController](https://github.com/kwangsoo-assemble/MCplugin_FiguraController) —
  the server-owned state & signal plugin (see 15 · Paper / Purpur 1.21.8 · MIT).
- [MCmod_SillyPlugin_quadaFork](https://github.com/kwangsoo-assemble/MCmod_SillyPlugin_quadaFork) —
  the SillyPlugin add-on built against this fork.

## License

**PolyForm Noncommercial 1.0.0**, the same as upstream (`LICENSE.md`) — noncommercial use only.
The upstream credits are in `CREDITS`, and the upstream README is kept as `README.upstream.md`.

---

# 한국어

# 안내

저는 이 레포지토리에서 피구라 모드를 제 의도대로 동작하도록 하는 여러 수정을 적용하였습니다.
(방송용 영상 콘텐츠를 제작하기 위한 서버와의 연동 및 제어, 리플레이 호환성 등)

그렇기에 이 피구라 모드는 기존 피구라 커뮤니티의 규칙을 위배하는 기능들이 추가되어 있습니다.
ex)
- 리플레이 환경에서 아바타를 고정하기 위해 추가한 netlock 명령어가 추가되어 있습니다.
- 타 플레이어에게 본인이 원하는 로컬 아바타를 착용시킬 수 있는 기능이 추가되어 있습니다.

그렇기에 이 모드를 함부로 사용하고 배포하여 공유하지 않는 것이 좋습니다.
코드를 잘 분석하고 이해할 줄 아시는 분들만 사용하거나 참고하길 바랍니다.

---

# MCmod_Figura_quadaFork

> [Figura](https://github.com/FiguraMC/Figura) 를 **AI 도구로 수정한 포크**다 — Minecraft **1.21.8 (Fabric)** 용.
> Figura 0.1.6 기능을 1.21.8 로 옮기고, 접속한 서버가 아바타를 중계하는 **FSB(Figura Server Backend) 클라이언트**와
> 리플레이 호환 · 클라이언트 셀렉터 · 파츠별 발광 · **서버가 주인인 상태**(`server_data`) · 서버 없이 싱글에서 그 상태 · 신호 · 핑을 확인하는
> **싱글 로컬 모드** 같은 기능을 더했다.

> ⚠ **비공식 포크다.** FiguraMC 와 관련이 없다. 수정의 대부분은 AI 코딩 도구(Claude Code)로 작성했고
> 유지보수자가 실제 사용으로 확인했다. 공식 Figura 에 문제를 알리기 전에 이 포크 때문인지 먼저 확인해 달라.

## 한눈에

| 항목 | 값 |
|---|---|
| 게임 버전 | Minecraft 1.21.8 |
| 로더 | Fabric 전용 (Forge · NeoForge 모듈은 빌드에서 빠져 있다) |
| Java | 21 |
| 모드 버전 | `0.1.6.18` — 업스트림 0.1.6 뒤 넷째 자리가 이 포크의 판 번호 (아래 11) |
| 바탕 | Figura 0.1.5 의 1.21.8 이식본 + Figura 0.1.6 (MC 1.21.4) 기능 이식 |
| 짝 서버 플러그인 | [MCplugin_FiguraFSB_quadaFork](https://github.com/kwangsoo-assemble/MCplugin_FiguraFSB_quadaFork) — **공식 FSB 와 통신 호환되지 않는다** |
| 짝 상태 · 신호 플러그인 | [MCplugin_FiguraController](https://github.com/kwangsoo-assemble/MCplugin_FiguraController) — 서버가 주인인 상태 · 신호 (아래 15) |
| Minecraft 26.4.1 | `main` 이 26.4.1 판이다 (아래 «26.4.1 판 (main)») · 1.21.8 판은 가지 [`1.21.8`](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/tree/1.21.8) |

## 원본 대비 변경 사항

비교 기준은 원본 `1.21.8` 브랜치의 [`19195ab`](https://github.com/FiguraMC/Figura/commit/19195ab98ae71f76957fdaf95156781daad728ca) 다.
각 항목의 **코드** 경로는 `common/src/main/java/org/figuramc/figura/` 기준이고, `fabric/` · `server-common/` 으로
시작하는 것만 저장소 루트 기준이다. **(새)** 는 원본에 없던 파일이다.

### 1. Figura 0.1.6 기능 이식

원본 `0.1.6-dev/1.21.4` 브랜치(MC 1.21.4)에 들어간 기능을 1.21.8 로 옮겼다.

- 설정 · 언어 항목 갱신
- Lua 편의 기능 — 벡터 `__div` 메타메서드 정적화, 연산자 오류 메시지 개선
- `PermissivePath` — 아바타 안의 스크립트 · 리소스 경로를 운영체제와 무관하게 해석하는 경로 구현
- 뱃지 시스템
- **Blockbench 파서 재작성** (`BlockbenchParser2`) — V4 · V5 포맷 지원, 키프레임 지연 컴파일
- 함께 들어온 원본 쪽 작은 수정 — 2×2 행렬 역행렬 부호, Lua `load()` 의 환경 인자, 크기 표시 KiB,
  잘못된 링크의 오류 메시지, Blockbench 내보내기 형식 4.10, 플레이어가 들어오면 그 아바타를 비우고 새로 받기
- 1.21.8 API 대응 — NBT 게터가 `Optional` 을 돌려주는 변화(`getXxxOr`), `ResourceLocation.fromNamespaceAndPath`,
  `Minecraft.disconnect(Screen, boolean)` 공통 진입점

코드: `parsers/BlockbenchParser2.java` 와 `parsers/` 의 새 파일 5개 (옛 `BlockbenchModel` · `BlockbenchModelParser` 는 삭제) ·
`animation/Keyframe.java` · `utils/PermissivePath.java` (새) · `commands/BadgeCommand.java` (새) · `lua/LuaTypeManager.java` ·
`math/` · `mixin/PlayerSocialManagerMixin.java` (새)

### 2. FSB (Figura Server Backend) 클라이언트

공식 클라우드 대신 **접속한 서버가 아바타 업로드 · 다운로드 · 핑을 중계**한다. 공식 Figura 저장소 1.20.6 브랜치에 있던 구현
(FSB 도입 직전 커밋 `35d1b591` 과의 차이)을 1.21.8 로 옮겼다.

- 업로드 대상 선택 — `Destination` (`BACKEND` · `FSB` · `BOTH` · `FSB_OR_BACKEND`)
- 옷장(Wardrobe) 의 업로드 · 삭제 메뉴 — **기본 클라우드 / FSB 두 갈래**(0.1.6.4). FSB 가 연결된 서버에서는 기본 클라우드가,
  그 밖(싱글 · 리플레이 · FSB 없는 서버)에서는 FSB 가 회색이다 — 회색 항목에 마우스를 올리면 이유가 보인다.
  «둘 다» 는 뺐다(템플릿 기반 아바타는 기본 클라우드 용량에 금방 걸린다 · `Destination.BOTH` 는 SillyPlugin 명령용으로 남는다)
- 상태 표시줄에 FSB 연결 상태, 서버 편집 화면에 FSB 사용 체크박스
- Lua — `server_packets` 전역(아바타 스크립트와 서버 플러그인이 패킷을 주고받는다),
  `client:fsbConnected()` · `client:pingRateLimit()` · `client:pingSizeLimit()`
- `server-common/` 모듈 — FSB 공용 프로토콜. 짝 서버 플러그인과 **같은 소스**다

코드: `backend2/FSB.java` · `server/` · `lua/api/ServerPacketsAPI.java` (모두 새) · `backend2/NetworkStuff.java` ·
`gui/screens/WardrobeScreen.java` · `gui/widgets/StatusWidget.java` · `mixin/gui/EditServerScreenMixin.java` (새) ·
`mixin/ServerDataMixin.java` (새) · `lua/api/ClientAPI.java` · `fabric/…/backend2/` (새) · `server-common/` (새)

### 3. 다른 플레이어 아바타의 서버 패킷 (프로토콜 변경)

`CustomFSBPacket` 에 `avatarOwner` UUID 를 더했다. 원본은 호스트(자기 아바타)만 `server_packets` 를 쓸 수 있었는데,
이제 **다른 플레이어의 아바타 스크립트도** 서버와 패킷을 주고받는다.

- ⚠ 이 변경 때문에 공식 FSB 서버 · 클라이언트와 **통신 호환이 깨진다.** 짝 서버 플러그인과 함께 써야 한다.
- 허용 여부는 서버가 정한다 — 서버 설정 `allowNonHostPackets` (기본 꺼짐).

코드: `server-common/…/packets/CustomFSBPacket.java` · `lua/api/ServerPacketsAPI.java` ·
`server/packets/handlers/s2c/S2CCustomFSBPacketHandler.java`

### 4. Flashback 리플레이 호환

[Flashback](https://modrinth.com/mod/flashback) 리플레이를 볼 때도 녹화된 FSB 서버 패킷이 아바타에 전달된다.

- 리플렉션으로 붙는 선택 의존이다. Flashback 이 없어도 그대로 동작한다.
- 서버 패킷 처리 조건을 `connected() || isInReplay()` 로 넓혔다.

코드: `compat/FlashbackCompat.java` (새) · `backend2/FSB.java` · `server/packets/handlers/s2c/ConnectedPacketHandler.java`

### 5. FSB 아바타 배포 결함 수정

- 아바타 해시가 어디서 왔는지를 `AvatarSource` enum 으로 명시해 넘긴다. 예전에는 FSB 해시로 공식 클라우드를 조회하고
  그 응답을 FSB 해시 이름으로 캐시해 **옛 아바타가 되살아나는** 일이 있었다.
- 캐시를 출처별로 나눴다 (공식 캐시 파일 이름은 그대로라 기존 캐시가 유지된다).
- `FSB.acceptDataChunk` 에서 빠져 있던 `return` 두 곳을 고쳤다.
- 서버가 아바타 스트림마다 먼저 보내는 `s2c/stream/init` 패킷의 수신기를 넣었다. 원본은 이 패킷을 받는 곳이 없어서
  아바타를 받을 때마다 로그에 `Unknown custom packet payload` 경고가 찍혔다(아바타 전달에는 영향이 없었다 — 새 수신기도 받기만 한다).

코드: `avatar/AvatarSource.java` (새) · `avatar/UserData.java` · `avatar/local/CacheAvatarLoader.java` ·
`backend2/NetworkStuff.java` · `backend2/FSB.java` · `server/packets/handlers/s2c/S2CInitializeAvatarStreamPacketHandler.java` (새) ·
`server/packets/handlers/s2c/Handlers.java`

### 6. 파츠별 바닐라 발광 (아웃라인)

- 모델 파츠 Lua 메서드 `setGlow(bool)` · `setGlowColor(r, g, b)` 와 게터 `getGlow()` · `getGlowColor()` —
  `nil` 이면 부모를 따르고, 값을 주면 덮어쓴다(곱해서 누적하지 않는다).
- `setGlow(false)` 는 엔티티 발광(발광 포션 · 팀 발광)의 윤곽선에서도 그 파츠를 뺀다(0.1.6.12 — 아래 23).
- 발광을 켠 파츠에 붙은 바닐라 갑옷 · 아이템도 같이 빛난다.
- 손에 든 아이템을 아바타의 아이템 피벗 자리에 그린다 — 3인칭 몸 파츠뿐 아니라 1인칭의 월드 부모 파츠 · `FirstPerson` 파츠(18) ·
  HUD 파츠 안 피벗에서도 (0.1.6.8). 1인칭 피벗에 그리면 바닐라 1인칭 손 아이템은 그리지 않는다.
  HUD 피벗은 인벤토리 칸처럼 그리고 바닐라 1인칭 손 아이템은 그대로 둔다. 1인칭 갑옷은 아직 안 된다.

![파츠별 발광 예시](docs/images/part_glow.webp)

*파츠마다 발광색을 따로 줄 수 있고(빨강 · 파랑), 손에 든 바닐라 아이템도 그 파츠의 색으로 빛난다.*

코드: `model/FiguraModelPart.java` · `model/PartCustomization.java` · `model/rendering/` · `utils/RenderUtils.java` ·
`avatar/Avatar.java` · `mixin/render/` (월드 렌더 · 레이어 · 손 아이템 믹스인) · `fabric/…/mixin/fabric/` (갑옷 · 월드 렌더 믹스인)

### 7. 1인칭 렌더 수정

- 1인칭에서 아이템 디스플레이 · 아이템 액자 · 떨어진 아이템 속 스컬 파츠의 `partToWorldMatrix()` 가 멈추던 문제를 고쳤다.
- 1인칭에서 숨긴 파츠는 행렬 계산을 건너뛴다 — 3인칭과 같은 동작이다.

코드: `avatar/Avatar.java` · `fabric/…/mixin/fabric/LevelRendererMixinFabric.java` · `model/rendering/ImmediateAvatarRenderer.java` ·
`model/rendering/texture/RenderTypes.java`

### 8. 새 명령 — `nonhost_load` · `nonhost_unload` · `netlock`

다른 플레이어에게 로컬 아바타를 입혀 두는 기능이다. 리플레이 촬영처럼 **남의 아바타를 내 쪽에서 고정**해야 할 때 쓴다.

- `/figura nonhost_load <대상> <경로>` — 대상에게 로컬 아바타를 입히고 **고정(pin)** 한다.
  클라우드 · FSB · 웹소켓 이벤트가 나중에 덮어쓰지 못한다.
- `/figura nonhost_unload <대상|all>` — 고정을 푼다.
- `/figura netlock on|off|status` — 네트워크로 오는 아바타 로딩을 통째로 멈춘다.
- 고정과 잠금은 월드(또는 리플레이)를 나갈 때 풀린다.
- `<대상>` 에 **클라이언트 셀렉터**를 쓸 수 있다 — `@s @p @r @a @e @n` 과
  `[type, name, team, gamemode, distance, x, y, z, dx, dy, dz, x_rotation, y_rotation, limit, sort]`.
  바닐라 셀렉터는 서버 전용이라 싱글플레이 · 리플레이에서 못 쓰므로, 클라이언트가 아는 정보(월드 엔티티 · 탭 목록 ·
  동기화된 팀)로 푼다. 클라이언트가 알 수 없는 조건(`tag` · `scores` · `nbt` 등)은 빈 결과 대신 **오류**를 낸다.
- 공개 API — `AvatarManager.loadLocalAvatarFor` · `unpinAvatar` · `isPinned` · `getPinnedAvatars` ·
  `setNetworkLocked` · `isNetworkLocked` · `acceptsNetworkAvatar` 등.
- 로컬 아바타 핫리로드 감시는 이제 호스트 아바타만 한다.

코드: `commands/NonhostLoadCommand.java` · `commands/NetlockCommand.java` · `commands/TargetArgumentType.java` ·
`utils/selector/` (모두 새) · `avatar/AvatarManager.java` · 고정을 지키는 네트워크 진입점(`avatar/UserData.java` · `backend2/`) ·
`mixin/MinecraftMixin.java` · `avatar/local/LocalAvatarLoader.java`

### 9. 새 명령 — `/figura reload all`

권한 화면의 «모두 다시 불러오기» 버튼과 같은 동작이다. 서버나 스크립트가 클라이언트에 리로드를 시킬 수 있도록 명령으로도 냈다.

코드: `commands/ReloadCommand.java`

### 10. UI

- FSB 연결 상태를 공식 클라우드 연결과 같은 모양 · 색(초록 `+`)으로 보여 준다.

코드: `gui/widgets/StatusWidget.java`

### 11. 버전 표기

공식 0.1.6 과 헷갈리지 않도록 업스트림 버전 뒤에 **넷째 자리**를 붙인다 — `0.1.6.18`
(jar 는 `figura-0.1.6.18+1.21.8-fabric-mc.jar`). 넷째 자리가 이 포크의 판 번호다. 셋째 판까지는 SemVer 프리릴리스 꼬리(`0.1.6-but-ai-edited.3`)였다.

- 옷장 · F3 · `client:getFiguraVersion()` 에는 넷째 자리까지 보인다.
- 업스트림 · 백엔드 · 아바타 버전과 **비교**할 때는 넷째 자리를 뗀 0.1.6 으로 비교한다 — 그대로 두면 `0.1.6.8` 가 `0.1.6` 보다 높아
  공식 0.1.6 아바타를 옛 버전으로 본다.
- `Version` 은 넷째 자리가 **있을 때만** 읽고 · 비교하고 · 문자열로 되돌린다 — 업스트림 꼴(`0.1.5`)은 그대로다. 옛 포크 · 공식 Figura 는
  `0.1.6.8` 를 «잘못된 버전» 으로 읽어 비교를 건너뛴다(아바타는 그대로 보인다).
- Fabric Loader 는 넷째 자리를 받는다 — 다른 모드의 `figura >=0.1.6` 조건도 채운다.
- jar 안 판(모드 목록에 보이는 것)은 `0.1.6.50+26.4.1` 꼴이다 — 업스트림처럼 git 해시(`-741b6afa`)를 붙이지 않는다(26.4.1 판 `0.1.6.50` 부터). 판은 바뀔 때마다 넷째 자리를 올리므로 해시가 필요 없다.

코드: 루트 `gradle.properties` · `utils/Version.java` · `FiguraMod.java` (`COMPARE_VERSION`) · `avatar/Avatar.java` · `backend2/NetworkStuff.java` ·
`gui/screens/WardrobeScreen.java`

### 12. 몹(CEM) 아바타 — 누수 수정 · 새 명령 `/figura cem build` · `status` · 바닐라 통째 숨기기 · 이름표 숨기기

Figura 는 리소스팩의 `assets/figura/cem/<ns>/<type>.nbt` 를 **그 종류의 몹 전부**에 아바타로 입힌다(CEM).

- **누수 수정** — 죽거나 사라진 몹의 아바타가 해제되지 않고 틱 · 렌더 이벤트를 계속 돌았다. 1.21.8 클라이언트는 지운 엔티티를
  `null` 로 돌려주는데 정리 조건이 `isRemoved()` 뿐이었다. 이제 `null` 도 사라진 것으로 보고 `clean()` 까지 부른다
  (추적 범위 밖으로 나간 몹도 내렸다가, 돌아오면 새로 만든다).
- **`/figura cem build <폴더>`** — 로컬 아바타 폴더를 CEM 아바타로 컴파일한다. 몹 종류마다 다른 아바타를 여러 벌 한 번에 만들 때 쓴다.
  - `<폴더>` 는 `/figura load` 처럼 로컬 아바타 폴더 기준이다. 거기에 `cem.json` 이 있으면 그 폴더 하나를,
    없으면 바로 아래 하위 폴더 중 `cem.json` 이 있는 것을 전부 빌드한다.
  - `cem.json` 은 `{"entity": "minecraft:husk"}` — 몹 종류 하나 또는 목록이다. 두 폴더가 같은 종류 · 같은 이름 조건을 가리키면 빌드하지 않는다.
  - **이름 조건**(0.1.6.15) — `cem.json` 에 `"name": "kraken"` 을 주면 **그 커스텀 이름을 단 몹에만** 입힌다. 이름이 없거나 다른 같은 종류 몹은
    아바타 없이 바닐라대로 그려진다. 다른 사람이 같은 종류(인터랙션 · 디스플레이 등)를 다른 용도로 쓸 때 섞이지 않게 한다.
    이름은 컴파일된 NBT 맨 위 `cemName` 에 담기고, 커스텀 이름(`getCustomName`)과 글자 그대로 비교한다(종류 이름 · 번역 이름은 안 본다).
    이름을 나중에 달면 다음 렌더에 붙는다. ⚠ 한 번 붙은 아바타는 이름을 지우거나 바꿔도 남는다(몹이 사라지거나 추적 범위 밖으로 나갈 때 내린다).
  - **이름마다 아바타**(0.1.6.16) — 같은 몹 종류라도 이름 조건이 다르면 아바타를 따로 둔다(예: 이름 `kraken` 과 `octo_corpse` 인 아이템 디스플레이 둘).
    커스텀 이름과 같은 이름 조건의 아바타를 입히고, 없으면 이름 조건 없는 아바타(종류마다 하나)를 입힌다.
    이름 조건이 있는 아바타는 `<type>.<이름 조각>.nbt` 로 쓴다 — 리소스 경로 글자(`a-z 0-9 _ -`)뿐이면 이름 그대로, 아니면 바꾸고 해시를 붙인다.
    같은 종류 · 같은 이름이면 `<type>.<이름 조각>.nbt` 가 `<type>.nbt` 를 이긴다(0.1.6.15 로 빌드한 옛 파일을 옛 jar 용으로 남겨 둘 수 있다).
    ⚠ 옛 jar(0.1.6.15 이하)는 `<type>.<이름 조각>.nbt` 를 어느 종류와도 못 맞춰 그 아바타를 안 입힌다.
  - 결과는 `figura/cem_out/<ns>/<type>.nbt`(이름 조건이 있으면 `<type>.<이름 조각>.nbt`) 에 쓴다 — 리소스팩의 `assets/figura/cem/` 아래로 그대로 옮기면 된다(리소스팩에 직접 쓰지는 않는다).
  - 쓴 파일을 다시 읽어 **바로 적용**한다 — 그 종류의 몹 아바타가 다음 렌더에 새로 만들어진다. 리소스 리로드(F3+T)를 하면 리소스팩 판으로 돌아간다.
- **`/figura cem status`** — 종류별로 지금 돌고 있는 몹 아바타 수. 몹 아바타는 처음 화면에 그려질 때 로드되고 F3 에는 나오지 않아서, 몇 마리에 실제로 붙었는지는 이것으로 본다.
- **바닐라 통째 숨기기** — 몹 아바타가 `vanilla_model.ALL:setVisible(false)` 를 하면 바닐라 몸과 **모든 레이어**(갑옷 · 손에 든 것 · 겉옷 ·
  머리 위 블록 · 직업 옷)를 그리지 않는다. 원본은 사람형 모델의 파츠만 숨겨서, 주민처럼 사람형이 아닌 몹은 몸이 그대로 남고
  드라운드 · 스트레이 · 보그드의 겉옷(자기 모델을 따로 가진 레이어)도 남았다. 그림자 · 이름표 · 아바타 파츠(맞았을 때 붉은빛 포함)는 그대로다.
  플레이어 아바타는 바뀌지 않는다.
- **몹 이름표 숨기기** — 몹 아바타의 `nameplate.ENTITY:setVisible(false)` 가 이제 먹는다(원본은 플레이어만 봤다). 커스텀 이름으로 변형을 고르는 몹이
  그 이름을 드러내지 않게 할 때 쓴다.

코드: `avatar/AvatarManager.java` (CEM 정리 · 종류별 `clearCEMAvatars`) · `commands/CemCommand.java` (새) ·
`avatar/local/LocalAvatarLoader.java` (`loadAvatar` 안의 컴파일을 `compileAvatarFolder` 로 떼어 냄 · 백그라운드 큐 `async` 를 public 으로 — 동작은 그대로) ·
`mixin/render/renderers/LivingEntityRendererMixin.java` (바닐라 몸 · 레이어) · `mixin/render/renderers/EntityRendererMixin.java` (이름표)

### 13. 글 태스크 · 이름표 바깥선

- 글 태스크(`TextTask`)와 이름표의 `setOutline(true)` 바깥선이 **보이지 않던** 문제를 고쳤다. 1.21.8 의 `Font` 는 받은 색의 알파를
  그대로 쓰는데(예전 판은 알파 0 을 불투명으로 바꿔 주었다), 바깥선 색이 `setOutlineColor` 의 RGB(알파 0) 그대로 넘어가 셰이더가 버렸다.
- 바깥선을 켠 글 태스크에서 `setOpacity` 가 **무시되던** 문제도 고쳤다 — 본문 색이 불투명 흰색으로 고정돼 있었다.
- 반투명 글의 바깥선은 **글보다 빨리 옅어진다** — 바깥선 알파 = 글 알파 ^ 8. 바깥선은 같은 글 8벌을 글 **밑에** 한 칸씩 밀어 그리는
  방식이라, 그대로 두면 반투명 글의 글자 속이 바깥선 색으로 탁해진다. 그래서 글이 거의 불투명할 때만 바깥선이 보인다
  (바닐라 셰이더 기준으로 투명도 0.75 이하면 바깥선이 없다).
- 시스루(`setSeeThrough(true)`) 글은 본문을 한 번만 그린다 — 두 번 겹쳐 더 진해지지 않게.

코드: `model/rendertasks/TextTask.java` · `mixin/render/renderers/EntityRendererMixin.java`

### 14. `entity:getVariable` · `world.avatarVars()` — 복사 대신 읽기 전용 뷰

다른 아바타가 `avatar:store(key, value)` 로 내놓은 값(«아바타 변수»)을 읽는 두 API 다.

- 부를 때마다 상대 아바타의 store 전체를 **재귀로 깊은 복사**하던 것을, 복사하지 않고 감싸는 **읽기 전용 뷰**로 바꿨다.
  - `entity:getVariable(key)` 는 그 칸 하나만 감싼다(키를 안 주면 store 전체) · `world.avatarVars()` 는 아바타마다 뷰 하나
  - 안쪽 표는 읽을 때 그 자리에서 감싼다(게으르게) — 값 10만 개짜리 store 에서 키 하나: 읽는 원본 칸 118,007 → 2 · 할당 3.1 MB → 1.3 KB ·
    1.2 ms → 73 ns (오프라인 실측)
- 쓰기(`t.x = 1` · `rawset` · `table.insert` · `setmetatable` …)는 `table is read-only` 오류다.
- ⚠ 스냅샷이 아니라 **살아 있는 뷰**다 — 들고 있으면 그 아바타가 나중에 바꾼 값이 보인다. 그 아바타가 다시 불러지면 다시 불러야 한다.
  `pairs` 로 도는 도중 주인이 키를 지우면 `next` 가 오류를 낼 수 있다.
- 덤 — 옛 복사는 순환하는 표(`a.b.a == a`)에서 스택이 넘쳤다. 뷰는 문제없다.
- 공개 API 시그니처는 그대로라 애드온은 다시 빌드하지 않아도 된다.

코드: `lua/ReadOnlyLuaView.java` (새) · `lua/api/entity/EntityAPI.java` · `lua/api/world/WorldAPI.java`

### 15. `server_data` — 서버가 주인인 상태 · 신호 (짝: FiguraController)

짝 서버 플러그인 [MCplugin_FiguraController](https://github.com/kwangsoo-assemble/MCplugin_FiguraController)(Paper · Purpur 1.21.8 · MIT)가 플레이어 · 몹 · 전역에 매단 상태를
**코어가 받아 아바타 밖의 클라이언트 공용 저장소에 두고**, 모든 아바타(플레이어 아바타 · 몹 CEM 아바타)가 Lua 전역 `server_data` 로 읽는다.

- 실어 나르는 길: FSB 서버 패킷 하나 — 이름 `figuracontroller:v1`(`id` = 이름의 `hashCode()`) · 몸 = 이진 op 줄(이름 사전 · 대상 · SET · UNSET · FULL · DROP · SIGNAL · RESET).
  코어가 **아바타보다 먼저** 가로챈다 — 아바타가 아직 안 실렸어도 안 잃고, 아바타를 다시 불러도 · 몹 아바타가 다시 생겨도 값이 그대로다.
- 누가 무엇을 받는지는 서버가 정한다 — 플레이어 · 몹 상태는 그 대상을 보고 있는(트래킹) 클라이언트에만 가고 멀어지면 버린다 · 전역 상태는 모두에게.
- Lua `server_data` (읽기만 — 쓰는 것은 서버뿐 · 메서드는 콜론 `:` 으로 부른다):
  - `server_data:get(name)` · `server_data:get(entity|uuid, name)` — 자기 값, 없으면 **전역 값** · `getGlobal(name)` · `getAll([entity|uuid])`
  - 돌려주는 표는 **읽기 전용**이다(고치면 오류) · `getAll` 은 부를 때마다 새 표
  - `watch(entity|uuid)` · `unwatch(…)` — 다른 대상의 변화도 이벤트로 받는다(걸자마자 지금 값을 `initial` 로 한 번)
  - `send(name, data)` — 서버로 신호. 호스트 플레이어 아바타만(몹 · 다른 플레이어 아바타에서는 오류) · FSB 가 안 붙었으면 `false`
- 이벤트 — `server_data.STATE_CHANGED:register(fn[, 이름])` 또는 `function server_data.STATE_CHANGED(...)`(대입도 등록이다 · 대소문자 무시 — `events` 와 같다):
  - `STATE_CHANGED(name, new, old, subject, initial)` — **다음 틱에, 옛 값 ≠ 새 값일 때만** · 아바타가 실릴 때 지금 값을 `initial = true` 로 한 번 ·
    `subject` 는 UUID(전역이면 `nil`)
  - `SIGNAL(name, data, subject)` — 일회성. 전역 신호는 그 클라이언트의 모든 아바타에 온다
  - 전역 값이 바뀌면 그 이름의 자기 값이 없는(전역 값을 보던) 아바타에만 온다
- 접속하면 코어가 HELLO(규약판)를 보내고, 서버는 전부를 한 번 보낸 뒤 바뀐 것만 보낸다 — 주기적인 전체 재전송이 없다.
- **Flashback** — 녹화 스냅샷마다 저장소 전체를 넣는다 → 되감기 · 앞질러 가기도 그 시점 상태가 된다.
- 플러그인이 없는 서버에서는 아무 일도 하지 않는다.

코드: `serverdata/` (새) · `lua/api/ServerDataAPI.java` (새) · `mixin/compat/FlashbackRecorderMixin.java` (새) ·
`server/packets/handlers/s2c/S2CCustomFSBPacketHandler.java` (가로채기) · 코덱 `kr/asmbl/figuracontroller/protocol/` (새 — 원본은 플러그인 저장소 · 같은 파일을 복사한다)

### 16. 싱글 로컬 모드 — 서버 없이 상태 · 신호 · 핑

싱글에는 FiguraController · FSB 서버가 없어 `server_data` 가 비어 있고, `sync_pings` 를 켜 두면 핑도 업로드하고 클라우드를 한 바퀴 돌기 전에는 돌지 않는다.
서버에 접속하지 않고 싱글에서 아바타를 빠르게 확인하려고, **내 PC 에 내장 서버가 떠 있을 때만** 코어가 그 몫을 흉내 낸다.

- 켜지는 때 — 내장 서버의 호스트(싱글 · LAN 을 연 호스트)이고 · Flashback 재생이 아니고 · FSB 에 안 붙었을 때.
  **멀티 접속 · 리플레이 · LAN 손님에서는 꺼져 있고, 그때는 원래 코드 그대로 돈다.**
- `/fc` — 서버 FiguraController 의 `/fc` 와 같은 꼴: `state get|set|unset|clear` · `signal` · `status` · `local quiet [on|off]`
  - 대상은 나(`@s` · 내 이름 · 내 UUID)와 `global` 만 — 몹은 없다
  - 값은 서버처럼 «엄격한 JSON 이면 그 값, 아니면 글 그대로» · 인자도 서버처럼 빈칸으로 쪼갠다 — 싱글에서 친 명령을 서버에서 그대로 칠 수 있다
  - `--expire <틱>` 은 흉내 낸다(일시정지 동안은 멈춘다) · `--private` · `--transient` · `--to` · `--dry-run` 은 받고 무시한다 · 프리셋은 없다
  - 클라이언트 명령이지만 **켜져 있을 때만** 쓸 수 있다 — 꺼져 있으면 «모르는 명령» 이 되어 Fabric 이 서버의 `/fc` 로 넘긴다(멀티에서 서버 명령 · 자동완성을 가리지 않는다)
  - 아바타가 `host:sendChatCommand("/fc …")` 로 친 것도 받는다(Figura «채팅 메시지» 설정이 켜져 있을 때)
  - 성공 응답(set · unset · clear · signal)은 채팅에 회색으로 찍는다 — `/fc local quiet on` 이면 성공 응답과 아바타 신호 찍기를 **같이** 끈다(조회 · 오류는 보인다 · 재시작하면 다시 켜짐). 서버 `/fc` 는 성공 응답이 기본으로 꺼져 있다(`commandFeedback`)
- 상태 · 신호는 서버와 **같은 규약 몸**을 만들어 저장소에 넣는다 → 이벤트 · `old` · `initial` 이 서버 때와 같은 경로로 온다. 월드를 나가면 비워진다(저장 없음)
- `server_data:send` — 받을 서버가 없으니 채팅에 `[싱글 fc] 신호 ← 이름 데이터` 로 찍고 `true` 를 돌려준다(`/fc local quiet on` 으로 끈다)
- 핑 — 업로드 · 클라우드 왕복 없이 **그 자리에서** 돈다(파일 저장 리로드 직후에도). 한도는 FSB 서버와 같은 셈법(20 틱 고정 창)으로, 값은 `PingLimiter` 의 상수
  (지금 64번 · 131,072 B — 유지보수자 서버의 FSB 설정. FSB 기본값 32 · 1,024 가 아니다)로 센다 — 넘으면 서버와 같은 오류 토스트를 띄우고 그 핑은 버린다. `client.pingRateLimit()` · `client.pingSizeLimit()` 도 이 값을 돌려준다
- 싱글 녹화(Flashback)에는 바뀜 · 신호 · 핑이 실리지 않는다 — 리플레이가 필요한 확인은 서버에서

코드: `serverdata/LocalServerData.java` · `serverdata/LocalBodies.java` · `serverdata/LocalValueParse.java`(FiguraController `core/ValueParse` 사본) ·
`serverdata/PingLimiter.java` · `serverdata/LocalArgs.java` · `commands/LocalFcCommand.java` (전부 새) · `serverdata/ServerDataStore.java` · `avatar/AvatarManager.java` ·
`lua/api/ping/PingFunction.java` · `backend2/NetworkStuff.java` · `fabric/src/main/java/org/figuramc/figura/commands/fabric/FiguraCommandsFabric.java` (`/fc` 등록)

### 17. 남 세팅용 옷장 · 데이터 고정 · 같은 폴더 한 번만 컴파일 (0.1.6.5)

- **디버그 막대기로 다른 플레이어를 우클릭**하면(26.4.1 판은 그 사람을 보고 팝업 키) «남 세팅용 옷장» 이 열린다 — 로컬 아바타 목록에서 골라 그 플레이어에게 입히고 고정한다
  (`/figura nonhost_load` 의 화면판). 리플레이(Flashback 의 Replay Viewer) · 싱글 · 멀티 · FSB 멀티 어디서나 된다.
  - 위쪽 탭 · 업로드 · 삭제 같은 내 아바타용 부품은 없다. 바뀐 아바타는 **내 화면에서만** 보인다.
  - «선택 해제» 는 고정을 푼다 — 리플레이면 녹화 당시 아바타([MCmod_FiguraFlashback](https://github.com/kwangsoo-assemble/MCmod_FiguraFlashback))로, 그 밖이면 그 플레이어의 아바타로 돌아간다.
  - 상호작용 패킷은 보내지 않는다. 블록 · 공중 · 플레이어 아닌 엔티티 우클릭은 바닐라 그대로다.
- **데이터로 고정** — `AvatarManager.pinAvatarData(UUID, CompoundTag)` · `getPinSource(UUID)`(`NONE` · `PATH` · `DATA`).
  경로 고정(손 · `nonhost_load` · 남 세팅용 옷장)이 늘 이긴다. 무엇이 지워도 같은 데이터로 되살린다.
- **아바타 로드 알림** — `AvatarManager.addAvatarLoadListener((UUID, CompoundTag) -> …)`. 네트워크 · 로컬 · 데이터 고정 어디서든
  로드를 마치면 클라 스레드 틱에서 부른다.
- **같은 폴더 한 번만 컴파일** — 폴더 지문(파일 경로 · 수정 시각 · 크기)이 같으면 컴파일 결과의 사본을 준다. 여럿에게 같은 아바타를 입히거나
  되감을 때 다시 컴파일하지 않는다. 파일을 저장하면 저절로 다시 컴파일한다.

코드: `gui/screens/NonhostWardrobeScreen.java` (새) · `gui/widgets/lists/AvatarList.java`(`Picker`) · `gui/widgets/avatar/AvatarWidget.java` ·
`mixin/MinecraftMixin.java`(`startUseItem`) · `avatar/AvatarManager.java` · `avatar/UserData.java` · `avatar/local/LocalAvatarLoader.java`

### 18. 새 부모 타입 `FirstPerson` — 바닐라 1인칭 손 패스 (0.1.6.6)

- 그룹 이름이 `FirstPerson` 으로 시작하거나(별칭 `FIRST_PERSON` · `FIRSTPERSON` — 대문자만) Lua 에서 `part:setParentType("FirstPerson")` 으로
  바꾸면, 그 파츠는 **바닐라 1인칭 손과 같은 패스**에서 그려진다.
- **좌표계는 카메라 공간**이다 — 단위 픽셀(1/16 블록) · +X 오른쪽 · +Y 위 · −Z 앞(Blockbench 의 북쪽이 시선 방향) · 원점은 눈.
- 바닐라 손처럼 **피격 · 걷기 흔들림**(설정 «화면 흔들림» 을 따른다)과 **시선 지연**을 받는다. 팔마다 붙는 바닐라 변환(들기 높이 · 휘두르기)은
  받지 않는다 — 모션은 아바타 애니메이션이 맡는다.
- 손 깊이로 그리므로 벽 · 바닥에 박히지 않는다. 셰이더팩(Iris)이 손으로 잡아 빛 · 그림자를 바닐라 손처럼 받는다.
- 보이는 때는 바닐라 손과 같다 — 내 화면의 1인칭 · GUI 보임 · 관전자 아님 · 잠자지 않음. 시야는 손 패스 그대로다(시야 설정 · 달리기와 무관).
- 새 Lua API 는 없다. 바닐라 팔 · 손 아이템은 기존 `renderer:setRenderLeftArm` · `setRenderRightArm` · `vanilla_model.LEFT_ITEM` · `RIGHT_ITEM` 으로 가린다.
  Lua `render` 이벤트(맥락 `FIRST_PERSON`)는 그리기 전에 돈다.
- 반투명은 한 렌더 타입 안에서 면을 정렬한다. 서로 파고든 반투명 부피 · 손에 든 반투명 아이템과 겹친 부피는 일부 면이 빠진다
  (바닐라 손과 같다 — 1.21.8 · OIT 끔). 26.4.1 판에서 Improved Transparency(OIT)를 켜면 손 패스도 OIT 로 그려 맞게 섞인다(셰이더팩이 없을 때).
  Iris 셰이더팩에서는 반투명 뒤 반투명이 더 빠진다.
- ⚠ **이 판보다 옛 코어(공식 Figura 포함)는 이 부모 이름을 몰라 그 파츠를 일반 몸 파츠로 그린다** — 다른 사람 화면에서 1인칭 파츠가 몸에 붙어 보인다.
  그 아바타를 보는 모든 클라이언트에 이 판이 깔린 뒤에 쓴다.

코드: `model/ParentType.java` · `model/rendering/PartFilterScheme.java` · `avatar/Avatar.java`(`firstPersonPartsRender`) ·
`mixin/render/renderers/ItemInHandRendererMixin.java`

### 19. HUD 파츠 층 — `part:setHudLevel(대상)` (0.1.6.9)

- HUD 부모 파츠에 `part:setHudLevel("CHAT")` 처럼 바닐라 GUI 묶음 이름을 주면, 그 파츠는 **그 묶음 바로 위 · 다음 묶음 밑**에 그려진다.
  `part:getHudLevel()` 은 그 파츠에 직접 준 값(없으면 `nil`). `nil` 이면 부모를 따르고, 맨 위 조상까지 없으면 `BOTTOM`(지금까지의 HUD 자리 — 모든 GUI 밑).
- 대상(아래에서 위로) — `BOTTOM` · `CAMERA_OVERLAY` · `CROSSHAIR` · `HOTBAR` · `STATUS_BARS`(갑옷 · 하트 · 배고픔 · 공기 · 탈것 체력) · `EXPERIENCE` ·
  `ITEM_NAME` · `EFFECTS` · `BOSS_BAR` · `SLEEP` · `DEBUG` · `SCOREBOARD` · `ACTIONBAR` · `TITLE` · `CHAT`(닫힌 채팅) · `PLAYER_LIST` · `SUBTITLES` ·
  `SCREEN_BACKGROUND`(화면 흐림 · 인벤토리 판) · `CHAT_FOCUSED`(열린 채팅 창의 채팅 글) · `SCREEN`(화면 내용) · `SCREEN_CARRIED`(마우스로 든 아이템) · `TOOLTIP`(모든 화면의 툴팁 — 채팅 글 툴팁 포함) · `TOP`(토스트까지 모두 위).
  목록 문서 `HudLevels` 에 같은 차례로 있다.
- 채팅은 둘이다 — 채팅 창을 열면 바닐라는 HUD 채팅을 건너뛰고 채팅 창(화면) 안에서 그린다.
  닫힌 채팅 위는 `CHAT`, 열린 채팅 위(입력칸 · 명령 제안 밑)는 `CHAT_FOCUSED` 다.
  `CHAT_FOCUSED` 는 채팅 창이 아닌 화면에선 배경 바로 위, 화면이 없으면 HUD 맨 위에 그려진다. 둘을 오가려면 Lua 에서 `host:isChatOpen()` 으로 바꾼다.
- 묶음 안에서 하트 · 갑옷 · 공기 방울 개수에 따라 GUI 칸이 몇 단 쌓이든, 채팅 글이든 파츠가 **그 위**다 — 바닐라 1.21.6+ GUI 는 숫자 z 대신
  «겹치는 것의 맨 위 칸 + 1» 로 자리를 정하므로, 묶음을 넣는 호출이 끝난 직후에 화면 크기 그림 하나로 넣는다.
- 층마다 화면 크기 텍스처를 따로 그린다(그 프레임에 쓰인 층만). 파츠의 보이는 z 는 −10000 ~ +10000(GUI 픽셀)이다.
- F1 · 관전 · 화면 없음처럼 바닐라가 그 묶음을 건너뛰어도 파츠는 다음 자리에서 그려진다(사라지지 않는다).
- ⚠ 부모 파츠의 Lua 렌더 함수(`preRender` · `midRender` · `postRender`)는 그 아래에서 쓰이는 층마다 한 번씩 돈다.
- ⚠ 다른 모드가 바닐라 HUD 사이에 끼운 요소와의 위아래는 그 모드가 끼운 곳에 따른다.

코드: `model/HudLevel.java` (새) · `model/FiguraModelPart.java`(`setHudLevel` · `getHudLevel`) · `model/rendering/AvatarRenderer.java`(`prepareHudLevels`) ·
`model/rendering/ImmediateAvatarRenderer.java`(층 거르기) · `gui/FiguraHudLayers.java` · `gui/FiguraHudRenderer.java` · `gui/FiguraHudRenderState.java` (새) ·
`mixin/gui/GuiHudLevelMixin.java` · `ScreenHudLevelMixin.java` · `ContainerScreenHudLevelMixin.java` · `ChatScreenHudLevelMixin.java` (새) · `mixin/render/GameRendererMixin.java`

### 20. 글 태스크의 그린 폭 · 높이 — `TextTask:getTextWidth()` · `getTextHeight()` (0.1.6.9)

- 글 태스크가 **지금 그리는 글**의 폭 · 높이를 GUI 픽셀로 돌려준다(태스크 배율 전) — 줄바꿈 폭(`setWidth`)으로 접은 뒤의 값이고, 배지 · 이모지를 바꿔 넣은 뒤의 값이다.
- `getWidth()` 는 줄바꿈 폭 **설정값**이라 글에 맞춘 상자 너비를 못 잰다 — 상자 · 배경을 글에 맞출 때 이것을 쓴다.
- 높이 = 줄 수 × 9 + (줄 수 − 1) × 1. 글이 없으면 둘 다 0.
- `client.getTextDimensions(text, maxWidth, wrap)` 와 같은 계산이지만 다시 해석하지 않는다(그리기가 쓰는 캐시 그대로).

코드: `model/rendertasks/TextTask.java`(`getTextWidth` · `getTextHeight`)

### 21. Lua 실행 비용 줄임 — 가벼운 디버그 라이브러리 (0.1.6.10)

- LuaJ 디버그 라이브러리는 실려 있기만 해도 Lua 명령 하나마다 호출 기록(동기화 잠금 포함)을 적는다. 명령 수 한도 · 오류 줄 번호 · 스택 추적이 이 기록을 쓴다. 훅을 안 걸어도 이 값이 Lua 시간의 절반쯤이었다.
- 하위 클래스 `FiguraDebugLib` 이 지금 프레임을 호출 · 반환 때 잡아 두고, 명령마다는 그 프레임의 명령 위치(`pc`) 하나만 적는다. 모든 아바타의 Lua 실행이 약 36 ~ 39% 빨라진다(오프라인 실측 — 몹 아바타 한 프레임 0.385 → 0.246ms).
- 오류 파일:줄 · 스택 추적 · `error(msg, 2)` · 명령 수 한도 · 한도 뒤 `pcall` 로 빠져나가기 막기 · 주기 훅(SillyPlugin 실행 시간 한도) · 줄 · 호출 · 반환 훅 · 코루틴은 원본과 출력이 같다(대조 24가지 — 차 0).
- 되돌리기: JVM 인자 `-Dfigura.stockDebugLib=true` 면 원본 `DebugLib` 을 쓴다(다시 빌드하지 않아도 된다). 어느 쪽이 실렸는지 `latest.log` 에 한 줄 남는다(`Lua debug library: …`).
- 디버그 라이브러리를 아예 떼지는 않는다. 떼면 끝없는 루프가 끊기지 않는다.

코드: `common/src/main/java/org/luaj/vm2/lib/FiguraDebugLib.java`(새 — LuaJ 의 패키지 전용 필드를 쓰려고 LuaJ 와 같은 패키지에 둔다) · `lua/FiguraLuaRuntime.java`

### 22. 열린 화면 제목 — `host:getScreenTitle()` (0.1.6.11)

- 지금 열린 화면의 제목을 **꾸밈을 뺀 글**(`Component.getString()`)로 돌려준다. 상자면 그 상자의 이름(모루 · 명령으로 붙인 `CustomName`)이다. 호스트가 아니거나 화면이 없으면 `nil`.
- 상자 · 덫상자 · 통의 이름은 클라이언트 블록 엔티티 NBT 로 오지 않는다(갱신 태그가 비어 있다). 클라이언트에 이름이 오는 곳은 «화면 열기» 패킷의 제목뿐이라, `getScreen()`(클래스 이름) · `getScreenSlotCount()` 와 함께 «어느 상자를 열었나» 를 안다.

코드: `lua/api/HostAPI.java`(`getScreenTitle`)

### 23. 엔티티 발광에서 파츠 빼기 — `setGlow(false)` (0.1.6.12)

- 발광 포션 · 팀 발광을 받은 엔티티는 바닐라가 그 엔티티를 그리는 버퍼를 윤곽선 버퍼로 감싼다. 포크는 월드 부모(`WORLD`) 파츠도 그 엔티티를 그릴 때 같은 버퍼로 그려서, 월드에 놓인 오브젝트까지 윤곽선이 생겼다.
- 이제 `setGlow(false)` 인 파츠(부모에게 물려받은 `false` 포함)는 감싸기 전 안쪽 버퍼로 그린다 → 윤곽선에 안 들어간다.
- `true` · `nil` 은 그대로다. 월드 파츠도 기본은 엔티티 발광을 따르고, `setGlow(true)` 로 따로 켤 수 있다.
- 판정은 파츠마다 물려받은 값 하나다. `false` 아래에서 `setGlow(true)` 를 준 파츠와 그 아래는 다시 빛난다.
- 그리는 버퍼 · 렌더 타입 묶음은 같다(안쪽 버퍼가 바닐라의 진짜 버퍼다). 옛 판에서는 `false` 가 «안 더한다» 로만 남는다(오류는 없다).

코드: `mixin/render/OutlineBufferSourceAccessor.java` (새) · `model/rendering/ImmediateAvatarRenderer.java`(`VertexBuffer` 의 «윤곽선 없음» 칸)

### 24. 1인칭 손 패스의 파츠 화면 위치 — `ModelPart:getFirstPersonScreenPos()` (0.1.6.13)

- `FirstPerson` 부모 파츠는 바닐라 1인칭 손 패스에서 그려진다 — 피격 기울기 · 걸음 흔들림 · 시선 지연이 곱해진 포즈라 바닐라 손처럼 흔들린다. 이 패스는 월드 좌표가 아니라 `partToWorldMatrix()` 는 여기서 바뀌지 않는다.
- 이제 그 패스에서 그린 파츠 피벗의 화면 자리를 돌려준다 — 화면 가운데 기준 **GUI 픽셀**(+x 오른쪽 · +y 아래) · `renderer:setCrosshairOffset` 과 같은 단위다. 손 패스와 같은 투영(`getFov(…, false)`)으로 바꾼다.
- 마지막 1인칭 손 패스에서 그 파츠가 안 그려졌거나(3인칭 · 숨김 · 다른 부모) 그 패스가 0.1초 넘게 지났거나 카메라 뒤면 `nil`.
- 손 패스가 끝나는 자리에서 `post_render`(컨텍스트 `FIRST_PERSON`)가 불린다 — 거기서 읽으면 같은 프레임의 GUI(십자선 등)에 쓸 수 있다.
- 26.4.1 판 `0.1.6.36` 고침 — 26.4.1 에서는 그려진 파츠도 늘 `nil` 이었다(저장한 손 패스 행렬이 카메라 공간과 Y축 180° 어긋나 «카메라 뒤» 로 판정) · 고친 뒤 십자선을 피벗에 두면 피격 기울기 · 걸음 흔들림을 따라간다.

코드: `model/FiguraModelPart.java`(`savedFirstPersonMat` · `getFirstPersonScreenPos`) · `model/rendering/ImmediateAvatarRenderer.java`(FIRST_PERSON 패스 기록) · `avatar/Avatar.java`(`fpRenderStamp` · `fpProjection`)

### 25. 작은 강체 묶음(래그돌)을 자바로 — 전역 `physics` (0.1.6.14)

- 래그돌처럼 몸 몇 개를 관절로 이은 묶음을 자바에서 계산한다 — 아바타 Lua 로 짠 물리보다 훨씬 가볍고, 블록 충돌을 Lua 객체 없이 바로 읽는다.
- `physics:newWorld(표)` 가 월드 핸들을 돌려준다 — 몸(반치수 · 질량 · 자리 · 회전) · 관절(점 관절 + 원뿔 · 비틀림 범위) · 서로 안 부딪힐 쌍을 표로 준다. `physics.VERSION` 으로 기능 판을 가른다.
- 핸들: `step()`(한 틱) · `setVelocity` · `getVelocity`(블록/틱) · `getBodyPos` · `getBodyRot` · `getState` · `setState`(몸 0 자리 + 몸마다 사원수 — 다른 화면에 보내고 다시 세우는 꼴) · 근육(`captureMuscleTargets` · `setMuscle` — 쓰러질 때 잠깐 버티다 풀리게) · 잡기 스프링(`setGrab` · `clearGrab`) · 잠들기(`isAsleep` · `wake`) · `isHealthy`(계산이 틀어지면 직전 자세로 되돌리고 false) · 진입 자세 다듬기 — `newWorld` 바로 뒤에 (`clampToLimits` — 관절마다 범위 안으로 접기 · `ignoreStartOverlaps` — 처음부터 서로 파고든 몸 쌍은 떨어질 때까지 충돌을 끈다).
- 계산은 순차 임펄스 + 서브스텝 + 부드러운 제약(강성을 Hz · 감쇠비로) — 관성이 작은 팔다리에도 안정하다. 값이 유한하지 않거나 너무 빠르면 그 틱을 되돌린다(Lua 로 예외를 던지지 않는다).
- 아바타 명령 수로 «몸 × 서브스텝» 만큼 매긴다(`Avatar.punish` 와 같은 꼴).

코드: `lua/api/physics/`(`PhysicsAPI` · `PhysicsWorldAPI` · `LevelBoxSource`) · `lua/api/physics/solver/`(마인크래프트와 무관한 솔버 — 오프라인 시험은 하네스 `projects/template_promotions/tests/ragdoll_physics/`)

### 26. 셰이더 켬 엔드 포탈 · 숨은 손 아이템 피벗 (0.1.6.17)

- **셰이더 켬 엔드 포탈** — Iris 셰이더팩을 켜면 렌더 타입 `END_PORTAL` · `END_GATEWAY` 파츠가 검은 실루엣으로 나왔다(Iris 가 Figura 렌더 타입을 몰라 기본 파이프라인으로 그린다).
  이제 바닐라 엔드 포탈 파이프라인의 복사본(`figura_iris_portal`)으로 그리고, 그 파츠의 정점을 쓰는 동안만 블록 엔티티 ID 를 엔드 포탈 블록 ID 로 켠다 —
  셰이더팩이 진짜 엔드 포탈 블록과 같은 분기로 그린다(BSL 계열 `gbuffers_block` 의 `blockID == 252`). 셰이더 끔 · Iris 없음은 원래 모습 그대로다.
  - ⚠ `IrisApi.assignPipeline(…, BLOCK)` 은 정점 꼴이 달라 `MOVING_BLOCK` 으로 떨어진다 — `IrisPipelines.copyPipeline(END_PORTAL, …)` 으로 본 패스 · 그림자를 받는다(Iris 1.9.6 기준).
  - 셰이더팩이 기운 면에서 별 무늬를 튀게 그리면 팩 쪽에서 UV 기준으로 그린다(하네스 셰이더팩 포크 `DrawEndPortalSurface`) — 이 모드는 블록 ID 만 준다.
- **숨은 손 아이템 피벗** — `renderer:setHiddenItemPivotsHideVanilla(bool)`(기본 `false` = 원래 Figura). 켜면 숨은(자신이나 부모가 `setVisible(false)`) 손 아이템 피벗도
  «피벗이 그렸다» 로 쳐서 바닐라 손 아이템을 그리지 않는다. 끄면 원래대로 — 피벗이 하나도 안 그려지면 바닐라 손 아이템이 보인다.
  아바타를 숨긴 스태프 손에 아이템만 떠 보이는 것을 막을 때 쓴다.

코드: `compat/IrisCompat.java` · `compat/IrisPortal.java`(Iris 없는 클래스 경계) · `model/rendering/texture/RenderTypes.java` · `model/rendering/ImmediateAvatarRenderer.java` ·
`model/rendering/AvatarRenderer.java` · `avatar/Avatar.java`(`pivotPartRender`) · `lua/api/RendererAPI.java`

### 27. 몸이 내려가 있던 동안 바뀐 서버 상태 — 쥐었다가 돌아오면 한 번 (0.1.6.18)

- 보는 쪽 클라에서 아바타 주인의 엔티티가 내려가 있는 동안(먼 텔레포트 · 시야 밖) 온 `server_data` 상태 변화는 `STATE_CHANGED` 가 나지 않고 버려졌다 —
  엔티티가 돌아와도 `ENTITY_INIT` 은 다시 돌지 않아, 이벤트로 모습을 바꾸는 아바타가 그 화면에서만 옛 모습으로 남았다.
- 이제 그 변화를 아바타마다 쥐고 있다가 엔티티가 돌아온 뒤 «처음 값 → 지금 값» 으로 **한 번** 준다. 값이 결국 같으면 주지 않는다.
  - 전역 값만 바뀐 이름은 돌아온 틱에 · 자기(또는 `watch` 한 대상) 값이 건드려진 이름은 3틱 뒤에 준다 —
    다시 보기 시작할 때 서버가 «지움 → 다시 보냄» 차례로 주는 사이에 값이 잠깐 없는 것으로 보이지 않게.
  - 그래서 다시 볼 때마다 나던 `nil → 값` 이벤트도 없어졌다(바뀐 것이 없으면 이벤트가 없다).
  - `SIGNAL` 은 예전처럼 버린다 — 엔티티가 없던 동안의 순간 연출은 지나간 것이다.
    `ENTITY_INIT` 전(아바타가 처음 실리는 중)의 변화도 예전처럼 버리고, 처음 값은 `ENTITY_INIT` 때 준다.
- 저장소 값(`server_data:get` · `getAll`)은 원래부터 늘 최신이다 — 달라진 것은 이벤트뿐이다.

코드: `serverdata/HeldChanges.java`(새 파일) · `serverdata/ServerDataStore.java`(`flushEvents`)

새 믹스인 · 명령 · Lua API 의 등록과 문서 문자열은 `figura-common.mixins.json` · `commands/FiguraCommands.java` ·
`lua/FiguraAPIManager.java` · `lua/docs/` · `assets/figura/lang/en_us.json` 에 모여 있다.

## 26.4.1 판 (main)

2026-12-18 부터 `main` 이 Minecraft **26.4.1** 판이다. 1.21.8 판은 가지 [`1.21.8`](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/tree/1.21.8) 로 옮겼다.
이 README 는 두 가지(`main` · `1.21.8`)에 같은 글로 둔다. 이 절 밖의 설명은 1.21.8 판 기준이고, 여기에는 26.4.1 판에서 다른 것을 적는다.
26.3 은 지원하지 않는다 — 처음에 26.3 으로 옮겼고, 그 가지를 26.4.1 로 올린 뒤 26.3 가지는 지웠다(옛 `+26.3` 릴리스는 남아 있다).

| 항목 | 값 |
|---|---|
| 게임 버전 | Minecraft 26.4.1 (Fabric) |
| Java | 25 |
| 모드 버전 | `0.1.6.50+26.4.1` — 넷째 자리는 26.4.1 판의 판 번호다 (1.21.8 판과 따로 센다) |
| 바탕 | [NoFigura](https://github.com/Stranik2504/NoFigura) 의 `26.3` 가지 (Figura 의 26.x 이식 · `ce0017d2` 까지 · 그쪽 Vulkan 렌더 포함) 위에 이 포크의 변경을 얹었다 |
| 짝 플러그인 | 두 플러그인 저장소의 `main` (Paper · Purpur 26.4.1) — FiguraFSB `0.1.6.2+26.4.1` · FiguraController `0.2.3+26.4.1` |
| 릴리스 | `v0.1.6.50+26.4.1` — `main` 의 «Latest» · 1.21.8 판 릴리스는 꼬리 없는 태그다 |

- **들어간 것** — 1.21.8 판 0.1.6.18 까지의 모든 것:
  FSB 클라이언트(연결 · 업로드 · 다운로드 · 핑) · 다른 플레이어 아바타의 서버 패킷 · `server_data` · 싱글 로컬 모드 ·
  버전 넷째 자리 · 데이터 고정 · 폴더 컴파일 캐시 · Flashback 패킷 받기 · 새 명령(8 · 9 · 12) · `FirstPerson` 부모 타입(18) · 몸이 내려가 있던 동안 바뀐 서버 상태를 쥐었다가 주기(27) ·
  파츠별 발광(붙은 갑옷 · 든 아이템 포함 · 1인칭에서도 · 6) · 1인칭 렌더 수정(7) · 몹(CEM) 아바타의 렌더 손질 · 바닐라 통째 숨기기 · 이름표 숨기기 · 이름 조건 · 이름마다 아바타(12) ·
  남 세팅용 옷장 화면(17) · 손 아이템 피벗을 1인칭 · HUD 에서도 · HUD 파츠 층(19) · 글 태스크 그린 폭 · 높이(20) · 가벼운 디버그 라이브러리(21) · 열린 화면 제목(22) ·
  엔티티 발광에서 파츠 빼기(23) · 1인칭 손 패스의 파츠 화면 위치(24) · 작은 강체 묶음 `physics`(25) · 셰이더 켬 엔드 포탈 · 숨은 손 아이템 피벗(26).
  1.21.8 판의 «옷장 업로드 두 갈래» 는 없다 — 아래 «공식 클라우드 연결 없음».
- **1.21.8 판과 다른 것**
  - 이 포크가 쓴 채팅, 오류, 문서 글은 줄표와 가운뎃점, 말줄임표, 화살표 대신 평범한 부호(`,` `.` `:` `...` `->`)를 쓴다(`0.1.6.37+26.4`).
  - HUD 파츠 층은 26.4.1 이 GUI 를 모으는 차례를 따른다. 셋이 바뀌었다:
    핫바 묶음 안은 하트 → 경험치 → 핫바 → 아이템 이름 차례다 · F3 디버그 화면은 화면 · 토스트 뒤에 모인다 ·
    자막은 맨 끝이다. 아래에서 위로 전체 차례:
    `BOTTOM · CAMERA_OVERLAY · CROSSHAIR · STATUS_BARS · EXPERIENCE · HOTBAR · ITEM_NAME · EFFECTS · BOSS_BAR · SLEEP · SCOREBOARD · ACTIONBAR · TITLE · CHAT · PLAYER_LIST · SCREEN_BACKGROUND · CHAT_FOCUSED · SCREEN · SCREEN_CARRIED · TOOLTIP · DEBUG · SUBTITLES · TOP`.
    층 이름은 1.21.8 판과 같고, 보이는 z 범위는 −10000 ~ +10000 이다.
  - [VanillaHUD](https://modrinth.com/mod/vanillahud) 가 있으면(`0.1.6.17+26.4`): VanillaHUD 는 가로챈 요소(하트 · 핫바 · 경험치 …)를 바닐라 HUD 뒤에 다시 그린다.
    그래서 그 요소의 층은 미뤘다가 그 직후에 넣는다. 파츠는 옮겨진 요소 위에 남는다.
    대신 그 층은 VanillaHUD 가 안 건드리는 바닐라 요소(채팅 글 등)보다도 위에 온다.
    VanillaHUD 가 없으면 달라지는 것이 없다.
  - `setGlow(false)` 는 26.x 발광(파츠를 바깥선 단계에 다시 보낸다) 위에 다시 짰다 — 동작은 같다.
- **26.4.1 에만 있는 것 — 촬영용 구조 개편 (`0.1.6.18` ~ `0.1.6.21`)** — 촬영 화면은 그대로 두고, 남의 아바타를 그리는 값을 줄인다. 1.21.8 판에는 없다.
  - **실측 도구** (`0.1.6.18`) — `/figura perf [초]`(1 ~ 120 · 기본 10)는 그 동안 아바타마다 틱 · 월드 렌더 Lua · 렌더 Lua · 파츠 순회 · 정점 쓰기 시간과 그린 파츠 · 면 · 건너뜀 수를 모은다.
    결과는 `figura/perf/perf_<시각>.txt` 와 로그에 쓰고, 채팅에는 한 줄만 낸다. `/figura perf size` 는 불러온 아바타마다 면 · 파츠 · 텍스처 수를 보인다.
    `0.1.6.39` 부터 칸이 셋 더 있다 — 애니 적용(ms/프레임) · 대기열 이벤트(핑 등 · ms/초와 개수/초) · 메인 스레드 할당(KB/프레임 · 정점 쓰기는 빠짐).
    바닐라 프로파일러(F3 + L)의 Figura 구간은 설정 `profiler_sections`(기본 끔)로 껐다 — 켜 두면 파츠마다 구간을 여닫는 값이 든다.
  - **권한 걷기** (`0.1.6.19`) — 모든 아바타가 늘 MAX 로 돈다. 권한 화면 · 팝업 메뉴의 등급 버튼 · 권한 저장 파일이 없다.
    `avatar:getPermissionLevel()` 은 늘 `"MAX"` 다. 권한 조회 Lua(`getMax…` · `canRenderOffscreen` …)는 이름 그대로 두고 값만 MAX 다.
    9 의 «모두 다시 불러오기» 버튼은 권한 화면과 함께 없어졌다 — 명령 `/figura reload all` 을 쓴다.
  - **아바타 반경 컬링** (`0.1.6.20`) — 옛 «화면 밖 렌더»(MAX 에서 등 뒤 · 벽 뒤 아바타까지 다 그렸다) 대신, 모델 둘레 구(가장 먼 정점 × 2 · 최소 2블록)가 시야에 걸칠 때만 그 엔티티를 그린다.
    거리 · Sodium 가림으로는 여전히 빼지 않는다(먼 아바타가 사라지지 않는다). Iris 그림자 패스는 그림자 시야로 따로 가르므로, 화면 밖 아바타의 그림자는 남는다.
    `renderer:setCullRadius(블록 | nil | false)` — nil = 자동 · false = 늘 그림. `renderer:getCullRadius()` 로 지금 값을 본다.
    보이는 WORLD 파츠가 있는 아바타는 컬링하지 않는다(숨겼거나 빈 WORLD 파츠 — 면도 렌더 태스크도 없는 것 — 는 안 센다 · 반경에도 WORLD · HUD 파츠는 넣지 않는다 · 0.1.6.41). 설정 `avatar_culling`(기본 켬)을 끄면 예전처럼 늘 그린다.
    스크립트로 파츠를 멀리 보내는 아바타(`setPos` 로 수십 블록)는 `setCullRadius(n)` 이나 `false` 를 준다.
  - **파츠 상자 · 시야 판정 · 자동 컬링** (`0.1.6.21`) — `part:getBounds()`(쉬는 자세 상자 · 파츠 좌표 픽셀) · `setBounds(min, max | nil)` · `getWorldBounds()`(1.5배로 키워 마지막 월드 행렬로 옮긴 상자).
    `isInView([여유 0.5])` · `isOccluded()`(불투명 꽉 찬 블록에 확실히 가렸을 때만 true · 유리 · 반블록 · 잎은 가림이 아니다 · 64블록 너머는 false).
    `setAutoCull(bool)`(기본 끔) — 켜면 주 패스에서 상자가 시야 밖인 프레임에 그 묶음(자기 · 태스크 · 자식 · 파츠 Lua)을 건너뛴다. `getAutoCull()` · `isCulled()`.
    그림자 패스 · 1인칭 · HUD · 초상화 · 머리 블록은 자동 컬링하지 않는다. 숨긴 파츠는 행렬이 멈추므로, 판정은 안 숨기는 부모 묶음에 부른다.
  - 실측(시험 아바타 · 셰이더 끔): 등 뒤 아바타(면 24,000) 7.24 → 0.63 ms/프레임 · 자동 컬링으로 묶음 절반이 시야 밖일 때 Figura 시간 3.17 → 1.36 ms.
- **26.4.1 에만 있는 것 — 아바타 내용 지문** (`0.1.6.23` · `0.1.6.24`) — `avatar:getContentHash()`(SHA-256 · 소문자 16진수 64자) · `avatar:getContentSize()`(바이트).
    같은 아바타면 누가 올렸든 · 어느 폴더에서 불렀든 같은 값이다 — 모두가 같은 아바타를 입었는지 견줄 때 쓴다.
    메타데이터의 이름 · 판 · 작가 · id · 올린 사람 UUID 를 빼고, 키를 이름순으로 정렬해 압축 없이 이어 쓴 바이트열로 잰다(규칙은 `utils/AvatarFingerprint.java` 머리 주석).
    `avatar:getSize()` 는 그대로 압축 크기다(올린 사람 · 판 · 폴더 이름에 따라 흔들린다).
- **26.4.1 에만 있는 것 — 공식 클라우드 연결 없음** (`0.1.6.25`) — 아바타를 주고받고 핑을 나르는 길은 짝 서버 플러그인(FSB) 하나뿐이다. 공식 Figura 클라우드에는 어떤 연결도 하지 않는다.
    - 옷장 업로드 · 삭제 버튼은 FSB 서버에 붙어 있을 때만 켜지고, 누르면 메뉴 없이 바로 서버로 올린다.
      버튼이 아닌 길(애드온 · 다른 모드)로 업로드를 불러도 FSB 가 없으면 올리지 않고 «Not uploaded: this server has no Server Cloud» 를 띄운다.
    - ⚠ FSB 가 없는 곳(싱글 · 리플레이 · FSB 없는 서버)에서는 **남의 아바타가 보이지 않고**, 핑은 자기 화면에서만 돈다. 자기 아바타는 로컬로 그대로 보인다.
    - 함께 없어진 것: 이모지 · 번역 파일 받기(이모지는 비어 있고 글은 영어) · 옷장 공지(motd) · «새 판 있음» 링크 · 특수 배지와 `/figura badge` · `/figura backend2` ·
      설정 `Figura Cloud IP` · `Update Channel` · `Cloud Connection Toasts` · `Local Assets` · `Redownload Assets`.
    - 상태 칸의 넷째(클라우드)는 FSB 서버 연결 여부다. 아바타 판 경고는 이 모드 판과만 견준다(올린 쪽 판의 넷째 자리는 뗀다 · `0.1.6.22`).
    - 옷장 Help 탭도 없다 — 탭은 Wardrobe · Settings 둘이다.
- **26.4.1 에만 있는 것 — 팝업 키로 남 세팅용 옷장** (`0.1.6.26`) — 다른 플레이어를 보고 팝업 키(설정 `Player Wardrobe` · 지정한 키는 그대로)를 누르면 그 사람의 남 세팅용 옷장(17)이 열린다.
    - 팝업 메뉴(취소 · 다시 불러오기)는 더 열리지 않는다. 다른 플레이어를 안 보고 누르면 아무 일도 없다.
    - 디버그 막대기로 플레이어를 우클릭해도 옷장이 안 열린다 — 디버그 막대기는 바닐라로 돌아갔다.
    - 옷장에 **«서버에서 다시 불러오기»**(Reload from Server) 단추가 있다 — 고정을 풀고 그 사람 아바타를 다시 받는다(리플레이면 녹화 당시 아바타). 고정이 없었으면 그 아바타를 다시 불러온다 — 옛 팝업 «다시 불러오기» 몫이다.
- **26.4.1 에만 있는 것 — 몸 조종 · 스킨 (SillyPlugin 쓰임 기능을 코어로)** (`0.1.6.27`) — SillyPlugin 없이 쓴다. 이름은 SillyPlugin 그대로이고 `silly:` 대신 `host:` · `client:` 다. 치트 설정 · 서버 옵트아웃 검사는 없다.
    - 호스트만(남의 아바타에서 부르면 아무 일도 안 한다): `host:setVelocity(vec)` · `setPos(vec, [패킷만])` · `setRot(vec2)` · `setGravity` · `setFriction(불 | 숫자)` · `setFly` · `setCanFly` · `setNoclip` · `setEntityCollisions` · `setSwimAllowed` · `setBindPressed("key.jump", 불)` · `setHandBobScale(배율, [틱])` · `setHandSwayScale`.
      몸 상태의 `nil` 은 바닐라로 되돌린다. 아바타가 내려가거나 스크립트가 멈추면 저절로 바닐라다.
    - 자기 몸 표시(보는 모든 클라에서): `host:setBoundingBoxScale(n | w, h)`(0.05 ~ 16 · 눈높이 · 서버 상자는 바닐라) · 몹(CEM) 아바타는 `user:setBoundingBoxScale` · `host:setSprintParticles(불)` · `host:setBodyRot(n)`.
      읽기: `host:getDeltaMovement()` · `getHandBobScale()` · `getHandSwayScale()`.
    - `client:getSkin(이름 | UUID | 플레이어)` → 스킨 텍스처 id(`setPrimaryTexture("RESOURCE", id)` 에 준다) · `client:getSkinModel(…)` → `"SLIM"` · `"WIDE"`.
      탭 목록에 없는 사람은 받아 오는 동안 `nil` 이고 다음 호출부터 값이다. 못 찾으면 `nil`.
    - SillyPlugin 과 다른 것: `silly` 전역 · `setVel` 별칭 · 스킨 콜백(아바타 텍스처 등록)은 없다 · 블록 미끄럼 값은 내 클라 스레드만 덮는다.
- **26.4.1 에만 있는 것 — HUD 후처리 층** (`0.1.6.28`) — `renderer:setHudPostEffect(id | nil)` 은 post effect(`post_effect/<id>.json` · 네임스페이스가 없으면 `minecraft`)를 HUD 위 · 화면(인벤토리 판 · 열린 채팅 · 메뉴 흐림) 밑에서 돌린다. 카메라 주인 아바타 것만 돈다(`setPostEffect` 와 같다).
    - 자리는 한 곳 — 바닐라가 메뉴 흐림을 돌리는 자리다. 같은 프레임에 메뉴 흐림이 있으면 이 효과가 먼저고 흐림이 그 뒤다. 토스트 · F3 · 자막 · HUD 파츠 층 `SCREEN_BACKGROUND` 부터는 그 위에 그려진다. 효과는 `minecraft:main` 타깃만 쓸 수 있다.
    - `renderer:setHudPostUniform(이름, 값)` 은 uniform 을 바꿀 때까지 매 프레임 넣는다 — 이름은 효과 `uniforms` 항목의 `name`(그 이름이 있는 패스가 모두 바뀐다) · 숫자 · `vec2` / `vec3` / `vec4` · `matrix4x4` · `nil` 은 파일 값으로 · 다른 효과를 걸면 값이 지워진다.
    - jar 안 시험 효과 `figura:hud_test_wave`(물결 비틀기 · uniform `Progress` 0 ~ 1) · 바닐라 `minecraft:blur` 도 된다(uniform `Radius`).
    - OneConfig · VanillaHUD 가 있을 때 그 모드가 다시 그리는 HUD 요소(하트 · 핫바 …)도 효과 밑이다(`0.1.6.29`).
- **26.4.1 에만 있는 것 — 입력 막기 · 웅크리기 강제 · 시점 강제** (`0.1.6.30`) — 키를 막지 않고 «이번 틱 입력» 을 덮는다. 서버로 가는 입력도 같이 바뀌어 남 화면에서도 맞는다.
  호스트만 · `nil` 은 바닐라 · 관전 모드이거나 다른 엔티티를 관전 카메라로 보는 동안은 걸리지 않는다. 아바타가 내려가거나 스크립트가 멈추면 저절로 풀린다.
    - 막기: `host:setMovementAllowed(불)` · `setSprintAllowed`(앞키 두 번 포함) · `setSneakAllowed`(웅크리기 키의 키 이벤트는 그대로 온다) · `setJumpAllowed`(자동 점프 포함) ·
      `setGlideAllowed`(겉날개 펴기) · `setHotbarAllowed`(숫자 키 · 휠 — 서버가 정한 슬롯은 그대로) · `setOffhandSwapAllowed`(손 바꾸기 키).
    - 강제: `host:setForcedSneak(불)` — 서버에도 웅크림으로 간다 · 탈것에 탄 동안은 걸리지 않는다(웅크리기가 하차 키다).
    - 시점: `host:setForcedCameraType("FIRST_PERSON" | "THIRD_PERSON_BACK" | "THIRD_PERSON_FRONT" | nil)` — 잠근다(F5 가 안 먹는다) · `nil` 로 풀면 잠그기 전 시점으로 ·
      `host:setCameraType(…)` 은 한 번만 바꾼다(잠금 없음 · 잠긴 동안은 잠금이 이긴다) · `host:getCameraType()`.
    - 고침: Figura 키 설정 화면에서 «지정되지 않음» 키가 다른 지정 안 된 바닐라 · 모드 · 아바타 키와 «충돌» 로 나오던 것(26.4.1 은 지정 안 된 키 번호가 -1 이 아니라 0이다).
- **26.4.1 에만 있는 것 — 아바타 키를 바닐라 조작 화면에** (`0.1.6.31`) — `keybinds:newKeybind(이름, 키, gui, 바닐라카테고리)` 넷째가 문자열이면 옵션 › 조작 › 키 설정에도 그 카테고리 머리글 아래 Lua 이름으로 나온다.
  내 아바타만 · 키는 하나다(어느 화면에서 바꿔도 Figura 키 · 아바타 쪽 저장) · `options.txt` 에 안 남는다 · 아바타가 내려가면 목록에서 빠진다 · `keybind:getVanillaCategory()`.
    - 바닐라 이름은 카테고리 · 키 이름에서 정해진다(`figura.<해시>.<해시>`) — Key Filter 숨기기 · 잠그기 · KeyBindProfiles 프로필이 아바타를 다시 입어도 이어진다 · Key Filter «끄기» 는 Figura 키에 안 먹는다.
- **26.4.1 에만 있는 것 — 카메라 효과 배율 · 몸 효과 끄기** (`0.1.6.32`)
    - 배율(호스트만 · `(배율, [틱])` · `nil` 은 1 · 틱을 주면 그동안 옮겨 간다): `host:setCameraBobScale`(걸을 때 카메라 흔들림) · `setHurtShakeScale`(맞을 때 기울기) · `setFovEffectScale`(달리기 · 속도 · 물속 시야각 효과).
      읽기: `getCameraBobScale()` · `getHurtShakeScale()` · `getFovEffectScale()`.
    - 자기 몸 표시(보는 모든 클라에서 · `nil` 은 켬): `host:setWaterEffects(불)`(물 튐 · 익사 거품 · 그 소리) · `host:setStepSounds(불)`(걸음 · 착지 · 헤엄 소리).
      발소리 엔진 모드(block_custom_rules)는 3.2.2 부터 `setStepSounds` 를 따른다(그 앞 판에서는 물 밖 걸음이 그 모드에서 난다).
- **26.4.1 에만 있는 것 — 속성 읽기 · 덮개 · 이름표 거리** (`0.1.6.33`)
    - 읽기: `entity:getAttribute(이름)` — 서버가 보낸 값(덮개 없음) · `minecraft:` 생략 가능 · 살아 있는 엔티티가 아니면 `nil` · 모르는 이름은 오류.
    - 덮개(호스트만 · 내 클라의 내 몸만): `host:setAttributeOverride(이름, 값 | nil)` · `host:getAttributeOverride(이름)` — 서버 값은 그대로라 움직임이 어긋나면 서버가 되돌릴 수 있다(예측 · 연출용).
      `LivingEntity.getAttributeValue` 로 읽는 속성만 먹는다(`gravity` · `friction_modifier` · `air_drag_modifier` · `bounciness` …) · `scale` 처럼 바로 읽는 것은 안 먹는다.
      `camera_distance` 덮개는 탑승 중에도 이긴다(바닐라는 «내 거리 · 탈것 거리 중 큰 것»).
    - 자기 몸 표시(보는 모든 클라에서): `host:setNameTagDistance(거리, 아래줄거리)` — 이름표 · 아래 줄(점수판)이 보이는 거리 · 0 이면 숨김 · `nil` 칸은 바닐라 속성 · 인자 없이 부르면 둘 다 바닐라.
- **26.4.1 에만 있는 것 — 밀림 끄기 · 엎드리기 강제** (`0.1.6.34`)
    - 자기 몸 표시(보는 모든 클라에서 · `nil` 은 바닐라): `host:setPushable(불)` — 거짓이면 남을 밀지도 남에게 밀리지도 않는다(사람 · 몹 · 마네킹).
    - 호스트만: `host:setForcedProne(불)` — 내 몸 자세를 수영 자세로(땅 = 기어가기 · 1칸 틈을 지나간다 · 물속 = 달리지 않아도 수영) · 탈것 · 잠 · 관전 중에는 안 먹는다.
      남의 화면 자세는 서버가 정한다 — 서버에서 그 플레이어 자세를 같이 고정해야 남에게도 엎드린 모습이 보인다(예: CommandHelper `set_entity_pose(uuid, 'SWIMMING', true)`).
- **26.4.1 에만 있는 것 — 바닐라 자세 읽기 · 탈것 쓰기** (`0.1.6.35`)
    - 읽기: `entity:getVanillaPose()` — 플레이어 · 마네킹의 바닐라 3인칭 파츠 회전 표(`head` · `body` · `leftArm` · `rightArm` · `leftLeg` · `rightLeg` · 도 · `vanilla_model` 의 `getOriginRot` 과 같은 부호) · 같은 틱은 캐시 · 다른 엔티티는 `nil`.
      렌더 이벤트 안에서 불러도 그려지던 몸이 흐트러지지 않는다(모델 자세를 부르기 전으로 되돌린다).
    - 호스트만: `host:setVehicleVelocity(v)` · `host:setVehiclePos(v)` · `host:setVehicleRot(v)` — 내가 조종하는 탈것(배 · 말 · 돼지 …)만 · 아니면 `false`.
      배 · 말은 자기 틱이 속도를 다시 셈하니 매 틱 부른다 · 한 틱에 10칸 넘게 옮기면 서버가 되돌린다 · 말처럼 탄 사람 시선을 따르는 탈것은 회전이 다음 틱에 덮인다.
- **26.4.1 에만 있는 것 — 자세 섞기 · 다리 풀이를 자바로, 전역 `kinematics`** (`0.1.6.42` ~ `0.1.6.44`) — 다리 많은 몹 아바타가 틱 · 프레임마다 하던 무거운 셈을 아바타 Lua 밖으로 뺀다. 문어 몹을 위해 만들었다 · 어느 다리를 언제 어디로 옮길지 고르는 것은 Lua 에 남는다.
    - `kinematics:newPose(slots)` — 파츠 칸 목록(`rot` · `pos` · `scale`) · 값은 Lua 표 둘에서 읽는다. `pose:lerp(a, b, t)` 는 t 로 섞어 `eps` 보다 많이 바뀐 칸만 쓴다 · `pose:invalidate()` 는 다음 번에 다 쓰게 한다.
    - `kinematics:newLegs(settings)` — 문어 다리 풀이기. 다리 상태는 아바타의 Lua 표에 그대로 있고, `legs:bind(표)` 로 한 번 잡는다.
      틱마다 `legs:begin(...)` 뒤 다리마다 `legs:anchored`(디딘 다리) · `legs:travel`(옮기는 다리 · Lua 가 목표를 적은 뒤) · `legs:air` · `legs:tentacle`.
      블록을 바로 읽는 높이 캐시 `ground` · `groundT` · `clearSpot` · `refresh` · `clear`. 맞대기 `snap` · `check` · `checkFree` · `checkStats` 는 같은 입력을 자바로도 풀어 Lua 풀이와 견준다.
    - 명령 수는 한 일만큼 매긴다 — Lua 판의 약 1/4(다리 한 번 풀기 370 · 높이 한 번 12 · 자세 칸 하나 4).
    - `kinematics.VERSION` 은 `3`.
    - 실측(문어 시험 몹 · 울퉁불퉁 바닥 · 셰이더 끔): 10 마리 — 틱 0.549 → 0.175 ms/마리 · 렌더 40.1 → 27.5 µs/마리·프레임 · FPS 192 → 205 · 20 마리 — 틱 0.471 → 0.186 ms · FPS 83 → 132.
      값은 Lua 풀이와 비트까지 같다 — 게임 밖 시험은 하네스 `projects/mc_repositories/tests/leg_java/`.
    코드: `lua/api/kinematics/`(`KinematicsAPI` · `PoseAPI` · `LegsAPI` · `LegsLua` · `LevelGround`) · `lua/api/kinematics/solver/`(`PoseBuffer` · `LegSolver` — 마인크래프트 · LuaJ 를 안 쓴다)
- **26.4.1 에만 있는 것 — 디스플레이 엔티티에 놓는 가구** (`0.1.6.45`) — `item_display` · `block_display` · `text_display` 에 실린 몹(CEM) 아바타는:
    - WORLD 파츠가 자동 컬링된다 — 스크립트가 그 파츠에 `setAutoCull` 을 부르면 그 값을 따른다(`setAutoCull(false)` 면 끔). 등 뒤 가구는 거의 비용이 없다.
    - `setLight` 안 한 파츠는 모두 엔티티 빛(디스플레이 자리 빛 · NBT `brightness` 가 있으면 그것)을 받는다 — 가구 하나에 빛 하나 · 횃불 · 낮밤을 따라온다.
      ⚠ 디스플레이 자리가 단단한 블록 안이면 그 빛이 0 이라 가구가 어둡다 — 바닐라 디스플레이와 같은 규칙이다. 엔티티를 공기 칸에 두거나 `brightness` 를 준다.
    - 다른 아바타(플레이어 · 살아 있는 몹)는 그대로다.
    - 실측(시험 가구 40 · 셰이더 켬): 등 뒤 0.958 → 0.042 ms/프레임 · 화면 안 0.920 → 0.878 ms/프레임. 화면 안에서 남는 것은 정점 쓰기다.
- **26.4.1 에만 있는 것 — 안 보이는 아바타의 블록벤치 애니** (`0.1.6.46`) — 지난 2 프레임 그려지지 않은 아바타는 애니 시간만 흘리고(반복 · 코드 키프레임은 돈다) 채널 보간을 건너뛴다.
    - 다시 그려질 때는 그리기 바로 전에 보간한다 — 다시 보이는 첫 프레임부터 제 자세다.
    - ⚠ 안 그려지는 동안 스크립트가 애니 걸린 파츠 값(`getAnimPos` 같은)을 읽으면 애니가 빠진 값이다.
- **26.4.1 에만 있는 것 — 아바타 텍스처 이름 다시 쓰기** (`0.1.6.47`) — 풀린 텍스처 이름은 다시 쓴다 — 아바타를 다시 불러도 게임의 렌더 타입 표가 자라지 않는다.
    - 텍스처 이름은 `figura:avatar_tex/<번호>` 다(전에는 주인 · 무작위 값이 붙었다).
- **26.4.1 에도 깔린다** (`0.1.6.49`) — 받는 게임 버전을 `26.4.1` 하나에서 `~26.4`(26.4.x)로 넓혔다. 코드는 그대로다.
- **26.4.1 에만 있는 것 — 원작 NoFigura 26.4.1 이식에서 들인 고침** (`0.1.6.48`) — 26.4.1 에서 HUD 글 깊이 끄기 · HUD 발광 컬링 끄기가 다시 돈다 · `_CULL` 렌더 타입의 풀브라이트 파츠가 풀브라이트로 보인다 · `host:screenshot` · 아틀라스 텍스처는 GPU 읽기가 끝나면 채워 올린다.
- **26.x 로 옮기며 고친 것** — HUD 파츠가 안 그려지던 것 · 마네킹에 아바타를 입히면 망토 단계에서 나던 크래시(`0.1.6.39`) · 글 태스크 배경 · 바깥선을 바닐라 글 기능으로 그리기 ·
  Improved Transparency(OIT)를 켜면 `CUTOUT` 같은 렌더 타입에서 게임이 멈추던 것 · `LINES` 렌더 타입 크래시 ·
  `GLINT2` · `SOLID` 를 1.21.8 모습으로 · Iris 셰이더팩에서 `SOLID` · 게임을 끌 때 나던 크래시 ·
  HUD · 초상화에서 글 배경 · 글 그림자 · 파츠 뒤쪽이 잘리던 것(투영의 깊이 범위) ·
  OIT 를 켜면 HUD 반투명 파츠의 앞뒤 정렬이 틀리던 것 · 1인칭에서 월드 부모 파츠(소품 포함)가 안 그려지던 것 ·
  1인칭 팔 파츠의 회전이 거의 사라지던 것(라디안을 도로 넘김) ·
  OIT 를 켜면 1인칭 손 패스의 반투명 정렬이 꺼지던 것(바닐라 반투명 손 아이템 포함) ·
  1인칭 손 패스도 OIT 로 — 서로 파고든 반투명 파츠 · 손에 든 색유리와 겹친 부피가 맞게 섞인다
  (바닐라 손 패스에는 OIT 가 없다 · 셰이더팩이 없을 때 · 반투명 손 파츠가 있을 때만 돈다 — 실측 약 0.08 ms/프레임) ·
  OIT 를 켜면 Figura 가 만든 섞기 렌더 타입 `BLURRY` · `CUTOUT_EMISSIVE_SOLID` 가 반투명 정렬을 잃던 것(바닐라 OIT 짝을 붙였다) ·
  OIT 를 켜면 반투명 바탕 위 반짝임(`GLINT` · `GLINT2` · `TEXTURED_GLINT`)이 안 보이던 것
  («빛만 더하는» OIT 짝 — 앞의 반투명만큼 가려진다 · 반짝임 파츠가 있어도 프레임 비용은 측정 오차 안).
- **알려진 문제** — 관리자가 아직 26.4.1 판을 게임에서 다 확인하지 않았다 ·
  OIT 를 켜면 반짝임이 맨 앞 면만이 아니라 겹친 반투명 면마다 얹혀 OIT 끔보다 밝다 ·
  바탕 없이 반짝임만 주 렌더 타입으로 둔 파츠는 OIT 켬에서만 보인다(OIT 끔 · 1.21.8 에서는 안 보인다) — 이 둘은 26.3 에서 본 것이고 26.4.1 에서 다시 보지 않았다 ·
  Iris 셰이더팩에서 `END_PORTAL` · `END_GATEWAY` · `TEXTURED_PORTAL` 이 검게 나온다 ·
  SillyPlugin · FiguraSVC 의 26.4.1 판은 아직 없다.
- **빌드** — JDK 25 · `./gradlew :fabric:build` → `fabric/build/libs/figura-0.1.6.49+26.4.1-fabric-mc.jar`.

## 빌드

JDK 21 이 필요하다 (그보다 높은 JDK 는 이 Gradle 버전과 맞지 않는다).

```
./gradlew :fabric:build
```

산출물: `fabric/build/libs/figura-0.1.6.18+1.21.8-fabric-mc.jar`

빌드 설정 변경: `settings.gradle` (Fabric · `server-common` 만 포함) · `gradle.properties` (버전 0.1.6.18) · `build.gradle` ·
`common/build.gradle` · `fabric/build.gradle` · `fabric.mod.json`

## 관련 프로젝트

- [MCplugin_FiguraFSB_quadaFork](https://github.com/kwangsoo-assemble/MCplugin_FiguraFSB_quadaFork) —
  짝 서버 플러그인 (Paper · Purpur 1.21.8). `server-common/` 의 원본은 그쪽이다.
- [MCplugin_FiguraController](https://github.com/kwangsoo-assemble/MCplugin_FiguraController) —
  서버가 주인인 상태 · 신호 플러그인 (위 15 · Paper · Purpur 1.21.8 · MIT).
- [MCmod_SillyPlugin_quadaFork](https://github.com/kwangsoo-assemble/MCmod_SillyPlugin_quadaFork) —
  이 포크를 대상으로 빌드한 SillyPlugin 애드온.

## 라이선스

원본과 같은 **PolyForm Noncommercial 1.0.0** 이다 (`LICENSE.md`) — 비상업적 용도로만 쓸 수 있다.
원본 제작자 목록은 `CREDITS`, 원본 README 는 `README.upstream.md` 에 그대로 두었다.
