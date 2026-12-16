package com.tripmint.service;

import com.tripmint.config.JwtProperties;
import com.tripmint.model.AppUser;
import com.tripmint.model.JwtClaims;
import com.tripmint.model.UserRole;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class JwtService {

	private static final String HMAC_ALGORITHM = "HmacSHA256";
	private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
	private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
	private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

	private final ObjectMapper objectMapper;
	private final byte[] secretKey;
	private final long expirationSeconds;
	private final Clock clock;

	public JwtService(ObjectMapper objectMapper, JwtProperties properties, Clock clock) {
		this.objectMapper = objectMapper;
		this.secretKey = decodeSecret(properties.secret());
		this.expirationSeconds = properties.expirationSeconds();
		this.clock = clock;
	}

	public IssuedToken generateToken(AppUser user) {
		Instant issuedAt = clock.instant();
		Instant expiresAt = issuedAt.plusSeconds(expirationSeconds);

		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("sub", String.valueOf(user.getId()));
		payload.put("email", user.getEmail());
		payload.put("role", user.getRole().name());
		payload.put("iat", issuedAt.getEpochSecond());
		payload.put("exp", expiresAt.getEpochSecond());

		String encodedHeader = URL_ENCODER.encodeToString(HEADER_JSON.getBytes(StandardCharsets.UTF_8));
		String encodedPayload = URL_ENCODER.encodeToString(
				objectMapper.writeValueAsString(payload).getBytes(StandardCharsets.UTF_8));
		String signingInput = encodedHeader + "." + encodedPayload;
		String signature = URL_ENCODER.encodeToString(sign(signingInput));
		return new IssuedToken(signingInput + "." + signature, expiresAt);
	}

	public Optional<JwtClaims> parseToken(String token) {
		if (token == null || token.isBlank()) {
			return Optional.empty();
		}
		String[] parts = token.split("\\.");
		if (parts.length != 3) {
			return Optional.empty();
		}
		try {
			String signingInput = parts[0] + "." + parts[1];
			byte[] expectedSignature = sign(signingInput);
			byte[] providedSignature = URL_DECODER.decode(parts[2]);
			if (!MessageDigest.isEqual(expectedSignature, providedSignature)) {
				return Optional.empty();
			}

			byte[] payloadBytes = URL_DECODER.decode(parts[1]);
			@SuppressWarnings("unchecked")
			Map<String, Object> payload = objectMapper.readValue(payloadBytes, Map.class);
			Long userId = Long.valueOf(String.valueOf(payload.get("sub")));
			String email = String.valueOf(payload.get("email"));
			UserRole role = UserRole.valueOf(String.valueOf(payload.get("role")));
			Instant issuedAt = Instant.ofEpochSecond(((Number) payload.get("iat")).longValue());
			Instant expiresAt = Instant.ofEpochSecond(((Number) payload.get("exp")).longValue());
			if (!expiresAt.isAfter(clock.instant())) {
				return Optional.empty();
			}
			return Optional.of(new JwtClaims(userId, email, role, issuedAt, expiresAt));
		} catch (RuntimeException ex) {
			return Optional.empty();
		}
	}

	private byte[] sign(String input) {
		try {
			Mac mac = Mac.getInstance(HMAC_ALGORITHM);
			mac.init(new SecretKeySpec(secretKey, HMAC_ALGORITHM));
			return mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
		} catch (Exception ex) {
			throw new IllegalStateException("Unable to sign JWT", ex);
		}
	}

	private static byte[] decodeSecret(String secret) {
		if (secret == null || secret.isBlank()) {
			throw new IllegalStateException("JWT_SECRET must be configured (Base64-encoded HMAC key)");
		}
		try {
			byte[] decoded = Base64.getDecoder().decode(secret);
			if (decoded.length < 32) {
				throw new IllegalStateException("JWT_SECRET must decode to at least 32 bytes");
			}
			return decoded;
		} catch (IllegalArgumentException ex) {
			throw new IllegalStateException("JWT_SECRET must be a valid Base64-encoded HMAC key", ex);
		}
	}

	public record IssuedToken(String accessToken, Instant expiresAt) {
	}
}
