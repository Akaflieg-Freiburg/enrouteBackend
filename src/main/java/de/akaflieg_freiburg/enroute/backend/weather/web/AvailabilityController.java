package de.akaflieg_freiburg.enroute.backend.weather.web;

import de.akaflieg_freiburg.enroute.backend.weather.api.AvailabilityApi;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.WeatherAvailability;
import de.akaflieg_freiburg.enroute.backend.weather.service.AvailabilityService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(WeatherApiConstants.BASE_PATH)
@RequiredArgsConstructor
public class AvailabilityController implements AvailabilityApi {

    private final AvailabilityService availabilityService;

    @Override
    public ResponseEntity<WeatherAvailability> getWeatherAvailability() {
        return ResponseEntity.ok(availabilityService.availability());
    }
}
