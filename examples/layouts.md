# Just Some Bars layout files

If bars lag or flashes arrive late with Gnetum 1.4.3, see the [optional Gnetum workaround](gnetum.md).

Cleanroom includes MixinBooter. On standard Forge, Just Some Bars can run without it. Without MixinBooter, the XP level stays in its original position, where bars can cover it. Held-item names and action messages stay at their native heights and may overlap taller stacks. Selective takeover of Potion Core's Magic Shielding overlay is also unavailable.

The editor may save `defaultX: true` when you move a default group vertically. This keeps the center gap while allowing a pack to set the horizontal position later. An explicit `x` takes precedence. Older group transforms without either field keep their zero horizontal offset.

Open `/jsb` to preview your HUD. Click a bar or use the row selector. In Layout, consecutive arrow movements on one group form a single Undo step, even if you change direction. Clicking or using another command ends that step.

In Display, Style, Colors, Effects and Trail, an asterisk marks a personal choice. Right-click a setting to clear it. The row selector on these tabs includes hidden entries. In Style, change Scope to edit default textures. Existing row overrides stay in place. Use Space to see the whole HUD.

Colors accepts hex values and swatches. Fixed maps the gradient across the whole track. Stretched fits it to the visible fill. Dynamic colors the entire fill according to its level. Select a stop to change its position or color. Choose Smooth for interpolation or Stepped for hard thresholds. In Effects, try a preview on the small sample. Normal, Reduced and Off apply globally and preserve individual choices. A preview never sends a gameplay request.

## XP Level

Open `/jsb` and choose **XP Level**. The preview uses level 100 even when you have no XP. It does not change your level. **Save** applies all tabs and closes the editor.

- **Automatic** keeps the original number when it is clear. If HUD rows cover it, the number moves to the right of the XP bar, then to the left if needed. A temporarily hidden row still counts while its space is reserved.
- **Left** and **Right** prefer that side even when the center is clear. If the number would cover a HUD row, the offhand slot or the attack indicator, it tries the opposite side. Your preference returns when space opens up. If neither side fits, Minecraft draws the original number, which may be obscured.
- **Vanilla** keeps Minecraft's original size and position. The side settings stay in your draft.

**Text size** accepts 75 to 150 percent of the global HUD label size. At GUI scale 1 the digits stay at least as large as Minecraft's original digits. **Offset** accepts -12 to +12 GUI pixels. Zero centers the number vertically on the strip. Positive values move it down. Both settings apply only beside the XP bar.

Right-click a setting to inherit its default. **Reset all 3** restores the built-in XP settings. **Use pack XP** restores the pack's choices when available. Neither resets other rows or changes earned experience. Choose **Discard** to leave without saving.

For a pack that prefers the left side and raises the level by two pixels, use these optional fields in `pack.json`. Existing layouts need no changes.

```json
{
  "schema": 1,
  "global": {
    "xp_position": "LEFT",
    "xp_text_percent": 100,
    "xp_offset_y": -2
  }
}
```

The built-in values are `AUTOMATIC`, `100` and `0`. Valid positions are `AUTOMATIC`, `LEFT`, `RIGHT` and `VANILLA`. Use whole numbers for the size and offset.

## Local diagnostics

Use `/jsb diagnostics` or the Diagnostics button in Layout. Opening the panel leaves the switch alone. Turn it on to inspect the current editor frame, then use the arrows to select an entry. The switch resets when Minecraft closes. Warnings remain available while it is off.

A full bar can be hidden and still reserve space. Compare Automatic and Compact in Display. A draw means JSB submitted that row. Other mods may cover it later. Original means JSB leaves drawing to its owner. A provider can be registered while its resource is absent or pending.

**Copy Diagnostic Report** replaces the clipboard only when pressed. The report includes recognized mod identifiers and versions, setting sources, registration and draw results, spacing and fallback categories. It excludes live values, arbitrary labels, raw errors, player and server details and file paths. Review the clipboard before sharing. Nothing is sent by the editor.

## File settings

Minecraft 1.12.2 loads two optional UTF-8 JSON files from `config/justsomebars/` when the client starts. Use `pack.json` for distributed defaults and `player.json` for personal changes. Close the game before manual edits. Missing files use the next available layer.

An example personal layout moves two registered bars to the top left. Substitute the IDs from the provider you use.

```json
{
  "schema": 1,
  "global": { "spacing": "AUTOMATIC" },
  "groups": {
    "pools": { "anchor": "TOP_LEFT", "growth": "DOWN", "x": 9, "y": 12 }
  },
  "entries": {
    "sample:stamina": { "group": "pools", "order": 1 },
    "sample:mana": { "group": "pools", "order": 2, "width": 72, "color": "#269BFF" }
  }
}
```

- Use TOP_LEFT, TOP_CENTER, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, HOTBAR_LEFT or HOTBAR_RIGHT. Positive offsets move right and down in scaled GUI pixels. Offsets range from -32767 to 32767. The built-in group names are `left` and `right`. Independent groups can overlap. Choose distinct offsets for groups sharing an anchor.
- Growth is UP or DOWN. Lower order numbers go first. An explicit order takes precedence over a tied suggestion. Remaining ties use the entry ID. A compact group of ratings shares one row.
- Global and entry dimensions are `width`, `height` (minimum 9), `icon_size` (minimum 1), `text_percent` (minimum 1) and `gap` (minimum 0). Maximum 32767. Entry settings override global values. The independent per-entry flag `icon` accepts true or false. Spacing accepts AUTOMATIC, COMPACT and FIXED.
- Choose a `fill` or `frame` by namespaced ID. Set per-entry `color`, `background`, `border` and `text` in #RRGGBB or #AARRGGBB. The first pair in eight-digit colors controls opacity. Use `owner` BARS, ORIGINAL or HIDDEN where supported.
- Edits to one field preserve other fields. A personal value equal to a pack value still counts as an override. Remove the personal field to resume inheritance. Unavailable entries retain their settings. The optional player lock stores inherited defaults separately from edits and holds back newly discovered entries.
- Global `feedback` accepts NORMAL, REDUCED or OFF. Global `absorption` accepts BESIDE, SEPARATE, OVERLAY or HIDDEN.
- Each entry accepts `tint` (SOLID, FIXED, STRETCHED or DYNAMIC), `stepped` (boolean) and `stops` such as `"0=#FF0000,50=#FFFF00,100=#00FF00"`. Use two or more distinct whole percentages from 0 through 100. Solid uses `color`.
- Set `always` to show a zero rating or full air. `hideFull` controls provider visibility at maximum. `flash`, `pulse`, `fade`, `marker` and `trail` are independent booleans. `intensity` and `trailOpacity` use percentages. `holdMs` starts at zero and `durationMs` at one. `trailStyle` accepts SHRINK, FADE or BOTH. `trailColor` uses RGB.
- Keep unknown keys when editing. An invalid field falls back independently. Unreadable or unsupported documents fall back to the source's `.last-good` copy or the built-in layer. Repair the source and restart before saving. A schema 0 JSB development document using `rows` is converted to `entries` only after an exact `.v0.bak` backup. This does not import Classic Bars Legacy files.

## Defaults in the HUD editor

Open `/jsb`, select a row, then choose **Defaults**. With a pack installed, click **Reset source** to switch between the pack and Just Some Bars. Reset Entry affects that row. Reset Group affects the selected group's placement and its current members. Reset All Appearance restores styles, colors and effects across the HUD while preserving layout. Reset Everything asks before previewing the entire HUD and keeps your lock choice. Use Undo to reverse a change, Discard to leave without saving, or Save to apply it.

Lock pack updates to freeze the inherited layer. New providers wait under **New** without taking space. Enable one there, or unlock to follow pack updates again. A reset to the pack while locked takes the current pack values for the chosen scope. A built-in reset records exceptions in `player.json` under `builtins`. Returning to pack defaults clears the corresponding exceptions. Notification receipts live in `notices.json`.

**Validate Configuration** reads the files on disk and reports errors without saving. **Export as Modpack Defaults** writes a new schema 1 file under `config/justsomebars/exports/` using the current draft. Review it and distribute it as `config/justsomebars/pack.json`. Leave personal files and notification receipts out of the pack.

## Statusworks selection

Use **Statusworks** on Layout or type `/jsb statusworks`. Search by name, kind or ID. Choose Add, then Edit to style the row. Choose Remove to give it back to Statusworks. Back to editor keeps the draft. Save applies it. To enter an ID before the server is ready, select its kind and type the exact ID, then press Add ID. Unknown and restricted entries remain unavailable. No shield is selected by default.

Icons sit beside the bar on the same edge as other HUD icons. **Display > Text above** defaults to Off. Turn it on for an individual entry to show its full caption above the bar. With it off, entries without artwork, mark targets and paused timers keep identifying text alongside the bar. An indicator with no numeric reading retains its text. Right-click the setting to inherit the pack choice.

Each key starts with `justsomebars:sw/`, followed by the kind (pool, status, cooldown or mark), a slash and the complete definition ID. For example, a pack can supply the following defaults.

```json
{
  "schema": 1,
  "entries": {
    "justsomebars:sw/pool/example:ward": {"selected": true, "mode": "INSIDE"},
    "justsomebars:sw/cooldown/example:dash": {"selected": true, "group": "right", "textAbove": true}
  }
}
```

The provider must permit the definition. An inactive entry leaves no gap. Zero is still a value. Timers use seconds and only use proportional fill with a matching total. Multiple marks share their definition's settings. Only the live screen knows the people involved. Paused and untimed examples on Display are temporary.
