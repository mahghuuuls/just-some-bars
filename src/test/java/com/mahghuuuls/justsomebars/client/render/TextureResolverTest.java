package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.api.v1.Style;
import com.mahghuuuls.justsomebars.core.StyleBook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.mahghuuuls.justsomebars.api.v1.Style.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class TextureResolverTest {
    @Test void reloadRetriesFailedDefinitionsAndHonorsNewChoices() {
        StyleBook book = new StyleBook();
        Set<Style> broken = new HashSet<>();
        List<Style> loads = new ArrayList<>();
        TextureResolver<String> resolver = new TextureResolver<>(book, style -> {
            loads.add(style);
            return broken.contains(style) ? null : style.texture;
        });
        String mana = "test:mana";
        String health = "justsomebars:health";
        String id = "justsomebars:smooth";
        book.global(FILL, id);
        broken.add(book.find(FILL, id));
        assertEquals(StyleBook.CLASSIC, resolver.effective(FILL, mana));
        assertEquals(book.find(FILL, StyleBook.CLASSIC).texture, resolver.resolve(FILL, health));
        assertEquals(2, loads.size());
        broken.clear();
        book.select(FILL, health, "justsomebars:flat");
        List<String> disposed = new ArrayList<>();
        resolver.clear(disposed::add);
        assertEquals(1, disposed.size());
        assertEquals(id, resolver.effective(FILL, mana));
        assertEquals("justsomebars:flat", resolver.effective(FILL, health));
        book.select(FRAME, mana, StyleBook.BORDERLESS);
        assertNull(resolver.resolve(FRAME, mana));
        assertEquals(StyleBook.BORDERLESS, resolver.effective(FRAME, mana));
        book.select(FRAME, mana, "missing:frame");
        assertEquals(StyleBook.CLASSIC, resolver.effective(FRAME, mana));
        assertEquals("missing:frame", book.selected(FRAME, mana));
        broken.add(book.find(FILL, StyleBook.CLASSIC));
        broken.add(book.find(FRAME, StyleBook.CLASSIC));
        resolver.clear(disposed::add);
        book.global(FILL, StyleBook.CLASSIC);
        assertNull(resolver.resolve(FILL, mana));
        assertNull(resolver.resolve(FRAME, mana));
        assertNotNull(resolver.resolve(FILL, health));
    }

    @Test void preservesOneCharacterTextureNamespace() {
        assertEquals("x:textures/foo.png", StyleTextures.location("x:textures/foo.png").toString());
    }

    @Test void packagedPngDimensionsAndCorruption() throws IOException {
        for (Style.Kind kind : Style.Kind.values()) {
            for (Style style : new StyleBook().available(kind)) {
                if (style.texture == null) continue;
                String path = "/assets/" + style.texture.replace(':', '/');
                try (InputStream stream = getClass().getResourceAsStream(path)) {
                    assertNotNull(stream, path);
                    assertEquals(kind.width, StyleTextures.decode(stream, kind).getWidth());
                }
                try (InputStream stream = getClass().getResourceAsStream(path)) {
                    assertThrows(IOException.class, () -> StyleTextures.decode(stream, kind == FILL ? FRAME : FILL));
                }
            }
        }
        assertThrows(IOException.class, () -> StyleTextures.decode(new ByteArrayInputStream(new byte[]{1}), FILL));
    }
}
