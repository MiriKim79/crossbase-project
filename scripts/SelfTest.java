import java.util.*;

/** Validation of the experiment tool itself (run with --selftest). Does not change the game. */
final class SelfTest {
    static int failed = 0, checked = 0;
    static void check(boolean ok, String what) {
        checked++;
        if (!ok) failed++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
    }

    static boolean run() {
        long[] seeds = {20261116L, 7};

        // 1. Reproducibility: same seed, same strategies, same side -> identical per-tick trace.
        boolean same = true;
        for (long s : seeds) for (String opp : List.of("rush"))
            same &= Experiment.play("t", s, "student", opp, 'A').trace().equals(Experiment.play("t", s, "student", opp, 'A').trace());
        check(same, "reproducible: repeated runs give identical per-tick trace (2 seeds)");

        // 2. Cross-check against qa/Bench.one (existing tool) incl. side swap.
        boolean cross = true;
        for (long s : seeds) {
            for (String opp : List.of("rush")) {
                var ra = Experiment.play("t", s, "baseline", opp, 'A');
                var ba = Bench.one(s, BotProfilesOrBaseline("baseline"), BotProfilesOrBaseline(opp));
                cross &= ra.ticks() == ba.ticks() && ra.meScore() == ba.scoreA() && ra.oppScore() == ba.scoreB()
                    && ra.meCaptures() == ba.catchA() && ra.meCaptured() == ba.catchB() && ra.meRescues() == ba.freeA()
                    && ra.oppRescues() == ba.freeB() && ra.mePoints() == ba.pointA() && ra.oppPoints() == ba.pointB()
                    && ra.firstCapture() == ba.first();
                var rb = Experiment.play("t", s, "baseline", opp, 'B');
                var bb = Bench.one(s, BotProfilesOrBaseline(opp), BotProfilesOrBaseline("baseline"));
                cross &= rb.ticks() == bb.ticks() && rb.meScore() == bb.scoreB() && rb.oppScore() == bb.scoreA()
                    && rb.meCaptures() == bb.catchB() && rb.meCaptured() == bb.catchA() && rb.meRescues() == bb.freeB()
                    && rb.mePoints() == bb.pointB() && rb.audit() && ra.audit();
            }
        }
        check(cross, "matches qa/Bench.one on ticks, scores, captures, rescues, points, first capture for A and B sides");

        // 3. Same underlying match seen from both strategies: A=rush,B=baseline must mirror the me/opp columns.
        var viewBaseline = Experiment.play("t", 7, "baseline", "rush", 'B');
        var viewRush = Experiment.play("t", 7, "rush", "baseline", 'A');
        check(viewBaseline.trace().equals(viewRush.trace()) && viewBaseline.meScore() == viewRush.oppScore()
                && viewBaseline.oppScore() == viewRush.meScore() && viewBaseline.meCaptures() == viewRush.meCaptured(),
            "side swap: 'baseline as B vs rush' and 'rush as A vs baseline' are the same match with me/opp columns mirrored");

        // 4. Tick limit end: nobody moves -> 360 ticks, tie.
        var idle = Experiment.play("t", 7, "idle", "idle", 'A');
        check(idle.ticks() == 360 && idle.reason().equals("TICK_LIMIT_TIE") && idle.result().equals("DRAW"),
            "tick limit: idle vs idle ends at tick 360 as DRAW (" + idle.reason() + ", tick " + idle.ticks() + ")");

        // 5. Immediate end by all runners jailed: search a few seeds against an idle team.
        Experiment.Result jail = null;
        for (long s = 1; s <= 12 && jail == null; s++) {
            var r = Experiment.play("t", s, "pressure", "idle", 'A');
            if (r.reason().equals("ALL_JAILED")) jail = r;
        }
        check(jail != null && jail.ticks() < 360 && jail.result().equals("WIN") && jail.meCaptures() >= 3,
            "all-jailed end: " + (jail == null ? "not observed in seeds 1-12" : "pressure vs idle seed " + jail.seed() + " ended at tick " + jail.ticks() + " with " + jail.meCaptures() + " captures"));

        // 6. Score audit (score == 5*captures + points + rescue transfer) on varied matches.
        boolean audit = true;
        for (String opp : List.of("combined", "rescue"))
            for (char side : new char[]{'A', 'B'}) audit &= Experiment.play("t", 11, "student", opp, side).audit();
        check(audit, "score audit: final scores equal 5*captures + points + rescue transfers (4 matches)");

        // 7. Action counts exist for MyCommander and are non-empty.
        var act = Experiment.play("t", 7, "student", "rush", 'A').actions();
        long total = act == null ? 0 : Arrays.stream(act).sum();
        check(total > 0, "action counts recorded for MyCommander (total unit-ticks: " + total + ")");

        System.out.println((failed == 0 ? "ALL PASS" : failed + " FAILED") + " (" + checked + " checks)");
        return failed == 0;
    }

    /**
     * Separate check (--check-initial): MyCommander must behave exactly like baseline.
     * Valid only while MyCommander.java still holds the initial code, so it is NOT part of --selftest.
     */
    static boolean checkInitial() {
        boolean ident = true;
        for (long s : new long[]{20261116L, 7}) for (char side : new char[]{'A', 'B'})
            ident &= Experiment.play("t", s, "student", "rush", side).trace().equals(Experiment.play("t", s, "baseline", "rush", side).trace());
        check(ident, "MyCommander trace == baseline trace (2 seeds x both sides vs rush)");
        System.out.println(ident ? "INITIAL STATE CONFIRMED: MyCommander behaves like baseline"
            : "MyCommander differs from baseline (expected after strategy changes)");
        return ident;
    }

    static Commander BotProfilesOrBaseline(String id) { return Bench.make(id); }
}
