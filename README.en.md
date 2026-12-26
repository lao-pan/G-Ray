# G-Ray for GTNH

[简体中文](README.md) · [MIT License](LICENSE)

<img src="docs/images/g-ray-cover.png" alt="G-Ray cover" width="480">

Check how the machines downstairs are laid out without tearing up the floor. G-Ray is a Minecraft 1.7.10 client mod for GTNH that temporarily hides blocks from view.

## Features

- Show or hide blocks by type. Save your settings as profiles and assign hotkeys to them.
- Search by keyword, wildcard, or Ore Dictionary entry, and edit matching results in bulk.
- You can also use it to find ores, view caves, or turn on fullbright.

![G-Ray in-game screenshot in GTNH](docs/images/g-ray-in-game.png)

## Installation and use

G-Ray 0.1.4 supports GTNH 2.9.2 and 2.9.3 with Angelica's Celeritas renderer and GregTech. X-ray and cave mode brighten the scene automatically, and you can also toggle fullbright on its own. With shaders enabled, the effect depends on the shader pack's night vision implementation. Compatibility with other versions depends on the interfaces G-Ray uses. If a required interface is missing or has changed, the startup log reports the specific reason. No server-side installation is needed.

1. Download the G-Ray `.jar` from [GitHub Releases](https://github.com/lao-pan/G-Ray/releases) and place it in your client's `.minecraft/mods` folder.
2. In-game, press `Insert` (default) to open the block menu. Search for blocks, choose which ones to show or hide, and save different profiles as needed.
3. Click **Use** to try a profile. You can also bind a hotkey to it. By default, `X` toggles X-ray, `C` toggles cave mode, and `L` toggles fullbright.

With NECH installed (either standalone or bundled with NEIGuess), plain keywords can match block names by pinyin or initials. No changes to other mods’ settings are needed.

G-Ray stores its settings in `config/grayxray.cfg`, created the first time you save settings in-game. If the config cannot be read, G-Ray uses defaults for that session and leaves the file untouched.

## Usage notice

Do not discuss or promote this mod in public spaces. Get explicit permission from the server owner before using it on a multiplayer server. If using the mod triggers anti-cheat action, such as a kick or ban, you are responsible for the consequences, not the author.
