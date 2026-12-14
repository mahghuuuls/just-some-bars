package com.mahghuuuls.justsomebars.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.function.Consumer;

/** Two independent sources. Only an explicit, validated player transaction may replace player.json. */
public final class HudFiles {
    private static final Gson JSON = new GsonBuilder().serializeNulls().setPrettyPrinting().disableHtmlEscaping().create();
    private final Source pack, player;
    private final java.util.List<String> problems = new java.util.ArrayList<>();

    public java.util.List<String> problems() { return java.util.Collections.unmodifiableList(problems); }
    private final Consumer<String> log;

    public HudFiles(Path directory, Consumer<String> log) {
        this.log = log;
        pack = new Source(directory.resolve("pack.json"));
        player = new Source(directory.resolve("player.json"));
    }

    public Settings load() {
        problems.clear();
        return resolve(true);
    }

    private Settings resolve(boolean commit) {
        pack.readSource();
        player.readSource();
        Settings settings = resolveGroups();
        if (commit) {
            // Resolve references across both documents before promoting either to a recovery copy.
            if (!pack.commit()) settings = resolveGroups();
            if (!player.commit()) settings = resolveGroups();
        }
        return settings;
    }

    private Settings resolveGroups() {
        return new Settings(pack.document, player.document, pack::invalid, player::invalid);
    }

    public void validate(Consumer<String> report) {
        // Separate readers leave this session's draft and stale-write guards untouched.
        new HudFiles(pack.path.getParent(), report).resolve(false);
    }

    void validateEditor(Consumer<String> report) {
        java.util.List<String> issues = new java.util.ArrayList<>();
        HudFiles check = new HudFiles(pack.path.getParent(), message -> {
            log.accept(message);
            issues.add(message);
        });
        check.resolve(false);
        if (issues.isEmpty()) {
            for (Source file : new Source[]{check.pack, check.player}) {
                report.accept(file.path.getFileName() + (file.loaded == null ? " missing. Using defaults." : " valid."));
            }
            report.accept("No edits applied.");
        } else {
            report.accept("Check config/justsomebars/ and restart after repair. Originals retained.");
            issues.forEach(report);
        }
    }

    String export(JsonObject document) throws IOException {
        byte[] bytes = encode(document);
        parse(bytes);
        Path directory = pack.path.resolveSibling("exports");
        Files.createDirectories(directory);
        Path output = Files.createTempFile(directory, "pack-", ".json");
        Files.write(output, bytes);
        log.accept("Exported HUD defaults to " + output);
        return output.getFileName().toString();
    }

    /** Notification receipts never participate in player history or touch a damaged source. */
    public boolean firstNotice(Iterable<String> pending) {
        Path path = player.path.resolveSibling("notices.json");
        try {
            JsonObject seen = Files.notExists(path) ? new JsonObject() : parse(Files.readAllBytes(path));
            boolean changed = false;
            for (String id : pending) {
                if (!seen.has(id)) {
                    seen.addProperty(id, true);
                    changed = true;
                }
            }
            if (changed) replace(path, encode(seen));
            return changed;
        } catch (IOException | SecurityException failure) {
            log.accept("notices.json unavailable. Check New entries in Display.");
            return false;
        }
    }

    public JsonObject draft() { return copy(player.document); }

    Settings preview(JsonObject draft) {
        Settings.validate(draft, "player.json", true, message -> { throw new IllegalArgumentException(message); });
        // Load already reported dangling group references. Preview the same fallback, but keep save strict.
        return new Settings(pack.document, draft, ignored -> {}, ignored -> {});
    }

    public Settings save(JsonObject draft) throws IOException {
        byte[] bytes = encode(draft);
        JsonObject checked = parse(bytes);
        if (version(checked) != 1) throw new IOException("Unsupported player schema");
        Settings.validate(checked, "player.json", true, message -> { throw new IllegalArgumentException(message); });
        Settings settings = new Settings(pack.document, checked, log, message -> {
            throw new IllegalArgumentException(message);
        });
        player.save(bytes, checked);
        return settings;
    }

    static JsonObject copy(JsonObject document) {
        try {
            return parse(encode(document));
        } catch (IOException ex) {
            throw new IllegalArgumentException("Invalid settings", ex);
        }
    }

    private static byte[] encode(JsonObject doc) {
        return (JSON.toJson(doc) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    private static int version(JsonObject root) throws IOException {
        JsonElement schema = root.get("schema");
        if (schema == null || !schema.isJsonPrimitive() || !schema.getAsJsonPrimitive().isNumber()
                || !schema.getAsString().matches("[01]")) throw new IOException("Missing or unsupported schema");
        return schema.getAsInt();
    }

    private static JsonObject parse(byte[] bytes) throws IOException {
        String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        try (JsonReader reader = new JsonReader(new StringReader(text))) {
            reader.setLenient(false);
            JsonElement element = read(reader, 0);
            if (!element.isJsonObject() || reader.peek() != JsonToken.END_DOCUMENT) throw new IOException("Invalid JSON document");
            return element.getAsJsonObject();
        } catch (NumberFormatException | IllegalStateException ex) {
            throw new IOException("Invalid JSON value", ex);
        }
    }

    // JsonParser in the bundled Gson enables lenient parsing. Do not repair a damaged file on save.
    private static JsonElement read(JsonReader input, int depth) throws IOException {
        if (depth > 64) throw new IOException("Exceeded JSON nesting limit");
        switch (input.peek()) {
            case BEGIN_OBJECT:
                JsonObject object = new JsonObject();
                input.beginObject();
                while (input.hasNext()) {
                    String name = input.nextName();
                    if (object.has(name)) throw new IOException("Duplicate field " + name);
                    object.add(name, read(input, depth + 1));
                }
                input.endObject();
                return object;
            case BEGIN_ARRAY:
                JsonArray array = new JsonArray();
                input.beginArray();
                while (input.hasNext()) array.add(read(input, depth + 1));
                input.endArray();
                return array;
            case NUMBER: return new JsonPrimitive(new BigDecimal(input.nextString()));
            case STRING: return new JsonPrimitive(input.nextString());
            case BOOLEAN: return new JsonPrimitive(input.nextBoolean());
            case NULL: input.nextNull(); return JsonNull.INSTANCE;
            default: throw new IOException("Invalid JSON token");
        }
    }

    private static void replace(Path path, byte[] bytes) throws IOException {
        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), ".jsb-", ".tmp");
        try {
            Files.write(temp, bytes);
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private final class Source {
        final Path path, good;
        private JsonObject document = empty();
        private byte[] loaded;
        private boolean writable;

        Source(Path path) {
            this.path = path;
            good = path.resolveSibling(path.getFileName() + ".last-good");
        }

        private boolean migration;

        void invalid(String message) {
            problems.add(message);
            writable = false;
            log.accept(message);
        }

        void readSource() {
            writable = true;
            migration = false;
            loaded = null;
            document = empty();
            try {
                if (Files.notExists(path)) return;
                loaded = Files.readAllBytes(path);
                document = parse(loaded);
                migration = version(document) == 0;
                if (migration) {
                    log.accept(path.getFileName() + " requires migration");
                    if (document.has("rows") && document.has("entries")) throw new IOException("Ambiguous legacy entries");
                    if (document.has("rows")) document.add("entries", document.remove("rows"));
                    document.addProperty("schema", 1);
                }
                Settings.validate(document, path.getFileName().toString(), this == player, this::invalid);
            } catch (IOException | SecurityException ex) {
                recover(ex);
            }
        }

        private void recover(Exception failure) {
            writable = false;
            String fallback = "built-ins";
            document = empty();
            try {
                JsonObject saved = parse(Files.readAllBytes(good));
                if (version(saved) == 1) {
                    Settings.validate(saved, good.getFileName().toString(), this == player, log);
                    document = saved;
                    fallback = "last good settings";
                }
            } catch (IOException | SecurityException ignored) {
                // A missing or corrupt recovery copy never replaces the source.
            }
            invalid(path.getFileName() + (migration ? " migration failed" : failure instanceof com.google.gson.stream.MalformedJsonException
                    || failure instanceof java.io.EOFException ? " invalid JSON" : " cannot load")
                    + ". Using " + fallback + ".");
        }

        boolean commit() {
            if (!writable || loaded == null) return true;
            try {
                if (migration) migrate();
                remember(loaded);
                return true;
            } catch (IOException | SecurityException ex) {
                recover(ex);
                return false;
            }
        }

        private void migrate() throws IOException {
            Path backup = path.resolveSibling(path.getFileName() + ".v0.bak");
            if (Files.notExists(backup)) Files.copy(path, backup);
            if (!Arrays.equals(loaded, Files.readAllBytes(backup)) || !Arrays.equals(loaded, Files.readAllBytes(path))) {
                throw new IOException("Migration backup mismatch");
            }
            byte[] migrated = encode(document);
            replace(path, migrated);
            loaded = migrated;
        }

        private void remember(byte[] bytes) {
            try {
                if (!Files.exists(good) || !Arrays.equals(bytes, Files.readAllBytes(good))) replace(good, bytes);
            } catch (IOException | SecurityException ex) {
                log.accept(good.getFileName() + " unavailable. Using validated settings without updating recovery copy.");
            }
        }

        void save(byte[] bytes, JsonObject value) throws IOException {
            if (!writable) throw new IOException("Reload a valid " + path.getFileName() + " before saving");
            byte[] current = Files.notExists(path) ? null : Files.readAllBytes(path);
            if (!Arrays.equals(loaded, current)) throw new IOException(path.getFileName() + " changed externally. Reload first.");
            if (loaded != null) replace(good, loaded);
            replace(path, bytes);
            document = value;
            loaded = bytes;
            remember(bytes);
        }
    }

    private static JsonObject empty() {
        JsonObject doc = new JsonObject();
        doc.addProperty("schema", 1);
        return doc;
    }
}
