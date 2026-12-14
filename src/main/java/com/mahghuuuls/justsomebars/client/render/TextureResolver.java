package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.api.v1.Style;
import com.mahghuuuls.justsomebars.api.v1.Style.Kind;
import com.mahghuuuls.justsomebars.core.StyleBook;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/** Cache successes and failures by definition for one resource generation. Late IDs remain discoverable. */
final class TextureResolver<T> {
    private final StyleBook book;
    private final Function<Style, T> loader;
    private final Map<Style, T> loaded = new HashMap<>();

    TextureResolver(StyleBook book, Function<Style, T> loader) {
        this.book = book;
        this.loader = loader;
    }

    private T texture(Style style) {
        if (!loaded.containsKey(style)) loaded.put(style, loader.apply(style));
        return loaded.get(style);
    }

    public String effective(Kind kind, String entry) {
        return effective(kind, entry, book);
    }

    String effective(Kind kind, String entry, StyleBook preferences) {
        String id = preferences.selected(kind, entry);
        Style style = book.find(kind, id);
        if (style != null && (style.texture == null || texture(style) != null)) return id;
        Style classic = book.find(kind, StyleBook.CLASSIC);
        return texture(classic) != null ? classic.id : null;
    }

    T resolve(Kind kind, String entry) {
        return resolve(kind, entry, book);
    }

    T resolve(Kind kind, String entry, StyleBook preferences) {
        String id = effective(kind, entry, preferences);
        if (id == null || id.equals(StyleBook.BORDERLESS)) return null;
        return texture(book.find(kind, id));
    }

    void clear(Consumer<T> dispose) {
        for (T texture : loaded.values()) if (texture != null) dispose.accept(texture);
        loaded.clear();
    }
}
