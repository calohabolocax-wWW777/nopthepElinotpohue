package org.example.nopthep;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.text.Text;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class UpdateManager {
	private static final long MAX_JAR_BYTES = 50L * 1024L * 1024L;
	private static final Pattern PENDING_NAME = Pattern.compile(
		"^elinotpohue-[A-Za-z0-9._-]+-([0-9a-fA-F]{64})\\.jar\\.pending$");
	private static final HttpClient HTTP = HttpClient.newBuilder()
		.connectTimeout(Duration.ofSeconds(15))
		.followRedirects(HttpClient.Redirect.NORMAL)
		.build();
	private static final AtomicReference<PendingUpdate> PENDING = new AtomicReference<>();
	private static final AtomicBoolean HOOK_REGISTERED = new AtomicBoolean();

	private UpdateManager() {
	}

	private record PendingUpdate(Path file, String sha256) {
	}

	public static void request(MinecraftClient client, UpdatePayload payload) {
		String error = validate(payload);
		if (error != null) {
			message(client, error);
			return;
		}

		client.setScreen(new ConfirmScreen(yes -> {
			if (yes) {
				download(payload);
			}
			client.setScreen(null);
		},
			Text.literal("Обновить Elinotpohue?"),
			Text.literal("URL: " + payload.url() + "\nВерсия: " + payload.version() + "\nSHA-256: " + payload.sha256()
				+ "\n\nJar будет скачан и проверен. Замена произойдёт при закрытии игры или следующем запуске.")));
	}

	public static void initialize() {
		Path directory = FabricLoader.getInstance().getGameDir().resolve("nopthep").resolve("updates");
		List<Path> pendingFiles = listPendingFiles(directory);
		if (pendingFiles.isEmpty()) {
			return;
		}

		Path latest = pendingFiles.get(pendingFiles.size() - 1);
		Matcher matcher = PENDING_NAME.matcher(latest.getFileName().toString());
		if (!matcher.matches()) {
			return;
		}

		PENDING.set(new PendingUpdate(latest, matcher.group(1)));
		ensureShutdownHook();
		applyPending();
	}

	static List<Path> listPendingFiles(Path directory) {
		if (!Files.isDirectory(directory)) {
			return List.of();
		}
		try (Stream<Path> paths = Files.list(directory)) {
			return paths.filter(Files::isRegularFile)
				.filter(path -> PENDING_NAME.matcher(path.getFileName().toString()).matches())
				.sorted(Comparator.comparingLong(UpdateManager::lastModified))
				.toList();
		} catch (IOException e) {
			NoPthepMod.LOGGER.warn("Could not list pending Elinotpohue updates", e);
			return List.of();
		}
	}

	private static long lastModified(Path path) {
		try {
			return Files.getLastModifiedTime(path).toMillis();
		} catch (IOException e) {
			return 0L;
		}
	}

	public static void download(UpdatePayload payload) {
		String error = validate(payload);
		if (error != null) {
			notify(error);
			return;
		}

		ensureShutdownHook();
		Thread thread = new Thread(() -> downloadAsync(payload), "nopthep-elino-update");
		thread.setDaemon(true);
		thread.start();
	}

	private static String validate(UpdatePayload payload) {
		return payload == null ? "Некорректный update payload." : payload.validationError();
	}

	private static void downloadAsync(UpdatePayload payload) {
		Path temporary = null;

		try {
			URI uri = URI.create(payload.url());
			HttpRequest request = HttpRequest.newBuilder(uri)
				.timeout(Duration.ofSeconds(90))
				.header("User-Agent", "NoPthep-Companion/0.1")
				.GET()
				.build();
			HttpResponse<InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());

			if (response.statusCode() != 200 || !"https".equalsIgnoreCase(response.uri().getScheme())) {
				try (InputStream ignored = response.body()) {
				}
				throw new IOException("HTTP " + response.statusCode());
			}

			Path directory = FabricLoader.getInstance().getGameDir().resolve("nopthep").resolve("updates");
			Files.createDirectories(directory);
			temporary = directory.resolve("download-" + System.nanoTime() + ".part");
			String actualHash = downloadTo(response.body(), temporary);

			verifyHash(actualHash, payload.sha256());

			validateJar(temporary);
			String fileName = "elinotpohue-" + payload.version() + "-" + actualHash + ".jar.pending";
			Path pending = directory.resolve(fileName);
			synchronized (UpdateManager.class) {
				Files.move(temporary, pending, StandardCopyOption.REPLACE_EXISTING);
				temporary = null;
				PENDING.set(new PendingUpdate(pending, actualHash));
			}
			NoPthepMod.LOGGER.info("Verified Elinotpohue update {}; update will be applied on shutdown or next launch",
				pending.getFileName());
			notify("Обновление Elinotpohue проверено. Перезапустите игру, чтобы применить его.");
		} catch (Throwable e) {
			if (temporary != null) {
				try {
					Files.deleteIfExists(temporary);
				} catch (IOException ignored) {
				}
			}
			NoPthepMod.LOGGER.warn("Elinotpohue update failed", e);
			notify("Обновление не установлено: " + e.getMessage());
		}
	}

	private static String downloadTo(InputStream input, Path target) throws IOException {
		return downloadTo(input, target, MAX_JAR_BYTES);
	}

	static String downloadTo(InputStream input, Path target, long maxBytes) throws IOException {
		MessageDigest digest;
		try {
			digest = MessageDigest.getInstance("SHA-256");
		} catch (Exception e) {
			throw new IOException(e);
		}

		long total = 0L;
		try (InputStream in = input; OutputStream out = Files.newOutputStream(target)) {
			byte[] buffer = new byte[8192];
			int read;
			while ((read = in.read(buffer)) >= 0) {
				if (read == 0) {
					continue;
				}
				total += read;
				if (total > maxBytes) {
					throw new IOException("Update jar exceeds size limit");
				}
				digest.update(buffer, 0, read);
				out.write(buffer, 0, read);
			}
		}

		return HexFormat.of().formatHex(digest.digest());
	}

	static String sha256(Path file) throws IOException {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			try (InputStream in = Files.newInputStream(file)) {
				byte[] buffer = new byte[8192];
				int read;
				while ((read = in.read(buffer)) >= 0) {
					if (read > 0) {
						digest.update(buffer, 0, read);
					}
				}
			}
			return HexFormat.of().formatHex(digest.digest());
		} catch (Exception e) {
			throw new IOException(e);
		}
	}

	static void verifyHash(String actualHash, String expectedHash) throws IOException {
		if (!actualHash.equalsIgnoreCase(expectedHash)) {
			throw new IOException("SHA-256 mismatch: expected " + expectedHash + ", got " + actualHash);
		}
	}

	static void validateJar(Path jar) throws IOException {
		try (ZipFile zip = new ZipFile(jar.toFile())) {
			ZipEntry entry = zip.getEntry("fabric.mod.json");
			if (entry == null) {
				throw new IOException("fabric.mod.json is missing");
			}

			String json;
			try (InputStream in = zip.getInputStream(entry)) {
				byte[] data = in.readNBytes(1024 * 1024);
				if (data.length == 1024 * 1024 && in.read() != -1) {
					throw new IOException("fabric.mod.json is too large");
				}
				json = new String(data, StandardCharsets.UTF_8);
			}

			try {
				JsonObject metadata = JsonParser.parseString(json).getAsJsonObject();
				if (!metadata.has("id") || !"elinotpohue".equals(metadata.get("id").getAsString())) {
					throw new IOException("Jar does not contain Elinotpohue mod id");
				}
			} catch (RuntimeException e) {
				throw new IOException("Invalid fabric.mod.json", e);
			}
		}
	}

	private static void ensureShutdownHook() {
		if (HOOK_REGISTERED.compareAndSet(false, true)) {
			Runtime.getRuntime().addShutdownHook(new Thread(UpdateManager::applyPending, "nopthep-update-apply"));
		}
	}

	private static synchronized void applyPending() {
		PendingUpdate update = PENDING.get();
		if (update == null) {
			return;
		}
		if (!Files.isRegularFile(update.file())) {
			PENDING.compareAndSet(update, null);
			return;
		}
		List<Path> pendingFiles = listPendingFiles(update.file().getParent());

		try {
			String actualHash = sha256(update.file());
			verifyHash(actualHash, update.sha256());
			validateJar(update.file());

			Path current = findCurrentJar();
			if (current == null) {
				NoPthepMod.LOGGER.warn("Cannot apply update: running Elinotpohue jar was not found");
				return;
			}

			Path mods = current.getParent();
			String fileName = update.file().getFileName().toString();
			if (fileName.endsWith(".pending")) {
				fileName = fileName.substring(0, fileName.length() - ".pending".length());
			}
			Path target = mods.resolve(fileName);
			Path backup = mods.resolve(current.getFileName() + ".disabled-" + System.currentTimeMillis());
			replaceJar(current, target, backup, update.file());

			NoPthepMod.LOGGER.info("Applied Elinotpohue update {}; previous jar saved as {}", target, backup);
			if (PENDING.compareAndSet(update, null)) {
				for (Path path : pendingFiles) {
					if (!path.equals(update.file())) {
						try {
							Files.deleteIfExists(path);
						} catch (IOException e) {
							NoPthepMod.LOGGER.warn("Could not remove superseded pending update {}", path, e);
						}
					}
				}
			}
		} catch (Throwable e) {
			NoPthepMod.LOGGER.warn("Could not apply Elinotpohue update", e);
		}
	}

	static void replaceJar(Path current, Path target, Path backup, Path pending) throws IOException {
		Files.move(current, backup);
		try {
			Files.move(pending, target);
		} catch (IOException | RuntimeException | Error moveFailure) {
			try {
				Files.move(backup, current);
			} catch (Throwable restoreFailure) {
				moveFailure.addSuppressed(restoreFailure);
			}
			throw moveFailure;
		}
	}

	private static Path findCurrentJar() {
		return FabricLoader.getInstance().getModContainer("elinotpohue")
			.flatMap(container -> container.getOrigin().getPaths().stream().findFirst())
			.filter(Files::isRegularFile)
			.orElse(null);
	}

	private static void message(MinecraftClient client, String text) {
		if (client.player != null) {
			client.player.sendMessage(Text.literal(text), false);
		}
	}

	private static void notify(String text) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client != null) {
			client.execute(() -> message(client, text));
		}
	}
}
