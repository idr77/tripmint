package com.tripmint.alert;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Activates {@code @Scheduled} processing only when {@code tripmint.alert.scheduler.enabled} is
 * {@code true}. Disabled by default in tests (via {@code src/test/resources/application.yml}) so no
 * cron triggers during test runs; the {@link PriceMonitoringScheduler} bean remains available for
 * direct invocation in tests.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "tripmint.alert.scheduler.enabled", havingValue = "true")
public class AlertSchedulerConfig {
}
