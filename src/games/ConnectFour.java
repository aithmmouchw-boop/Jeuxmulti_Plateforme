package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;

public class ConnectFour implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name, char symbol) implements Event {}
        record Dropped(String name, int row, int col) implements Event {}
        record Won(String name) implements Event {}
        record Draw() implements Event {}
    }

    private static final int ROWS = 6;
    private static final int COLS = 7;

    private final char[][] board = new char[ROWS][COLS];
    private final List<String> players = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private int current = 0;
    private int moves = 0;
    private String winnerName = null;

    public ConnectFour() {
        for (char[] row : board) Arrays.fill(row, '.');
    }

    @Override public String name() { return "Puissance 4"; }
    @Override public int minPlayers() { return 2; }
    @Override public int maxPlayers() { return 2; }

    @Override
    public void addListener(Consumer<GameEvent> l) { listeners.add(l); }

    private void fire(GameEvent e) { listeners.forEach(l -> l.accept(e)); }

    private char symbolOf(int playerIndex) { return playerIndex == 0 ? 'X' : 'O'; }

    @Override
    public void join(String playerName) {
        if (players.size() >= 2) throw new IllegalStateException("Partie pleine");
        players.add(playerName);
        fire(new Event.Joined(playerName, symbolOf(players.size() - 1)));
    }

    @Override
    public boolean isFinished() { return winnerName != null || moves == ROWS * COLS; }

    @Override
    public Optional<String> winner() { return Optional.ofNullable(winnerName); }

    @Override
    public String currentPlayer() { return players.get(current); }

    @Override
    public String moveHelp() { return "numero de colonne (1 a 7)"; }

    @Override
    public void play(String player, String move) {
        if (isFinished()) throw new IllegalStateException("Partie terminee");
        if (!player.equals(currentPlayer()))
            throw new IllegalStateException("Ce n'est pas ton tour");

        int col;
        try {
            col = Integer.parseInt(move.trim()) - 1;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Tape un numero de colonne (1 a 7)");
        }
        if (col < 0 || col >= COLS)
            throw new IllegalArgumentException("Colonne entre 1 et 7");

        int row = -1;
        for (int r = ROWS - 1; r >= 0; r--) {
            if (board[r][col] == '.') { row = r; break; }
        }
        if (row == -1) throw new IllegalArgumentException("Colonne pleine");

        char symbol = symbolOf(current);
        board[row][col] = symbol;
        moves++;
        fire(new Event.Dropped(player, row, col));

        if (hasWon(row, col, symbol)) {
            winnerName = player;
            fire(new Event.Won(player));
        } else if (moves == ROWS * COLS) {
            fire(new Event.Draw());
        } else {
            current = 1 - current;
        }
    }

    private boolean hasWon(int row, int col, char s) {
        int[][] directions = {{0, 1}, {1, 0}, {1, 1}, {1, -1}};
        for (int[] d : directions) {
            int count = 1 + countDirection(row, col, d[0], d[1], s)
                          + countDirection(row, col, -d[0], -d[1], s);
            if (count >= 4) return true;
        }
        return false;
    }

    private int countDirection(int row, int col, int dr, int dc, char s) {
        int count = 0;
        int r = row + dr, c = col + dc;
        while (r >= 0 && r < ROWS && c >= 0 && c < COLS && board[r][c] == s) {
            count++;
            r += dr;
            c += dc;
        }
        return count;
    }

    @Override
    public String render() {
        var sb = new StringBuilder(" 1 2 3 4 5 6 7\n");
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) sb.append(' ').append(board[r][c]);
            sb.append('\n');
        }
        if (players.size() == 2)
            sb.append("X = ").append(players.get(0)).append(" | O = ").append(players.get(1)).append('\n');
        return sb.toString();
    }
}
