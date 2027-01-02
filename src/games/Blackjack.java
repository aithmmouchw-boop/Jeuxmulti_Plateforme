package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;

public class Blackjack implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name) implements Event {}
        record Started() implements Event {}
        record Hit(String name, String card, int total) implements Event {}
        record Stood(String name) implements Event {}
        record Busted(String name) implements Event {}
        record DealerDone(int total) implements Event {}
        record Won(String name) implements Event {}
        record Draw() implements Event {}
    }

    private record Card(String rank, String suit) {
        int value() {
            return switch (rank) {
                case "A" -> 11;
                case "K", "Q", "J" -> 10;
                default -> Integer.parseInt(rank);
            };
        }
        @Override public String toString() { return rank + suit; }
    }

    private static final String[] SUITS = {"S", "H", "D", "C"};
    private static final String[] RANKS = {"A","2","3","4","5","6","7","8","9","10","J","Q","K"};

    private final List<String> players = new ArrayList<>();
    private final List<List<Card>> hands = new ArrayList<>();
    private final List<String> status = new ArrayList<>();
    private final List<String> results = new ArrayList<>();
    private final List<Card> dealer = new ArrayList<>();
    private final List<Card> deck = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private boolean started = false, finished = false;
    private int current = 0;
    private String winnerName = null;

    @Override public String name() { return "Blackjack 21"; }
    @Override public int minPlayers() { return 2; }
    @Override public int maxPlayers() { return 4; }
    @Override public void addListener(Consumer<GameEvent> l) { listeners.add(l); }
    private void fire(GameEvent e) { listeners.forEach(l -> l.accept(e)); }

    @Override
    public void join(String playerName) {
        if (started) throw new IllegalStateException("La partie a deja commence");
        if (players.size() >= maxPlayers()) throw new IllegalStateException("Partie pleine");
        players.add(playerName);
        hands.add(new ArrayList<>());
        status.add("");
        fire(new Event.Joined(playerName));
    }

    private int total(List<Card> hand) {
        int t = 0, aces = 0;
        for (Card c : hand) { t += c.value(); if (c.rank().equals("A")) aces++; }
        while (t > 21 && aces-- > 0) t -= 10;
        return t;
    }

    private Card draw() { return deck.remove(deck.size() - 1); }

    private void ensureStarted() {
        if (started) return;
        if (players.size() < minPlayers()) throw new IllegalStateException("Il faut au moins 2 joueurs");
        started = true;
        for (String s : SUITS) for (String r : RANKS) deck.add(new Card(r, s));
        Collections.shuffle(deck);
        for (int round = 0; round < 2; round++) {
            for (List<Card> h : hands) h.add(draw());
            dealer.add(draw());
        }
        fire(new Event.Started());
        skipDone();
    }

    // passe les joueurs deja a 21, puis lance le croupier si tout le monde a fini
    private void skipDone() {
        while (current < players.size() && total(hands.get(current)) == 21) {
            status.set(current, "21 !");
            current++;
        }
        if (current >= players.size()) dealerPlays();
    }

    private void next() {
        current++;
        skipDone();
    }

    private void dealerPlays() {
        while (total(dealer) < 17) dealer.add(draw());
        int d = total(dealer);
        fire(new Event.DealerDone(d));
        int best = -1;
        boolean tie = false;
        for (int i = 0; i < players.size(); i++) {
            int t = total(hands.get(i));
            String res;
            if (t > 21) res = "perd (depasse 21)";
            else if (d > 21 || t > d) {
                res = "gagne contre le croupier";
                if (t > best) { best = t; winnerName = players.get(i); tie = false; }
                else if (t == best) tie = true;
            } else if (t == d) res = "egalite avec le croupier";
            else res = "perd contre le croupier";
            results.add(players.get(i) + " " + res);
        }
        if (tie) winnerName = null;
        finished = true;
        if (winnerName != null) fire(new Event.Won(winnerName)); else fire(new Event.Draw());
    }

    @Override public boolean isFinished() { return finished; }
    @Override public Optional<String> winner() { return Optional.ofNullable(winnerName); }

    @Override
    public String currentPlayer() {
        ensureStarted();
        return players.get(Math.min(current, players.size() - 1));
    }

    @Override public String moveHelp() { return "hit (tirer une carte) ou stand (rester)"; }

    @Override
    public void play(String player, String move) {
        ensureStarted();
        if (finished) throw new IllegalStateException("Partie terminee");
        if (!player.equals(currentPlayer())) throw new IllegalStateException("Ce n'est pas ton tour");

        switch (move.trim().toLowerCase()) {
            case "hit", "h", "tirer" -> {
                Card c = draw();
                hands.get(current).add(c);
                int t = total(hands.get(current));
                fire(new Event.Hit(player, c.toString(), t));
                if (t > 21) {
                    status.set(current, "depasse 21");
                    fire(new Event.Busted(player));
                    next();
                } else if (t == 21) {
                    next();
                }
            }
            case "stand", "s", "rester" -> {
                status.set(current, "reste");
                fire(new Event.Stood(player));
                next();
            }
            default -> throw new IllegalArgumentException("Tape hit ou stand");
        }
    }

    private String show(List<Card> hand) {
        var sb = new StringBuilder();
        for (Card c : hand) sb.append(c).append(' ');
        return sb.toString().trim();
    }

    @Override
    public String render() {
        ensureStarted();
        var sb = new StringBuilder();
        if (finished) sb.append("Croupier : ").append(show(dealer)).append(" = ").append(total(dealer)).append('\n');
        else sb.append("Croupier : ").append(dealer.get(0)).append(" ?\n");
        for (int i = 0; i < players.size(); i++) {
            sb.append(players.get(i)).append(" : ").append(show(hands.get(i)))
              .append(" = ").append(total(hands.get(i)));
            if (!status.get(i).isEmpty()) sb.append(" - ").append(status.get(i));
            sb.append('\n');
        }
        results.forEach(r -> sb.append("> ").append(r).append('\n'));
        return sb.toString();
    }
}
