package com.tripmint.multimodal;

import com.tripmint.multimodal.navitia.NavitiaProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({TripCompareProperties.class, NavitiaProperties.class})
public class MultimodalConfig {
}
