package com.mahghuuuls.justsomebars.config;

import com.google.gson.JsonObject;
import com.mahghuuuls.justsomebars.api.v1.Style;
import com.mahghuuuls.justsomebars.core.HudGroups;
import com.mahghuuuls.justsomebars.core.SurvivalLayout;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.mahghuuuls.justsomebars.api.v1.Entry.Side.RIGHT;
import static com.mahghuuuls.justsomebars.api.v1.Registration.Display.*;
import static org.junit.jupiter.api.Assertions.*;

class HudFilesTest {
    private static final String MANA = "sample:mana";
    private static final String SHIELD = "sample:shield";
    private static final String BASE = "{'schema':1,'global':{'width':88},'groups':{'pools':{'anchor':'TOP_LEFT','x':7}},"
            + "'entries':{'sample:mana':{'group':'pools','fill':'sample:silk','height':15}}}";
    @TempDir Path dir;
    private final List<String> errors = new ArrayList<>();
    private final SurvivalLayout layout = new SurvivalLayout();
    private HudFiles files() { return new HudFiles(dir, errors::add); }

    private byte[] write(String name, String text) throws IOException {
        byte[] bytes = text.replace('\'', '"').getBytes(StandardCharsets.UTF_8);
        Files.write(dir.resolve(name), bytes);
        return bytes;
    }

    @Test void neverFlattensUntouchedDefaultsOrDropsUnknownFields() throws IOException {
        write("pack.json", BASE);
        write("player.json", "{'schema':1,'future':[null,{'enabled':true}],'entries':{'sample:mana':{'height':15,'future':9}}}");
        HudFiles first = files();
        Settings settings = first.load();
        assertEquals(Settings.Origin.PLAYER, settings.origin("entries", MANA, "height"));
        assertEquals(Settings.Origin.PACK, settings.origin("entries", MANA, "fill"));
        JsonObject draft = first.draft();
        draft.getAsJsonObject("entries").getAsJsonObject(MANA).addProperty("group", "right");
        first.save(draft);
        draft.addProperty("schema", 44);
        write("pack.json", BASE.replace("silk", "paper").replace("15", "24").replace("88", "120"));
        HudFiles restart = files();
        restart.load().apply(layout);
        assertEquals(120, layout.presentation.get(MANA).width);
        assertEquals(15, layout.presentation.get(MANA).height);
        assertEquals("sample:paper", layout.styles.selected(Style.Kind.FILL, MANA));
        assertEquals(9, restart.draft().getAsJsonObject("entries").getAsJsonObject(MANA).get("future").getAsInt());
        assertTrue(restart.draft().getAsJsonArray("future").get(0).isJsonNull());
        HudGroups.Frame frame = layout.groups.new Frame();
        frame.add(MANA, RIGHT, 1, 80, 15, 1);
        frame.place(320, 240, 39, 39);
        assertEquals(160, frame.box(MANA).left);
        assertTrue(errors.isEmpty(), errors.toString());
    }

    @Test void lockFreezesInheritedSettingsButAllowsPersonalEdits() throws IOException {
        write("pack.json", BASE);
        HudFiles files = files();
        Settings initial = files.load();
        JsonObject draft = files.draft();
        initial.lock(draft, Collections.singleton(MANA));
        files.save(draft);
        write("pack.json", BASE.replace("silk", "new").replace("88", "130").replace("7", "18"));
        HudFiles restart = files();
        Settings frozen = restart.load();
        frozen.apply(layout);
        assertEquals(Settings.Origin.LOCKED, frozen.origin("entries", MANA, "fill"));
        assertEquals("sample:silk", layout.styles.selected(Style.Kind.FILL, MANA));
        assertEquals(88, layout.presentation.get(MANA).width);
        assertEquals(HIDDEN, layout.owner(SHIELD, BARS));
        assertFalse(layout.pending(MANA));
        JsonObject edited = restart.draft();
        edited.getAsJsonObject("lock").getAsJsonObject("known").addProperty(SHIELD, true);
        JsonObject entries = new JsonObject(), personal = new JsonObject();
        personal.addProperty("width", 94);
        entries.add(MANA, personal);
        edited.add("entries", entries);
        restart.save(edited).apply(layout);
        assertEquals(94, layout.presentation.get(MANA).width);
        assertEquals(BARS, layout.owner(SHIELD, BARS));
        edited.remove("lock");
        restart.save(edited).apply(layout);
        assertEquals(94, layout.presentation.get(MANA).width);
        assertEquals(130, layout.presentation.get(SHIELD).width);
        assertEquals("sample:new", layout.styles.selected(Style.Kind.FILL, MANA));
    }

    @Test void invalidFieldsFallBackSeparatelyAndValidationDoesNotSave() throws IOException {
        write("pack.json", BASE);
        byte[] broken = write("player.json","{'schema':1,'entries':{'sample:mana':"
                + "{'width':-3,'color':'#broken','order':2,'height':30,'frame':'missing:style','text':'#ffeeaa'}}}");
        HudFiles files = files();
        files.validate(errors::add);
        assertEquals(2, errors.size());
        assertFalse(Files.exists(dir.resolve("pack.json.last-good")));
        assertTrue(errors.stream().anyMatch(e -> e.contains("player.json.entries.sample:mana.color")));
        assertTrue(errors.stream().anyMatch(e -> e.contains("player.json.entries.sample:mana.width")));
        files.load().apply(layout);
        assertEquals(88, layout.presentation.get(MANA).width);
        assertEquals(30, layout.presentation.get(MANA).height);
        assertNull(layout.styles.colors(MANA).fill);
        assertEquals(0xffffeeaa, layout.styles.colors(MANA).text);
        assertEquals("missing:style", layout.styles.selected(Style.Kind.FRAME, MANA));
        assertThrows(IOException.class, () -> files.save(files.draft()));
        assertArrayEquals(broken, Files.readAllBytes(dir.resolve("player.json")));
    }

    @Test void badPackUsesIndependentLastGoodAcrossRestarts() throws IOException {
        write("pack.json", BASE);
        write("player.json", "{'schema':1,'entries':{'sample:mana':{'height':18}}}");
        files().load();
        for (String invalid : new String[]{"{", "{'schema':2}", "{'schema':1,'schema':1}", "{schema:1}", "[]", "{}{}"}) {
            byte[] bytes = write("pack.json", invalid);
            files().load().apply(layout);
            assertEquals(88, layout.presentation.get(MANA).width);
            assertEquals(18, layout.presentation.get(MANA).height);
            assertArrayEquals(bytes, Files.readAllBytes(dir.resolve("pack.json")));
        }
        assertEquals(6, errors.size());
        Files.delete(dir.resolve("pack.json.last-good"));
        files().load().apply(layout);
        assertEquals(80, layout.presentation.get(MANA).width);
        assertEquals(18, layout.presentation.get(MANA).height);
    }

    @Test void iconDimensionsDoNotCollideWithVisibilityOrCoerceArrays() throws IOException {
        write("pack.json", "{'schema':1,'global':{'icon_size':14},'entries':{'sample:mana':"
                + "{'icon':false,'icon_size':11,'color':['#abcdef'],'owner':['HIDDEN']}}}");
        files().load().apply(layout);
        assertEquals(14, layout.presentation.get(SHIELD).iconSize);
        assertEquals(11, layout.presentation.get(MANA).iconSize);
        assertFalse(layout.presentation.get(MANA).icon);
        assertEquals(BARS, layout.owner(MANA, BARS));
        assertNull(layout.styles.colors(MANA).fill);
        assertEquals(2, errors.size());
    }

    @Test void missingPersonalGroupHonorsPackAndReportsItsSource() throws IOException {
        write("pack.json", BASE);
        byte[] raw = write("player.json", "{'schema':1,'entries':{'sample:mana':{'group':'typo','height':23}}}");
        HudFiles f = files();
        f.validate(errors::add);
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).contains("player.json.entries.sample:mana.group"));
        Settings resolved = f.load();
        assertEquals(Settings.Origin.PACK, resolved.origin("entries", MANA, "group"));
        resolved.apply(layout);
        HudGroups.Frame frame = layout.groups.new Frame();
        frame.add(MANA, RIGHT, 0, 80, 23, 1);
        frame.place(320, 240, 39, 39);
        assertEquals(7, frame.box(MANA).left);
        assertEquals(23, layout.presentation.get(MANA).height);
        assertArrayEquals(raw, Files.readAllBytes(dir.resolve("player.json")));
    }

    @Test void explicitHiddenAndLockSurviveCorruptSources() throws IOException {
        write("pack.json", BASE);
        write("player.json", "{'schema':1,'entries':{'justsomebars:armor':{'owner':'HIDDEN'}}}");
        HudFiles session = files();
        Settings loaded = session.load();
        JsonObject draft = session.draft();
        loaded.lock(draft, Collections.singleton(MANA));
        session.save(draft);
        String replacement = "{'schema':1,'entries':{'justsomebars:armor':{'owner':'BARS'}}}";
        write("pack.json", replacement);
        byte[] bad = write("player.json", "{");
        Settings recovered = files().load();
        recovered.apply(layout);
        assertTrue(recovered.locked());
        assertEquals(HIDDEN, layout.owner("justsomebars:armor", BARS));
        assertEquals(88, layout.presentation.get(MANA).width);
        assertArrayEquals(bad, Files.readAllBytes(dir.resolve("player.json")));
        write("pack.json", "{");
        files().load().apply(layout);
        assertTrue(layout.pending(SHIELD));
        assertEquals(88, layout.presentation.get(MANA).width);
        draft.remove("lock");
        write("player.json", draft.toString());
        files().load().apply(layout);
        assertFalse(layout.pending(SHIELD));
        assertEquals(HIDDEN, layout.owner("justsomebars:armor", BARS));
    }

    @Test void malformedStyleFallsThroughButUninstalledStyleIsRemembered() throws IOException {
        write("pack.json", BASE);
        write("player.json", "{'schema':1,'entries':{'sample:mana':{'fill':'test:../bad','frame':'test:missing'}}}");
        files().load().apply(layout);
        assertEquals("sample:silk", layout.styles.selected(Style.Kind.FILL, MANA));
        assertEquals("test:missing", layout.styles.selected(Style.Kind.FRAME, MANA));
        assertEquals(1, errors.size());
    }

    @Test void unresolvedGroupsCannotReplaceLastGoodOrMigrateOriginal() throws IOException {
        String valid = "{'schema':1,'entries':{'sample:mana':{'group':'left'}}}";
        byte[] original = write("player.json", valid);
        files().load();
        Path good = dir.resolve("player.json.last-good");
        write("player.json", valid.replace("left", "typo"));
        files().load();
        assertArrayEquals(original, Files.readAllBytes(good));
        write("player.json", "{");
        files().load().apply(layout);
        HudGroups.Frame frame = layout.groups.new Frame();
        frame.add(MANA, RIGHT, 0, 80, 12, 1);
        frame.place(320, 240, 39, 39);
        assertEquals(80, frame.box(MANA).left);
        byte[] legacy = write("player.json", valid.replace("left", "typo").replace("entries", "rows").replace("1", "0"));
        files().load();
        assertFalse(Files.exists(dir.resolve("player.json.v0.bak")));
        assertArrayEquals(legacy, Files.readAllBytes(dir.resolve("player.json")));
        assertArrayEquals(original, Files.readAllBytes(good));
    }

    @Test void validationResolvesPackRecoveryWithoutChangingAnyFileOrDraft() throws IOException {
        byte[] good = write("pack.json", BASE);
        write("player.json", "{'schema':1,'entries':{'sample:mana':{'group':'pools'}}}");
        HudFiles current = files();
        current.load();
        JsonObject draft = current.draft();
        byte[] corrupt = write("pack.json", "{");
        current.validate(errors::add);
        assertEquals(1, errors.size(), errors.toString());
        assertTrue(errors.get(0).startsWith("pack.json"));
        assertTrue(errors.get(0).contains("last good"));
        assertArrayEquals(corrupt, Files.readAllBytes(dir.resolve("pack.json")));
        assertArrayEquals(good, Files.readAllBytes(dir.resolve("pack.json.last-good")));
        assertEquals(draft, current.draft());
        current.load().apply(layout);
        assertEquals(88, layout.presentation.get(MANA).width);
    }

    @Test void corruptPersonalOrConcurrentEditsRemainUntouched() throws IOException {
        HudFiles f = files();
        f.load();
        JsonObject settings = f.draft();
        JsonObject global = new JsonObject();
        global.addProperty("width", 96);
        settings.add("global", global);
        f.save(settings);
        byte[] bad = write("player.json", "{bad");
        assertThrows(IOException.class, () -> f.save(settings));
        f.load().apply(layout);
        assertEquals(96, layout.presentation.get(MANA).width);
        assertThrows(IOException.class, () -> f.save(settings));
        assertArrayEquals(bad, Files.readAllBytes(dir.resolve("player.json")));
    }

    @Test void migrationRequiresAnExactBackupAndNeverOverwritesACollision() throws IOException {
        String old = BASE.replace("entries","rows").replace("schema':1","schema':0");
        byte[] original = write("player.json", old);
        Path backup = dir.resolve("player.json.v0.bak");
        Files.createDirectory(backup);
        files().load().apply(layout);
        assertEquals(80, layout.presentation.get(MANA).width);
        assertArrayEquals(original, Files.readAllBytes(dir.resolve("player.json")));
        assertTrue(errors.stream().anyMatch(e -> e.contains("migration failed")));
        Files.delete(backup);
        files().load().apply(layout);
        assertArrayEquals(original, Files.readAllBytes(backup));
        assertEquals(15, layout.presentation.get(MANA).height);
        assertFalse(new String(Files.readAllBytes(dir.resolve("player.json")), StandardCharsets.UTF_8).contains("rows"));
    }
}
