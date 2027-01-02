package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;

public class SnakesLadders implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name) implements Event {}
        record Step(String name, int roll, int from, int to) implements Event {}
        record Won(String name) implements Event {}
    }

    private static final int END = 30;
    private static final Map<Integer, Integer> JUMPS =
            Map.of(3, 11, 6, 17, 9, 18, 14, 25, 16, 6, 19, 7, 23, 12, 27, 15, 29, 21);

    private final List<String> players = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private final int[] pos = new int[4];
    private final Random rnd = new Random();
    private int current = 0;
    private String winnerName = null;

    @Override public String name() { return "Serpents et echelles"; }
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
    @Override public String moveHelp() { return "lance le de (arrivee exacte sur la case " + END + ")"; }

    @Override
    public void play(String player, String move) {
        if (isFinished()) throw new IllegalStateException("Partie terminee");
        if (!player.equals(currentPlayer())) throw new IllegalStateException("Ce n'est pas ton tour");
        int roll = rnd.nextInt(6) + 1, from = pos[current], to = from + roll;
        if (to > END) to = from;
        to = JUMPS.getOrDefault(to, to);
        pos[current] = to;
        fire(new Event.Step(player, roll, from, to));
        if (to == END) {
            winnerName = player;
            fire(new Event.Won(player));
        } else {
            current = (current + 1) % players.size();
        }
    }

    @Override
    public String render() {
        var sb = new StringBuilder("Arrivee : case " + END + "\n");
        sb.append("Echelles : 3>11, 6>17, 9>18, 14>25\n");
        sb.append("Serpents : 16>6, 19>7, 23>12, 27>15, 29>21\n");
        for (int i = 0; i < players.size(); i++)
            sb.append(players.get(i)).append(" : case ").append(pos[i]).append('\n');
        return sb.toString();
    }
}
