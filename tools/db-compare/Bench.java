import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/** 같은 조건으로 두 DB의 쿼리 지연 시간을 잰다. 사용: java -cp <드라이버> Bench.java <jdbcUrl> <user> <password> <시나리오.sql> [스레드] [측정초] */
public class Bench {
    record Scenario(String name, String sql) {}

    public static void main(String[] a) throws Exception {
        int threads = a.length > 4 ? Integer.parseInt(a[4]) : 4, seconds = a.length > 5 ? Integer.parseInt(a[5]) : 4;
        List<Scenario> scenarios = new ArrayList<>();
        for (String block : Files.readString(Path.of(a[3])).replace("\r", "").split("(?m)^-- @")) {
            if (block.isBlank()) continue;
            int line = block.indexOf('\n');
            scenarios.add(new Scenario(block.substring(0, line).strip(), block.substring(line + 1).strip().replaceAll(";$", "")));
        }
        System.out.println("scenario\trows\truns\tp50_ms\tp95_ms\tp99_ms\tqps");
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        for (Scenario s : scenarios) {
            List<Future<double[]>> parts = new ArrayList<>();
            int[] rows = new int[1];
            CyclicBarrier start = new CyclicBarrier(threads);
            for (int t = 0; t < threads; t++) parts.add(pool.submit(() -> {
                try (Connection c = DriverManager.getConnection(a[0], a[1], a[2]); PreparedStatement p = c.prepareStatement(s.sql())) {
                    long warm = System.nanoTime() + 1_500_000_000L;
                    do rows[0] = run(p); while (System.nanoTime() < warm);
                    start.await();
                    List<Double> times = new ArrayList<>();
                    long end = System.nanoTime() + seconds * 1_000_000_000L;
                    do { long b = System.nanoTime(); run(p); times.add((System.nanoTime() - b) / 1e6); } while (System.nanoTime() < end);
                    return times.stream().mapToDouble(Double::doubleValue).toArray();
                }
            }));
            List<double[]> done = new ArrayList<>();
            for (var f : parts) done.add(f.get());
            double[] all = done.stream().flatMapToDouble(Arrays::stream).sorted().toArray();
            System.out.printf(Locale.ROOT, "%s\t%d\t%d\t%.2f\t%.2f\t%.2f\t%.0f%n", s.name(), rows[0], all.length, at(all, .5), at(all, .95), at(all, .99), all.length / (double) seconds);
        }
        pool.shutdown();
    }
    static int run(PreparedStatement p) throws SQLException { try (ResultSet r = p.executeQuery()) { int n = 0; while (r.next()) { r.getObject(1); n++; } return n; } }
    static double at(double[] v, double q) { return v[(int) Math.min(v.length - 1, Math.floor(v.length * q))]; }
}
