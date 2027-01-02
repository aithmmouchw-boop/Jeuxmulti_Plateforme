package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;

public class Mastermind implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name) implements Event {}
        record Guessed(String name, String code, int exact, int partial) implements Event {}
        record Won(String name) implements Event {}
        record Failed(String code) implements Event {}
    }

    private static final String COLORS = "123456";
    private static final int LEN = 4, MAX_GUESSES = 12;

    private final String secret;
    private final List<String> players = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private final List<String> history = new ArrayList<>();
    private int current = 0, guesses = 0;
    private boolean finished = false;
    private String winnerName = null;

    public Mastermind() {
        Random rnd = new Random();
        var sb = new StringBuilder();
        for (int i = 0; i < LEN; i++) sb.append(COLORS.charAt(rnd.nextInt(COLORS.length())));
        secret = sb.toString();
    }

    @Override public String name() { return "Mastermind"; }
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
    @Override public String moveHelp() { return "4 chiffres de 1 a 6 (ex : 1234)"; }

    @Override
    public void play(String player, String move) {
        if (finished) throw new IllegalStateException("Partie terminee");
        if (!player.equals(currentPlayer())) throw new IllegalStateException("Ce n'est pas ton tour");

        String g = move.trim().trim();
        if (g.length() != LEN || !g.chars().allMatch(ch -> COLORS.indexOf(ch) >= 0))
            throw new IllegalArgumentException("Donne " + LEN + " chiffres de 1 a 6");

        int exact = 0;
        for (int i = 0; i < LEN; i++) if (g.charAt(i) == secret.charAt(i)) exact++;
        int common = 0;
        for (char c : COLORS.toCharArray()) {
            long a = g.chars().filter(x -> x == c).count();
            long b = secret.chars().filter(x -> x == c).count();
            common += (int) Math.min(a, b);
        }
        int partial = common - exact;

        history.add(player + " : " + g + " -> " + exact + " bien, " + partial + " mal");
        fire(new Event.Guessed(player, g, exact, partial));
        guesses++;

        if (exact == LEN) {
            finished = true;
            winnerName = player;
            fire(new Event.Won(player));
        } else if (guesses >= MAX_GUESSES) {
            finished = true;
            fire(new Event.Failed(secret));
        } else {
            current = (current + 1) % players.size();
        }
    }

    @Override
    public String render() {
        var sb = new StringBuilder();
        sb.append("Code secret de ").append(LEN).append(" pions parmi 1 a 6. Essais : ")
          .append(guesses).append('/').append(MAX_GUESSES).append('\n');
        int from = Math.max(0, history.size() - 14);
        history.subList(from, history.size()).forEach(h -> sb.append(h).append('\n'));
        if (finished && winnerName == null) sb.append("Le code etait ").append(secret).append('\n');
        return sb.toString();
    }
}
