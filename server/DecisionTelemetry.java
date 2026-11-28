import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The pre-move decision for the transition into a replay frame. */
record DecisionTelemetry(int decisionTick, List<Team> teams) {
    record Order(int id, Pos p) {
        String json() { return "{\"id\":" + id + ",\"p\":" + Main.pos(p) + "}"; }
    }

    record Team(View observation, List<Order> orders, Integer manualId) {
        static Team capture(View view, Map<Integer, Pos> submitted, int player) {
            var orders = new ArrayList<Order>();
            Integer manualId = null;
            for (Unit ally : view.allies()) {
                int id = ally.id();
                Pos p = submitted.get(id);
                if (p != null) orders.add(new Order(id, p));
                if (id == player) manualId = id;
            }
            return new Team(view, List.copyOf(orders), manualId);
        }

        String json() {
            return "{\"observation\":{\"allies\":" + units(observation.allies())
                + ",\"visibleEnemies\":" + units(observation.visibleEnemies())
                + ",\"visiblePoints\":" + Main.poses(observation.visiblePoints())
                + ",\"prisons\":" + Main.poses(observation.prisons())
                + ",\"seekerOnly\":" + Main.poses(observation.seekerOnly())
                + ",\"runnerOnly\":" + Main.poses(observation.runnerOnly())
                + "},\"orders\":"
                + orders.stream().map(Order::json).collect(Collectors.joining(",", "[", "]"))
                + ",\"manualId\":" + manualId + "}";
        }

        private static String units(List<Unit> units) {
            return units.stream().map(u -> "{\"id\":" + u.id() + ",\"team\":" + u.team()
                + ",\"seeker\":" + u.seeker() + ",\"jailed\":" + u.jailed()
                + ",\"p\":" + Main.pos(u.pos()) + "}")
                .collect(Collectors.joining(",", "[", "]"));
        }
    }

    String json() {
        return "{\"decisionTick\":" + decisionTick + ",\"teams\":"
            + teams.stream().map(Team::json).collect(Collectors.joining(",", "[", "]")) + "}";
    }
}
