Replace hearts and hunger icons with bars, put a number inside a bar or show a value on its own. Type `/jsb` to move and style your HUD while you play.
<br>

<span style="color:#d6a100">**AI usage disclaimer:** This mod was developed with AI-agent assistance using [this agent workflow](https://github.com/mahghuuuls/minecraft-1.12.2-mod-agent-workflow). The project owner reviewed the work during development.</span>

## Your first layout

Install the Forge JAR on your Minecraft 1.12.2 client. [Cleanroom](https://github.com/CleanroomMC/Cleanroom) is the supported runtime and includes [MixinBooter](https://www.curseforge.com/minecraft/mc-mods/mixin-booter). The basic HUD also works on standard Forge without MixinBooter. You can join a server without Just Some Bars.

In survival, health and its current value sit on the left. Hunger sits on the right. When you ride a horse or another mount that normally shows hearts, one Mount Health bar takes that spot. Dismount and hunger returns. Air appears when you need it. Four points of absorption show up as a gold heart with **+4** beside health.

Open `/jsb`, select a row and drag its group. Use the arrow keys for small adjustments. In **Layout**, use **Join** to move a row to another group and **Pin** to anchor the group to a screen corner. You can reorder rows and resize bars, icons and text.

**Show all** previews inactive rows with sample values. Press **Space** to hide the controls and again to bring them back. Choose **Save** to keep the layout.

## XP Level

With MixinBooter, the green level number stays centered when it's clear. If your bars cover it, the number moves beside the XP bar, first trying the right side and then the left. If neither side fits, Minecraft uses the original position.

Open **XP Level** in `/jsb` to choose **Left** or **Right**. If that side is blocked, the number can switch sides until the space clears. **Text size** and **Offset** apply only beside the XP bar. **Vanilla** restores Minecraft's original display. The preview works even when [No Vanilla XP](https://www.curseforge.com/minecraft/mc-mods/no-vanilla-xp) hides XP in play.

![XP Level controls and the green level number beside the XP bar](https://raw.githubusercontent.com/mahghuuuls/just-some-bars/main/docs/xp-level.png)

*The preview shows level 100. The number beside the XP bar is the player's actual level.*

## Make each row different

In **Style**, choose **Mode** to try a segmented health bar or put the number beside it. At 18 out of 20 health, **Text** can show `18`, `18/20`, `-2` or `90%` without changing the fill. **Digits** can shorten large values.

- **Display** lets you hide a row or choose **Show Original** to use the original game or mod display where available. Use **Bonus** to put absorption in a separate bar, overlay it on health or hide it.
- **Style** lets you mix five fills (Classic, Flat, Glossy, Smooth and Striped) with four frames (Classic, Minimal, RPG and Borderless). Set a look for the whole HUD or change individual bars. The gallery shows how the five fills look on the same layout.
- **Colors** can blend several colors along a bar or change the whole fill as its level drops.
- **Effects** and **Trail** control flashes and how lost health lingers after a hit. Reduce feedback or switch it off.

## Optional integrations

Stamina and mana come from the resource mods below. Each mod has its own installation requirements.

- [Just Another Stamina System](https://www.curseforge.com/minecraft/mc-mods/just-another-stamina-system) 1.4.0 and [Just Another Wizardry Mana System](https://www.curseforge.com/minecraft/mc-mods/just-another-wizardry-mana-system) 1.6.0 send their values to Just Some Bars. When a spell costs five mana and you have four, the mana bar can flash on refusal. The resource mod decides whether the action succeeds.
- [Just Another Food System](https://www.curseforge.com/minecraft/mc-mods/just-another-food-system) keeps its food display and removes the hunger row. With stamina and mana above the hotbar, the 1.2.0 timer can cover mana while riding or air underwater. In our 1.2.1 tests it cleared both but touched the food warning on foot. To move the timer to a corner, set `S:hudAnchor=bottom-right` in `config/jafs/jafs-client.cfg`.
- [Potion Core](https://www.curseforge.com/minecraft/mc-mods/potion-core) provides Magic Shielding. With MixinBooter, Just Some Bars shows positive shielding by default even when armor is hidden. To use the original shielding display, restore original armor too.
- With [Statusworks](https://www.curseforge.com/minecraft/mc-mods/statusworks) 1.6.0, use `/jsb statusworks` to select permitted pools, statuses, cooldowns and marks. For instance, a pack can offer a shield pool. Choose which entries to add, then save.

With the stamina and mana mods installed, stamina sits below mana. **Automatic** spacing holds their places when full bars fade out, so mana stays put as stamina refills. Turn off **Hide full** in Display to keep a bar visible. **Compact** closes gaps. **Fixed** reserves space for temporarily hidden rows.

## Modpacks and troubleshooting

To include armor and toughness in a pack layout, select each row in **Display** and choose **Show Bars**. Both start off and hide at zero. In **Defaults**, choose **Export as Modpack Defaults**. Copy the file from `config/justsomebars/exports/` to `config/justsomebars/pack.json`. Share only `pack.json` and restart the client to try the layout.

Pack updates apply to settings players have left alone. Players can reset rows or groups, or lock pack updates and enable new entries under **New**. See the [layout guide and examples](https://github.com/mahghuuuls/just-some-bars/blob/main/examples/layouts.md).

If [Gnetum](https://www.curseforge.com/minecraft/mc-mods/gnetum) 1.4.3 delays updates, try the [tested settings](https://github.com/mahghuuuls/just-some-bars/blob/main/examples/gnetum.md). They do not fix a separate issue where XP can appear instead of the horse jump meter, even with Just Some Bars removed.

Without MixinBooter, the XP level can sit behind the bars, and held-item names and action messages may overlap tall stacks. Selective control of Potion Core's shielding overlay also requires MixinBooter.

Type `/jsb diagnostics` to check why a row is missing. Turn diagnostics on to inspect values. You can copy a report without player names, file paths or live HUD values.

## For mod developers

Use the [Java API and examples](https://github.com/mahghuuuls/just-some-bars/tree/main/examples) to register resources, numeric values or custom fill and frame textures. Supply your own readings or let Just Some Bars read a player attribute available on the client. Your mod can also report confirmed shortages. Just Some Bars handles layout and drawing.

[Source](https://github.com/mahghuuuls/just-some-bars) | [Report an issue](https://github.com/mahghuuuls/just-some-bars/issues)
