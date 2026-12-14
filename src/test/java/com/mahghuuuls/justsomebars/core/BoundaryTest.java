package com.mahghuuuls.justsomebars.core;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class BoundaryTest {
    @Test void sharedCodeDoesNotResolveGameOrProviderClasses() throws Exception {
        Path base = Paths.get("src/main/java/com/mahghuuuls/justsomebars");
        Pattern reference = Pattern.compile("\\b(?:[a-z][a-z0-9_]*\\.){2,}(?:[A-Z]|\\*)");
        for (String area : new String[]{"api", "core", "config"}) {
            Path dir = base.resolve(area);
            if (area.equals("config") && !Files.exists(dir)) continue;
            try (Stream<Path> paths = Files.walk(dir)) {
                for (Path path : (Iterable<Path>) paths.filter(p -> p.toString().endsWith(".java"))::iterator) {
                    Matcher matcher = reference.matcher(new String(Files.readAllBytes(path), StandardCharsets.UTF_8));
                    while (matcher.find()) {
                        String name = matcher.group();
                        if (name.startsWith("java.")) continue;
                        String own = "com.mahghuuuls.justsomebars.";
                        assertTrue(name.startsWith(own + "api.") || (!area.equals("api") && name.startsWith(own + "core."))
                                || (area.equals("config") && (name.startsWith(own + "config.") || name.startsWith("com.google.gson."))), path + " -> " + name);
                    }
                }
            }
        }
    }
}
