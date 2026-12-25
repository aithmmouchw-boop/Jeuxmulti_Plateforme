package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.*;

public class Memory implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name) implements Event {}
        record Pair(String name, int a, int b, char symbol) implements Event {}
        record Miss(String name, int a, int b) implements Event {}
        record Finished() implements Event {}
    }

    private static final int CELLS = 16, COLS = 4;

    private final char[] cards = new char[CELLS];
    private final boolean[] matched = new boolean[CELLS];
    private final int[] scores = new int[4];
    private final List<String> players = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private int current = 0, pairsFound = 0;
    private String lastTry = "";
    private boolean finished = false;
    private String winnerName = null;

    public Memory() {
        List<Character> symbols = new ArrayList<>();
        for (char c = 'A'; c < 'A' + CELLS / 2; c++) {
            symbols.add(c);
            symbols.add(c);
        }
        Collections.shuffle(symbols);
        for (int i = 0; i < CELLS; i++) cards[i] = symbols.get(i);
    }

    @Override public String name() { return "Memory"; }
    @Override public int minPlayers() { return 2; }
    @Override public int maxPlayers() { return 4; }
    @Override public void addListener(Consumer<GameEvent> l) { listeners.add(l); }
    private void fire(GameEvent e) { listeners.forEach(l -> l.accept(e)); }

    @Override
    public void join(String playerName) {
        if (players.size() >= maxPlayers()) throw new IllegalStateException("Partie pleine");
        players.add(playerName);
        fire(new Event.Joined(playerName));
    }

    @Override public boolean isFinished() { return finished; }
    @Override public Optional<String> winner() { return Optional.ofNullable(winnerName); }
    @Override public String currentPlayer() { return players.get(current); }
    @Override public String moveHelp() { return "deux numeros de cartes (1 a 16), ex : 3 7. Paire trouvee = tu rejoues"; }

    @Override
    public void play(String player, String move) {
        if (finished) throw new IllegalStateException("Partie terminee");
        if (!player.equals(currentPlayer())) throw new IllegalStateException("Ce n'est pas ton tour");

        String[] parts = move.trim().split("[ ,]+");
        if (parts.length != 2) throw new IllegalArgumentException("Donne deux numeros, ex : 3 7");
        int a, b;
        try {
            a = Integer.parseInt(parts[0]) - 1;
            b = Integer.parseInt(parts[1]) - 1;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Donne deux numeros, ex : 3 7");
        }
        if (a < 0 || a >= CELLS || b < 0 || b >= CELLS) throw new IllegalArgumentException("Numeros de 1 a 16");
        if (a == b) throw new IllegalArgumentException("Choisis deux cartes differentes");
        if (matched[a] || matched[b]) throw new IllegalArgumentException("Carte deja trouvee");

        if (cards[a] == cards[b]) {
            matched[a] = true;
            matched[b] = true;
            scores[current]++;
            pairsFound++;
            lastTry = player + " : " + (a + 1) + "=" + cards[a] + ", " + (b + 1) + "=" + cards[b] + " -> PAIRE !";
            fire(new Event.Pair(player, a + 1, b + 1, cards[a]));
            if (pairsFound == CELLS / 2) finish();
        } else {
            lastTry = player + " : " + (a + 1) + "=" + cards[a] + ", " + (b + 1) + "=" + cards[b] + " -> rate";
            fire(new Event.Miss(player, a + 1, b + 1));
            current = (current + 1) % players.size();
        }
    }

    private void finish() {
        finished = true;
        int best = Arrays.stream(scores, 0, players.size()).max().orElse(0);
        int[] leaders = IntStream.range(0, players.size()).filter(i -> scores[i] == best).toArray();
        if (leaders.length == 1) winnerName = players.get(leaders[0]);
        fire(new Event.Finished());
    }

    @Override
    public String render() {
        var sb = new StringBuilder();
        for (int r = 0; r < CELLS / COLS; r++) {
            for (int c = 0; c < COLS; c++) {
                int i = r * COLS + c;
                sb.append(matched[i] ? " " + cards[i] + " " : String.format("%2d ", i + 1));
            }
            sb.append('\n');
        }
        sb.append(IntStream.range(0, players.size())
                .mapToObj(i -> players.get(i) + " : " + scores[i])
                .collect(Collectors.joining("   "))).append('\n');
        if (!lastTry.isEmpty()) sb.append("Dernier essai -> ").append(lastTry).append('\n');
        return sb.toString();
    }
}
