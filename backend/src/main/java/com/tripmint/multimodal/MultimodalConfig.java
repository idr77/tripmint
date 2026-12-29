package com.tripmint.multimodal;

import com.tripmint.multimodal.navitia.NavitiaProperties;
import com.tripmint.multimodal.overpass.OverpassProperties;
import com.tripmint.multimodal.transitous.TransitousProperties;
import com.tripmint.search.serpapi.SerpApiProperties;
import com.tripmint.search.travelpayouts.TravelpayoutsProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({
	TripCompareProperties.class,
	NavitiaProperties.class,
	TransitousProperties.class,
	OverpassProperties.class,
	TravelpayoutsProperties.class,
	SerpApiProperties.class
})
public class MultimodalConfig {
}
