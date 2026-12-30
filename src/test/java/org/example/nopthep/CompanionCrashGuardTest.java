package org.example.nopthep;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompanionCrashGuardTest {
	@Test
	void deduplicatesOnlyRecentCrashes() {
		String key = "test-" + UUID.randomUUID();
		long start = 1_000_000L;

		assertFalse(CompanionCrashGuard.isDuplicate(key, start));
		assertTrue(CompanionCrashGuard.isDuplicate(key, start + 999L));
		assertFalse(CompanionCrashGuard.isDuplicate(key, start + 2_000L));
		assertFalse(CompanionCrashGuard.isDuplicate(key + "-other", start));
	}
}
