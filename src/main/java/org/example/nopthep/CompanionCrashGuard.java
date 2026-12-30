package org.example.nopthep;

import net.fabricmc.loader.api.FabricLoader;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentHashMap;

public final class CompanionCrashGuard {
	private static final ConcurrentHashMap<String, Long> RECENT = new ConcurrentHashMap<>();

	private CompanionCrashGuard() {
	}

	public static void capture(Throwable throwable, String message) {
		if (throwable == null) {
			return;
		}

		try {
			String key = throwable.getClass().getName() + ":" + throwable.getMessage();
			long now = System.currentTimeMillis();
			if (isDuplicate(key, now)) {
				return;
			}

			StringWriter stack = new StringWriter();
			throwable.printStackTrace(new PrintWriter(stack));
			boolean elinotpohue = containsElinotpohue(throwable);
			Path directory = FabricLoader.getInstance().getGameDir().resolve("nopthep").resolve("crashes");
			Files.createDirectories(directory);
			Path report = directory.resolve("crash-" + now + "-" + Long.toHexString(System.nanoTime()) + ".txt");
			String text = "Elinotpohue companion crash report\n"
				+ "Time: " + now + "\n"
				+ "Message: " + message + "\n"
				+ "Elinotpohue frames: " + elinotpohue + "\n\n"
				+ stack;
			Files.writeString(report, text, StandardCharsets.UTF_8);
			NoPthepMod.LOGGER.warn("Crash report saved to {}", report);
		} catch (Throwable ignored) {
		}
	}

	static boolean isDuplicate(String key, long now) {
		Long previous = RECENT.put(key, now);
		return previous != null && now - previous < 1000L;
	}

	private static boolean containsElinotpohue(Throwable throwable) {
		for (Throwable current = throwable; current != null; current = current.getCause()) {
			for (StackTraceElement frame : current.getStackTrace()) {
				String name = frame.getClassName();
				if (name.startsWith("org.example.ronin.") || name.contains("elinotpohue")) {
					return true;
				}
			}
		}
		return false;
	}
}
