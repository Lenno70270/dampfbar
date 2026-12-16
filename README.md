<p align="center">
  <img src="docs/icon.png" width="96" alt="DampfBar">
</p>

<h1 align="center">DampfBar</h1>

<p align="center">
  Press <b>R</b>, pick something, hold <b>F</b> to draw, let go to blow out the smoke.<br>
  Friends with the mod see it too.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-1.21.11%20–%2026.4-3C8527?style=flat-square" alt="Minecraft 1.21.11 to 26.4">
  <img src="https://img.shields.io/badge/Loader-Fabric-DBD0B4?style=flat-square" alt="Fabric">
  <img src="https://img.shields.io/badge/Side-Client-6A9FD4?style=flat-square" alt="Client only">
  <img src="https://img.shields.io/badge/License-MIT-white?style=flat-square" alt="MIT">
</p>

![Two players sharing a hookah](docs/hookah.png)

## Features

- **7 items**: cigarette, cigar, joint, vape, pipe, hookah, bong
- **Vape game**: let go at the right moment for rings, a jellyfish or a ghost
- **Together**: share a hookah, pass a joint with **G**
- **Real smoke**: drifts with the wind, the longer you draw the bigger the cloud
- **Nicotine shock**: overdo it and your character gets dizzy (can be turned off)
- **Cosmetic only**, English and German

<table>
  <tr>
    <td><img src="docs/bar.png" alt="The bar"></td>
    <td><img src="docs/first-person.png" alt="First person"></td>
  </tr>
  <tr>
    <td><img src="docs/vape-game.png" alt="The vape game"></td>
    <td><img src="docs/rings.png" alt="Smoke rings"></td>
  </tr>
  <tr>
    <td><img src="docs/jellyfish.png" alt="Jellyfish"></td>
    <td><img src="docs/liquid.png" alt="Tinted liquid"></td>
  </tr>
  <tr>
    <td><img src="docs/lighter.png" alt="Lighting up"></td>
    <td><img src="docs/shock.png" alt="Nicotine shock"></td>
  </tr>
  <tr>
    <td colspan="2"><img src="docs/settings.png" alt="Settings"></td>
  </tr>
</table>

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) and [Fabric API](https://modrinth.com/mod/fabric-api)
2. Put the jar for your version from [Releases](../../releases) into your `mods` folder

The server needs nothing. The 26.1.2 jar also runs on 26.1 and 26.1.1.

## How others see it

The mods talk through a tiny relay (`relay/relay.py`), so it works on any server.
You log in to it the way you join a server (Mojang session check); your access token only goes to Mojang.

## Build

```
./gradlew build -Pmc=26.3
```

Needs Java 25. Also `26.1.2`, `26.2`, `26.4`. For 1.21.11 run it inside `legacy-1.21.11/`.

## License

MIT. Font: Poppins ([SIL OFL 1.1](src/main/resources/assets/dampfbar/font/poppins-ofl.txt)).
