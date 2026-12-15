package com.mahghuuuls.justsomebars.client.integration;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration.Display;
import com.mahghuuuls.justsomebars.core.StatusKey;
import com.mahghuuuls.justsomebars.core.SurvivalLayout;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import org.apache.logging.log4j.LogManager;

import java.util.*;

/** Only catalog metadata survives a frame. This boundary is loadable without Statusworks. */
public final class StatusBoard {
    public enum State { PENDING, UNAVAILABLE, ABSENT, PRESENT }

    public static final class Definition {
        public final StatusKey key;
        public final Entry entry;
        public final String item;
        public final int meta;
        public final boolean hidden;

        public Definition(StatusKey key, String name, String texture, String item, int meta, boolean hidden) {
            this.key = key;
            this.item = item;
            this.meta = meta;
            this.hidden = hidden;
            entry = new Entry(key.key, name, texture, EnumSet.allOf(Entry.Mode.class), Entry.Mode.INSIDE,
                    key.kind == StatusKey.Kind.POOL ? Entry.Side.LEFT : Entry.Side.RIGHT,
                    40, key.kind.color, 10);
        }
    }

    /** A null reading is a label-only indicator, for example a permanent mark. */
    public static final class Value {
        public final Reading reading;
        public final String caption, compact;
        public final boolean needsLabel;

        public Value(Reading reading, String caption) {
            this(reading, caption, caption, true);
        }

        public Value(Reading reading, String caption, String compact, boolean needsLabel) {
            this.needsLabel = needsLabel;
            this.compact = compact;
            this.reading = reading;
            this.caption = caption;
        }
    }

    interface Source {
        boolean ready();
        void list(Map<String, Definition> catalog);
        State state(StatusKey key);
        void grant(Collection<Definition> selected, Map<String, List<Value>> output,
                   java.util.function.BiConsumer<String, Throwable> failure);
        default void disconnect() { clear(); }
        void clear();
    }

    private Source source;
    private Object session;
    private final Map<String, Definition> catalog = new TreeMap<>();
    private final Set<String> failed = new HashSet<>();
    private final Map<String, List<Value>> rows = new LinkedHashMap<>();
    private final List<Definition> requests = new ArrayList<>();
    private boolean loaded;
    private int catalogRevision;
    public int catalogRevision() { return catalogRevision; }
    private String message;

    public static StatusBoard detect() {
        ModContainer mod = Loader.instance().getIndexedModList().get("statusworks");
        if (mod == null) return new StatusBoard(null, "Statusworks is not installed.");
        String version = mod.getVersion();
        try {
            if (!"1.6.0".equals(version)) {
                LogManager.getLogger("justsomebars").warn("Untested Statusworks {}. Checking player entries.", version);
            }
            return new StatusBoard(new StatusworksSource(), "");
        } catch (LinkageError | RuntimeException error) {
            LogManager.getLogger("justsomebars").warn("Statusworks player entries unavailable for {}", version, error);
            return new StatusBoard(null, "Statusworks 1.6.0 or newer required.");
        }
    }

    StatusBoard(Source source, String message) {
        this.source = source;
        this.message = message;
    }

    public String message() { return message; }
    public Map<String, Definition> definitions() { return Collections.unmodifiableMap(catalog); }
    public Map<String, List<Value>> rows() { return Collections.unmodifiableMap(rows); }
    public boolean failed(String id) { return failed.contains(id); }

    public void fail(String id, Throwable error) {
        if (failed.add(id)) LogManager.getLogger("justsomebars").warn("Returning {} to Statusworks", id, error);
    }

    private void disable(Throwable cause) {
        source = null;
        loaded = false;
        session = null;
        catalogRevision++;
        catalog.clear();
        rows.clear();
        requests.clear();
        message = "Statusworks read failed. Using its own HUD.";
        LogManager.getLogger("justsomebars").warn(message, cause);
    }

    public void refresh(Object identity, boolean needed) {
        rows.clear();
        requests.clear();
        if (source == null) return;
        try {
            boolean ready = identity != null && source.ready();
            if (identity != session || loaded && !ready) {
                catalog.clear();
                catalogRevision++;
                failed.clear();
                loaded = false;
                session = identity;
                source.disconnect();
            }
            if (!ready) {
                message = "Waiting for player data.";
                return;
            }
            message = "";
            if (needed && !loaded) {
                source.list(catalog);
                catalogRevision++;
                loaded = true;
            }
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
        }
    }

    public State state(StatusKey key) {
        if (source == null) return State.UNAVAILABLE;
        if (!loaded) return State.PENDING;
        try {
            return source.state(key);
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
            return State.UNAVAILABLE;
        }
    }

    /** Called only at Pre ALL, after the provider has opened its grant window. */
    public void capture(SurvivalLayout layout) {
        if (!loaded || source == null) return;
        for (String id : layout.selections) {
            Definition def = catalog.get(id);
            if (def != null && !failed.contains(id) && layout.owner(id, Display.BARS) != Display.ORIGINAL) {
                requests.add(def);
            }
        }
        try {
            if (requests.isEmpty()) source.clear();
            else source.grant(requests, rows, this::fail);
        } catch (RuntimeException | LinkageError failure) {
            disable(failure);
        }
    }
}
