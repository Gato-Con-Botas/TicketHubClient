package com.cyberleek.frontend.util;

import com.cyberleek.frontend.model.Venue;
import javafx.scene.image.Image;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Resuelve el mapa visual de zonas por recinto, combinando mapas integrados
 * y mapas personalizados configurados localmente por el organizador.
 */
public final class VenueMapManager {
    private static final String RESOURCE_BASE = "/com/cyberleek/frontend/venue-maps/";
    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final List<String> EXTENSIONS = List.of(".png", ".jpg", ".jpeg");

    private static final Path DEFAULT_STORAGE_DIR =
            Path.of(System.getProperty("user.home"), ".tickethub", "venue-maps");

    private VenueMapManager() {}

    public static class ResolvedMap {
        private final Image image;
        private final String sourceDescription;
        private final boolean custom;

        public ResolvedMap(Image image, String sourceDescription, boolean custom) {
            this.image = image;
            this.sourceDescription = sourceDescription;
            this.custom = custom;
        }

        public Image getImage() { return image; }
        public String getSourceDescription() { return sourceDescription; }
        public boolean isCustom() { return custom; }
    }

    public static ResolvedMap loadVenueMap(Venue venue) {
        return loadVenueMap(venue, DEFAULT_STORAGE_DIR);
    }

    public static ResolvedMap loadVenueMap(Venue venue, Path storageDir) {
        if (venue == null) return null;

        Path customPath = findCustomMapFile(venue.getId(), storageDir);
        if (customPath != null) {
            try (InputStream in = Files.newInputStream(customPath)) {
                Image img = new Image(in);
                if (!img.isError()) {
                    return new ResolvedMap(img, "Mapa personalizado (" + customPath.getFileName() + ")", true);
                }
            } catch (IOException ignored) {
            }
        }

        String resourcePath = findBundledResourcePath(venue);
        if (resourcePath != null) {
            try (InputStream in = VenueMapManager.class.getResourceAsStream(resourcePath)) {
                if (in != null) {
                    Image img = new Image(in);
                    if (!img.isError()) {
                        String fileName = resourcePath.substring(resourcePath.lastIndexOf('/') + 1);
                        return new ResolvedMap(img, "Mapa oficial integrado (" + fileName + ")", false);
                    }
                }
            } catch (IOException ignored) {
            }
        }

        return null;
    }

    public static String findBundledResourcePath(Venue venue) {
        if (venue == null || venue.getName() == null) return null;
        String normalized = normalize(venue.getName());
        if (normalized.contains("diana")) {
            return RESOURCE_BASE + "teatro-diana.png";
        }
        if (normalized.contains("telcel")) {
            return RESOURCE_BASE + "teatro-telcel.png";
        }
        if (normalized.contains("telmex")) {
            return RESOURCE_BASE + "auditorio-telmex.jpg";
        }
        return null;
    }

    public static URL findBundledResourceUrl(Venue venue) {
        String path = findBundledResourcePath(venue);
        return path != null ? VenueMapManager.class.getResource(path) : null;
    }

    public static void saveCustomMap(long venueId, Path sourceFile) throws IOException {
        saveCustomMap(venueId, sourceFile, DEFAULT_STORAGE_DIR);
    }

    public static void saveCustomMap(long venueId, Path sourceFile, Path storageDir) throws IOException {
        if (sourceFile == null || !Files.isRegularFile(sourceFile)) {
            throw new IOException("El archivo seleccionado no existe.");
        }
        long size = Files.size(sourceFile);
        if (size <= 0 || size > MAX_BYTES) {
            throw new IOException("La imagen debe pesar entre 1 byte y 5 MB.");
        }
        String fileName = sourceFile.getFileName().toString().toLowerCase(Locale.ROOT);
        String ext = EXTENSIONS.stream().filter(fileName::endsWith).findFirst()
                .orElseThrow(() -> new IOException("Formato no compatible. Usa PNG o JPG."));

        Files.createDirectories(storageDir);
        clearCustomMap(venueId, storageDir);
        Path target = storageDir.resolve("venue-" + venueId + ext);
        Files.copy(sourceFile, target, StandardCopyOption.REPLACE_EXISTING);
    }

    public static void clearCustomMap(long venueId) throws IOException {
        clearCustomMap(venueId, DEFAULT_STORAGE_DIR);
    }

    public static void clearCustomMap(long venueId, Path storageDir) throws IOException {
        if (storageDir == null || !Files.isDirectory(storageDir)) return;
        for (String ext : EXTENSIONS) {
            Files.deleteIfExists(storageDir.resolve("venue-" + venueId + ext));
        }
    }

    public static Path findCustomMapFile(long venueId, Path storageDir) {
        if (storageDir == null || !Files.isDirectory(storageDir)) return null;
        for (String ext : EXTENSIONS) {
            Path candidate = storageDir.resolve("venue-" + venueId + ext);
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    public static boolean hasCustomMap(long venueId) {
        return findCustomMapFile(venueId, DEFAULT_STORAGE_DIR) != null;
    }

    private static String normalize(String input) {
        String nfd = Normalizer.normalize(input, Normalizer.Form.NFD);
        return DIACRITICS.matcher(nfd).replaceAll("").toLowerCase(Locale.ROOT).trim();
    }
}
