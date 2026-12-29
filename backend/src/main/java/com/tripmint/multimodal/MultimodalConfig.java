package com.tripmint.multimodal;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(TripCompareProperties.class)
public class MultimodalConfig {
}
