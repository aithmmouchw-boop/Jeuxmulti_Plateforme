package web;

import com.sun.net.httpserver.*;
import core.MiniGame;
import games.*;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public class WebServer {
    private static final Path ROOT = Path.of("public").toAbsolutePath().normalize();
    private static final Map<String, Room> rooms = new ConcurrentHashMap<>();
    private static final Map<String, Supplier<MiniGame>> games = new LinkedHashMap<>();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long IDLE_LIMIT = 30L * 60 * 1000;   // 30 minutes

    interface Api { String handle(Map<String, String> p) throws Exception; }

    public static void main(String[] args) throws IOException {
        games.put("morpion", TicTacToe::new);
        games.put("puissance4", ConnectFour::new);
        games.put("dice", DiceGame::new);
        games.put("uno", Uno::new);
        games.put("pfc", RockPaperScissors::new);
        games.put("devine", GuessNumber::new);
        games.put("nim", Nim::new);
        games.put("pendu", Hangman::new);
        games.put("memory", Memory::new);
        games.put("cochon", Pig::new);
        games.put("bataille", BattleShip::new);
        games.put("blackjack", Blackjack::new);
        games.put("mastermind", Mastermind::new);
        games.put("gomoku", Gomoku::new);
        games.put("serpents", SnakesLadders::new);
        games.put("othello", Othello::new);

        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        String bind = System.getenv().getOrDefault("BIND", "0.0.0.0");

        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getByName(bind), port), 0);
        server.createContext("/api/create", api(WebServer::create));
        server.createContext("/api/join", api(WebServer::join));
        server.createContext("/api/start", api(WebServer::start));
        server.createContext("/api/move", api(WebServer::move));
        server.createContext("/api/chat", api(WebServer::chat));
        server.createContext("/api/rooms", api(p -> rooms.values().stream()
                .map(Room::lobbyJson).filter(Objects::nonNull).limit(20)
                .collect(Collectors.joining(",", "[", "]"))));
        server.createContext("/api/state", api(WebServer::state));
        server.createContext("/api/leaderboard", api(p -> Leaderboard.topJson()));
        server.createContext("/", WebServer::serveStatic);
        server.setExecutor(Executors.newFixedThreadPool(16));   // pool de threads
        server.start();

        // Thread de nettoyage : supprime les salles inactives
        var cleaner = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "cleaner");
            t.setDaemon(true);
            return t;
        });
        cleaner.scheduleAtFixedRate(
                () -> rooms.values().removeIf(r -> r.idleMillis() > IDLE_LIMIT),
                5, 5, TimeUnit.MINUTES);

        System.out.println("Serveur lance sur " + bind + ":" + port + "  (http://localhost:" + port + ")");
    }

    // ---------- API ----------

    private static String create(Map<String, String> p) {
        if (rooms.size() >= 1000) throw new IllegalStateException("Trop de salles, reessaie plus tard");
        String key = p.getOrDefault("game", "");
        Supplier<MiniGame> s = games.get(key);
        if (s == null) throw new IllegalArgumentException("Jeu inconnu");
        String code = newCode();
        boolean pub = !"0".equals(p.getOrDefault("public", "1"));
        Room room = new Room(code, key, s.get(), pub);
        String token = room.join(p.get("name"));
        rooms.put(code, room);
        return "{\"code\":" + Room.q(code) + ",\"token\":" + Room.q(token) + "}";
    }

    private static String join(Map<String, String> p) {
        String code = p.getOrDefault("code", "").trim().toUpperCase();
        String token = findRoom(code).join(p.get("name"));
        return "{\"code\":" + Room.q(code) + ",\"token\":" + Room.q(token) + "}";
    }

    private static String start(Map<String, String> p) {
        findRoom(p.getOrDefault("code", "")).start(p.getOrDefault("token", ""));
        return "{\"ok\":true}";
    }

    private static String move(Map<String, String> p) {
        findRoom(p.getOrDefault("code", "")).play(p.getOrDefault("token", ""), p.get("move"));
        return "{\"ok\":true}";
    }

    private static String chat(Map<String, String> p) {
        findRoom(p.getOrDefault("code", "")).chat(p.getOrDefault("token", ""), p.get("text"));
        return "{\"ok\":true}";
    }

    private static String state(Map<String, String> p) {
        return findRoom(p.getOrDefault("code", "")).stateJson(p.getOrDefault("token", ""));
    }

    private static Room findRoom(String code) {
        Room room = rooms.get(code.trim().toUpperCase());
        if (room == null) throw new IllegalArgumentException("Salle introuvable");
        return room;
    }

    private static String newCode() {
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        String code;
        do {
            var sb = new StringBuilder();
            for (int i = 0; i < 4; i++) sb.append(alphabet.charAt(RANDOM.nextInt(alphabet.length())));
            code = sb.toString();
        } while (rooms.containsKey(code));
        return code;
    }

    // ---------- Outils HTTP ----------

    private static HttpHandler api(Api a) {
        return ex -> {
            if (!ex.getRequestMethod().equals("POST")) {
                send(ex, 405, "application/json; charset=utf-8", "{\"error\":\"POST requis\"}".getBytes(StandardCharsets.UTF_8));
                return;
            }
            int status = 200;
            String json;
            try {
                // corps limite a 4 Ko
                String body = new String(ex.getRequestBody().readNBytes(4096), StandardCharsets.UTF_8);
                json = a.handle(params(body));
            } catch (IllegalArgumentException | IllegalStateException e) {
                status = 400;
                json = "{\"error\":" + Room.q(String.valueOf(e.getMessage())) + "}";
            } catch (Exception e) {
                e.printStackTrace();
                status = 500;
                json = "{\"error\":\"Erreur serveur\"}";
            }
            send(ex, status, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
        };
    }

    private static Map<String, String> params(String body) {
        Map<String, String> m = new HashMap<>();
        if (body == null || body.isEmpty()) return m;
        for (String pair : body.split("&")) {
            int i = pair.indexOf('=');
            if (i < 0) continue;
            m.put(URLDecoder.decode(pair.substring(0, i), StandardCharsets.UTF_8),
                  URLDecoder.decode(pair.substring(i + 1), StandardCharsets.UTF_8));
        }
        return m;
    }

    // Sert les fichiers du dossier public/ (entrees/sorties)
    private static void serveStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.equals("/")) path = "/index.html";
        Path file;
        try {
            file = ROOT.resolve(path.substring(1)).normalize();
        } catch (InvalidPathException e) {
            send(ex, 404, "text/plain; charset=utf-8", "Introuvable".getBytes(StandardCharsets.UTF_8));
            return;
        }
        if (!file.startsWith(ROOT)) {                       // empeche ../../
            send(ex, 403, "text/plain; charset=utf-8", "Interdit".getBytes(StandardCharsets.UTF_8));
            return;
        }
        if (!Files.isRegularFile(file)) {
            send(ex, 404, "text/plain; charset=utf-8", "Introuvable".getBytes(StandardCharsets.UTF_8));
            return;
        }
        send(ex, 200, contentType(file.toString()), Files.readAllBytes(file));
    }

    private static String contentType(String name) {
        if (name.endsWith(".html")) return "text/html; charset=utf-8";
        if (name.endsWith(".css")) return "text/css; charset=utf-8";
        if (name.endsWith(".js")) return "text/javascript; charset=utf-8";
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }

    private static void send(HttpExchange ex, int status, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        ex.sendResponseHeaders(status, body.length);
        try (var os = ex.getResponseBody()) {
            os.write(body);
        }
    }
}
