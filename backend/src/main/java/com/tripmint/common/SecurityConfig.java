package com.tripmint.common;

import com.tripmint.user.JwtAuthenticationFilter;
import com.tripmint.user.JwtProperties;
import com.tripmint.user.JwtService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

	private final ObjectMapper objectMapper;
	private final Clock clock;
	private final boolean localH2Console;

	public SecurityConfig(ObjectMapper objectMapper, Clock clock, Environment environment) {
		this.objectMapper = objectMapper;
		this.clock = clock;
		this.localH2Console = environment.acceptsProfiles(Profiles.of("local"));
	}

	@Bean
	JwtAuthenticationFilter jwtAuthenticationFilter(JwtService jwtService) {
		return new JwtAuthenticationFilter(jwtService);
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationFilter jwtAuthenticationFilter)
			throws Exception {
		if (localH2Console) {
			http.headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));
		}
		return http
				.csrf(AbstractHttpConfigurer::disable)
				.httpBasic(AbstractHttpConfigurer::disable)
				.formLogin(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> {
					if (localH2Console) {
						auth.requestMatchers("/h2-console/**").permitAll();
					}
					auth.requestMatchers(
									HttpMethod.GET,
									"/api/v1/health",
									"/api/v1/pricing/trends",
									"/api/v1/airports",
									"/api/v1/places",
									"/api/v1/boards/public/**")
							.permitAll()
							.requestMatchers(
									HttpMethod.POST,
									"/api/v1/flights/search",
									"/api/v1/flights/search/flexible",
									"/api/v1/trips/compare",
									"/api/v1/trips/compare/flexible",
									"/api/v1/discover",
									"/api/v1/auth/register",
									"/api/v1/auth/login")
							.permitAll()
							.requestMatchers("/error")
							.permitAll()
							.anyRequest()
							.authenticated();
				})
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint((request, response, ex) ->
								writeError(response, request.getRequestURI(), HttpStatus.UNAUTHORIZED, "Authentication required"))
						.accessDeniedHandler((request, response, ex) ->
								writeError(response, request.getRequestURI(), HttpStatus.FORBIDDEN, "Access denied")))
				.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
				.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	private void writeError(
			HttpServletResponse response,
			String path,
			HttpStatus status,
			String message) throws IOException {
		ApiError error = new ApiError(
				clock.instant(),
				status.value(),
				status.getReasonPhrase(),
				message,
				path,
				Map.of());
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.getWriter().write(objectMapper.writeValueAsString(error));
	}
}
