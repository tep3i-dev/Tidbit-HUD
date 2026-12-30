# Tidbit HUD

English | [日本語](README.ja.md)

A Minecraft HUD mod (Fabric, client-side) that shows coordinates, facing, biome, time, FPS and more, wherever you like and in the style you like.

[![CurseForge](https://img.shields.io/badge/CurseForge-Download-F16436?logo=curseforge&logoColor=white)](https://www.curseforge.com/minecraft/mc-mods/tidbit-hud)
[![GitHub Releases](https://img.shields.io/github/v/release/tep3i-dev/Tidbit-HUD?label=GitHub%20Releases)](https://github.com/tep3i-dev/Tidbit-HUD/releases)

![Tidbit HUD in action](docs/images/en/hero.jpg)

> Tidbit HUD is fully translated into English and follows your game language.

## Features

- **Show only what you need**: nine parts — coordinates, facing, biome, day and time, sunrise / sunset, real time, light level, FPS and a compass. You can also combine several into one "group".
- **Put them anywhere**: any corner or edge of the screen, or right above the hotbar, with fine-tuning offsets. Click an offset value to type a number, or press "Reset to 0" to clear it.
- **Pick a style**: "card" with a background panel, clean "text only", or a single "line". Size, text color, outline and panel opacity are adjustable too.
- **Easy-to-read Japanese**: Japanese text uses the bundled pixel font PixelMplus 10 (you can also switch to k8x12, a tightly spaced gothic pixel font, or back to the vanilla Minecraft font).
- **Presets to get started**: eight ready-made layouts for different play styles, applied with one click.
- **Configure in-game**: every change shows up instantly in a live preview.

## Presets

Click a preset on the Presets tab to replace all parts at once (the plate behind text-only and one-line parts is turned off; text color and font stay as they are). You can fine-tune each part afterwards, and save the result as [your own preset](#presets-1).

| Preset | What it shows |
| --- | --- |
| Default | Coordinates and time, text only, top left (same as a fresh install)<br>![Default](docs/images/en/preset_default.jpg) |
| Separate cards | Coordinates, facing and biome top left; time and sunrise/sunset top right<br>![Separate cards](docs/images/en/preset_cards.jpg) |
| Hotbar | Coordinates and time in one line above the hotbar<br>![Hotbar](docs/images/en/preset_subtle.jpg) |
| Field exploring | Time, sunset, facing, coordinates and biome bottom right<br>![Field exploring](docs/images/en/preset_field.jpg) |
| Clock | A big clock top left (in-game time by default; real time optional)<br>![Clock](docs/images/en/preset_slowlife.jpg) |
| Compass | Compass on top, coordinates top left<br>![Compass](docs/images/en/preset_compass.jpg) |
| Spawn proofing & light | Coordinates and XZ directions, light level on top (turns red where mobs can spawn)<br>![Spawn proofing & light](docs/images/en/preset_build.jpg) |
| Header | One info line, FPS top right<br>![Header](docs/images/en/preset_stream.jpg) |

## Settings screen

Press **J** to open it. With Mod Menu installed, you can also open it from the gear button next to Tidbit HUD in the mod list. The preview on the right reflects every change right away.

### Parts

Choose which parts to show, and set the position, style and size of each one. Parts placed in the same spot stack from the top of the list down.

![Parts tab](docs/images/en/config_parts.jpg)

Some parts have extra options:

- Coordinates: add the converted Nether coordinates (Nether coordinates in the Overworld, Overworld coordinates in the Nether). The X, Y, Z labels can be red / green / blue or use the text color
- Facing / compass: directions in Japanese, English or XZ (until you choose one, they follow your game language: Japanese for Japanese, English otherwise). The compass comes in several designs (simple, ticks, line, needle)
- Needle compass: three styles, Ring (a see-through ring and needle), Flat (a flat-colored icon) and Dial (a white card with N, E, S, W that turns as a whole). The direction name beside it can be turned off
- Biome: name in your game language, English name or code name
- Day and time: both, day only or time only
- Light level: warn when mobs can spawn
- FPS: color by frame rate, optionally with one decimal place

### General

Settings shared by all parts, plus the key controls.

![General tab](docs/images/en/config_look.jpg)

Under "Controls" at the bottom of this tab, you can also change the two keys listed in [Controls](#controls).

- Font: PixelMplus 10 / k8x12 Gothic / vanilla Minecraft (only Japanese text changes; Latin letters and digits stay vanilla)
- Text color: white, yellow, green, aqua, orange, pink, or custom (pick any color with the hue / saturation / brightness sliders or by typing `#RRGGBB`; the last custom color is remembered)
- Monochrome: turns every HUD color gray, including text, badges, icons and compass marks (panel opacity is unchanged)
- Text outline / shadow: thin outline, thick outline, shadow, none
- Panel opacity and distance from the screen edge

### Presets

![Presets tab](docs/images/en/config_presets.jpg)

Below the eight built-in presets, "My presets" lets you save your current settings and go back to them any time.

- What is saved: the part list (including parts that are off), text color, font, outline, monochrome, panel, distance from the screen edge and the big clock choice. Whether the whole HUD is shown is not included
- Click a preset to apply it. You can also overwrite, rename, export or delete it (overwrite and delete ask for a second click)
- "Export" copies the preset to the clipboard as text (JSON). Add text you received with "Import from clipboard" (it is added to the list, not applied)
- Each preset is a file in `config/tidbithud-presets/` ("Open folder" takes you there). Files you put in that folder show up the next time you open the settings screen

## Controls

| Key | Action |
| --- | --- |
| H | Toggle the HUD |
| J | Open the settings screen |

You can rebind them under Options → Controls → Key Binds, in the Tidbit HUD section. You can also change them at the bottom of the General tab on the settings screen (they are saved to the same game key bindings).

## Installation

Requirements (Tidbit HUD 1.1.0):

| | Required | Built with |
| --- | --- | --- |
| Minecraft (Java Edition) | 26.4.1 | 26.4.1 |
| [Fabric Loader](https://fabricmc.net/) | 0.20.1 or newer | 0.20.1 |
| [Fabric API](https://modrinth.com/mod/fabric-api) | for Minecraft 26.4.1 | 0.170.0+26.4.1 |
| [Cloth Config API](https://modrinth.com/mod/cloth-config) | 26.4 or newer | 26.4.173 |
| Java | 25 or newer | 25 |
| (Optional) [Mod Menu](https://modrinth.com/mod/modmenu), to open the settings from the mod list | for Minecraft 26.4.1 | 22.0.0-rc.2 |

Forge and NeoForge are not supported.

Download the jar that matches your Minecraft version from [CurseForge](https://www.curseforge.com/minecraft/mc-mods/tidbit-hud) or [GitHub Releases](https://github.com/tep3i-dev/Tidbit-HUD/releases). Files are named `tidbithud-fabric-mc<Minecraft version>-<mod version>.jar` (for example, `tidbithud-fabric-mc26.4.1-1.1.0.jar`).

See [CHANGELOG.md](CHANGELOG.md) for what changed in each version.

Put the Tidbit HUD jar into your `.minecraft/mods` folder together with the mods above. Tidbit HUD is client-side only, so servers don't need it.

Settings are saved to `.minecraft/config/tidbithud.json`.

## For developers

- Based on FabricMC/fabric-example-mod (26.4 branch)
- Builds with JDK 25 (`gradle/gradle-daemon-jvm.properties` runs Gradle on Java 25)
- Run: `./gradlew runClient` (Mod Menu is included)
- Build: `./gradlew build` → `build/libs/tidbithud-fabric-mc<Minecraft version>-<mod version>.jar` (a compatibility table, `COMPATIBILITY.md`, is written next to it)
- Automated screen tests: `./gradlew runClientGameTest` (screenshots go to `build/run/clientGameTest/screenshots/`)
- README images: `python -I tools/readme/make_images.py` crops and shrinks the screenshots from the test above into `docs/images/` (needs Pillow)

### Converting the font

The bundled PixelMplus 10 is generated from the original TTF with the command below. Get the TTF from its distributor and pass its path. Output goes to `font/` and `textures/font/` under `src/client/resources/assets/tidbithud/`.

```
python -I tools/font/bdf_to_bitmap_font.py <font.ttf> pmplus10 --ttf-size 10 --charset-from <k8x12.bdf>
```

The bundled k8x12 is generated from the original BDF (k8x12.bdf in k8x12_bdf_2021-05-05.zip) with:

```
python -I tools/font/bdf_to_bitmap_font.py <k8x12.bdf> k8x12
```

## ♡ Support

Tidbit HUD is free and open source. If you like it, you can support it here.
Every feature is available to everyone, whether or not you support it.

- **GitHub Sponsors**: … coming soon

## License

- Code and images of this mod: MIT License ([LICENSE](LICENSE), Copyright (c) 2026 tep3i-dev)
- This is an unofficial mod. It is not an official Minecraft product, and it is not approved by or associated with Mojang or Microsoft
- Minecraft assets (textures, etc.) that appear in the screenshots are not covered by the MIT License; they belong to Mojang and Microsoft
- The bundled font PixelMplus 10 (generated files under `src/client/resources/assets/tidbithud/font/` and `textures/font/`): M+ FONT LICENSE, not MIT. The license text is in `src/client/resources/assets/tidbithud/font/license_pixelmplus_*.txt`. Source: http://itouhiro.hatenablog.com/entry/20130602/font
- The bundled font k8x12 (Copyright (C) 2015-2021 Num Kadoma): free software (unlimited permission to use, copy and distribute, with or without modification, commercially or not; no warranty). The license text is in `src/client/resources/assets/tidbithud/font/license_k8x12.txt`. Source: https://littlelimit.net/k8x12.htm
