# Celeritas Density Culling

A Minecraft Forge 1.12.2 backport of [Sodium Density Culling](https://github.com/txnimc/SodiumDensityCulling) by ol1v3.

If you are far enough away from a crowded pen of animals, you won't notice if half of them aren't rendering: the mod
caps how many entities of one kind render in each 16x16x16 section once it is at least 16 blocks away (LODs for crowds
of entities). Up close, rendering is unaffected. Hidden entities still tick and can still be hit; only drawing is
skipped (model, shadow, name tag, hitbox).

Two presets: HIGH (the default: at most 8 of each kind per section 16+ blocks away, 4 at 32+, 2 at 64+) and LOW (6, 2,
1), or your own tiers in the config file.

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
| `profile` | the farm in HIGH for 30 s between `Director.profileStart()` and `profileStop()`, for a profiler's method triggers |

The results are in `playtest/<script>.txt` of the run folder (`run/obfuscated/` for `runObfClient`, `run/` for
`runClient`), the screenshots in its `screenshots/` folder.

## Credits

- ol1v3 - オリジナルModの作者で、DensityCullingのアルゴリズムをOSSのもとで開発してくれたことに心から感謝しています。
- Embeddedt - Celeritasの作者で、このフォークを作るためのモチベーションです。

## License

[MIT](LICENSE), 
