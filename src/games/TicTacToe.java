package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;

public class TicTacToe implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name, char symbol) implements Event {}
        record Moved(String name, int row, int col) implements Event {}
        record Won(String name) implements Event {}
        record Draw() implements Event {}
    }

    private final char[][] board = new char[3][3];
    private final List<String> players = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private int current = 0;
    private int moves = 0;
    private String winnerName = null;

    public TicTacToe() {
        for (char[] row : board) Arrays.fill(row, ' ');
    }

    @Override public String name() { return "Morpion"; }
    @Override public int minPlayers() { return 2; }
    @Override public int maxPlayers() { return 2; }

    @Override
    public void addListener(Consumer<GameEvent> l) { listeners.add(l); }

    private void fire(GameEvent e) { listeners.forEach(l -> l.accept(e)); }

    @Override
    public void join(String playerName) {
        if (players.size() >= 2) throw new IllegalStateException("Partie pleine");
        players.add(playerName);
        fire(new Event.Joined(playerName, players.size() == 1 ? 'X' : 'O'));
    }

    @Override
    public boolean isFinished() { return winnerName != null || moves == 9; }

    @Override
    public Optional<String> winner() { return Optional.ofNullable(winnerName); }

    @Override
    public void play(String player, String move) {
        if (isFinished()) throw new IllegalStateException("Partie terminee");
        if (!player.equals(players.get(current)))
            throw new IllegalStateException("Ce n'est pas ton tour");

        String[] parts = move.split(",");
        if (parts.length != 2) throw new IllegalArgumentException("Format attendu : ligne,colonne");
        int r, c;
        try {
            r = Integer.parseInt(parts[0].trim());
            c = Integer.parseInt(parts[1].trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Format attendu : ligne,colonne");
        }

        if (r < 0 || r > 2 || c < 0 || c > 2 || board[r][c] != ' ')
            throw new IllegalArgumentException("Coup invalide");

        char symbol = current == 0 ? 'X' : 'O';
        board[r][c] = symbol;
        moves++;
        fire(new Event.Moved(player, r, c));

        if (hasWon(symbol)) {
            winnerName = player;
            fire(new Event.Won(player));
        } else if (moves == 9) {
            fire(new Event.Draw());
        } else {
            current = 1 - current;
        }
    }

    private boolean hasWon(char s) {
        for (int i = 0; i < 3; i++) {
            if (board[i][0] == s && board[i][1] == s && board[i][2] == s) return true;
            if (board[0][i] == s && board[1][i] == s && board[2][i] == s) return true;
        }
        return (board[0][0] == s && board[1][1] == s && board[2][2] == s)
            || (board[0][2] == s && board[1][1] == s && board[2][0] == s);
    }

    @Override
    public String render() {
        var sb = new StringBuilder("   0 1 2\n");
        for (int r = 0; r < 3; r++) {
            sb.append(r).append("  ");
            for (int c = 0; c < 3; c++) sb.append(board[r][c]).append(' ');
            sb.append('\n');
        }
        if (players.size() == 2)
            sb.append("X = ").append(players.get(0)).append(" | O = ").append(players.get(1)).append('\n');
        return sb.toString();
    }

    @Override
    public String currentPlayer() { return players.get(current); }

    @Override
    public String moveHelp() { return "ligne,colonne (0 a 2), exemple 1,1"; }
}
