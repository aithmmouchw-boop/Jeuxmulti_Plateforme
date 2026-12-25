package web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

public class Leaderboard {
    private static final Path FILE = Path.of("data", "leaderboard.csv");

    // synchronized : plusieurs threads peuvent terminer une partie en meme temps
    public static synchronized void record(String game, List<String> players, Optional<String> winner) {
        try {
            Files.createDirectories(FILE.getParent());
            List<String> lines = players.stream()
                    .map(p -> game + ";" + p + ";" + (winner.filter(p::equals).isPresent() ? "WIN" : "PLAY"))
                    .toList();
            Files.write(FILE, lines, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("Classement non sauvegarde : " + e.getMessage());
        }
    }

    public static synchronized String topJson() {
        if (!Files.exists(FILE)) return "[]";
        try (Stream<String> lines = Files.lines(FILE, StandardCharsets.UTF_8)) {
            Map<String, Long> wins = lines
                    .map(l -> l.split(";"))
                    .filter(a -> a.length == 3 && a[2].equals("WIN"))
                    .collect(Collectors.groupingBy(a -> a[1], Collectors.counting()));
            return wins.entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                    .limit(10)
                    .map(e -> "{\"name\":" + Room.q(e.getKey()) + ",\"wins\":" + e.getValue() + "}")
                    .collect(Collectors.joining(",", "[", "]"));
        } catch (IOException e) {
            return "[]";
        }
    }
}
