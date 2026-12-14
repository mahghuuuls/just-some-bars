# Just Some Bars layout files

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

- Use TOP_LEFT, TOP_CENTER, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, HOTBAR_LEFT or HOTBAR_RIGHT. Positive offsets move right and down in scaled GUI pixels. Offsets range from −32767 to 32767. The built-in group names are `left` and `right`. Independent groups can overlap. Choose distinct offsets for groups sharing an anchor.
- Growth is UP or DOWN. Lower order numbers go first. An explicit order takes precedence over a tied suggestion. Remaining ties use the entry ID. A compact group of ratings shares one row.
- Global and entry dimensions are `width`, `height` (minimum 9), `icon_size` (minimum 1), `text_percent` (minimum 1) and `gap` (minimum 0). Maximum 32767. Entry settings override global values. The independent per-entry flag `icon` accepts true or false. Spacing accepts AUTOMATIC, COMPACT and FIXED.
- Choose a `fill` or `frame` by namespaced ID. Set per-entry `color`, `background`, `border` and `text` in #RRGGBB or #AARRGGBB. The first pair in eight-digit colors controls opacity. Use `owner` BARS, ORIGINAL or HIDDEN where supported.
- Edits to one field preserve other fields. A personal value equal to a pack value still counts as an override. Remove the personal field to resume inheritance. Unavailable entries retain their settings. The optional player lock stores inherited defaults separately from edits and holds back newly discovered entries.
- Keep unknown keys when editing. An invalid field falls back independently. Unreadable or unsupported documents fall back to the source's `.last-good` copy or the built-in layer. Repair the source and restart before saving. A schema 0 JSB development document using `rows` is converted to `entries` only after an exact `.v0.bak` backup. This does not import Classic Bars Legacy files.
