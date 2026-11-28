import java.util.Map;

final class TelemetryTests {
    public static void main(String[] args) {
        var game = new Main.Game(20261116);
        var aStart = game.bots.get(0).p;
        var bStart = game.bots.get(5).p;
        Tests.check(!game.frames.get(0).contains("\"telemetry\""), "telemetry absent on reset");

        View[] observed = new View[2];
        int[] calls = new int[2];
        var aSubmitted = Main.neighbors(aStart).get(0);
        var bSubmitted = Main.neighbors(bStart).get(0);
        var manualPos = Main.neighbors(aStart).stream().filter(p -> !p.equals(aSubmitted)).findFirst().orElseThrow();
        game.commanders = new Commander[]{
            view -> { calls[0]++; observed[0] = view; return Map.of(0, aSubmitted, 7, bSubmitted); },
            view -> { calls[1]++; observed[1] = view; return Map.of(5, bSubmitted); }
        };
        game.advance(0, manualPos, 0, 0, 0);
        String f1 = game.frames.get(1);
        String a = DecisionTelemetry.Team.capture(observed[0], Map.of(0, aSubmitted), 0).json();
        String b = DecisionTelemetry.Team.capture(observed[1], Map.of(5, bSubmitted), -1).json();
        Tests.check(calls[0] == 1 && calls[1] == 1 && observed[0].tick() == 0 && observed[1].tick() == 0,
            "telemetry takes the exact pre-move View without additional strategy calls");
        Tests.check(observed[0].allies().get(0).pos().equals(aStart) && game.bots.get(0).p.equals(manualPos)
            && observed[1].allies().get(0).pos().equals(bStart) && game.bots.get(5).p.equals(bSubmitted),
            "telemetry observation stays pre-move while final state advances");
        Tests.check(f1.endsWith(",\"telemetry\":{\"decisionTick\":0,\"teams\":[" + a + "," + b + "]}}")
            && !a.contains("\"id\":7,\"p\":") && a.contains("\"manualId\":0") && b.contains("\"manualId\":null"),
            "telemetry isolates team orders and preserves submitted manual override");
        game.advance();
        Tests.check(game.frames.get(2).contains("\"decisionTick\":1") && game.frames.get(1).equals(f1),
            "telemetry decision ticks and prior replay frame are independent");
    }
}
