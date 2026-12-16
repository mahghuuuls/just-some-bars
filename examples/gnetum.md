# Delayed bars with Gnetum 1.4.3

If values or shortage flashes lag, first compare the same scene with Gnetum caching turned off. If that helps and you want to keep caching elsewhere, try the settings below. Just Some Bars never edits your Gnetum settings.

This workaround was tested on Windows with Minecraft 1.12.2 and Cleanroom 0.7.20-alpha. It can increase rendering work for other mods whose overlays Gnetum groups under `gnetum_unknown`. **Changing only that group caused health, armor and hunger to disappear in testing.** Excluding Just Some Bars and the test observer by name still left a delay.

## Horse jump meter

If the green XP strip stays visible while you charge a horse jump, compare the same ride without Gnetum. On Cleanroom 0.7.20-alpha we saw the blue jump meter without Gnetum. With Gnetum 1.4.3 and the settings below, the XP strip stayed visible even with Just Some Bars removed. Turning off caching for both `minecraft:jump_meter` and `minecraft:experience` also left the XP strip in place in our test.

## Apply the settings together

1. Close Minecraft and back up the instance's `config/gnetum.json`. If you have no file yet, save your settings in Gnetum first.
2. In each map below, set the listed entries to the tested values. Merge entries into the existing maps. Preserve all other keys and settings.
3. Restart Minecraft. Check health, hunger, armor, air and a changing resource. Check the item name and action message while holding an item. If a row disappears or performance suffers, close the game and restore your backup.

| Map | Entry | enabled.value | pass |
| --- | --- | --- | --- |
| mapModdedElementsPre | gnetum_unknown | OFF | 1 |
| mapModdedElementsPost | gnetum_unknown | OFF | 3 |
| mapVanillaElements | gnetum:player_left | OFF | 2 |
| mapVanillaElements | gnetum:player_right | OFF | 2 |
| mapVanillaElements | minecraft:tool_highlight | OFF | 2 |
| mapVanillaElements | minecraft:record_overlay | OFF | 2 |
| mapVanillaElements | minecraft:chat_panel | OFF | 2 |

For example, the player-left entry inside `mapVanillaElements` looks like this.

```json
"gnetum:player_left": { "enabled": { "value": "OFF" }, "pass": 2 }
```

At 30 and 60 FPS the test HUD calculated the new values on the same render tick as each measured change. Screenshots confirmed that the rows were visible. We did not measure when each frame reached the monitor. Results may differ with other versions, platforms or mod combinations.
