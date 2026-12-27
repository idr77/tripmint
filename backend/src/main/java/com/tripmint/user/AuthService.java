package com.tripmint.user;

import com.tripmint.common.ConflictException;
import com.tripmint.common.UnauthorizedException;
import com.tripmint.user.AppUser;
import com.tripmint.user.AuthResponse;
import com.tripmint.user.LoginRequest;
import com.tripmint.user.RegisterRequest;
import com.tripmint.user.UserProfileResponse;
import com.tripmint.user.UserRole;
import com.tripmint.user.UserRepository;
import java.time.Clock;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

	private static final String TOKEN_TYPE = "Bearer";
	private static final String EMAIL_CONFLICT_MESSAGE = "An account with this email already exists";

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final Clock clock;

	public AuthService(
			UserRepository userRepository,
			PasswordEncoder passwordEncoder,
			JwtService jwtService,
			Clock clock) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.clock = clock;
	}

	@Transactional
	public AuthResponse register(RegisterRequest request) {
		String normalizedEmail = normalizeEmail(request.email());
		if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
			throw new ConflictException(EMAIL_CONFLICT_MESSAGE);
		}
		AppUser user = new AppUser(
				normalizedEmail,
				passwordEncoder.encode(request.password()),
				request.displayName().trim(),
				UserRole.USER,
				clock.instant());
		AppUser saved;
		try {
			saved = userRepository.save(user);
		} catch (DataIntegrityViolationException ex) {
			// Concurrent registration won the unique-email constraint race.
			throw new ConflictException(EMAIL_CONFLICT_MESSAGE);
		}
		return issueResponse(saved);
	}

	@Transactional(readOnly = true)
	public AuthResponse login(LoginRequest request) {
		String normalizedEmail = normalizeEmail(request.email());
		AppUser user = userRepository.findByEmailIgnoreCase(normalizedEmail)
				.filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
				.orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
		return issueResponse(user);
	}

	@Transactional(readOnly = true)
	public UserProfileResponse getProfile(Long userId) {
		AppUser user = userRepository.findById(userId)
				.orElseThrow(() -> new UnauthorizedException("Authentication required"));
		return UserProfileResponse.from(user);
	}

	private AuthResponse issueResponse(AppUser user) {
		JwtService.IssuedToken token = jwtService.generateToken(user);
		return new AuthResponse(
				token.accessToken(),
				TOKEN_TYPE,
				token.expiresAt(),
				UserProfileResponse.from(user));
	}

	private static String normalizeEmail(String email) {
		return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
	}
}
