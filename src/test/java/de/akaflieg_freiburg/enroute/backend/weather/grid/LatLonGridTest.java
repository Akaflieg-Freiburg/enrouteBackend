package de.akaflieg_freiburg.enroute.backend.weather.grid;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LatLonGridTest {

    /** ICON-EU grid as read from the DWD files. */
    private final LatLonGrid iconEu = new LatLonGrid(29.5, -23.5, 0.0625, 0.0625, 657, 1377);

    @Test
    void extentOfIconEuGrid() {
        assertThat(iconEu.north()).isEqualTo(70.5);
        assertThat(iconEu.east()).isEqualTo(62.5);
        assertThat(iconEu.size()).isEqualTo(904_689);
    }

    @Test
    void clippedSubGridIncludesBoxEdges() {
        SubGrid subGrid = iconEu.subGridClippedTo(new GeoBox(47, 5, 55, 16)).orElseThrow();

        assertThat(subGrid.grid().south()).isEqualTo(47.0);
        assertThat(subGrid.grid().west()).isEqualTo(5.0);
        assertThat(subGrid.grid().north()).isEqualTo(55.0);
        assertThat(subGrid.grid().east()).isEqualTo(16.0);
        assertThat(subGrid.grid().rows()).isEqualTo(8 * 16 + 1);
        assertThat(subGrid.grid().cols()).isEqualTo(11 * 16 + 1);
    }

    @Test
    void clippedSubGridIsLimitedToGrid() {
        SubGrid subGrid = iconEu.subGridClippedTo(new GeoBox(60, 50, 80, 90)).orElseThrow();

        assertThat(subGrid.grid().north()).isEqualTo(70.5);
        assertThat(subGrid.grid().east()).isEqualTo(62.5);
    }

    @Test
    void clippedSubGridOutsideGridIsEmpty() {
        assertThat(iconEu.subGridClippedTo(new GeoBox(-10, 0, -5, 5))).isEmpty();
    }

    @Test
    void tileSubGridSharesEdgesWithNeighbours() {
        SubGrid tile = iconEu.subGridIfInside(new TileId(47, 7).box()).orElseThrow();

        assertThat(tile.grid().rows()).isEqualTo(17);
        assertThat(tile.grid().cols()).isEqualTo(17);
        assertThat(tile.grid().south()).isEqualTo(47.0);
        assertThat(tile.grid().north()).isEqualTo(48.0);

        SubGrid north = iconEu.subGridIfInside(new TileId(48, 7).box()).orElseThrow();
        assertThat(north.firstRow()).isEqualTo(tile.firstRow() + tile.grid().rows() - 1);
    }

    @Test
    void tileSubGridRejectsPartlyCoveredTiles() {
        assertThat(iconEu.subGridIfInside(new TileId(50, -24).box())).isEmpty();
        assertThat(iconEu.subGridIfInside(new TileId(29, 0).box())).isEmpty();
        assertThat(iconEu.subGridIfInside(new TileId(70, 0).box())).isEmpty();
        assertThat(iconEu.subGridIfInside(new TileId(69, 61).box())).isPresent();
    }

    @Test
    void subGridExtractsItsValues() {
        var grid = new LatLonGrid(0, 0, 1, 1, 3, 4);
        float[] values = new float[12];
        for (int i = 0; i < values.length; i++) {
            values[i] = i;
        }
        SubGrid subGrid = grid.subGridClippedTo(new GeoBox(1, 1, 2, 2)).orElseThrow();

        assertThat(subGrid.extractFrom(values)).containsExactly(5, 6, 9, 10);
        assertThat(subGrid.parentIndex(1, 0)).isEqualTo(9);
    }
}
