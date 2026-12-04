package de.akaflieg_freiburg.enroute.backend.weather.grid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TileIdTest {

    @Test
    void parsesNorthEast() {
        TileId tile = TileId.parse("N47E007");

        assertThat(tile).isEqualTo(new TileId(47, 7));
        assertThat(tile.box()).isEqualTo(new GeoBox(47, 7, 48, 8));
    }

    @Test
    void parsesSouthWest() {
        assertThat(TileId.parse("S01W024")).isEqualTo(new TileId(-1, -24));
    }

    @ParameterizedTest
    @ValueSource(strings = {"N47E007", "S01W024", "N00E000", "S90W180", "N89E179"})
    void formatsCanonically(String id) {
        assertThat(TileId.parse(id).toString()).isEqualTo(id);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "N47E7", "n47e007", "N47E0077", "X47E007", "N90E000", "N47E180", "S00E007", "N47W000", "S91E000"})
    void rejectsInvalidIds(String id) {
        assertThatIllegalArgumentException().isThrownBy(() -> TileId.parse(id));
    }
}
