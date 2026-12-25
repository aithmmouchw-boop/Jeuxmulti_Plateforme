package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;

public class GuessNumber implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name) implements Event {}
        record Guessed(String name, int value, String hint) implements Event {}
        record Won(String name, int attempts) implements Event {}
    }

    private static final int MAX = 100;

    private final int secret = new Random().nextInt(MAX) + 1;
    private final List<String> players = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private final List<String> history = new ArrayList<>();
    private int current = 0, lo = 1, hi = MAX, attempts = 0;
    private String winnerName = null;

    @Override public String name() { return "Devine le nombre"; }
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

    @Override public boolean isFinished() { return winnerName != null; }
    @Override public Optional<String> winner() { return Optional.ofNullable(winnerName); }
    @Override public String currentPlayer() { return players.get(current); }
    @Override public String moveHelp() { return "un nombre entre 1 et " + MAX; }

    @Override
    public void play(String player, String move) {
        if (isFinished()) throw new IllegalStateException("Partie terminee");
        if (!player.equals(currentPlayer())) throw new IllegalStateException("Ce n'est pas ton tour");

        int value;
        try {
            value = Integer.parseInt(move.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Tape un nombre entre 1 et " + MAX);
        }
        if (value < 1 || value > MAX) throw new IllegalArgumentException("Nombre entre 1 et " + MAX);

        attempts++;
        if (value == secret) {
            winnerName = player;
            history.add(player + " : " + value + " -> TROUVE !");
            fire(new Event.Guessed(player, value, "trouve"));
            fire(new Event.Won(player, attempts));
            return;
        }
        String hint;
        if (value < secret) {
            hint = "trop petit";
            lo = Math.max(lo, value + 1);
        } else {
            hint = "trop grand";
            hi = Math.min(hi, value - 1);
        }
        history.add(player + " : " + value + " -> " + hint);
        fire(new Event.Guessed(player, value, hint));
        current = (current + 1) % players.size();
    }

    @Override
    public String render() {
        var sb = new StringBuilder();
        sb.append(isFinished() ? "Le nombre etait " + secret + "\n"
                               : "Le nombre mystere est entre " + lo + " et " + hi + "\n");
        int from = Math.max(0, history.size() - 8);
        history.subList(from, history.size()).forEach(h -> sb.append(h).append('\n'));
        return sb.toString();
    }
}
