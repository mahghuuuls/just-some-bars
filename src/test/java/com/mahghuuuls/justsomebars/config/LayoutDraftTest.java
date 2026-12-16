package com.mahghuuuls.justsomebars.config;

import com.mahghuuuls.justsomebars.core.HudGroups.Anchor;
import com.mahghuuuls.justsomebars.core.HudGroups.Growth;
import com.mahghuuuls.justsomebars.core.Presentation.Dimension;
import com.mahghuuuls.justsomebars.core.SurvivalLayout;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class LayoutDraftTest {
    @TempDir Path dir;
    private final SurvivalLayout live = new SurvivalLayout();

    private HudFiles load() {
        HudFiles files = new HudFiles(dir, message -> fail(message));
        files.load().apply(live);
        return files;
    }

    @Test void unresolvedGroupCanBePreviewedWithoutPromotingBadSettings() throws IOException {
        Path file = dir.resolve("player.json");
        byte[] original = "{\"schema\":1,\"entries\":{\"sample:mana\":{\"group\":\"typo\"}}}"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(file, original);
        HudFiles files = new HudFiles(dir, ignored -> {});
        files.load().apply(live);
        LayoutDraft d = new LayoutDraft(files);
        assertEquals("right", d.preview.groups.groupOf("sample:mana",
                com.mahghuuuls.justsomebars.api.v1.Entry.Side.RIGHT));
        d.size(null, Dimension.GAP, 3);
        d.undo();
        assertThrows(IllegalArgumentException.class, () -> d.apply(live));
        assertArrayEquals(original, Files.readAllBytes(file));
        assertFalse(Files.exists(dir.resolve("player.json.last-good")));
    }

    @Test void untouchedFieldsStillFollowThePackAfterANudge() throws IOException {
        HudFiles files = load();
        LayoutDraft d = new LayoutDraft(files);
        d.move("right", Anchor.HOTBAR_RIGHT, Growth.UP, 1, 0);
        d.editSize("sample:mana", Dimension.WIDTH, 80, false);
        d.editSize(null, Dimension.GAP, 1, false);
        d.size("sample:mana", Dimension.WIDTH, null);
        assertFalse(d.canUndo());
        d.editSize("sample:mana", Dimension.WIDTH, 80, true);
        assertTrue(d.canUndo());
        d.undo();
        d.move("right", Anchor.HOTBAR_RIGHT, Growth.UP, 2, 0);
        d.apply(live);
        assertEquals("{\"x\":2}", files.draft().getAsJsonObject("groups").get("right").toString());
        Files.write(dir.resolve("pack.json"), ("{\"schema\":1,\"global\":{\"width\":90,\"gap\":3},"
                + "\"groups\":{\"right\":{\"anchor\":\"TOP_LEFT\",\"y\":12}}}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        load();
        assertEquals(90, live.presentation.get("sample:mana").width);
        assertEquals(3, live.presentation.get("sample:mana").gap);
        assertEquals(2, live.groups.get("right").x);
        assertEquals(12, live.groups.get("right").y);
        assertEquals(Anchor.TOP_LEFT, live.groups.get("right").anchor);
        assertEquals(Growth.DOWN, live.groups.get("right").growth);
    }

    @Test void verticalEditsKeepNewGapAndLegacyOffsets() throws IOException {
        LayoutDraft d = new LayoutDraft(load());
        d.nudge("left", 0, -1);
        d.nudge("left", 0, -1);
        d.move("right", Anchor.HOTBAR_RIGHT, Growth.UP, 1, 4);
        d.apply(live);
        load();
        assertEquals(-1, live.groups.get("left").x);
        assertEquals(-2, live.groups.get("left").y);
        assertEquals(1, live.groups.get("right").x);
        Files.write(dir.resolve("player.json"), ("{\"schema\":1,\"groups\":{"
                + "\"left\":{\"y\":-2},\"right\":{\"x\":0}}}").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        load();
        assertEquals(0, live.groups.get("left").x);
        assertEquals(0, live.groups.get("right").x);
    }

    @Test void verticalOnlyEditsStillInheritLaterPackOffsets() throws IOException {
        HudFiles files = load();
        LayoutDraft draft = new LayoutDraft(files);
        draft.nudge("left", 0, -2);
        draft.move("right", Anchor.HOTBAR_RIGHT, Growth.UP, 1, 4);
        draft.apply(live);
        for (String name : Arrays.asList("left", "right")) {
            assertFalse(files.draft().getAsJsonObject("groups").getAsJsonObject(name).has("x"));
        }
        Files.write(dir.resolve("pack.json"), ("{\"schema\":1,\"groups\":{"
                + "\"left\":{\"x\":-20},\"right\":{\"x\":18}}}").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        load();
        assertEquals(-20, live.groups.get("left").x);
        assertEquals(18, live.groups.get("right").x);
        assertEquals(-2, live.groups.get("left").y);
        assertEquals(4, live.groups.get("right").y);
    }

    @Test void arrowBurstKeepsThePreviousDragAndOneRedo() {
        LayoutDraft draft = new LayoutDraft(load());
        draft.move("right", Anchor.TOP_LEFT, Growth.DOWN, 0, 0);
        for (int i = 0; i < 300; i++) draft.nudge("right", 1, 0);
        draft.nudge("right", 0, 1);
        draft.undo();
        assertEquals(0, draft.preview.groups.get("right").x);
        assertEquals(0, draft.preview.groups.get("right").y);
        draft.undo();
        assertEquals(Anchor.HOTBAR_RIGHT, draft.preview.groups.get("right").anchor);
        draft.redo();
        draft.redo();
        assertEquals(300, draft.preview.groups.get("right").x);
        assertEquals(1, draft.preview.groups.get("right").y);
        draft.nudge("right", -1, 0);
        draft.finishNudge();
        draft.nudge("right", -1, 0);
        draft.undo();
        assertEquals(299, draft.preview.groups.get("right").x);
    }

    @Test void gestureHistoryAndCancel() {
        HudFiles files = load();
        LayoutDraft d = new LayoutDraft(files);
        d.move("right", Anchor.TOP_LEFT, Growth.DOWN, 12, 9);
        d.reorder(Arrays.asList("sample:mana", "sample:stamina"));
        d.undo();
        assertEquals(12, d.preview.groups.get("right").x);
        d.undo();
        assertFalse(d.canUndo());
        assertEquals(Anchor.HOTBAR_RIGHT, d.preview.groups.get("right").anchor);
        d.redo();
        d.redo();
        assertFalse(d.canRedo());
        assertEquals(12, d.preview.groups.get("right").x);
        d.undo();
        d.size(null, Dimension.GAP, 3);
        assertFalse(d.canRedo());
        assertFalse(Files.exists(dir.resolve("player.json")));
        assertEquals(Anchor.HOTBAR_RIGHT, live.groups.get("right").anchor);
        assertEquals(1, live.presentation.get("sample:mana").gap);
    }

    @Test void saveReopenAndPreviewReset() throws IOException {
        LayoutDraft d = new LayoutDraft(load());
        for (Anchor a : Anchor.values()) {
            d.move("right", a, Growth.DOWN, 9, -2);
            assertEquals(a, d.preview.groups.get("right").anchor);
        }
        for (Dimension key : Dimension.values()) {
            d.size(null, key, 20);
            d.size("sample:mana", key, 25);
            assertEquals(25, d.preview.presentation.get("sample:mana").dimension(key));
            d.size(null, key, 21);
            assertEquals(25, d.preview.presentation.get("sample:mana").dimension(key));
            assertEquals(21, d.preview.presentation.get("sample:other").dimension(key));
            d.size("sample:mana", key, null);
            assertEquals(21, d.preview.presentation.get("sample:mana").dimension(key));
            d.size(null, key, 20);
        }
        d.apply(live);
        LayoutDraft next = new LayoutDraft(load());
        assertEquals(20, next.preview.presentation.get("sample:mana").width);
        assertEquals(-2, next.preview.groups.get("right").y);
        next.reset(LayoutDraft.Scope.EVERYTHING, "sample:mana", "right", id -> "right", true);
        assertEquals(80, next.preview.presentation.get("sample:mana").width);
        assertEquals(20, live.presentation.get("sample:mana").width);
        next.undo();
        assertEquals(20, next.preview.presentation.get("sample:mana").width);
    }

    @Test void failureKeepsDraftAndLiveDistinct() throws IOException {
        LayoutDraft d = new LayoutDraft(load());
        d.size(null, Dimension.GAP, 3);
        Path file = dir.resolve("player.json");
        Files.write(file, new byte[]{42});
        assertThrows(IOException.class, () -> d.apply(live));
        assertEquals(1, live.presentation.get(null).gap);
        assertEquals(3, d.preview.presentation.get(null).gap);
        assertArrayEquals(new byte[]{42}, Files.readAllBytes(file));
    }
}
