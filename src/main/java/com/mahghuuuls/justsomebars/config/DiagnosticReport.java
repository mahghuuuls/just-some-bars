package com.mahghuuuls.justsomebars.config;

import com.mahghuuuls.justsomebars.core.HudTrace;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Consumer;

/** The clipboard is an allowlist projection. Never serialize a screen, source document or log. */
public final class DiagnosticReport {
    private DiagnosticReport() {}

    private static String version(String version) {
        if ("1.9_for_1.12.2".equals(version)) return " " + version;
        return version != null && version.matches("[0-9]{1,3}(\\.[0-9]{1,3}){1,2}(-(alpha|beta|rc)[0-9]*)?")
                ? " " + version : "";
    }

    private static String provider(String id, Map<String, String> installed) {
        if ("potioncore".equals(id) && !installed.containsKey(id)) return "potioncore";
        if (!installed.containsKey(id) || !id.matches("[a-z][a-z0-9_]{0,31}")) return "external";
        return id + version(installed.get(id));
    }

    public static String origin(LayoutDraft draft, String id, String key) {
        Settings.Origin source = draft.origin(id, key);
        if (key.equals("spacing") && source == Settings.Origin.BUILT_IN) source = draft.origin(null, key);
        switch (source) {
            case PLAYER: return "Player";
            case LOCKED: return "Locked pack";
            case PACK: return "Pack";
            default: return "Default";
        }
    }

    public static String ownerSource(LayoutDraft draft, HudTrace.Row row) {
        if (row.reason == HudTrace.Reason.LOCKED) return "Lock";
        if (row.reason == HudTrace.Reason.FOOD_CLAIM) return "Integration";
        String id = row.id.equals("justsomebars:absorption") ? "justsomebars:health" : row.id;
        return origin(draft, id, "owner");
    }

    public static String ruleSource(LayoutDraft draft, HudTrace.Row row) {
        if (row.rule == HudTrace.Rule.UNKNOWN) return null;
        if (row.rule == HudTrace.Rule.ABSORPTION) return origin(draft, null, "absorption");
        if (row.rule == HudTrace.Rule.HIDE_FULL || !row.id.startsWith("justsomebars:")) return origin(draft, row.id, "hideFull");
        if (row.rule == HudTrace.Rule.AVAILABLE) return null;
        return origin(draft, row.id, "always");
    }

    private static String setting(String message) {
        String path = message.split(" ", 2)[0];
        String key = path.substring(path.lastIndexOf('.') + 1);
        for (String section : Arrays.asList("global", "groups", "entries")) {
            if (Preferences.includes(section, key, false)) return key;
        }
        return "configuration";
    }

    public static void copy(HudTrace trace, LayoutDraft draft, Map<String, String> installed,
                            Iterable<String> warnings, boolean samples, Consumer<String> sink) {
        StringBuilder out = new StringBuilder("Just Some Bars / Minecraft 1.12.2 / editor");
        out.append(version(installed.get("justsomebars"))).append(samples || trace.hasSamples() ? " samples" : " live").append('\n');
        if (installed.containsKey("jafs")) out.append(provider("jafs", installed)).append('\n');
        int index = 0;
        for (HudTrace.Row row : trace.rows.values()) {
            String id = row.id;
            out.append(++index).append(' ').append(provider(row.source, installed));
            String name = id.substring(id.indexOf(':') + 1);
            if (Arrays.asList("health", "absorption", "armor", "toughness", "magic_shielding", "hunger",
                    "mount_health", "air", "mana", "stamina", "shield").contains(name)) out.append(' ').append(name);
            out.append(row.registered ? " registered" : " not registered");
            if (row.requested != null) out.append(" owner=").append(row.requested).append('/').append(ownerSource(draft, row));
            if (row.owner != null) out.append(" handoff=").append(row.owner);
            if (!id.startsWith("justsomebars:") && row.rule != HudTrace.Rule.UNKNOWN) {
                out.append(" hideFull=").append(row.rule == HudTrace.Rule.HIDE_FULL).append('/').append(ruleSource(draft, row));
            } else {
                out.append(" rule=").append(row.rule);
                String origin = ruleSource(draft, row);
                if (origin != null) out.append('/').append(origin);
                if (row.rule == HudTrace.Rule.ABSORPTION) out.append(" absorption=").append(draft.preview.bonus);
            }
            out.append(" spacing=").append(draft.preview.spacingFor(id)).append('/').append(origin(draft, id, "spacing"));
            out.append(" result=").append(row.reason).append(" reserved=").append(row.reserved);
            if (row.fallbackFill) out.append(" fill=fallback");
            if (row.fallbackFrame) out.append(" frame=fallback");
            out.append('\n');
        }
        for (String warning : warnings) out.append("Check ").append(setting(warning)).append(" / fallback\n");
        sink.accept(out.toString());
    }
}
