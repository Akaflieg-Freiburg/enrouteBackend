package de.akaflieg_freiburg.enroute.backend.weather.service;

import de.akaflieg_freiburg.enroute.backend.weather.api.model.BoundingBox;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.Source;
import de.akaflieg_freiburg.enroute.backend.weather.grid.GeoBox;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import lombok.experimental.UtilityClass;

/** Small conversions to API model values, shared by the services. */
@UtilityClass
class ApiConversions {

    static Source source() {
        return new Source(
                "Deutscher Wetterdienst (DWD)",
                "Data basis: Deutscher Wetterdienst, ICON-EU model"
        );
    }

    static BoundingBox boundingBox(GeoBox box) {
        return new BoundingBox(box.south(), box.west(), box.north(), box.east());
    }

    static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
