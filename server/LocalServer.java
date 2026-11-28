import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class LocalServer {
    static final long DEFAULT_SEED = 20261116;
    static final String HOST = "127.0.0.1";
    static final int DEFAULT_PORT = 64232;
    private String activeA = BotProfiles.DEFAULT_A;
    private String activeB = BotProfiles.DEFAULT_B;
    private Main.Game game = newGame(DEFAULT_SEED, activeA, activeB);

    private static Main.Game newGame(long seed, String a, String b) {
        var g = new Main.Game(seed);
        g.commanders = new Commander[]{ BotProfiles.create(a), BotProfiles.create(b) };
        return g;
    }
    private final Path web;
    private final byte[] map;

    LocalServer(Path serverDir) throws IOException {
        web = serverDir.resolve("../web").toRealPath();
        map = Files.readAllBytes(serverDir.resolve("map.json"));
    }

    HttpServer bind(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(HOST, port), 0);
        server.createContext("/", this::handle);
        return server;
    }

    private void handle(HttpExchange e) throws IOException {
        try {
            String path = e.getRequestURI().getPath();
            String method = e.getRequestMethod();
            int port = e.getLocalAddress().getPort();
            String host = e.getRequestHeaders().getFirst("Host");
            if (!(HOST + ":" + port).equals(host) && !("localhost:" + port).equalsIgnoreCase(host)) {
                json(e, 403, "{\"error\":\"Local host required\"}");
                return;
            }
            if (path.startsWith("/api/")) {
                boolean mutates = path.equals("/api/step") || path.equals("/api/reset");
                String expected = mutates ? "POST" : "GET";
                if (!method.equals(expected)) {
                    e.getResponseHeaders().set("Allow", expected);
                    json(e, 405, "{\"error\":\"Invalid request method\"}");
                    return;
                }
                String origin = e.getRequestHeaders().getFirst("Origin");
                if (mutates && origin != null && !origin.equals("http://" + host)) {
                    json(e, 403, "{\"error\":\"Cross-origin changes are not allowed\"}");
                    return;
                }
                switch (path) {
                    case "/api/map" -> reply(e, 200, "application/json", map, false);
                    case "/api/state", "/api/replay", "/api/reset", "/api/step", "/api/profiles" ->
                        json(e, 200, gameApi(path, e.getRequestURI().getRawQuery()));
                    default -> json(e, 404, "{\"error\":\"Unknown API route\"}");
                }
                return;
            }

            if (!method.equals("GET") && !method.equals("HEAD")) {
                e.getResponseHeaders().set("Allow", "GET, HEAD");
                json(e, 405, "{\"error\":\"Invalid request method\"}");
                return;
            }
            Path file = web.resolve(path.equals("/") ? "index.html" : path.substring(1)).normalize();
            if (!file.startsWith(web) || !Files.isRegularFile(file) || !file.toRealPath().startsWith(web)) {
                json(e, 404, "{\"error\":\"File not found\"}");
                return;
            }
            reply(e, 200, mime(file), Files.readAllBytes(file), method.equals("HEAD"));
        } catch (IllegalArgumentException ex) {
            json(e, 400, "{\"error\":\"Malformed input or invalid move arguments\"}");
        } catch (Exception ex) {
            ex.printStackTrace();
            json(e, 500, "{\"error\":\"Local simulation request failed\"}");
        } finally {
            e.close();
        }
    }

    private synchronized String gameApi(String path, String rawQuery) {
        if (path.equals("/api/profiles")) return BotProfiles.json(activeA, activeB);
        if (path.equals("/api/replay")) return "[" + String.join(",", game.frames) + "]";
        if (path.equals("/api/reset")) {
            Map<String, String> q = query(rawQuery);
            String a = q.getOrDefault("botA", BotProfiles.DEFAULT_A);
            String b = q.getOrDefault("botB", BotProfiles.DEFAULT_B);
            Main.Game updated = newGame(Long.parseLong(q.getOrDefault("seed", String.valueOf(DEFAULT_SEED))), a, b);
            game = updated; activeA = a; activeB = b;
        } else if (path.equals("/api/step")) {
            Map<String, String> q = query(rawQuery);
            boolean controlled = q.containsKey("player");
            int player = integer(q, "player", -1);
            if (controlled && (player < 0 || player >= game.bots.size())) throw new IllegalArgumentException();
            boolean target = q.containsKey("floor") || q.containsKey("x") || q.containsKey("y");
            boolean delta = q.containsKey("dx") || q.containsKey("dy") || q.containsKey("dz");
            if ((target && delta) || (!controlled && (target || delta))) throw new IllegalArgumentException();
            int dx = integer(q, "dx", 0), dy = integer(q, "dy", 0), dz = integer(q, "dz", 0);
            if (dx < -1 || dx > 1 || dy < -1 || dy > 1 || dz < -1 || dz > 1
                || Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 1) throw new IllegalArgumentException();
            Pos goal = target ? new Pos(integer(q, "floor", -1), integer(q, "x", -1), integer(q, "y", -1)) : null;
            if (goal != null && (goal.floor() < 0 || goal.floor() > 1 || goal.x() < 0 || goal.x() >= Main.W
                || goal.y() < 0 || goal.y() >= Main.H)) throw new IllegalArgumentException();
            game.advance(player, goal, dx, dy, dz);
        }
        return game.frames.get(game.frames.size() - 1);
    }

    private static int integer(Map<String, String> q, String key, int fallback) {
        return Integer.parseInt(q.getOrDefault(key, String.valueOf(fallback)));
    }

    private static Map<String, String> query(String raw) {
        Map<String, String> values = new HashMap<>();
        if (raw == null || raw.isEmpty()) return values;
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length != 2 || values.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                URLDecoder.decode(kv[1], StandardCharsets.UTF_8)) != null) throw new IllegalArgumentException();
        }
        return values;
    }

    private static String mime(Path file) {
        String filename = file.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        int dot = filename.lastIndexOf('.');
        return switch (dot < 0 ? "" : filename.substring(dot)) {
            case ".html" -> "text/html; charset=utf-8";
            case ".js", ".mjs" -> "text/javascript; charset=utf-8";
            case ".css" -> "text/css; charset=utf-8";
            case ".json", ".gltf" -> "application/json";
            case ".glb" -> "model/gltf-binary";
            case ".png" -> "image/png";
            case ".jpg", ".jpeg" -> "image/jpeg";
            case ".webp" -> "image/webp";
            case ".svg" -> "image/svg+xml";
            case ".woff2" -> "font/woff2";
            case ".wasm" -> "application/wasm";
            default -> "application/octet-stream";
        };
    }

    private static void json(HttpExchange e, int status, String body) throws IOException {
        reply(e, status, "application/json; charset=utf-8", body.getBytes(StandardCharsets.UTF_8), false);
    }

    private static void reply(HttpExchange e, int status, String mime, byte[] body, boolean head) throws IOException {
        e.getResponseHeaders().set("Content-Type", mime);
        e.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        e.getResponseHeaders().set("Cache-Control", "no-store");
        if (head) e.getResponseHeaders().set("Content-Length", String.valueOf(body.length));
        e.sendResponseHeaders(status, head ? -1 : body.length);
        if (!head) e.getResponseBody().write(body);
    }

    static void launchBrowser(String url) {
        try {
            String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
            if (os.contains("win")) new ProcessBuilder("rundll32.exe", "url.dll,FileProtocolHandler", url).start();
            else if (os.contains("mac")) new ProcessBuilder("open", url).start();
            else new ProcessBuilder("xdg-open", url).start();
        } catch (IOException ex) {
            System.out.println("No default browser could be opened. Open the address above manually.");
        }
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(".").toAbsolutePath();
        int port = DEFAULT_PORT;
        boolean open = true;
        for (String arg : args) {
            if (arg.equals("test")) { Tests.run(); ServerTests.run(root); DemoTests.main(new String[0]); ProfileTests.main(new String[0]); TelemetryTests.main(new String[0]); ReleaseTests.run(); EffectTests.run(); RuleTests.run(); BaselineTests.run(); PursuitTests.run(); SpeedTests.run(); return; }
            else if (arg.equals("--no-open")) open = false;
            else if (arg.startsWith("--port=")) port = Integer.parseInt(arg.substring(7));
            else throw new IllegalArgumentException("Unknown option: " + arg);
        }
        LocalServer app = new LocalServer(root);
        HttpServer server = app.bind(port);
        server.start();
        String url = "http://" + HOST + ":" + server.getAddress().getPort() + "/";
        System.out.println("Open " + url + "   Ctrl+C stops. Trusted local Java strategies only.");
        if (open) launchBrowser(url);
    }
}
