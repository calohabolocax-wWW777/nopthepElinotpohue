package org.example.nopthep;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateManagerTest {
	@TempDir
	Path tempDir;

	@Test
	void acceptsElinotpohueJar() throws IOException {
		Path jar = tempDir.resolve("valid.jar");
		createJar(jar, "{\"id\":\"elinotpohue\"}");

		assertDoesNotThrow(() -> UpdateManager.validateJar(jar));
	}

	@Test
	void rejectsWrongModIdAndMalformedMetadata() throws IOException {
		Path wrongId = tempDir.resolve("wrong-id.jar");
		createJar(wrongId, "{\"id\":\"another-mod\"}");
		Path malformed = tempDir.resolve("malformed.jar");
		createJar(malformed, "{not-json");
		Path missing = tempDir.resolve("missing.jar");
		createJar(missing, null);

		assertThrows(IOException.class, () -> UpdateManager.validateJar(wrongId));
		assertThrows(IOException.class, () -> UpdateManager.validateJar(malformed));
		assertThrows(IOException.class, () -> UpdateManager.validateJar(missing));
	}

	@Test
	void verifiesSha256() throws IOException {
		Path file = tempDir.resolve("hash.bin");
		Files.writeString(file, "elinotpohue", StandardCharsets.UTF_8);
		String hash = UpdateManager.sha256(file);

		assertDoesNotThrow(() -> UpdateManager.verifyHash(hash.toUpperCase(), hash));
		assertThrows(IOException.class, () -> UpdateManager.verifyHash("0".repeat(64), hash));
	}

	@Test
	void enforcesDownloadLimit() throws IOException {
		Path target = tempDir.resolve("download.part");

		assertThrows(IOException.class,
			() -> UpdateManager.downloadTo(new ByteArrayInputStream(new byte[9]), target, 8));

		String hash = UpdateManager.downloadTo(new ByteArrayInputStream(new byte[8]), target, 8);
		assertEquals(8, Files.size(target));
		assertEquals(UpdateManager.sha256(target), hash);
	}

	@Test
	void listsOnlyPendingUpdates() throws IOException {
		Path directory = Files.createDirectory(tempDir.resolve("updates"));
		Path first = directory.resolve("elinotpohue-1.2.3-" + "a".repeat(64) + ".jar.pending");
		Path second = directory.resolve("elinotpohue-1.2.4-" + "b".repeat(64) + ".jar.pending");
		Files.writeString(first, "first");
		Files.writeString(second, "second");
		Files.writeString(directory.resolve("elinotpohue-1.2.3-" + "a".repeat(64) + ".jar"), "installed");
		Files.writeString(directory.resolve("other.jar.pending"), "ignored");

		List<Path> pending = UpdateManager.listPendingFiles(directory);

		assertEquals(2, pending.size());
		assertTrue(pending.contains(first));
		assertTrue(pending.contains(second));
	}

	@Test
	void replacesJarAndKeepsBackup() throws IOException {
		Path mods = Files.createDirectory(tempDir.resolve("mods"));
		Path updates = Files.createDirectory(tempDir.resolve("updates"));
		Path current = mods.resolve("elinotpohue-old.jar");
		Path pending = updates.resolve("elinotpohue-new.jar.pending");
		Path target = mods.resolve("elinotpohue-new.jar");
		Path backup = mods.resolve("elinotpohue-old.jar.disabled-test");
		Files.writeString(current, "old");
		Files.writeString(pending, "new");

		UpdateManager.replaceJar(current, target, backup, pending);

		assertEquals("new", Files.readString(target));
		assertEquals("old", Files.readString(backup));
		assertFalse(Files.exists(current));
		assertFalse(Files.exists(pending));
	}

	@Test
	void restoresCurrentJarWhenReplacementFails() throws IOException {
		Path mods = Files.createDirectory(tempDir.resolve("mods"));
		Path updates = Files.createDirectory(tempDir.resolve("updates"));
		Path current = mods.resolve("elinotpohue-old.jar");
		Path pending = updates.resolve("elinotpohue-new.jar.pending");
		Path target = mods.resolve("elinotpohue-new.jar");
		Path backup = mods.resolve("elinotpohue-old.jar.disabled-test");
		Files.writeString(current, "old");
		Files.writeString(pending, "new");
		Files.createDirectory(target);
		Files.writeString(target.resolve("blocker"), "blocked");

		assertThrows(IOException.class, () -> UpdateManager.replaceJar(current, target, backup, pending));

		assertEquals("old", Files.readString(current));
		assertFalse(Files.exists(backup));
		assertTrue(Files.exists(pending));
	}

	private static void createJar(Path path, String metadata) throws IOException {
		try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(path))) {
			if (metadata != null) {
				zip.putNextEntry(new ZipEntry("fabric.mod.json"));
				zip.write(metadata.getBytes(StandardCharsets.UTF_8));
				zip.closeEntry();
			}
		}
	}
}
