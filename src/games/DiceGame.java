package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;

public class DiceGame implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name) implements Event {}
        record Rolled(String name, int value) implements Event {}
        record Won(String name) implements Event {}
    }

    private static final int TARGET = 30;

    private final List<Player> players = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private final Random random = new Random();
    private int current = 0;

    @Override public String name() { return "Course aux des"; }
    @Override public int minPlayers() { return 2; }
    @Override public int maxPlayers() { return 4; }

    @Override
    public void addListener(Consumer<GameEvent> l) { listeners.add(l); }

    private void fire(GameEvent e) { listeners.forEach(l -> l.accept(e)); }

    @Override
    public void join(String playerName) {
        if (players.size() >= maxPlayers()) throw new IllegalStateException("Partie pleine");
        players.add(new Player(playerName, 0));
        fire(new Event.Joined(playerName));
    }

    @Override
    public Optional<String> winner() {
        return players.stream()
                .filter(p -> p.score() >= TARGET)
                .map(Player::name)
                .findFirst();
    }

    @Override
    public boolean isFinished() { return winner().isPresent(); }

    @Override
    public String currentPlayer() { return players.get(current).name(); }

    @Override
    public String moveHelp() { return "appuie sur Entree (ou 'roll') pour lancer le de"; }

    @Override
    public void play(String player, String move) {
        if (isFinished()) throw new IllegalStateException("Partie terminee");
        if (!player.equals(currentPlayer()))
            throw new IllegalStateException("Ce n'est pas ton tour");

        Player p = players.get(current);
        int roll = random.nextInt(6) + 1;
        players.set(current, p.withScore(p.score() + roll));
        fire(new Event.Rolled(p.name(), roll));

        if (isFinished()) {
            fire(new Event.Won(p.name()));
        } else {
            current = (current + 1) % players.size();
        }
    }

    @Override
    public String render() {
        var sb = new StringBuilder("--- Scores (objectif " + TARGET + ") ---\n");
        players.stream()
                .sorted(Comparator.comparingInt(Player::score).reversed())
                .forEach(p -> sb.append(p.name()).append(" : ").append(p.score()).append('\n'));
        return sb.toString();
    }
}
