package com.mahghuuuls.justsomebars.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mahghuuuls.justsomebars.core.SurvivalLayout;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class DefaultsTest {
    @TempDir Path root;
    private final SurvivalLayout live = new SurvivalLayout();
    private static final String MANA = "sample:mana";

    @Test void diagnosticCopyIdentifiesSyntheticMountAndNoFrame() {
        com.mahghuuuls.justsomebars.core.HudTrace trace = new com.mahghuuuls.justsomebars.core.HudTrace();
        String id = SurvivalLayout.MOUNT;
        trace.includeVanilla();
        trace.missing(id);
        assertTrue(trace.rows.get(id).registered);
        assertEquals("NO_FRAME", trace.rows.get(id).reason.name());
        trace.record(id, "minecraft", com.mahghuuuls.justsomebars.api.v1.Reading.resource(30, 60),
                com.mahghuuuls.justsomebars.api.v1.Registration.Display.BARS,
                com.mahghuuuls.justsomebars.core.HudTrace.Rule.AVAILABLE,
                com.mahghuuuls.justsomebars.core.HudTrace.Reason.SAMPLE);
        trace.drawn(id);
        trace.finish(null);
        assertTrue(trace.hasSamples());
        StringBuilder report = new StringBuilder();
        DiagnosticReport.copy(trace, reload(), Collections.emptyMap(), Collections.emptyList(), false, report::append);
        assertTrue(report.toString().contains(" samples"));
        assertTrue(report.toString().contains("mount_health registered"));
        assertTrue(report.toString().contains("result=SAMPLE"));
    }

    @Test void mountingNeverAliasesHungerDuringEditingAndPackExport() throws Exception {
        LayoutDraft d = reload();
        String mount = SurvivalLayout.MOUNT, food = SurvivalLayout.HUNGER;
        d.set(food, "mode", "BAR");
        d.set(mount, "mode", "INSIDE");
        d.assign(mount, "left");
        assertEquals("left", d.preview.groups.groupOf(mount, com.mahghuuuls.justsomebars.api.v1.Entry.Side.RIGHT));
        d.undo();
        assertEquals("right", d.preview.groups.groupOf(mount, com.mahghuuuls.justsomebars.api.v1.Entry.Side.RIGHT));
        d.redo();
        d.apply(live);
        d = reload();
        assertEquals("left", d.value(mount, "group", ""));
        assertEquals("right", d.value(food, "group", "right"));
        String exported = new String(Files.readAllBytes(root.resolve("exports").resolve(d.export())), UTF_8);
        d.reset(LayoutDraft.Scope.ENTRY, mount, "left", id -> "left", false);
        assertEquals("-", d.value(mount, "mode", "-"));
        assertEquals("BAR", d.value(food, "mode", "-"));
        write("player", "{'schema':1}");
        write("pack", exported);
        d = reload();
        assertEquals("INSIDE", d.value(mount, "mode", ""));
        assertEquals("BAR", d.value(food, "mode", ""));
        assertEquals("left", d.value(mount, "group", ""));
    }

    @Test void lockedBeforeMountSupportPreservesHeartsUntilEnabled() throws Exception {
        String id = SurvivalLayout.MOUNT;
        LayoutDraft d = reload();
        d.toggleLock(Collections.emptyList());
        d.apply(live);
        assertFalse(reload().preview.pending(id));
        JsonObject player = new JsonParser().parse(new String(Files.readAllBytes(root.resolve("player.json")), UTF_8))
                .getAsJsonObject();
        player.getAsJsonObject("lock").getAsJsonObject("known").remove(id);
        write("player", player.toString());
        d = reload();
        assertTrue(d.preview.pending(id));
        d.enable(id);
        d.set(id, "owner", "HIDDEN");
        d.apply(live);
        d = reload();
        assertFalse(d.preview.pending(id));
        assertEquals("HIDDEN", d.value(id, "owner", ""));
        assertEquals("BARS", d.value(SurvivalLayout.HUNGER, "owner", "BARS"));
    }

    @Test void statusSelectionsSurviveHistoryLockExportAndReloadWithoutInstances() throws Exception {
        String pool = "justsomebars:sw/pool/demo:twin";
        String mark = "justsomebars:sw/mark/demo:twin";
        LayoutDraft d = reload();
        d.set(pool, "selected", "true");
        assertFalse(d.preview.presentation.get(pool).textAbove);
        d.set(pool, "textAbove", "true");
        d.set(pool, "color", "#123456");
        d.set(mark, "selected", "true");
        d.undo();
        assertEquals(Collections.singleton(pool), d.preview.selections);
        d.redo();
        d.toggleLock(Collections.emptyList());
        d.apply(live);
        assertEquals(2, reload().preview.selections.size());
        Path exported = root.resolve("exports").resolve(d.export());
        String json = new String(Files.readAllBytes(exported), UTF_8);
        assertFalse(json.contains("lock"));
        assertFalse(json.contains("participant"));
        write("player", "{'schema':1}");
        write("pack", json);
        LayoutDraft imported = reload();
        assertEquals(2, imported.preview.selections.size());
        assertEquals("#123456", imported.value(pool, "color", ""));
        assertTrue(imported.preview.presentation.get(pool).textAbove);
        assertFalse(imported.preview.presentation.get(mark).textAbove);
        imported.set(pool, "textAbove", "false");
        assertFalse(imported.preview.presentation.get(pool).textAbove);
        imported.undo();
        assertTrue(imported.preview.presentation.get(pool).textAbove);
        assertEquals("", imported.value(mark, "color", ""));
        imported.set(pool, "selected", "false");
        assertEquals(Collections.singleton(mark), imported.preview.selections);
        imported.set(pool, "selected", null);
        assertEquals(2, imported.preview.selections.size());
    }
    private static final String PACK = "{'schema':1,'groups':{'right':{'x':3}},'global':{'frame':'art:steel'},"
            + "'entries':{'sample:mana':{'group':'right','fill':'art:wave','color':'#000099','order':4},"
            + "'sample:new':{'order':8}}}";

    private void write(String name, String data) throws Exception {
        Files.write(root.resolve(name + ".json"), data.replace((char) 39, '"').getBytes(UTF_8));
    }

    private LayoutDraft reload() {
        HudFiles files = new HudFiles(root, msg -> {});
        files.load().apply(live);
        return new LayoutDraft(files);
    }

    @Test void lockedUpdatesReceiptsAndPortableView() throws Exception {
        write("pack", PACK);
        write("player", "{'schema':1,'history':[5],'entries':{'sample:mana':{'private':true}}}");
        LayoutDraft d = reload();
        d.set(MANA, "order", "4");
        d.toggleLock(Collections.singleton(MANA));
        d.apply(live);
        write("pack", PACK.replace("wave", "water").replace("4", "6"));
        d = reload();
        assertEquals("art:wave", d.value(MANA, "fill", ""));
        assertTrue(live.pending("sample:new"));
        for (int i = 0; i < 3; i++) {
            HudFiles files = new HudFiles(root, msg -> fail(msg));
            assertEquals(i == 0, files.firstNotice(Collections.singleton("sample:new")));
        }
        byte[] before = Files.readAllBytes(root.resolve("player.json"));
        String json = new String(Files.readAllBytes(root.resolve("exports").resolve(d.export())), UTF_8);
        assertArrayEquals(before, Files.readAllBytes(root.resolve("player.json")));
        JsonObject result = new JsonParser().parse(json).getAsJsonObject();
        assertEquals(1, result.get("schema").getAsInt());
        assertFalse(json.matches("(?s).*(history|private|lock|HIDDEN|notices).*"));
        assertTrue(json.contains("art:wave"));
        d.enable("sample:new");
        d.apply(live);
        d = reload();
        assertFalse(live.pending("sample:new"));
        d.set("sample:new", "owner", "HIDDEN");
        d.toggleLock(Collections.emptyList());
        d.apply(live);
        d = reload();
        assertEquals("4", d.value(MANA, "order", ""));
        assertEquals("art:water", d.value(MANA, "fill", ""));
        assertEquals("HIDDEN", d.value("sample:new", "owner", ""));
        Files.delete(root.resolve("player.json"));
        write("pack", json.replace("#000099", "#FFAABB").replace("\"x\": 3", "\"x\": 13"));
        d = reload();
        assertFalse(d.locked());
        assertEquals("#FFAABB", d.value(MANA, "color", ""));
        assertEquals(13, live.groups.get("right").x);
    }

    @Test void eachScopeIsReversibleAndDoesNotTouchOtherGroupsOrUnknownFields() throws Exception {
        write("pack", PACK);
        for (LayoutDraft.Scope scope : LayoutDraft.Scope.values()) {
            write("player", "{'schema':1,'groups':{'right':{'x':22}},'entries':{"
                    + "'sample:mana':{'fill':'art:mine','order':9,'future':true},'other:id':{'order':7}}}");
            LayoutDraft d = reload();
            d.reset(scope, MANA, "right", id -> id.equals(MANA) ? "right" : "left", false);
            assertEquals("-", d.value(MANA, "fill", "-"));
            assertEquals(scope == LayoutDraft.Scope.APPEARANCE ? "9" : "-", d.value(MANA, "order", "-"));
            assertEquals(scope == LayoutDraft.Scope.EVERYTHING ? "-" : "7", d.value("other:id", "order", "-"));
            assertEquals(scope == LayoutDraft.Scope.GROUP || scope == LayoutDraft.Scope.EVERYTHING
                    ? 1 : 22, d.preview.groups.get("right").x);
            d.undo();
            assertEquals("art:mine", d.value(MANA, "fill", "-"));
            assertEquals("art:mine", reload().value(MANA, "fill", "-"));
            d.redo();
            d.apply(live);
            d = reload();
            assertEquals("-", d.value(MANA, "fill", "-"));
            assertEquals("true", d.value(MANA, "future", "-"));
            d.reset(scope, MANA, "right", id -> "right", true);
            assertEquals("art:wave", d.value(MANA, "fill", "-"));
        }
    }

    @Test void absentProviderDoesNotBelongToLeftUnlessAssigned() throws Exception {
        write("player", "{'schema':1,'entries':{'sample:mana':{'order':7,'color':'#FF0000'},"
                + "'sample:other':{'group':'left','order':5}}}");
        LayoutDraft d = reload();
        d.reset(LayoutDraft.Scope.GROUP, "justsomebars:health", "left", id -> null, false);
        d.apply(live);
        LayoutDraft restored = reload();
        assertEquals("7", restored.value(MANA, "order", ""));
        assertEquals("#FF0000", restored.value(MANA, "color", ""));
        assertEquals("-", restored.value("sample:other", "order", "-"));
        assertEquals("right", live.groups.groupOf(MANA, com.mahghuuuls.justsomebars.api.v1.Entry.Side.RIGHT));
    }

    @Test void damagedMasksFallBackIndependentlyAndCanBeCleared() throws Exception {
        write("pack", PACK);
        write("player", "{'schema':1,'builtins':{'entries':{'sample:bad':5,'sample:new':{'order':true},"
                + "'sample:mana':{'fill':'true','order':true}}}}");
        LayoutDraft d = reload();
        java.util.List<String> messages = d.validate();
        assertTrue(messages.stream().anyMatch(s -> s.contains("player.json.builtins.entries.sample:bad")));
        assertTrue(messages.stream().anyMatch(s -> s.contains("player.json.builtins.entries.sample:mana.fill")));
        assertEquals("art:wave", d.value(MANA, "fill", ""));
        assertEquals("-", d.value(MANA, "order", "-"));
        assertEquals("-", d.value("sample:new", "order", "-"));
        d.set(MANA, "order", null);
        assertEquals("4", d.value(MANA, "order", "-"));
    }

    @Test void explicitHiddenIsPortableWhilePendingIsNot() throws Exception {
        write("pack", PACK);
        LayoutDraft d = reload();
        d.toggleLock(Collections.singleton(MANA));
        d.set(MANA, "owner", "HIDDEN");
        assertTrue(d.preview.pending("sample:new"));
        String json = new String(Files.readAllBytes(root.resolve("exports").resolve(d.export())), UTF_8);
        JsonObject entries = new JsonParser().parse(json).getAsJsonObject().getAsJsonObject("entries");
        assertEquals("HIDDEN", entries.getAsJsonObject(MANA).get("owner").getAsString());
        assertFalse(entries.getAsJsonObject("sample:new").has("owner"));
    }

    @Test void lockedResetCanOptIntoUpdatedStyleOnly() throws Exception {
        write("pack", PACK);
        LayoutDraft d = reload();
        d.toggleLock(Collections.singleton(MANA));
        d.apply(live);
        write("pack", PACK.replace("wave", "water").replace("4", "6"));
        d = reload();
        d.reset(LayoutDraft.Scope.APPEARANCE, MANA, "right", id -> "right", true);
        d.apply(live);
        d = reload();
        assertTrue(d.locked());
        assertEquals("art:water", d.value(MANA, "fill", ""));
        assertEquals("4", d.value(MANA, "order", ""));
    }

    @Test void xpHistoryPackUpdateLockAndExport() throws Exception {
        String pack = "{'schema':1,'global':{'xp_position':'LEFT','xp_offset_y':-4,'xp_text_percent':90}}";
        write("pack", pack);
        LayoutDraft d = reload();
        assertEquals(-4, d.preview.xp.offset);
        d.set(null, "xp_offset_y", "-7");
        d.undo();
        assertEquals(-4, d.preview.xp.offset);
        d.redo();
        d.apply(live);
        write("pack", pack.replace("90", "120"));
        d = reload();
        assertEquals(120, live.xp.percent);
        assertEquals(-7, live.xp.offset);
        d.toggleLock(Collections.emptyList());
        d.set(MANA, "order", "5");
        d.apply(live);
        write("pack", pack.replace("90", "150"));
        d = reload();
        assertEquals(120, live.xp.percent);
        d.resetXp(false);
        assertEquals(100, d.preview.xp.percent);
        assertEquals("5", d.value(MANA, "order", ""));
        d.resetXp(true);
        assertEquals(150, d.preview.xp.percent);
        assertEquals(-4, d.preview.xp.offset);
        String json = new String(Files.readAllBytes(root.resolve("exports").resolve(d.export())), UTF_8);
        JsonObject exported = new JsonParser().parse(json).getAsJsonObject().getAsJsonObject("global");
        assertEquals(150, exported.get("xp_text_percent").getAsInt());
        assertEquals("LEFT", exported.get("xp_position").getAsString());
        assertEquals(-4, exported.get("xp_offset_y").getAsInt());
    }

    @Test void missingAndMalformedXpFieldsDoNotLoseOtherSettings() throws Exception {
        reload();
        assertEquals(100, live.xp.percent);
        write("player", "{'schema':1,'global':{'xp_position':'LEFT','xp_offset_y':-13,'xp_text_percent':151}}");
        reload();
        assertEquals("LEFT", live.xp.position.name());
        assertEquals(100, live.xp.percent);
        assertEquals(0, live.xp.offset);
        assertTrue(new String(Files.readAllBytes(root.resolve("player.json")), UTF_8).contains("-13"));
    }
}
