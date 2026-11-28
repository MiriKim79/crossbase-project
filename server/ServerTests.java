import com.sun.net.httpserver.HttpServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

final class ServerTests {
    static void run(Path root) throws Exception {
        engine();
        HttpServer server = new LocalServer(root).bind(0);
        server.start();
        try {
            HttpClient client = HttpClient.newHttpClient();
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            var reset = request(client, base + "/api/reset?seed=7", true);
            Tests.check(reset.statusCode() == 200 && reset.body().contains("\"tick\":0")
                && reset.body().contains("\"seed\":7"), "HTTP reset seeds fresh state");
            var hold = request(client, base + "/api/step?player=0", true);
            Tests.check(hold.statusCode() == 200 && hold.body().contains("\"tick\":1") &&
                hold.body().contains("\"id\":0,\"team\":0,\"seeker\":true,\"jailed\":false,\"p\":[0,6,11]"),
                "HTTP player hold");
            var step = request(client, base + "/api/step?player=0&dx=-1", true);
            Tests.check(step.statusCode() == 200 && step.body().contains("\"tick\":2") &&
                step.body().contains("\"id\":0,\"team\":0,\"seeker\":true,\"jailed\":false,\"p\":[0,5,11]"),
                "HTTP player move");
            var state = request(client, base + "/api/state", false);
            var replay = request(client, base + "/api/replay", false);
            Tests.check(state.body().equals(step.body()) &&
                replay.body().equals("[" + reset.body() + "," + hold.body() + "," + step.body() + "]"),
                "HTTP state/replay preserve original snapshots");
            var map = request(client, base + "/api/map", false);
            Tests.check(map.statusCode() == 200 && map.body().equals(Files.readString(root.resolve("map.json"))),
                "HTTP map serves original bytes");
            Tests.check(request(client, base + "/api/step", false).statusCode() == 405 &&
                request(client, base + "/api/step?player=0&dx=1&dy=1", true).statusCode() == 400 &&
                request(client, base + "/api/step?player=10", true).statusCode() == 400 &&
                request(client, base + "/api/state", false).body().equals(step.body()),
                "HTTP invalid requests cannot advance state");
            var cross = client.send(HttpRequest.newBuilder(URI.create(base + "/api/reset"))
                .header("Origin", "https://example.test").POST(HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());
            Tests.check(cross.statusCode() == 403 &&
                request(client, base + "/api/state", false).body().equals(step.body()),
                "cross-origin state mutation rejected");
            if (Files.exists(root.resolve("../web/index.html"))) {
                var webpage = request(client, base + "/", false);
                Tests.check(webpage.statusCode() == 200 && webpage.headers().firstValue("Content-Type")
                    .orElse("").startsWith("text/html"), "HTTP serves static web entry");
            }
            Tests.check(request(client, base + "/Main.java", false).statusCode() == 404 &&
                request(client, base + "/%2e%2e/server/Main.java", false).statusCode() == 404,
                "HTTP serves only web directory");
            var profiles = request(client, base + "/api/profiles", false);
            Tests.check(profiles.statusCode() == 200 && profiles.body().equals(BotProfiles.json(BotProfiles.DEFAULT_A, BotProfiles.DEFAULT_B)), "HTTP current bot profiles");
            var chosen = request(client, base + "/api/reset?seed=7&botA=pressure&botB=rush", true);
            var expectedGame = new Main.Game(7);
            expectedGame.commanders = new Commander[]{BotProfiles.create("pressure"), BotProfiles.create("rush")};
            Tests.check(chosen.statusCode() == 200 && chosen.body().equals(expectedGame.frames.get(0)) &&
                request(client, base + "/api/profiles", false).body().equals(BotProfiles.json("pressure", "rush")), "HTTP reset selects two distinct bot policies");
            for(int i=0;i<5;i++){
                expectedGame.advance();
                Tests.checkSilent(request(client, base + "/api/step", true).body().equals(expectedGame.frames.get(i+1)), "selected controllers execute");
            }
            Tests.check(true,"HTTP steps execute selected policies");
            var beforeBad = request(client, base + "/api/state", false).body();
            Tests.check(request(client, base + "/api/reset?seed=8&botA=invalid&botB=demo", true).statusCode() == 400 &&
                request(client, base + "/api/state", false).body().equals(beforeBad) &&
                request(client, base + "/api/profiles", false).body().equals(BotProfiles.json("pressure","rush")), "HTTP invalid profile cannot replace the active game");
        } finally {
            server.stop(0);
        }
    }

    private static HttpResponse<String> request(HttpClient client, String url, boolean post) throws Exception {
        var h = HttpRequest.newBuilder(URI.create(url));
        if (post) h.POST(HttpRequest.BodyPublishers.noBody());
        return client.send(h.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void engine() {
        Main.Game g = new Main.Game(7);
        Pos start = g.bots.get(0).p;
        Pos aiGoal = new Pos(0, 5, 12);
        g.commanders = new Commander[]{v -> Map.of(0, new Pos(0, 5, 11), 1, aiGoal), v -> Map.of()};
        g.advance(0, null, 0, 0, 0);
        Tests.check(g.bots.get(0).p.equals(start) && g.bots.get(1).p.equals(aiGoal),
            "manual hold leaves other commanders active");
        g.advance(0, null, -1, 0, 0);
        Tests.check(g.bots.get(0).p.equals(new Pos(0, 5, 11)), "manual legal cardinal movement");
        g.advance(0, null, 0, 0, 1);
        Tests.check(g.bots.get(0).p.floor() == 0, "manual stairs restricted to staircase");
        Pos stairs = Main.stairs.stream().filter(p -> p.floor() == 0).findFirst().orElseThrow();
        g.bots.get(0).p = stairs;
        g.advance(0, null, 0, 0, 1);
        Tests.check(g.bots.get(0).p.equals(new Pos(1, stairs.x(), stairs.y())), "manual floor changes on stairs");
        Pos target = new Pos(0, 5, 11), old = g.bots.get(0).p;
        g.advance(0, target, 0, 0, 0);
        Tests.check(!old.equals(g.bots.get(0).p) && g.bots.get(0).p.equals(Main.step(old, target)),
            "manual destination uses original BFS");
        g.bots.get(0).jailed = true;
        Pos jailed = g.bots.get(0).p;
        g.advance(0, target, 0, 0, 0);
        Tests.check(g.bots.get(0).p.equals(jailed), "jailed bot cannot be moved manually");
    }
}
