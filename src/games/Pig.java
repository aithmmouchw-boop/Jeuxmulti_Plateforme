package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.*;

public class Pig implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name) implements Event {}
        record Rolled(String name, int value, int turnTotal) implements Event {}
        record Busted(String name) implements Event {}
        record Held(String name, int total) implements Event {}
        record Won(String name) implements Event {}
    }

    private static final int TARGET = 50;

    private final Random random = new Random();
    private final int[] scores = new int[4];
    private final List<String> players = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private int current = 0, turnTotal = 0;
    private String winnerName = null;

    @Override public String name() { return "Cochon (Pig)"; }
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
    @Override public String moveHelp() { return "roll (lancer) ou hold (garder). Un 1 fait perdre le total du tour"; }

    @Override
    public void play(String player, String move) {
        if (isFinished()) throw new IllegalStateException("Partie terminee");
        if (!player.equals(currentPlayer())) throw new IllegalStateException("Ce n'est pas ton tour");

        switch (move.trim().toLowerCase()) {
            case "", "r", "roll" -> roll(player);
            case "h", "hold" -> hold(player);
            default -> throw new IllegalArgumentException("Tape roll ou hold");
        }
    }

    private void roll(String player) {
        int d = random.nextInt(6) + 1;
        if (d == 1) {
            turnTotal = 0;
            fire(new Event.Busted(player));
            current = (current + 1) % players.size();
            return;
        }
        turnTotal += d;
        fire(new Event.Rolled(player, d, turnTotal));
        if (scores[current] + turnTotal >= TARGET) {
            scores[current] += turnTotal;
            turnTotal = 0;
            winnerName = player;
            fire(new Event.Won(player));
        }
    }

    private void hold(String player) {
        if (turnTotal == 0) throw new IllegalArgumentException("Lance d'abord le de");
        scores[current] += turnTotal;
        fire(new Event.Held(player, scores[current]));
        turnTotal = 0;
        if (scores[current] >= TARGET) {
            winnerName = player;
            fire(new Event.Won(player));
        } else {
            current = (current + 1) % players.size();
        }
    }

    @Override
    public String render() {
        var sb = new StringBuilder("Objectif : " + TARGET + " points\n");
        sb.append(IntStream.range(0, players.size())
                .mapToObj(i -> players.get(i) + " : " + scores[i])
                .collect(Collectors.joining("   "))).append('\n');
        if (!isFinished()) sb.append("Total du tour en cours : ").append(turnTotal).append('\n');
        return sb.toString();
    }
}
