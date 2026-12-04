import java.nio.file.Files;
import java.nio.file.Path;

/** Model level heights: profile at Freiburg, levels below FL200 for the tile and for all of Europe. */
public class HhlStats {
    static final double FL200_M = 6096;

    public static void main(String[] a) throws Exception {
        Path dir = Path.of(a[0]);
        Grib.Field[] hhl = new Grib.Field[76];
        try (var files = Files.list(dir)) {
            for (Path p : files.toList()) {
                int level = Integer.parseInt(p.getFileName().toString().replaceAll(".*_(\\d+)_HHL.*", "$1"));
                hhl[level] = Grib.read(p);
            }
        }
        Grib.Field g = hhl[75];
        System.out.printf("grid %d x %d, south %.4f west %.4f step %.4f%n", g.rows(), g.cols(), g.south(), g.west(), g.step());
        int fr = g.index(48.0, 7.8125);
        System.out.printf("Freiburg ground (HHL75) %.0f m%n", hhl[75].v()[fr]);
        System.out.println("level | bottom m | top m | thickness m (full level k between HHL k+1 and k)");
        for (int k = 74; k >= 14; k--) {
            float bot = hhl[k + 1].v()[fr], top = hhl[k].v()[fr];
            System.out.printf("%2d | %6.0f | %6.0f | %4.0f%n", k, bot, top, top - bot);
            if (bot > 7000) break;
        }
        // highest level index needed so that every grid point is covered up to FL200
        for (String box : new String[] {"tile", "europe"}) {
            int need = 75;
            int maxLevels = 0, minLevels = 99;
            for (int r = 0; r < g.rows(); r++) for (int c = 0; c < g.cols(); c++) {
                double lat = g.south() + r * g.step(), lon = g.west() + c * g.step();
                if (box.equals("tile") && !(lat >= 47 && lat <= 48 && lon >= 7 && lon <= 8)) continue;
                int i = r * g.cols() + c;
                int k = 74;
                while (hhl[k + 1].v()[i] < FL200_M) k--;   // first level whose bottom is above FL200
                int top = k + 1;                           // lowest-numbered level still (partly) below FL200
                need = Math.min(need, top);
                int n = 74 - top + 1;
                maxLevels = Math.max(maxLevels, n); minLevels = Math.min(minLevels, n);
            }
            System.out.printf("%s: levels %d..74 cover ground..FL200 everywhere; per point %d..%d levels below FL200%n",
                    box, need, minLevels, maxLevels);
        }
    }
}
