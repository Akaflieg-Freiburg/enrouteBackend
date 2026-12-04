import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Derives cloud layers (contiguous model levels with CLC > 50 %) for tile N47E007 and compares the
 * lowest base with CEILING and the highest top with HTOP_CON.
 * Args: hhlDir clcDir singleLevelDir step(000|006)
 */
public class Layers {
    static final double FL200_M = 6096;
    static final float THRESHOLD = 50;
    static final int TOP_LEVEL = 43;

    record Layer(double base, double top, float maxCover, int levels) {}

    public static void main(String[] a) throws Exception {
        Locale.setDefault(Locale.ROOT);
        Path hhlDir = Path.of(a[0]), clcDir = Path.of(a[1]), slDir = Path.of(a[2]);
        String step = a[3];
        Grib.Field[] hhl = new Grib.Field[76], clc = new Grib.Field[75];
        for (int k = TOP_LEVEL; k <= 75; k++) hhl[k] = Grib.read(find(hhlDir, "_" + k + "_HHL"));
        for (int k = TOP_LEVEL; k <= 74; k++) clc[k] = Grib.read(find(clcDir, "_" + step + "_" + k + "_CLC"));
        Grib.Field ceiling = Grib.read(find(slDir, "_" + step + "_CEILING"));
        Grib.Field htop = Grib.read(find(slDir, "_" + step + "_HTOP_CON"));
        Grib.Field hbas = Grib.read(find(slDir, "_" + step + "_HBAS_CON"));
        Grib.Field clcl = Grib.read(find(slDir, "_" + step + "_CLCL"));

        int points = 0, withLayer = 0, moreThan3 = 0, ceilAgree = 0, ceilAgreeInterp = 0, ceilDefined = 0, both = 0, onlyCeiling = 0, onlyLayers = 0, convective = 0, convectiveBelow = 0, convectiveTopMatch = 0;
        int thinGaps = 0, onTop = 0;
        double sumAbs = 0, sumAbsInterp = 0;
        List<Double> diffs = new ArrayList<>();
        int[] layerCount = new int[10];
        List<String> samples = new ArrayList<>();
        Grib.Field g = hhl[75];
        for (double lat = 47; lat <= 48 + 1e-9; lat += g.step()) {
            for (double lon = 7; lon <= 8 + 1e-9; lon += g.step()) {
                int i = g.index(lat, lon);
                points++;
                List<Layer> layers = new ArrayList<>();
                int start = -1;
                float max = 0;
                for (int k = 74; k >= TOP_LEVEL - 1; k--) {
                    boolean inside = k >= TOP_LEVEL && hhl[k + 1].v()[i] < FL200_M && clc[k].v()[i] > THRESHOLD;
                    if (inside) {
                        if (start < 0) { start = k; max = 0; }
                        max = Math.max(max, clc[k].v()[i]);
                    } else if (start >= 0) {
                        layers.add(new Layer(hhl[start + 1].v()[i], hhl[k + 1].v()[i], max, start - k));
                        start = -1;
                    }
                }
                for (int j = 1; j < layers.size(); j++) if (layers.get(j).base() - layers.get(j - 1).top() < 150) thinGaps++;
                layerCount[Math.min(layers.size(), 9)]++;
                if (layers.size() > 3) moreThan3++;
                if (!layers.isEmpty()) withLayer++;
                // "VFR on top": a layer exists and its top is below FL200 with no cloud > 50 % above up to FL200
                if (!layers.isEmpty() && layers.getLast().top() < FL200_M - 300) onTop++;
                float ce = ceiling.v()[i];
                boolean ceilBelow = ce < FL200_M;
                if (ceilBelow) ceilDefined++;
                if (ceilBelow && !layers.isEmpty()) {
                    both++;
                    double d = layers.getFirst().base() - ce, di = interpolatedBase(hhl, clc, i) - ce;
                    sumAbs += Math.abs(d); sumAbsInterp += Math.abs(di); diffs.add(di);
                    if (Math.abs(d) <= 100) ceilAgree++;
                    if (Math.abs(di) <= 100) ceilAgreeInterp++;
                } else if (ceilBelow) {
                    onlyCeiling++;
                    int km = 74;
                    for (int k = 74; k >= TOP_LEVEL; k--) if (clc[k].v()[i] > clc[km].v()[i]) km = k;
                    float nmax = 0;
                    for (int dr = -1; dr <= 1; dr++) for (int dc = -1; dc <= 1; dc++) nmax = Math.min(nmax == 0 ? 99999 : nmax, ceiling.v()[i + dr * g.cols() + dc]);
                    System.out.printf("only CEILING %.4fN %.4fE: CEILING %.0f, column max CLC %.0f%% at %.0f m, min CEILING of 3x3 neighbours %.0f%n",
                            lat, lon, ce, clc[km].v()[i], mid(hhl, km, i), nmax);
                }
                else if (!layers.isEmpty()) onlyLayers++;
                float ht = htop.v()[i];
                if (ht > 0) {
                    convective++;
                    if (ht < FL200_M) convectiveBelow++;
                    for (Layer l : layers) if (Math.abs(l.top() - ht) <= 100) { convectiveTopMatch++; break; }
                }
                if (samples.size() < 400 && (Math.abs(lat - 48.0) < 1e-6 && Math.abs(lon - 7.8125) < 1e-6
                        || (Math.round((lat - 47) * 16) % 4 == 0 && Math.round((lon - 7) * 16) % 8 == 0))) {
                    StringBuilder sb = new StringBuilder(String.format("%.4fN %.4fE gnd %4.0f | CEILING %6.0f | HBAS/HTOP_CON %6.0f/%6.0f | CLCL %3.0f | layers:",
                            lat, lon, g.v()[i], ce, hbas.v()[i], ht, clcl.v()[i]));
                    for (Layer l : layers) sb.append(String.format(" [%4.0f-%4.0f m, %3.0f%%, %d lv]", l.base(), l.top(), l.maxCover(), l.levels()));
                    samples.add(sb.toString());
                }
            }
        }
        System.out.printf("step %s, tile N47E007, %d points%n", step, points);
        System.out.printf("points with >=1 layer below FL200: %d; layer count histogram 0..: %s; >3 layers: %d; gaps <150 m between layers: %d%n",
                withLayer, java.util.Arrays.toString(java.util.Arrays.copyOf(layerCount, 6)), moreThan3, thinGaps);
        System.out.printf("CEILING < FL200: %d; layers: %d; both: %d (base at level edge within 100 m: %d, mean |diff| %.0f m; interpolated base within 100 m: %d, mean |diff| %.0f m); only CEILING: %d; only layers: %d%n",
                ceilDefined, withLayer, both, ceilAgree, sumAbs / Math.max(1, both), ceilAgreeInterp, sumAbsInterp / Math.max(1, both), onlyCeiling, onlyLayers);
        System.out.printf("HTOP_CON > 0 at %d points (%d below FL200), a layer top within 100 m of HTOP_CON at %d; 'on top' candidates (top layer ends >300 m below FL200): %d%n", convective, convectiveBelow, convectiveTopMatch, onTop);
        samples.forEach(System.out::println);
        diffs.sort(null);
        List<Double> abs = diffs.stream().map(Math::abs).sorted().toList();
        System.out.printf("interpolated base - CEILING: median |diff| %.0f m, p75 %.0f m, p90 %.0f m, min %.0f m, max %.0f m%n",
                abs.get(abs.size() / 2), abs.get(abs.size() * 3 / 4), abs.get(abs.size() * 9 / 10), diffs.getFirst(), diffs.getLast());
        for (double[] p : new double[][] {{48.0, 7.8125}, {48.0, 7.5}}) {
            int i = g.index(p[0], p[1]);
            StringBuilder sb = new StringBuilder(String.format("profile %.4fN %.4fE (mid height m: CLC %%):", p[0], p[1]));
            for (int k = 74; k >= TOP_LEVEL; k--) if (clc[k].v()[i] >= 1) sb.append(String.format(" %.0f:%.0f", mid(hhl, k, i), clc[k].v()[i]));
            System.out.println(sb);
        }
    }

    static double mid(Grib.Field[] hhl, int k, int i) {
        return (hhl[k].v()[i] + hhl[k + 1].v()[i]) / 2;
    }

    /** Height where CLC first exceeds the threshold, linearly interpolated between full-level mid heights. */
    static double interpolatedBase(Grib.Field[] hhl, Grib.Field[] clc, int i) {
        if (clc[74].v()[i] > THRESHOLD) return hhl[75].v()[i];
        for (int k = 73; k >= TOP_LEVEL; k--) {
            float lo = clc[k + 1].v()[i], hi = clc[k].v()[i];
            if (hi > THRESHOLD) {
                double f = (THRESHOLD - lo) / (hi - lo);
                return mid(hhl, k + 1, i) + f * (mid(hhl, k, i) - mid(hhl, k + 1, i));
            }
        }
        return Double.NaN;
    }

    static Path find(Path dir, String part) throws Exception {
        try (var s = Files.list(dir)) {
            return s.filter(p -> p.getFileName().toString().contains(part)).findFirst().orElseThrow(() -> new IllegalStateException(part));
        }
    }
}
