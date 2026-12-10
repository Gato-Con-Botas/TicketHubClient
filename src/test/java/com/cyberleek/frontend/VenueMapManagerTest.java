package com.cyberleek.frontend;

import com.cyberleek.frontend.model.Venue;
import com.cyberleek.frontend.util.VenueMapManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VenueMapManagerTest {

    @TempDir
    Path tempDir;

    @Test
    void resolvesBundledVenueMapsByVenueName() {
        Venue diana = new Venue();
        diana.setName("Teatro Diana");
        assertNotNull(VenueMapManager.findBundledResourceUrl(diana));
        assertTrue(VenueMapManager.findBundledResourcePath(diana).endsWith("teatro-diana.png"));

        Venue telcel = new Venue();
        telcel.setName("Teatro Telcel");
        assertNotNull(VenueMapManager.findBundledResourceUrl(telcel));
        assertTrue(VenueMapManager.findBundledResourcePath(telcel).endsWith("teatro-telcel.png"));

        Venue telmex = new Venue();
        telmex.setName("Auditorio Telmex");
        assertNotNull(VenueMapManager.findBundledResourceUrl(telmex));
        assertTrue(VenueMapManager.findBundledResourcePath(telmex).endsWith("auditorio-telmex.jpg"));

        Venue unknown = new Venue();
        unknown.setName("Foro Desconocido");
        assertNull(VenueMapManager.findBundledResourcePath(unknown));
    }

    @Test
    void savesAndClearsOrganizerCustomVenueMap() throws Exception {
        Path fakePng = tempDir.resolve("custom-map.png");
        Files.write(fakePng, new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 1, 2, 3, 4});

        VenueMapManager.saveCustomMap(42L, fakePng, tempDir);
        Path saved = VenueMapManager.findCustomMapFile(42L, tempDir);
        assertNotNull(saved);
        assertEquals("venue-42.png", saved.getFileName().toString());

        VenueMapManager.clearCustomMap(42L, tempDir);
        assertNull(VenueMapManager.findCustomMapFile(42L, tempDir));

        Path badExt = tempDir.resolve("invalid.avif");
        Files.write(badExt, new byte[]{1, 2, 3});
        assertThrows(Exception.class, () -> VenueMapManager.saveCustomMap(42L, badExt, tempDir));
    }
}
