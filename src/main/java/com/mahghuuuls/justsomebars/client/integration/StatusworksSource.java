package com.mahghuuuls.justsomebars.client.integration;

import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.client.integration.StatusBoard.Definition;
import com.mahghuuuls.justsomebars.client.integration.StatusBoard.Value;
import com.mahghuuuls.justsomebars.core.StatusKey;
import com.mahghuuuls.statusworks.api.client.*;
import net.minecraft.client.resources.I18n;

import java.util.*;

/** All links to the optional player entries API stay in this class. */
final class StatusworksSource implements StatusBoard.Source {
    private final Map<EntryRef, EntryDefinition> definitions = new HashMap<>();
    private final Map<String, EntryRef> refs = new HashMap<>();
    private final Map<EntryHandle, Integer> marks = new HashMap<>();
    private int nextMark;

    StatusworksSource() {
        StatusworksClient.playerEntries(); // Probe the method before enabling a 1.x installation.
    }

    @Override public boolean ready() {
        PlayerEntries view = StatusworksClient.playerEntries();
        return view != null && view.isReady();
    }

    @Override public void list(Map<String, Definition> catalog) {
        definitions.clear();
        refs.clear();
        for (EntryDefinition d : StatusworksClient.playerEntries().definitions()) {
            EntryRef ref = d.ref();
            for (StatusKey.Kind kind : StatusKey.Kind.values()) {
                if (!kind.wire().equals(ref.kind())) continue;
                StatusKey key = StatusKey.of(kind, ref.id());
                if (key == null) continue;
                String name = d.nameIsKey() ? I18n.format(d.name()) : d.name();
                catalog.put(key.key, new Definition(key, name, d.iconTexture(), d.iconItem(), d.iconMeta(),
                        d.hiddenByPlayer()));
                refs.put(key.key, ref);
                definitions.put(ref, d);
            }
        }
    }

    @Override public StatusBoard.State state(StatusKey key) {
        return StatusBoard.State.valueOf(StatusworksClient.playerEntries()
                .state(EntryRef.of(key.kind.wire(), key.id)).name());
    }

    @Override public void clear() {
        marks.clear();
        nextMark = 0;
    }

    @Override public void disconnect() {
        clear();
        definitions.clear();
        refs.clear();
    }

    @Override public void grant(Collection<Definition> selected, Map<String, List<Value>> output,
                                java.util.function.BiConsumer<String, Throwable> failure) {
        Map<EntryRef, Definition> requested = new HashMap<>();
        Map<String, Integer> labels = new HashMap<>();
        for (Definition d : selected) {
            requested.put(refs.get(d.key.key), d);
            labels.merge(d.entry.label, 1, Integer::sum);
        }
        Set<EntryHandle> seen = new HashSet<>();
        for (PlayerEntry instance : StatusworksClient.playerEntries().takeOver("justsomebars", requested.keySet())) {
            Definition def = requested.get(instance.ref());
            if (def == null) continue;
            try {
                int ordinal = 0;
                if (def.key.kind == StatusKey.Kind.MARK) {
                    EntryHandle handle = instance.handle();
                    seen.add(handle);
                    ordinal = marks.computeIfAbsent(handle, h -> ++nextMark);
                }
                String label = def.entry.label;
                if (labels.get(label) > 1) label = def.key.kind.wire() + " " + label;
                Value value = project(label, definitions.get(instance.ref()), instance, ordinal);
                output.computeIfAbsent(def.key.key, id -> new ArrayList<>()).add(value);
            } catch (RuntimeException | LinkageError error) {
                failure.accept(def.key.key, error);
            }
        }
        marks.keySet().retainAll(seen);
        if (marks.isEmpty()) nextMark = 0;
    }

    static Value project(String name, EntryDefinition d, PlayerEntry e, int ordinal) {
        int ticks = d.showTime() ? e.remaining() : PlayerEntry.NO_TIMER;
        String pause = ticks >= 0 && e.paused() ? "Paused " : "";
        String time = ticks < 0 ? "" : " " + pause + seconds(ticks) + "s";
        switch (d.ref().kind()) {
            case EntryRef.POOL:
                return new Value(d.showAmount() ? Reading.resource(e.amount(), e.capacity()) : null, name + time, pause + name, !pause.isEmpty());
            case EntryRef.STATUS:
                Reading stacks = !d.showCount() ? null : e.maxCount() > 0
                        ? Reading.resource(e.count(), e.maxCount()) : Reading.number(e.count());
                return new Value(stacks, name + time, pause + name, !pause.isEmpty());
            case EntryRef.MARK:
                String role = e.markRole() == MarkRole.SOURCE ? "To " : "From ";
                String other = e.otherName() == null ? name : e.otherName();
                name = "#" + ordinal + " " + role + other;
                break;
            case EntryRef.COOLDOWN:
                break;
            default:
                throw new IllegalArgumentException("Unknown Statusworks entry kind");
        }
        if (ticks < 0) return new Value(null, name);
        Reading clock = e.total() > 0 ? Reading.resource(ticks / 20.0, e.total() / 20.0)
                : Reading.number(ticks / 20.0);
        return new Value(clock, pause + name + " (s)", pause + name, !pause.isEmpty());
    }

    private static long seconds(int ticks) { return (ticks + 19L) / 20L; }
}
