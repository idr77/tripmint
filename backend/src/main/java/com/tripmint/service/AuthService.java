package com.tripmint.service;

import com.tripmint.exception.ConflictException;
import com.tripmint.exception.UnauthorizedException;
import com.tripmint.model.AppUser;
import com.tripmint.model.AuthResponse;
import com.tripmint.model.LoginRequest;
import com.tripmint.model.RegisterRequest;
import com.tripmint.model.UserProfileResponse;
import com.tripmint.model.UserRole;
import com.tripmint.repository.UserRepository;
import java.time.Clock;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

	private static final String TOKEN_TYPE = "Bearer";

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
			throw new ConflictException("An account with this email already exists");
		}
		AppUser user = new AppUser(
				normalizedEmail,
				passwordEncoder.encode(request.password()),
				request.displayName().trim(),
				UserRole.USER,
				clock.instant());
		AppUser saved = userRepository.save(user);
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
