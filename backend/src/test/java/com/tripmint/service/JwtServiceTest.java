package com.tripmint.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tripmint.config.JwtProperties;
import com.tripmint.model.AppUser;
import com.tripmint.model.JwtClaims;
import com.tripmint.model.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

class JwtServiceTest {

	private static final String SECRET = Base64.getEncoder()
			.encodeToString("tripmint-test-secret-key-32-bytes!!".getBytes());
	private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
	private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

	private final JsonMapper objectMapper = JsonMapper.builder().build();

	@Test
	void generatesAndParsesSignedTokenWithUserClaims() {
		JwtService service = new JwtService(objectMapper, new JwtProperties(SECRET, 3600), FIXED_CLOCK);
		AppUser user = user(7L, "alice@tripmint.dev", UserRole.USER);

		JwtService.IssuedToken issued = service.generateToken(user);
		Optional<JwtClaims> parsed = service.parseToken(issued.accessToken());

		assertThat(issued.expiresAt()).isEqualTo(Instant.parse("2026-12-10T11:00:00Z"));
		assertThat(parsed).contains(new JwtClaims(
				7L,
				"alice@tripmint.dev",
				UserRole.USER,
				NOW,
				Instant.parse("2026-12-10T11:00:00Z")));
	}

	@Test
	void rejectsExpiredTokenUsingInjectedClock() {
		JwtService issuer = new JwtService(objectMapper, new JwtProperties(SECRET, 60), FIXED_CLOCK);
		String token = issuer.generateToken(user(1L, "alice@tripmint.dev", UserRole.USER)).accessToken();

		JwtService laterService = new JwtService(objectMapper, new JwtProperties(SECRET, 60), Clock.fixed(NOW.plusSeconds(61), ZoneOffset.UTC));

		assertThat(laterService.parseToken(token)).isEmpty();
	}

	@Test
	void rejectsTokenSignedWithAnotherSecretOrTampered() {
		JwtService issuer = new JwtService(objectMapper, new JwtProperties(SECRET, 3600), FIXED_CLOCK);
		String token = issuer.generateToken(user(1L, "alice@tripmint.dev", UserRole.USER)).accessToken();
		String otherSecret = Base64.getEncoder()
				.encodeToString("another-tripmint-secret-key-32-bytes".getBytes());
		JwtService otherService = new JwtService(objectMapper, new JwtProperties(otherSecret, 3600), FIXED_CLOCK);

		assertThat(otherService.parseToken(token)).isEmpty();
		assertThat(issuer.parseToken(token + "x")).isEmpty();
		assertThat(issuer.parseToken("not-a-jwt")).isEmpty();
		assertThat(issuer.parseToken("")).isEmpty();
	}

	@Test
	void rejectsWeakOrMissingSecret() {
		String shortSecret = Base64.getEncoder().encodeToString("too-short".getBytes());

		assertThatThrownBy(() -> new JwtService(objectMapper, new JwtProperties(shortSecret, 3600), FIXED_CLOCK))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("at least 32 bytes");
		assertThatThrownBy(() -> new JwtService(objectMapper, new JwtProperties("", 3600), FIXED_CLOCK))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("JWT_SECRET");
	}

	private static AppUser user(Long id, String email, UserRole role) {
		AppUser user = new AppUser(email, "hash", "Alice", role, NOW);
		ReflectionTestUtils.setField(user, "id", id);
		return user;
	}
}
