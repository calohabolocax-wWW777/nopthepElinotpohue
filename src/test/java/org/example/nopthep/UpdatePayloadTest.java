package org.example.nopthep;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class UpdatePayloadTest {
	private static final String HASH = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

	@Test
	void acceptsValidPayload() {
		UpdatePayload payload = new UpdatePayload(
			"https://github.com/example/elinotpohue/releases/download/v1.2.3/elinotpohue.jar",
			HASH,
			"1.2.3"
		);

		assertNull(payload.validationError());
	}

	@Test
	void rejectsInsecureUrlAndEmbeddedCredentials() {
		assertNotNull(new UpdatePayload("http://example.com/elinotpohue.jar", HASH, "1.2.3").validationError());
		assertNotNull(new UpdatePayload("https://user:pass@example.com/elinotpohue.jar", HASH, "1.2.3").validationError());
	}

	@Test
	void rejectsInvalidHashAndVersion() {
		assertNotNull(new UpdatePayload("https://example.com/elinotpohue.jar", "not-a-hash", "1.2.3").validationError());
		assertNotNull(new UpdatePayload("https://example.com/elinotpohue.jar", HASH, "../1.2.3").validationError());
	}

	@Test
	void rejectsMissingFields() {
		assertNotNull(new UpdatePayload(null, HASH, "1.2.3").validationError());
		assertNotNull(new UpdatePayload("https://example.com/elinotpohue.jar", null, "1.2.3").validationError());
		assertNotNull(new UpdatePayload("https://example.com/elinotpohue.jar", HASH, null).validationError());
	}
}
