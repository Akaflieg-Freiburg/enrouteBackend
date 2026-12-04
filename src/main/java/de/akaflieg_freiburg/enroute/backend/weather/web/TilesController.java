package de.akaflieg_freiburg.enroute.backend.weather.web;

import de.akaflieg_freiburg.enroute.backend.weather.api.TilesApi;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.ParameterName;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.WeatherTile;
import de.akaflieg_freiburg.enroute.backend.weather.service.WeatherTileService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(WeatherApi.BASE_PATH)
@RequiredArgsConstructor
public class TilesController implements TilesApi {

    private final WeatherTileService weatherTileService;

    @Override
    public ResponseEntity<WeatherTile> getWeatherTile(String tileId, String times, @Nullable List<ParameterName> parameters) {
        return ResponseEntity.ok(weatherTileService.tile(tileId, times, parameters));
    }
}
