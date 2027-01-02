package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.*;

public class Uno implements MiniGame {

    public enum Color {
        ROUGE("Rouge"), VERT("Vert"), BLEU("Bleu"), JAUNE("Jaune"), JOKER("Joker");

        private final String label;
        Color(String label) { this.label = label; }
        public String label() { return label; }
    }

    public enum Kind { NUMBER, SKIP, REVERSE, DRAW_TWO, WILD, WILD_DRAW_FOUR }

    public record Card(Color color, Kind kind, int number) {
        @Override
        public String toString() {
            return switch (kind) {
                case NUMBER -> color.label() + " " + number;
                case SKIP -> color.label() + " Passe";
                case REVERSE -> color.label() + " Sens";
                case DRAW_TWO -> color.label() + " +2";
                case WILD -> "Joker";
                case WILD_DRAW_FOUR -> "Joker +4";
            };
        }
    }

    public sealed interface Event extends GameEvent {
        record Joined(String name) implements Event {}
        record Started(Card topCard) implements Event {}
        record Played(String name, Card card, Color color) implements Event {}
        record Drew(String name, int count) implements Event {}
        record Skipped(String name) implements Event {}
        record Reversed() implements Event {}
        record UnoCall(String name) implements Event {}
        record Won(String name) implements Event {}
    }

    private final List<String> players = new ArrayList<>();
    private final List<List<Card>> hands = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private final List<Card> deck = new ArrayList<>();
    private final List<Card> discard = new ArrayList<>();

    private boolean started = false;
    private int current = 0;
    private int direction = 1;
    private Color currentColor;
    private String winnerName = null;

    @Override public String name() { return "UNO"; }
    @Override public int minPlayers() { return 2; }
    @Override public int maxPlayers() { return 4; }

    @Override
    public void addListener(Consumer<GameEvent> l) { listeners.add(l); }

    private void fire(GameEvent e) { listeners.forEach(l -> l.accept(e)); }

    @Override
    public void join(String playerName) {
        if (started) throw new IllegalStateException("La partie a deja commence");
        if (players.size() >= maxPlayers()) throw new IllegalStateException("Partie pleine");
        players.add(playerName);
        hands.add(new ArrayList<>());
        fire(new Event.Joined(playerName));
    }

    private void ensureStarted() {
        if (started) return;
        if (players.size() < minPlayers())
            throw new IllegalStateException("Il faut au moins 2 joueurs");
        started = true;

        buildDeck();
        Collections.shuffle(deck);
        for (int i = 0; i < players.size(); i++) give(i, 7);

        Card first;
        while (true) {
            first = deck.remove(deck.size() - 1);
            if (first.kind() == Kind.NUMBER) break;
            deck.add(0, first);
        }
        discard.add(first);
        currentColor = first.color();
        fire(new Event.Started(first));
    }

    private void buildDeck() {
        Color[] colors = {Color.ROUGE, Color.VERT, Color.BLEU, Color.JAUNE};
        for (Color c : colors) {
            deck.add(new Card(c, Kind.NUMBER, 0));
            for (int n = 1; n <= 9; n++) {
                deck.add(new Card(c, Kind.NUMBER, n));
                deck.add(new Card(c, Kind.NUMBER, n));
            }
            for (Kind k : List.of(Kind.SKIP, Kind.REVERSE, Kind.DRAW_TWO)) {
                deck.add(new Card(c, k, -1));
                deck.add(new Card(c, k, -1));
            }
        }
        for (int i = 0; i < 4; i++) {
            deck.add(new Card(Color.JOKER, Kind.WILD, -1));
            deck.add(new Card(Color.JOKER, Kind.WILD_DRAW_FOUR, -1));
        }
    }

    private Card draw() {
        if (deck.isEmpty()) {
            Card top = discard.remove(discard.size() - 1);
            deck.addAll(discard);
            discard.clear();
            discard.add(top);
            Collections.shuffle(deck);
        }
        return deck.isEmpty() ? null : deck.remove(deck.size() - 1);
    }

    private void give(int playerIndex, int count) {
        for (int i = 0; i < count; i++) {
            Card c = draw();
            if (c != null) hands.get(playerIndex).add(c);
        }
    }

    private int nextIndex(int steps) {
        return Math.floorMod(current + direction * steps, players.size());
    }

    private Card topCard() { return discard.get(discard.size() - 1); }

    private boolean isPlayable(Card card) {
        Card top = topCard();
        return card.color() == Color.JOKER
                || card.color() == currentColor
                || (card.kind() == Kind.NUMBER && top.kind() == Kind.NUMBER
                    && card.number() == top.number())
                || (card.kind() != Kind.NUMBER && card.kind() == top.kind());
    }

    private Color parseColor(String s) {
        return switch (s.toLowerCase()) {
            case "r" -> Color.ROUGE;
            case "v" -> Color.VERT;
            case "b" -> Color.BLEU;
            case "j" -> Color.JAUNE;
            default -> throw new IllegalArgumentException("Couleur invalide (R, V, B ou J)");
        };
    }

    @Override
    public void play(String player, String move) {
        ensureStarted();
        if (isFinished()) throw new IllegalStateException("Partie terminee");
        if (!player.equals(currentPlayer()))
            throw new IllegalStateException("Ce n'est pas ton tour");

        String input = move.trim().toLowerCase();

        if (input.equals("draw")) {
            give(current, 1);
            fire(new Event.Drew(player, 1));
            current = nextIndex(1);
            return;
        }

        String[] parts = input.split("\\s+");
        int index;
        try {
            index = Integer.parseInt(parts[0]) - 1;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Tape un numero de carte ou 'draw'");
        }
        List<Card> hand = hands.get(current);
        if (index < 0 || index >= hand.size())
            throw new IllegalArgumentException("Numero de carte invalide");

        Card card = hand.get(index);
        if (!isPlayable(card))
            throw new IllegalArgumentException("Tu ne peux pas jouer " + card);

        Color chosen = card.color();
        if (card.color() == Color.JOKER) {
            if (parts.length < 2)
                throw new IllegalArgumentException("Joker : ajoute une couleur (ex: 3 V)");
            chosen = parseColor(parts[1]);
        }

        hand.remove(index);
        discard.add(card);
        currentColor = chosen;
        fire(new Event.Played(player, card, chosen));

        if (hand.isEmpty()) {
            winnerName = player;
            fire(new Event.Won(player));
            return;
        }
        if (hand.size() == 1) fire(new Event.UnoCall(player));

        int next = nextIndex(1);
        switch (card.kind()) {
            case NUMBER, WILD -> current = next;
            case SKIP -> {
                fire(new Event.Skipped(players.get(next)));
                current = nextIndex(2);
            }
            case REVERSE -> {
                direction = -direction;
                fire(new Event.Reversed());
                current = players.size() == 2 ? nextIndex(2) : nextIndex(1);
            }
            case DRAW_TWO -> {
                give(next, 2);
                fire(new Event.Drew(players.get(next), 2));
                current = nextIndex(2);
            }
            case WILD_DRAW_FOUR -> {
                give(next, 4);
                fire(new Event.Drew(players.get(next), 4));
                current = nextIndex(2);
            }
        }
    }

    @Override
    public boolean isFinished() { return winnerName != null; }

    @Override
    public Optional<String> winner() { return Optional.ofNullable(winnerName); }

    @Override
    public String currentPlayer() {
        ensureStarted();
        return players.get(current);
    }

    @Override
    public String moveHelp() {
        return "numero de carte, 'draw' pour piocher, joker = numero + couleur R/V/B/J (ex: 3 V)";
    }

    // Vue console : montre la main du joueur courant
    @Override
    public String render() {
        ensureStarted();
        return view(current);
    }

    // Vue reseau / web : chaque joueur ne voit que SA main
    @Override
    public String renderFor(String player) {
        ensureStarted();
        return view(players.indexOf(player));
    }

    private String view(int me) {
        var sb = new StringBuilder();
        sb.append("Carte du dessus : ").append(topCard())
          .append("  |  Couleur : ").append(currentColor.label())
          .append("  |  Sens : ").append(direction == 1 ? "->" : "<-").append('\n');
        sb.append("Cartes restantes : ")
          .append(IntStream.range(0, players.size())
                  .mapToObj(i -> players.get(i) + "=" + hands.get(i).size())
                  .collect(Collectors.joining(", ")))
          .append('\n');

        if (!isFinished() && me >= 0) {
            List<Card> hand = hands.get(me);
            boolean myTurn = me == current;
            sb.append("\nMain de ").append(players.get(me))
              .append(myTurn ? " (* = jouable) :" : " :").append('\n');
            IntStream.range(0, hand.size())
                    .forEach(i -> sb.append("  ").append(i + 1).append(". ")
                            .append(hand.get(i))
                            .append(myTurn && isPlayable(hand.get(i)) ? " *" : "")
                            .append('\n'));
        }
        return sb.toString();
    }
}
