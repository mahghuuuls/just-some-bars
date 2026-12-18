# Just Some Bars 1.0.1 Java API

See [layout and optional loader notes](layouts.md) for the XP level, held-item, action message and Potion Core features that require MixinBooter. Cleanroom includes it.

To build JSB itself, place the Statusworks 1.6.0 development JAR in `dev-libs/statusworks-1.6.0-dev.jar` (SHA-256 `0f60dbd1930b3d0077d44e77311b9f741f2be5a520cd5eefd06ad4a96560b1ee`). This local compile and test dependency is excluded from JSB's packaged mod. It is optional for players and unnecessary when building a provider against JSB's API alone. See [Statusworks selection](layouts.md#statusworks-selection).

## Mana bridge example

Minecraft 1.12.2, Java 8, API generation 1. This example uses [Just Another Wizardry Mana System](https://www.curseforge.com/minecraft/mc-mods/just-another-wizardry-mana-system) as a model for registration, ownership and optional shortage feedback. Use your own mod ID, entry ID and draw hook in your integration.

Build with `gradlew build`. Compile [ManaBridge](provider/example/ManaBridge.java) with only `build/libs/justsomebars-1.0.1-api.jar` on the compile classpath. In a Forge project use `compileOnly files('libs/justsomebars-1.0.1-api.jar')`. Never ship that JAR or copy JSB classes into the addon. Install the full JSB mod on the client for paired testing. Use the dev JAR for an MCP development launch.

1. Keep the bridge on the physical client. In post-init call `bridge.connect(Loader.isModLoaded("justsomebars"), this::readMana, icon)`. Use a standalone namespaced texture path or null. The sample checks the stable generation method before loading v1. An older mod with no probe keeps native control.
2. Read the current synchronized player profile each time. Return null until ready, then a Mana with finite current and positive maximum. Zero is a real reading. Clear the provider's cached state on disconnect, world change and respawn. No server messages or gameplay changes belong in a reader.
3. Keep one accepted registration for `jawms:mana`. Check `bridge.useNative()` in the normal native draw hook after Forge Pre ALL on every frame. True means follow the existing JAWMS display settings. False suppresses only that indicator. Use the Chat event before JSB draws in Post ALL. Preserve the existing ManaHudRenderEvent. Never gate spell logic or event delivery on rendering.
4. Keep the registration across ordinary reconnects. Call `bridge.close()` on permanent removal, outside overlay callbacks. Register and release on the client thread. Mid-pass changes take effect at the next pass. Do not reconnect on every draw.
5. Use a stable namespaced ID outside the reserved justsomebars namespace. Include VALUE in supported modes as the safe fallback. The preferred mode must be supported. Segmented entries accept 2 through 38 segments. Default order increases away from the hotbar. Providers recommend appearance. JSB handles drawing.

Just Some Bars draws eligible survival and adventure readings. Pending, absent, failed, rejected and released readings leave control with the companion. The example hides full mana, reserving its place. See [saved layout files](layouts.md) for player overrides, pack defaults and recovery. Keep shortage delivery independent of drawing. Never infer it from balance or chat. Before a compatibility claim, test a precise client and server pair, including no JSB, first sync, zero, hidden GUI, alternative display settings, respawn, reconnect and targeted server refusals.

## Player attributes

Inside your optional client bridge, register once at post-init or later. This example shows the effective movement speed attribute on a scale from 0 to 0.2. The bounds affect only the display. Replace `sample` with your mod ID.

```java
Entry speed = new Entry("sample:speed", "Speed", null,
        java.util.EnumSet.of(Entry.Mode.VALUE, Entry.Mode.INSIDE),
        Entry.Mode.INSIDE, Entry.Side.LEFT, 20, 0x52C7A5, 10);
Registration handle = Hud.attribute(1, "sample", speed, "generic.movementSpeed", 0D, 0.2D);
```

Use `Entry`, `Hud` and `Registration` from `com.mahghuuuls.justsomebars.api.v1`. Check `handle.result()` and retain an accepted handle. Omit both bounds for a numeric reading. The attribute must be visible on the client. If it is absent, the row has no reading. Your mod handles any synchronization it needs.

## Confirmed shortages

On the client thread, after a profile is synchronized, bind one callback to that specific player, world, connection and resource. Use `LongPredicate notify = bridge.bindShortages();` with the optional example, or `Feedback feedback = handle.feedback();` with the feedback-capable v1 API. The sample isolates older generation-one installations. A missing extension keeps the mana display working and returns false on notification.

Call `notify.test(sequence)` or `feedback.confirmedShortage(sequence)` only for an authoritative mana refusal delivered to this player. Send strictly increasing nonnegative long IDs in order. A fresh refusal returns true even when no flash is visible. Never resend because of a false result. A held cast can produce distinct attempts. Ignore successes, cooldowns, tier restrictions, unavailable profiles, seal failures, other vetoes and price inquiries.

Keep the callback with its original synchronization context. On world change, respawn or disconnect invalidate the old profile and queued messages, then wait for fresh data before binding again. A delayed packet must carry or otherwise preserve its original association. Merely calling bindShortages on packet arrival can mislabel an old packet as current. Schedule delivery on the client thread. An older server without negotiated support must receive no extra request.

The default shortage highlight lasts 300 ms. Separate resources do not share the 750 ms minimum interval between starts. Replays never restart it. A confirmed refusal can reveal a full resource temporarily. The optional cosmetic calls `request(Feedback.Effect.FLASH)`, `PULSE` and `FADE` do not reveal a hidden resource. Never substitute them for a shortage notification.

## Spacing and food ownership

The optional last Entry constructor argument, reserveWhenHidden, recommends whether Automatic spacing keeps a slot while a resource temporarily fades. The earlier constructors default to true. Fixed reserves available slots and Compact closes them. Per-entry choices take precedence. Explicitly hidden, absent, released and native entries reserve no JSB slot. In the default groups lower order numbers are closer to the hotbar. Other groups follow their anchor and growth direction. Use 10 for stamina and 20 for mana. Saved order wins a tie with a suggestion. Remaining ties use the namespaced ID.

A client replacing hunger can call `FoodClaim claim = Hud.claimFood(1, "examplemod");` after both mods initialize. Check `claim.active()` for ownership and call `claim.close()` on removal. An active claim does not guarantee that JSB manages the current frame. Keep this optional extension behind a linkage guard on older builds. JSB skips its hunger replacement while claimed. Providers keep drawing their own food UI.

JAFS needs no API call. JSB detects it and hides hunger without changing saved preferences. When JAFS cancels FOOD and reserves exactly ten pixels above the starting height, JSB reuses that space only if the height is unchanged when layout begins.

## Optional markers and damage trails

A shield provider can return `Reading.resource(points, capacity).withDamageTrail().withThreshold(40, 0xffcc44)`. Repeat the recommendations on each snapshot. A new reading without a threshold removes the marker. The position is in the same units as the value, so `Reading.scaled(temperature, -20, 80).withThreshold(50, 0xff6600)` places it at 70%. Nonfinite and out-of-range positions omit the marker. A reading has at most one marker. The last call wins.

Only recommend trails for loss-bearing pools. Leave ordinary mana and stamina spending unmarked. Crossing a threshold has no gameplay or shortage effect. Guard these optional methods for older v1 builds that lack them, for example by catching NoSuchMethodError around only these calls and returning the base reading.

## Client style registration

Register once per launch on the client thread after initialization. No resource reader is needed. Keep the call in an optional client bridge and guard older v1 builds that lack the Style class or registration method.

```java
Registration.Result fill = Hud.registerStyle(1, "sample", new Style(
    Style.Kind.FILL, "sample:silk", "Silk", "sample:textures/gui/silk.png"));
Registration.Result frame = Hud.registerStyle(1, "sample", new Style(
    Style.Kind.FRAME, "sample:brass", "Brass", "sample:textures/gui/brass.png"));
```

Use stable namespaced IDs and standalone PNGs under assets/sample. The first accepted ID per kind wins. Supply a horizontally repeatable 16x8 fill or a 9x9 frame with a transparent center and four-pixel corners. The renderer stretches only the center row and column of the frame edges. White accepts the full tint. Darker pixels shade it. Keep text and numbers out of the image.

Registration accepts a description independently of PNG availability. Resource packs can replace either path. Missing or unreadable textures and wrong dimensions temporarily resolve to Classic. If Classic also fails, a plain tinted fill or no border keeps the value visible. Reload resources after correcting the image.
