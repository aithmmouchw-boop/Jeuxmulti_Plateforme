package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class Hangman implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name) implements Event {}
        record Guessed(String name, char letter, boolean correct) implements Event {}
        record Won(String name) implements Event {}
        record Lost(String word) implements Event {}
    }

    private static final List<String> WORDS = List.of(
            "JAVA", "SERVEUR", "RESEAU", "CLIENT", "SOCKET", "THREAD", "LAMBDA",
            "COMPILATEUR", "ORDINATEUR", "PROGRAMME", "VARIABLE", "INTERFACE", "NAVIGATEUR");
    private static final int MAX_MISTAKES = 7;

    private final String word = WORDS.get(new Random().nextInt(WORDS.size()));
    private final TreeSet<Character> used = new TreeSet<>();
    private final List<String> players = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private int mistakes = 0, current = 0;
    private boolean lost = false;
    private String winnerName = null;

    @Override public String name() { return "Pendu"; }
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

    @Override public boolean isFinished() { return winnerName != null || lost; }
    @Override public Optional<String> winner() { return Optional.ofNullable(winnerName); }
    @Override public String currentPlayer() { return players.get(current); }
    @Override public String moveHelp() { return "une lettre (A a Z). Bonne lettre = tu rejoues"; }

    private boolean isComplete() {
        return word.chars().allMatch(c -> used.contains((char) c));
    }

    @Override
    public void play(String player, String move) {
        if (isFinished()) throw new IllegalStateException("Partie terminee");
        if (!player.equals(currentPlayer())) throw new IllegalStateException("Ce n'est pas ton tour");

        String m = move.trim().toUpperCase();
        if (m.length() != 1 || m.charAt(0) < 'A' || m.charAt(0) > 'Z')
            throw new IllegalArgumentException("Tape une seule lettre (A-Z)");
        char letter = m.charAt(0);
        if (!used.add(letter)) throw new IllegalArgumentException("Lettre deja jouee");

        boolean correct = word.indexOf(letter) >= 0;
        fire(new Event.Guessed(player, letter, correct));

        if (correct) {
            if (isComplete()) {
                winnerName = player;
                fire(new Event.Won(player));
            }
        } else {
            mistakes++;
            if (mistakes >= MAX_MISTAKES) {
                lost = true;
                fire(new Event.Lost(word));
            } else {
                current = (current + 1) % players.size();
            }
        }
    }

    @Override
    public String render() {
        String masked = word.chars()
                .mapToObj(c -> used.contains((char) c) ? String.valueOf((char) c) : "_")
                .collect(Collectors.joining(" "));
        var sb = new StringBuilder();
        sb.append("Mot : ").append(masked).append('\n');
        sb.append("Erreurs : ").append(mistakes).append('/').append(MAX_MISTAKES).append('\n');
        sb.append("Lettres jouees : ")
          .append(used.stream().map(String::valueOf).collect(Collectors.joining(" "))).append('\n');
        if (lost) sb.append("Perdu ! Le mot etait : ").append(word).append('\n');
        return sb.toString();
    }
}
