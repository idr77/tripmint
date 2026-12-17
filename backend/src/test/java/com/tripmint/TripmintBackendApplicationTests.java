package com.tripmint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmint.search.SearchLog;
import com.tripmint.search.SearchLogRepository;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "tripmint.flight-provider.type=stub")
@AutoConfigureMockMvc
class TripmintBackendApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private SearchLogRepository searchLogRepository;

	@Value("${spring.jpa.open-in-view}")
	private boolean openInView;

	@Test
	void contextLoadsAndFlywaySchemaMatchesJpaEntity() {
		SearchLog saved = searchLogRepository.save(new SearchLog("PAR", "LIS", new BigDecimal("180.00")));
		assertThat(saved.getId()).isNotNull();
		assertThat(saved.getCreatedAt()).isNotNull();
		assertThat(searchLogRepository.findById(saved.getId())).isPresent();
	}

	@Test
	void mainApplicationPropertiesApplyToTests() {
		assertThat(openInView).isFalse();
	}

	@Test
	void healthEndpointReturnsUp() throws Exception {
		mockMvc.perform(get("/api/v1/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"))
				.andExpect(jsonPath("$.service").value("tripmint-backend"))
				.andExpect(jsonPath("$.timestamp").isNotEmpty());
	}

	@Test
	void unknownEndpointIsUnauthorizedByDefault() throws Exception {
		mockMvc.perform(get("/api/v1/does-not-exist"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.message").value("Authentication required"))
				.andExpect(jsonPath("$.path").value("/api/v1/does-not-exist"));
	}

	@Test
	void h2ConsoleIsNotPublicOutsideLocalProfile() throws Exception {
		mockMvc.perform(get("/h2-console/"))
				.andExpect(status().isUnauthorized());
	}
}
