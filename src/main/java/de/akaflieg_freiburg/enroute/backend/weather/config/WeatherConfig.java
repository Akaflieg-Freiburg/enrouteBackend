package de.akaflieg_freiburg.enroute.backend.weather.config;

import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(WeatherProperties.class)
public class WeatherConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
