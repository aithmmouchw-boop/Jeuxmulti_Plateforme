package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;

public class RockPaperScissors implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name) implements Event {}
        record RoundPlayed(String playerA, String choiceA, String playerB,
                           String choiceB, String result) implements Event {}
        record Won(String name) implements Event {}
    }

    private static final String[] NAMES = {"pierre", "feuille", "ciseaux"};
    private static final int WINS_NEEDED = 2;

    private final List<String> players = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private final int[] choice = {-1, -1};
    private final int[] score = new int[2];
    private int round = 1;
    private String winnerName = null;

    @Override public String name() { return "Pierre-Feuille-Ciseaux"; }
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
    @Override public String currentPlayer() { return players.get(choice[0] == -1 ? 0 : 1); }
    @Override public String moveHelp() { return "pierre, feuille ou ciseaux (ou p, f, c)"; }

    private int parse(String move) {
        return switch (move.trim().toLowerCase()) {
            case "p", "pierre" -> 0;
            case "f", "feuille" -> 1;
            case "c", "ciseaux" -> 2;
            default -> throw new IllegalArgumentException("Choisis pierre, feuille ou ciseaux");
        };
    }

    @Override
    public void play(String player, String move) {
        if (isFinished()) throw new IllegalStateException("Partie terminee");
        int me = players.indexOf(player);
        if (me < 0) throw new IllegalArgumentException("Joueur inconnu");
        if (choice[me] != -1) throw new IllegalStateException("Tu as deja choisi, attends ton adversaire");
        choice[me] = parse(move);
        if (choice[0] != -1 && choice[1] != -1) resolve();
    }

    private void resolve() {
        int a = choice[0], b = choice[1];
        String result;
        if (a == b) {
            result = "egalite";
        } else if ((a - b + 3) % 3 == 1) {
            score[0]++;
            result = players.get(0) + " gagne la manche";
        } else {
            score[1]++;
            result = players.get(1) + " gagne la manche";
        }
        fire(new Event.RoundPlayed(players.get(0), NAMES[a], players.get(1), NAMES[b], result));
        choice[0] = -1;
        choice[1] = -1;
        round++;
        for (int i = 0; i < 2; i++) {
            if (score[i] >= WINS_NEEDED) {
                winnerName = players.get(i);
                fire(new Event.Won(winnerName));
            }
        }
    }

    @Override public String render() { return renderFor(""); }

    @Override
    public String renderFor(String player) {
        if (players.size() < 2) return "En attente d'un adversaire...";
        int me = players.indexOf(player);
        var sb = new StringBuilder();
        sb.append("Manche ").append(round).append(" (premier a ").append(WINS_NEEDED).append(" victoires)\n");
        sb.append(players.get(0)).append(" : ").append(score[0]).append("    ")
          .append(players.get(1)).append(" : ").append(score[1]).append('\n');
        if (!isFinished() && me >= 0) {
            sb.append(choice[me] == -1
                    ? "Tu n'as pas encore choisi\n"
                    : "Ton choix : " + NAMES[choice[me]] + " (en attente de l'adversaire)\n");
        }
        return sb.toString();
    }
}
