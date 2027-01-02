package web;

import core.MiniGame;
import java.security.SecureRandom;
import java.util.*;
import java.util.regex.Pattern;

public class Room {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N} _-]{1,20}");

    private final String code, key;
    private final boolean isPublic;
    private final MiniGame game;
    private final List<String> chat = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    private final Map<String, String> tokens = new HashMap<>();   // jeton -> nom
    private final List<String> log = new ArrayList<>();
    private boolean started = false, recorded = false;
    private volatile long lastActivity = System.currentTimeMillis();

    public Room(String code, String key, MiniGame game, boolean isPublic) {
        this.code = code;
        this.key = key;
        this.isPublic = isPublic;
        this.game = game;
        game.addListener(e -> log.add(e.toString()));
    }

    public long idleMillis() { return System.currentTimeMillis() - lastActivity; }
    private void touch() { lastActivity = System.currentTimeMillis(); }

    private String requirePlayer(String token) {
        String name = tokens.get(token);
        if (name == null) throw new IllegalArgumentException("Jeton invalide");
        return name;
    }

    // synchronized : plusieurs threads HTTP peuvent arriver en meme temps
    public synchronized String join(String name) {
        touch();
        if (started) throw new IllegalStateException("La partie a deja commence");
        if (name == null || !NAME.matcher(name.trim()).matches())
            throw new IllegalArgumentException("Nom invalide (1 a 20 lettres, chiffres, espace, _ ou -)");
        String clean = name.trim();
        if (names.contains(clean)) throw new IllegalArgumentException("Nom deja pris dans cette salle");
        if (names.size() >= game.maxPlayers()) throw new IllegalStateException("Salle pleine");

        game.join(clean);
        names.add(clean);
        if (names.size() == game.maxPlayers()) started = true;   // salle pleine : on demarre

        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        String token = HexFormat.of().formatHex(bytes);
        tokens.put(token, clean);
        return token;
    }

    public synchronized void start(String token) {
        touch();
        String me = requirePlayer(token);
        if (started) throw new IllegalStateException("Deja demarree");
        if (!me.equals(names.get(0))) throw new IllegalStateException("Seul le createur peut demarrer");
        if (names.size() < game.minPlayers()) throw new IllegalStateException("Pas assez de joueurs");
        started = true;
    }

    // Resume pour la liste des salles ouvertes (null si privee, commencee ou pleine)
    public synchronized String lobbyJson() {
        if (started || !isPublic || names.size() >= game.maxPlayers()) return null;
        return "{\"code\":" + q(code) + ",\"key\":" + q(key) + ",\"game\":" + q(game.name())
                + ",\"host\":" + q(names.get(0)) + ",\"players\":" + names.size()
                + ",\"max\":" + game.maxPlayers() + "}";
    }

    public synchronized void chat(String token, String text) {
        touch();
        String me = requirePlayer(token);
        if (text == null || text.isBlank()) return;
        String t = text.strip();
        if (t.length() > 200) throw new IllegalArgumentException("Message trop long (200 max)");
        chat.add(me + ": " + t);
        if (chat.size() > 50) chat.remove(0);
    }

    public synchronized void play(String token, String move) {
        touch();
        String name = requirePlayer(token);
        if (!started) throw new IllegalStateException("La partie n'a pas commence");
        if (move != null && move.length() > 50) throw new IllegalArgumentException("Coup trop long");
        game.play(name, move == null ? "" : move);
        if (game.isFinished() && !recorded) {
            recorded = true;
            Leaderboard.record(game.name(), names, game.winner());
        }
    }

    public synchronized String stateJson(String token) {
        touch();
        String me = requirePlayer(token);
        boolean finished = started && game.isFinished();
        String status = finished ? "finished" : started ? "playing" : "waiting";

        var sb = new StringBuilder("{");
        sb.append("\"code\":").append(q(code));
        sb.append(",\"key\":").append(q(key));
        sb.append(",\"game\":").append(q(game.name()));
        sb.append(",\"me\":").append(q(me));
        sb.append(",\"host\":").append(q(names.get(0)));
        sb.append(",\"min\":").append(game.minPlayers());
        sb.append(",\"max\":").append(game.maxPlayers());
        sb.append(",\"status\":").append(q(status));
        sb.append(",\"players\":[").append(String.join(",", names.stream().map(Room::q).toList())).append("]");
        sb.append(",\"current\":").append(q(started && !finished ? game.currentPlayer() : ""));
        sb.append(",\"help\":").append(q(game.moveHelp()));
        sb.append(",\"board\":").append(q(started ? game.renderFor(me) : ""));
        sb.append(",\"winner\":").append(q(finished ? game.winner().orElse("") : ""));
        int from = Math.max(0, log.size() - 15);
        int c0 = Math.max(0, chat.size() - 30);
        sb.append(",\"chat\":[")
          .append(String.join(",", chat.subList(c0, chat.size()).stream().map(Room::q).toList()))
          .append("]");
        sb.append(",\"log\":[")
          .append(String.join(",", log.subList(from, log.size()).stream().map(Room::q).toList()))
          .append("]}");
        return sb.toString();
    }

    // Echappe une chaine pour JSON
    public static String q(String s) {
        var sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\t' -> sb.append("\\t");
                case '\r' -> { }
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.append('"').toString();
    }
}
