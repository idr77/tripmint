package com.tripmint.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class AuthServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

	private UserRepository userRepository;
	private JwtService jwtService;
	private AuthService authService;

	@BeforeEach
	void setUp() {
		userRepository = mock(UserRepository.class);
		jwtService = mock(JwtService.class);
		PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
		when(jwtService.generateToken(any()))
				.thenReturn(new JwtService.IssuedToken("signed.jwt.token", Instant.parse("2026-12-11T10:00:00Z")));
		authService = new AuthService(
				userRepository,
				passwordEncoder,
				jwtService,
				Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Test
	void registerNormalizesEmailHashesPasswordAndIssuesToken() {
		when(userRepository.existsByEmailIgnoreCase("alice@tripmint.dev")).thenReturn(false);
		when(userRepository.save(any(AppUser.class))).thenAnswer(invocation -> {
			AppUser saved = invocation.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 12L);
			return saved;
		});

		AuthResponse response = authService.register(
				new RegisterRequest("  Alice@TripMint.dev ", "StrongPassword123", "  Alice  "));

		assertThat(response.accessToken()).isEqualTo("signed.jwt.token");
		assertThat(response.tokenType()).isEqualTo("Bearer");
		assertThat(response.expiresAt()).isEqualTo(Instant.parse("2026-12-11T10:00:00Z"));
		assertThat(response.user().id()).isEqualTo(12L);
		assertThat(response.user().email()).isEqualTo("alice@tripmint.dev");
		assertThat(response.user().displayName()).isEqualTo("Alice");
		assertThat(response.user().role()).isEqualTo(UserRole.USER);
		assertThat(response.user().createdAt()).isEqualTo(NOW);

		org.mockito.ArgumentCaptor<AppUser> captor = org.mockito.ArgumentCaptor.forClass(AppUser.class);
		verify(userRepository).save(captor.capture());
		assertThat(captor.getValue().getPasswordHash()).isNotEqualTo("StrongPassword123");
		assertThat(new BCryptPasswordEncoder().matches("StrongPassword123", captor.getValue().getPasswordHash()))
				.isTrue();
	}

	@Test
	void registerRejectsDuplicateEmailCaseInsensitively() {
		when(userRepository.existsByEmailIgnoreCase("alice@tripmint.dev")).thenReturn(true);

		assertThatThrownBy(() -> authService.register(
				new RegisterRequest("ALICE@tripmint.dev", "StrongPassword123", "Alice")))
				.isInstanceOf(ConflictException.class)
				.hasMessage("An account with this email already exists");
		verify(userRepository, never()).save(any());
	}

	@Test
	void registerTranslatesConcurrentUniqueEmailViolationIntoConflict() {
		when(userRepository.existsByEmailIgnoreCase("alice@tripmint.dev")).thenReturn(false);
		when(userRepository.save(any(AppUser.class)))
				.thenThrow(new DataIntegrityViolationException("users.email unique constraint"));

		assertThatThrownBy(() -> authService.register(
				new RegisterRequest("alice@tripmint.dev", "StrongPassword123", "Alice")))
				.isInstanceOf(ConflictException.class)
				.hasMessage("An account with this email already exists");
		verify(jwtService, never()).generateToken(any());
	}

	@Test
	void loginRejectsUnknownEmailAndWrongPasswordWithSameMessage() {
		when(userRepository.findByEmailIgnoreCase("unknown@tripmint.dev")).thenReturn(Optional.empty());
		AppUser alice = new AppUser(
				"alice@tripmint.dev",
				new BCryptPasswordEncoder(4).encode("StrongPassword123"),
				"Alice",
				UserRole.USER,
				NOW);
		when(userRepository.findByEmailIgnoreCase("alice@tripmint.dev")).thenReturn(Optional.of(alice));

		assertThatThrownBy(() -> authService.login(new LoginRequest("unknown@tripmint.dev", "whatever")))
				.isInstanceOf(UnauthorizedException.class)
				.hasMessage("Invalid email or password");
		assertThatThrownBy(() -> authService.login(new LoginRequest("alice@tripmint.dev", "WrongPassword")))
				.isInstanceOf(UnauthorizedException.class)
				.hasMessage("Invalid email or password");
	}

	@Test
	void loginReturnsTokenAndProfileForValidCredentials() {
		AppUser alice = new AppUser(
				"alice@tripmint.dev",
				new BCryptPasswordEncoder(4).encode("StrongPassword123"),
				"Alice",
				UserRole.USER,
				NOW);
		ReflectionTestUtils.setField(alice, "id", 3L);
		when(userRepository.findByEmailIgnoreCase("alice@tripmint.dev")).thenReturn(Optional.of(alice));

		AuthResponse response = authService.login(new LoginRequest(" Alice@Tripmint.dev ", "StrongPassword123"));

		assertThat(response.accessToken()).isEqualTo("signed.jwt.token");
		assertThat(response.user().id()).isEqualTo(3L);
		assertThat(response.user().email()).isEqualTo("alice@tripmint.dev");
	}

	@Test
	void getProfileReturnsUserOrUnauthorizedWhenDeleted() {
		AppUser alice = new AppUser("alice@tripmint.dev", "hash", "Alice", UserRole.USER, NOW);
		ReflectionTestUtils.setField(alice, "id", 5L);
		when(userRepository.findById(5L)).thenReturn(Optional.of(alice));
		when(userRepository.findById(99L)).thenReturn(Optional.empty());

		UserProfileResponse profile = authService.getProfile(5L);

		assertThat(profile.id()).isEqualTo(5L);
		assertThat(profile.email()).isEqualTo("alice@tripmint.dev");
		assertThatThrownBy(() -> authService.getProfile(99L))
				.isInstanceOf(UnauthorizedException.class);
	}
}
