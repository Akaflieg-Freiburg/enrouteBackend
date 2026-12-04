package de.akaflieg_freiburg.enroute.backend.weather.web;

import de.akaflieg_freiburg.enroute.backend.weather.api.model.ParameterName;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addFormatters(FormatterRegistry registry) {
        // Query values use the API names (cloudCover), not the Java enum constants (CLOUD_COVER).
        registry.addConverter(String.class, ParameterName.class, ParameterName::fromValue);
    }

    /** Serves the OpenAPI files, e.g. for Swagger UI. */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/openapi/**").addResourceLocations("classpath:/openapi/");
    }
}
