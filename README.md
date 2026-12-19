# MCmod_Figura_quadaFork

An AI-assisted fork of [Figura](https://github.com/FiguraMC/Figura) for Fabric.
The server you are connected to relays avatars through an FSB (Figura Server Backend) client.
It also adds server-owned states (`server_data`), a single-player local mode, replay support, per-part glow and much more.

> This is an unofficial fork and is not affiliated with FiguraMC.
> Most changes were written with an AI coding assistant (Claude Code) and checked by the maintainer in real use.
> Some features break the rules of the Figura community, such as `netlock` and putting local avatars on other players.
> Please do not casually use, redistribute or share this mod.
> It is meant for people who can read and understand the code.
> Before reporting a problem to upstream Figura, please make sure it is not caused by this fork.

## At a glance

| | 26.4.1 (`main`) | 1.21.8 ([`1.21.8`](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/tree/1.21.8) branch) |
|---|---|---|
| Version | `0.1.6.50+26.4.1` | `0.1.6.20` (latest release `v0.1.6.18`) |
| Loader | Fabric only | Fabric only |
| Java | 25 | 21 |
| Based on | The `26.3` branch of [NoFigura](https://github.com/Stranik2504/NoFigura), a 26.x port of Figura | A 1.21.8 port of Figura 0.1.5, plus the Figura 0.1.6 features |
| Server plugins | FiguraFSB `0.1.6.2+26.4.1`, FiguraController `0.2.3+26.4.1` | FiguraFSB `0.1.6.2`, FiguraController `0.2.1` |

The fourth version number is this fork's own release number.
The fork is not wire-compatible with the official FSB, so use it with [MCplugin_FiguraFSB_quadaFork](https://github.com/kwangsoo-assemble/MCplugin_FiguraFSB_quadaFork).
Downloads are on the [Releases](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/releases) page.
26.4.1 releases have a `+26.4.1` tag suffix, and 1.21.8 releases have none.

## What it does

- FSB client: the server you join relays avatar uploads, downloads and pings.
- Other players' avatar scripts can exchange packets with the server too.
- `server_data` reads server-owned states and signals from [MCplugin_FiguraController](https://github.com/kwangsoo-assemble/MCplugin_FiguraController).
- A single-player local mode runs states, signals and pings without a server, with a client `/fc` command.
- `/figura nonhost_load`, `netlock` and a wardrobe for other players keep local avatars pinned on other players.
- Server packets and states also work in [Flashback](https://modrinth.com/mod/flashback) replays.
- Mob (CEM) avatars get a leak fix, `/figura cem build`, name conditions and full vanilla hiding.
- Per-part vanilla glow, fixed text outlines, the `FirstPerson` parent type and HUD part levels.
- New Lua APIs such as `physics`, `TextTask:getTextWidth()` and `host:getScreenTitle()`, and a faster Lua debug library.
- On 26.4.1 only: no official cloud, avatar culling and other speedups, body and input control APIs, and `kinematics`.

## More

The [wiki](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/wiki) has the details.
Its Home page maps the old README section numbers (such as "section 17") to the new pages.

- [Upstream Base](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/wiki/Upstream-Base): what was ported and how versions are numbered
- [FSB Client](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/wiki/FSB-Client): the server backend, server packets and replays
- [Avatars on Other Players](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/wiki/Avatars-On-Other-Players): pins, `netlock` and the wardrobe for other players
- [Server Data](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/wiki/Server-Data): `server_data` and the single-player local mode
- [Mob Avatars](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/wiki/Mob-Avatars): CEM avatars and `/figura cem`
- [Rendering](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/wiki/Rendering): glow, outlines and render fixes
- [First Person and HUD](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/wiki/First-Person-and-HUD): the `FirstPerson` parent type and HUD part levels
- [Lua Additions](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/wiki/Lua-Additions): new Lua APIs and the lighter debug library
- [Builds](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/wiki/Builds): the two builds, what differs on 26.4.1 and how to build
- [Performance on 26.4.1](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/wiki/Main-Build-Performance): measuring, culling and other speedups
- [Host APIs on 26.4.1](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/wiki/Main-Build-Host-API): body, input, camera and other new APIs
- [History](https://github.com/kwangsoo-assemble/MCmod_Figura_quadaFork/wiki/History): which version added what

## License

PolyForm Noncommercial 1.0.0, the same as upstream (`LICENSE.md`). Noncommercial use only.
The upstream credits are in `CREDITS`, and the upstream README is kept as `README.upstream.md`.
