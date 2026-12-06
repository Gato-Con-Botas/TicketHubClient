package com.cyberleek.frontend;

import javafx.fxml.FXML;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FxmlBindingsTest {
    private static final int MAX_JAVAFX_MAJOR_VERSION = 21;
    private static final Pattern XMLNS_PATTERN = Pattern.compile("xmlns=\"http://javafx\\.com/javafx/([^\"]+)\"");
    private static final Pattern CONTROLLER_PATTERN = Pattern.compile("fx:controller=\"([^\"]+)\"");
    private static final Pattern FX_ID_PATTERN = Pattern.compile("fx:id=\"([^\"]+)\"");
    private static final Pattern ON_ACTION_PATTERN = Pattern.compile("onAction=\"#([^\"]+)\"");

    @Test
    void allFxmlFilesMatchJavaFx21AndControllerBindings() throws Exception {
        Path viewsDir = Path.of("src/main/resources/com/cyberleek/frontend/views");
        List<Path> fxmlFiles;
        try (Stream<Path> stream = Files.list(viewsDir)) {
            fxmlFiles = stream.filter(p -> p.toString().endsWith(".fxml")).sorted().toList();
        }
        assertFalse(fxmlFiles.isEmpty(), "Expected at least one FXML view in " + viewsDir);

        for (Path fxmlPath : fxmlFiles) {
            String content = Files.readString(fxmlPath);
            String fileName = fxmlPath.getFileName().toString();

            Matcher xmlnsMatcher = XMLNS_PATTERN.matcher(content);
            assertTrue(xmlnsMatcher.find(), fileName + " is missing a JavaFX xmlns declaration");
            int majorVersion = parseMajorVersion(xmlnsMatcher.group(1));
            assertTrue(majorVersion <= MAX_JAVAFX_MAJOR_VERSION,
                    fileName + " targets JavaFX " + xmlnsMatcher.group(1) + " (> " + MAX_JAVAFX_MAJOR_VERSION + ")");

            Matcher controllerMatcher = CONTROLLER_PATTERN.matcher(content);
            assertTrue(controllerMatcher.find(), fileName + " is missing fx:controller");
            Class<?> controllerClass = Class.forName(controllerMatcher.group(1));

            Set<String> fxIds = extractMatches(FX_ID_PATTERN, content);
            for (Field field : getAllDeclaredFields(controllerClass)) {
                if (field.isAnnotationPresent(FXML.class)) {
                    assertTrue(fxIds.contains(field.getName()),
                            fileName + " is missing fx:id=\"" + field.getName()
                                    + "\" required by " + controllerClass.getSimpleName());
                }
            }

            Set<String> methodNames = getAllDeclaredMethodNames(controllerClass);
            for (String action : extractMatches(ON_ACTION_PATTERN, content)) {
                assertTrue(methodNames.contains(action),
                        controllerClass.getSimpleName() + " is missing onAction handler #" + action
                                + " referenced in " + fileName);
            }
        }
    }

    private static int parseMajorVersion(String version) {
        int dot = version.indexOf('.');
        String majorPart = dot >= 0 ? version.substring(0, dot) : version;
        return Integer.parseInt(majorPart);
    }

    private static Set<String> extractMatches(Pattern pattern, String text) {
        Set<String> matches = new HashSet<>();
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            matches.add(m.group(1));
        }
        return matches;
    }

    private static Set<Field> getAllDeclaredFields(Class<?> type) {
        Set<Field> fields = new HashSet<>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            fields.addAll(List.of(c.getDeclaredFields()));
        }
        return fields;
    }

    private static Set<String> getAllDeclaredMethodNames(Class<?> type) {
        Set<String> names = new HashSet<>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method method : c.getDeclaredMethods()) {
                names.add(method.getName());
            }
        }
        return names;
    }
}
