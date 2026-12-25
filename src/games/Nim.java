package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;

public class Nim implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name) implements Event {}
        record Took(String name, int count, int left) implements Event {}
        record Won(String name) implements Event {}
    }

    private final List<String> players = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private int sticks = 21;
    private int current = 0;
    private String winnerName = null;

    @Override public String name() { return "Nim (21 batonnets)"; }
    @Override public int minPlayers() { return 2; }
    @Override public int maxPlayers() { return 2; }
    @Override public void addListener(Consumer<GameEvent> l) { listeners.add(l); }
    private void fire(GameEvent e) { listeners.forEach(l -> l.accept(e)); }

    @Override
    public void join(String playerName) {
        if (players.size() >= 2) throw new IllegalStateException("Partie pleine");
        players.add(playerName);
        fire(new Event.Joined(playerName));
    }

    @Override public boolean isFinished() { return winnerName != null; }
    @Override public Optional<String> winner() { return Optional.ofNullable(winnerName); }
    @Override public String currentPlayer() { return players.get(current); }
    @Override public String moveHelp() { return "1, 2 ou 3 batonnets (celui qui prend le dernier gagne)"; }

    @Override
    public void play(String player, String move) {
        if (isFinished()) throw new IllegalStateException("Partie terminee");
        if (!player.equals(currentPlayer())) throw new IllegalStateException("Ce n'est pas ton tour");

        int n;
        try {
            n = Integer.parseInt(move.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Tape 1, 2 ou 3");
        }
        if (n < 1 || n > 3 || n > sticks) throw new IllegalArgumentException("Prends 1 a 3 batonnets (max " + sticks + ")");

        sticks -= n;
        fire(new Event.Took(player, n, sticks));
        if (sticks == 0) {
            winnerName = player;
            fire(new Event.Won(player));
        } else {
            current = 1 - current;
        }
    }

    @Override
    public String render() {
        return "Batonnets restants : " + sticks + "\n" + "| ".repeat(sticks) + "\n";
    }
}
