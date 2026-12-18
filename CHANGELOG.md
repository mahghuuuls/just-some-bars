# Changelog

## 1.0.1

### Fixed

- The XP level moves beside the experience bar when HUD rows cover it. Automatic placement tries the right side first, then the left. Other bars stay in place.

### Added

- Open **XP Level** in `/jsb` to preview the number, choose a side, adjust text size and vertical offset, or restore the vanilla display.
- Packs can set `xp_position`, `xp_text_percent` and `xp_offset_y` under `global`. Existing layouts work without edits.

### Compatibility

- XP adjustments use MixinBooter, included with Cleanroom. If neither side fits, the original number can still overlap the HUD.
- The editor can preview a sample even when No Vanilla XP hides experience in play.

## 1.0.0

Initial release for Minecraft 1.12.2.

- Replace the survival HUD with configurable bars, values and icons, including a single health bar for mounts.
- Move groups and preview styles, gradients and feedback in the in-game editor.
- Share modpack defaults while preserving local overrides.
- Inspect entry visibility and copy a redacted diagnostic report.
- Integrate optional resources and styles through the client Java API.
