# Celeritas/Nothirium Density Culling

A fork of [Sodium Density Culling](https://github.com/txnimc/SodiumDensityCulling) by ol1v3 for Minecraft 1.12.2.

Density Culling is a mod that optimizes large groups of entities with a unique method of culling: if you are far enough
away from a crowded pen of animals, you won't notice if half of them aren't rendering. In essence, it brings LODs to
crowds of entities.

## Description

This mod caps the number of entities of one kind that can render in each 16x16x16 block section, but only for sections
at least 16 blocks away; up close, rendering is unaffected. There are two built-in quality presets: LOW, which culls more
aggressively, and HIGH (the default), which aims to stay unnoticeable while still improving performance at a distance.
HIGH draws at most 8 of each kind per section 16+ blocks away, 4 at 32+ and 2 at 64+; LOW draws 6, 2 and 1. You can
also set your own tiers in the config file. Hidden entities still tick and can still be hit; only drawing is skipped.

![Density Culling OFF vs HIGH](https://raw.githubusercontent.com/Sumire-Labs/CeleritasDensityCulling/main/images/comparison-off-vs-high.png)

*Captured on Forge 1.12.2 with only Density Culling installed (no Celeritas / Nothirium).*

## Requirements

- Minecraft 1.12.2 with Forge, and [MixinBooter](https://github.com/CleanroomMC/MixinBooter) (built and tested with 11.18).
- Client side only.
- [Celeritas](https://git.taumc.org/embeddedt/celeritas) is optional. With it, the settings are on the Density Culling
  page of the Celeritas video settings. Without it (vanilla rendering, [Nothirium](https://modrinth.com/mod/nothirium),
  ...), the culling works the same, and the vanilla video settings get a "Density Culling..." button for the same
  settings. The Config button in the mod list opens them too, and so does editing
  `config/celeritas_density_culling.properties`.
- Works together with Entity Culling, both [tr7zw's](https://modrinth.com/mod/entityculling) and
  [Meldexun's](https://modrinth.com/mod/entity-culling) (with RenderLib, which replaces the entity render loop: this mod
  culls in RenderLib's loop too). Entity Culling hides what is behind walls, this mod thins out crowds in sight; together
  they skip both.

## Playtests

Like the original mod, the culling is checked inside the real game: a playtest creates a fresh superflat world, runs a
script and quits; the Gradle run fails when a check fails. The playtest classes (`src/playtest`) only go into the jar
of a playtest run (it is named `*-playtest.jar`), never into a normal build or a release.

```sh
./gradlew runObfClient -Pplaytest=all
```

`runObfClient` has Celeritas (from `libs/`); `runClient` runs without it.

| Script | What it checks |
|---|---|
| `all` | `pens` and `screen`, then `page` when Celeritas is installed |
| `pens` | the original's pens test: 20 sheep and 20 cows drawn from 0, 16+ and 32+ blocks (20, 8, 4), the same ones stay hidden while they wander |
| `screen` | the original's settings page test on the settings screen without Celeritas, by clicking its buttons, and the ways to open it (mod list, vanilla video settings) |
| `page` | the original's settings page test on the Celeritas page: modes, presets, greyed out options, each setting saved |
| `perf` | frame times on a 2,560 animal farm from two views, in OFF, HIGH and LOW |
| `baseline` | `perf` with the mod's mixins not applied, as if it were not installed |
| `showcase` | the farm from both views in OFF, HIGH and LOW: frame rate and a screenshot without the HUD each, for comparison images |
| `profile` | the farm in HIGH for 30 s between `Director.profileStart()` and `profileStop()`, for a profiler's method triggers |

The results are in `playtest/<script>.txt` of the run folder (`run/obfuscated/` for `runObfClient`, `run/` for
`runClient`), the screenshots in its `screenshots/` folder.

## Credits

- **ol1v3**: author of the original mod. Heartfelt thanks for developing the Density Culling algorithm as open source.
  Parts of this description are taken from the original mod's page.
- **embeddedt**: author of Celeritas, and the motivation for this fork.

## License

[MIT](https://github.com/Sumire-Labs/CeleritasDensityCulling/blob/main/LICENSE), the same as the original mod.
