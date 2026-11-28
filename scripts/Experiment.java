import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;

/**
 * Headless experiment runner. Uses the unmodified engine (Main.Game), the same
 * BotProfiles.create() the web server uses, and the seed sets from qa/Bench.java.
 * Compile together with server/*.java and qa/Bench.java (see scripts/experiment.bat|sh).
 */
final class Experiment {
    static final Set<String> BUILTIN = Set.of("student", "baseline", "combined", "pressure", "rush", "rescue", "demo", "old", "idle");

    /** Test-only commander: gives no orders, so every unit stays in place. */
    static final class Idle implements Commander { public Map<Integer, Pos> orders(View v) { return Map.of(); } }

    /** Same decisions as MyCommander; only counts the chosen actions. MyCommander.java is not touched. */
    static final class CountingStudent extends MyCommander {
        final long[] n = new long[6];
        @Override protected SeekerAction chooseSeeker(Unit u, SeekerFacts f) { var a = super.chooseSeeker(u, f); n[a.ordinal()]++; return a; }
        @Override protected RunnerAction chooseRunner(Unit u, RunnerFacts f) { var a = super.chooseRunner(u, f); n[3 + a.ordinal()]++; return a; }
    }
    static final class CountingBaseline extends BaselineCommander {
        final long[] n = new long[6];
        @Override protected SeekerAction chooseSeeker(Unit u, SeekerFacts f) { var a = super.chooseSeeker(u, f); n[a.ordinal()]++; return a; }
        @Override protected RunnerAction chooseRunner(Unit u, RunnerFacts f) { var a = super.chooseRunner(u, f); n[3 + a.ordinal()]++; return a; }
    }

    static Commander make(String id) {
        if (id.equals("idle")) return new Idle();
        if (id.equals("student")) return new CountingStudent();
        if (id.equals("baseline")) return new CountingBaseline();
        return Bench.make(id);
    }
    static long[] counts(Commander c) {
        return c instanceof CountingStudent s ? s.n : c instanceof CountingBaseline b ? b.n : null;
    }

    /** One finished match, from the point of view of "me". */
    record Result(String split, long seed, String me, String opp, char side, String end, String result, String reason,
                  int ticks, int meScore, int oppScore, int meCaptures, int meCaptured, int mePoints, int oppPoints,
                  int meRescues, int oppRescues, int firstCapture, long[] actions, boolean audit, String trace) {
        int diff() { return meScore - oppScore; }
    }

    static Result play(String split, long seed, String me, String opp, char side) {
        int mi = side == 'A' ? 0 : 1, oi = 1 - mi;
        Commander meCmd = make(me), oppCmd = make(opp);
        var g = new Main.Game(seed);
        g.commanders = new Commander[2];
        g.commanders[mi] = meCmd; g.commanders[oi] = oppCmd;
        int[] cap = new int[2], captured = new int[2], pts = new int[2], resc = new int[2], gain = new int[2];
        int first = 0;
        MessageDigest md = sha();
        md.update(g.frames.get(0).getBytes(StandardCharsets.UTF_8));
        while (g.end.isEmpty()) {
            g.advance();
            for (var e : g.lastEffects) switch (e.type()) {
                case "capture" -> { cap[e.team()]++; captured[e.bot() / 5]++; if (first == 0) first = g.tick; }
                case "point" -> pts[e.team()]++;
                case "rescue" -> { resc[e.team()]++; gain[e.team()] += e.points(); gain[1 - e.team()] -= e.points(); }
                default -> { }
            }
            md.update(g.frames.get(g.frames.size() - 1).getBytes(StandardCharsets.UTF_8));
            if (g.frames.size() > 1) g.frames.remove(0);
        }
        boolean audit = true;
        for (int t = 0; t < 2; t++) audit &= g.score[t] == 5 * cap[t] + pts[t] + gain[t];
        boolean jailedA = allRunnersJailed(g, 0), jailedB = allRunnersJailed(g, 1);
        String reason = jailedA || jailedB ? (jailedA && jailedB ? "BOTH_ALL_JAILED" : "ALL_JAILED") : "TICK_LIMIT_" + (g.score[0] == g.score[1] ? "TIE" : "SCORE");
        String winner = g.end.equals("A WIN") ? "A" : g.end.equals("B WIN") ? "B" : "DRAW";
        String result = winner.equals("DRAW") ? "DRAW" : winner.charAt(0) == side ? "WIN" : "LOSS";
        return new Result(split, seed, me, opp, side, g.end, result, reason, g.tick, g.score[mi], g.score[oi], cap[mi], captured[mi],
            pts[mi], pts[oi], resc[mi], resc[oi], first, counts(meCmd), audit, hex(md.digest()).substring(0, 16));
    }
    static boolean allRunnersJailed(Main.Game g, int team) {
        return g.bots.stream().filter(b -> b.team == team && !b.seeker).allMatch(b -> b.jailed);
    }
    static MessageDigest sha() { try { return MessageDigest.getInstance("SHA-256"); } catch (Exception e) { throw new RuntimeException(e); } }
    static String hex(byte[] b) { var s = new StringBuilder(); for (byte x : b) s.append(String.format("%02x", x)); return s.toString(); }

    // ---------------------------------------------------------------- CSV
    static final String HEADER = "run_id,label,code_version,split,seed,me,opponent,me_side,end,result,end_reason,ticks,me_score,opp_score,score_diff,"
        + "me_captures,me_captured,me_points,opp_points,me_rescues,opp_rescues,first_capture_tick,"
        + "act_PURSUE,act_INTERCEPT,act_SEARCH,act_COLLECT,act_RESCUE,act_EVADE,audit_ok,trace_hash";
    static String row(String runId, String label, String version, Result r) {
        var s = new StringJoiner(",");
        s.add(runId).add(label).add(version).add(r.split()).add("" + r.seed()).add(r.me()).add(r.opp()).add("" + r.side()).add(r.end().replace(' ', '_'))
         .add(r.result()).add(r.reason()).add("" + r.ticks()).add("" + r.meScore()).add("" + r.oppScore()).add("" + r.diff())
         .add("" + r.meCaptures()).add("" + r.meCaptured()).add("" + r.mePoints()).add("" + r.oppPoints())
         .add("" + r.meRescues()).add("" + r.oppRescues()).add(r.firstCapture() == 0 ? "" : "" + r.firstCapture());
        for (int i = 0; i < 6; i++) s.add(r.actions() == null ? "" : "" + r.actions()[i]);
        return s.add("" + r.audit()).add(r.trace()).toString();
    }
    static final String SUM_HEADER = "run_id,label,code_version,me,opponent,me_side,games,wins,draws,losses,win_rate,avg_me_score,avg_opp_score,avg_score_diff,"
        + "all_jailed_wins,score_wins,all_jailed_losses,score_losses,avg_ticks,avg_me_captures,avg_me_captured,avg_me_points,avg_me_rescues";
    static String sumRow(String runId, String label, String version, String me, String opp, String side, List<Result> rs) {
        int n = rs.size(), w = 0, d = 0, l = 0, jw = 0, sw = 0, jl = 0, sl = 0;
        double sm = 0, so = 0, tk = 0, c = 0, cd = 0, p = 0, rc = 0;
        for (var r : rs) {
            boolean jail = r.reason().contains("ALL_JAILED");
            switch (r.result()) {
                case "WIN" -> { w++; if (jail) jw++; else sw++; }
                case "LOSS" -> { l++; if (jail) jl++; else sl++; }
                default -> d++;
            }
            sm += r.meScore(); so += r.oppScore(); tk += r.ticks(); c += r.meCaptures(); cd += r.meCaptured(); p += r.mePoints(); rc += r.meRescues();
        }
        return String.join(",", runId, label, version, me, opp, side, "" + n, "" + w, "" + d, "" + l, f(w / (double) n), f(sm / n), f(so / n), f((sm - so) / n),
            "" + jw, "" + sw, "" + jl, "" + sl, f(tk / n), f(c / n), f(cd / n), f(p / n), f(rc / n));
    }
    static String f(double v) { return String.format(Locale.ROOT, "%.3f", v); }

    // ------------------------------------------------------------ options
    static long[] seeds(String spec, String[] splitOut) {
        switch (spec) {
            case "dev" -> { splitOut[0] = "dev"; return Bench.TRAIN; }
            case "final" -> { splitOut[0] = "final"; return Bench.HOLD; }
            case "default" -> { splitOut[0] = "custom"; return new long[]{20261116L}; }
            default -> { }
        }
        splitOut[0] = "custom";
        var out = new ArrayList<Long>();
        for (String part : spec.split(",")) {
            part = part.trim();
            int dash = part.indexOf('-', 1);
            if (dash > 0) { long a = Long.parseLong(part.substring(0, dash)), b = Long.parseLong(part.substring(dash + 1)); for (long x = a; x <= b; x++) out.add(x); }
            else out.add(Long.parseLong(part));
        }
        return out.stream().mapToLong(Long::longValue).toArray();
    }
    static String git(String... args) {
        try {
            var cmd = new ArrayList<String>(); cmd.add("git"); cmd.addAll(List.of(args));
            var p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            return p.waitFor() == 0 ? out : "";
        } catch (Exception e) { return ""; }
    }
    static String version() {
        String branch = git("rev-parse", "--abbrev-ref", "HEAD"), commit = git("rev-parse", "--short", "HEAD");
        String dirty = git("status", "--porcelain", "--", "server").isEmpty() ? "" : "+dirty";
        String my = "nofile";
        try { my = hex(sha().digest(Files.readAllBytes(Path.of("server", "MyCommander.java")))).substring(0, 8); } catch (IOException e) { }
        String base = commit.isEmpty() ? "nogit" : branch.replace(',', '_') + "@" + commit + dirty;
        return base + "|MyCommander:" + my;
    }

    static void usage() {
        System.out.println(String.join("\n",
            "Usage: Experiment [options]",
            "  --me=ID            evaluated strategy (default: student = MyCommander)",
            "  --opp=ID[,ID...]   opponents (default: baseline,combined,pressure,rush,rescue)",
            "  --seeds=SPEC       dev | final | default | 7,8,9 | 100-120   (default: dev)",
            "  --side=A|B|both    side of --me (default: both = swap sides)",
            "  --out=DIR          output directory (default: results/evaluation/runs, git-ignored scratch;",
            "                     use e.g. results/evaluation/official for CSVs to share)",
            "  --label=TEXT       label stored in CSV and file names (default: run)",
            "  --threads=N        parallel matches (default: min(4, cores))",
            "  --quiet            do not print each match",
            "  --selftest         run tool validation checks and exit (independent of MyCommander edits)",
            "  --check-initial    check MyCommander == baseline (only valid before strategy edits) and exit",
            "  --list             list valid strategy IDs",
            "IDs: student baseline combined pressure rush rescue demo old idle(test only) or a class name"));
    }

    public static void main(String[] argv) throws Exception {
        var o = new HashMap<String, String>();
        for (String a : argv) {
            if (!a.startsWith("--")) { System.err.println("Unknown argument: " + a); usage(); System.exit(2); }
            int eq = a.indexOf('=');
            o.put(eq < 0 ? a.substring(2) : a.substring(2, eq), eq < 0 ? "true" : a.substring(eq + 1));
        }
        if (o.containsKey("help")) { usage(); return; }
        if (o.containsKey("list")) { System.out.println(String.join(" ", new TreeSet<>(BUILTIN))); return; }
        if (o.containsKey("selftest")) { System.exit(SelfTest.run() ? 0 : 1); }
        if (o.containsKey("check-initial")) { System.exit(SelfTest.checkInitial() ? 0 : 1); }
        String me = o.getOrDefault("me", "student");
        List<String> opps = List.of(o.getOrDefault("opp", "baseline,combined,pressure,rush,rescue").split(","));
        String[] split = new String[1];
        long[] seeds = seeds(o.getOrDefault("seeds", "dev"), split);
        String side = o.getOrDefault("side", "both").toUpperCase(Locale.ROOT);
        if (!Set.of("A", "B", "BOTH").contains(side)) { System.err.println("--side must be A, B or both"); System.exit(2); }
        String label = o.getOrDefault("label", "run").replaceAll("[^A-Za-z0-9_.-]", "_");
        int threads = Integer.parseInt(o.getOrDefault("threads", "" + Math.min(4, Runtime.getRuntime().availableProcessors())));
        boolean quiet = o.containsKey("quiet");
        for (String id : concat(me, opps)) { try { make(id); } catch (RuntimeException e) { System.err.println("Unknown strategy ID: " + id); System.exit(2); } }
        if (split[0].equals("final")) System.out.println("NOTE: final seeds are for the final validation only. Do not tune strategies on them.");

        String runId = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        String version = version();
        var jobs = new ArrayList<Callable<Result>>();
        for (String opp : opps) for (long seed : seeds) for (char s : side.equals("BOTH") ? new char[]{'A', 'B'} : new char[]{side.charAt(0)})
            jobs.add(() -> play(split[0], seed, me, opp, s));
        System.out.println("run " + runId + " | " + version + " | " + jobs.size() + " matches | seeds=" + split[0] + "(" + seeds.length + ") threads=" + threads);
        var pool = Executors.newFixedThreadPool(threads);
        var results = new ArrayList<Result>();
        try {
            var futures = new ArrayList<Future<Result>>();
            for (var j : jobs) futures.add(pool.submit(j));
            for (var fu : futures) {
                Result r = fu.get(); results.add(r);
                if (!quiet) System.out.printf("seed=%d %s(%c) vs %s: %s %d:%d tick=%d %s%n", r.seed(), r.me(), r.side(), r.opp(), r.result(), r.meScore(), r.oppScore(), r.ticks(), r.reason());
            }
        } finally { pool.shutdownNow(); }

        Path dir = Path.of(o.getOrDefault("out", "results/evaluation/runs"));
        Files.createDirectories(dir);
        String stem = label + "_" + runId;
        var m = new ArrayList<String>(); m.add(HEADER);
        for (var r : results) m.add(row(runId, label, version, r));
        Files.write(dir.resolve(stem + "_matches.csv"), m, StandardCharsets.UTF_8);
        var s = new ArrayList<String>(); s.add(SUM_HEADER);
        for (String opp : opps) {
            var rs = results.stream().filter(r -> r.opp().equals(opp)).toList();
            for (String sd : List.of("A", "B")) {
                var part = rs.stream().filter(r -> ("" + r.side()).equals(sd)).toList();
                if (!part.isEmpty()) s.add(sumRow(runId, label, version, me, opp, sd, part));
            }
            s.add(sumRow(runId, label, version, me, opp, "ALL", rs));
        }
        s.add(sumRow(runId, label, version, me, "ALL", "ALL", results));
        Files.write(dir.resolve(stem + "_summary.csv"), s, StandardCharsets.UTF_8);
        System.out.printf("%n%-10s %5s %4s %4s %4s %8s %8s %8s %9s%n", "opponent", "games", "win", "draw", "loss", "win_rate", "me_avg", "opp_avg", "diff_avg");
        var all = new ArrayList<>(opps); all.add("ALL");
        for (String opp : all) {
            var rs = opp.equals("ALL") ? results : results.stream().filter(r -> r.opp().equals(opp)).toList();
            long w = rs.stream().filter(r -> r.result().equals("WIN")).count(), d = rs.stream().filter(r -> r.result().equals("DRAW")).count();
            double sm = rs.stream().mapToInt(Result::meScore).average().orElse(0), so = rs.stream().mapToInt(Result::oppScore).average().orElse(0);
            System.out.printf(Locale.ROOT, "%-10s %5d %4d %4d %4d %8.3f %8.2f %8.2f %9.2f%n", opp, rs.size(), w, d, rs.size() - w - d, w / (double) rs.size(), sm, so, sm - so);
        }
        long bad = results.stream().filter(r -> !r.audit()).count();
        if (bad > 0) System.out.println("WARNING: " + bad + " matches failed the score audit (check the metric collection).");
        System.out.println("Saved: " + dir.resolve(stem + "_matches.csv") + "\n       " + dir.resolve(stem + "_summary.csv"));
    }
    static List<String> concat(String a, List<String> b) { var l = new ArrayList<String>(); l.add(a); l.addAll(b); return l; }
}
