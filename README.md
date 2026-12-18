# Just Some Bars

A client-side HUD editor for Minecraft 1.12.2. Replace the survival display, group bars around the hotbar and draw resources supplied by other mods. Each player keeps a local layout. The server can omit Just Some Bars.

[Player guide](MOD-PAGE.md) | [Layout files](examples/layouts.md) | [Java integration](examples/README.md) | [Changelog](CHANGELOG.md) | [MIT license](LICENSE) | [Third-party notices](THIRD-PARTY-NOTICES.md)

## Using the mod

Install `justsomebars-1.0.1.jar` on the client. Open `/jsb` in a world. Use `/jsb diagnostics` to check registration, visibility and spacing. Mount Health replaces the usual mount hearts with a single row. Choose Show Original for that row to keep the hearts. The player guide covers optional integrations and the features that use MixinBooter.

With MixinBooter, the XP level moves beside the experience bar when the HUD covers it. Cleanroom includes MixinBooter. Open **XP Level** in `/jsb` to [choose a side, change text size or adjust the offset](examples/layouts.md#xp-level).

## Sharing a layout

Choose **Defaults** and **Export as Modpack Defaults**. Review the export under `config/justsomebars/exports/` and distribute it as `config/justsomebars/pack.json`. Keep `player.json` and `notices.json` local. For example, this pack shows armor and toughness when positive.

```json
{
  "schema": 1,
  "entries": {
    "justsomebars:armor": { "owner": "BARS" },
    "justsomebars:toughness": { "owner": "BARS" }
  }
}
```

## Building and extending

Use the Gradle wrapper with JDK 25 and the Java 8 toolchain. The build needs the [Statusworks](https://www.curseforge.com/minecraft/mc-mods/statusworks) 1.6.0 development JAR at `dev-libs/statusworks-1.6.0-dev.jar`. See the [local dependency and API guide](examples/README.md) for its checksum and a provider example. The development JAR is optional at play time and excluded from the distribution.

Run `gradlew.bat build` on Windows or `./gradlew build` on Linux. The normal mod JAR and the separate compile-only API JAR appear under `build/libs/`. Use mod ID `justsomebars` for optional client integration. Keep resource state, gameplay decisions and network synchronization in the provider.
