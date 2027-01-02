package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;

public class Gomoku implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name, char symbol) implements Event {}
        record Placed(String name, int row, int col) implements Event {}
        record Won(String name) implements Event {}
        record Draw() implements Event {}
    }

    private static final int N = 9;

    private final char[][] board = new char[N][N];
    private final List<String> players = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private int current = 0, moves = 0;
    private String winnerName = null;

    public Gomoku() {
        for (char[] row : board) Arrays.fill(row, '.');
    }

    @Override public String name() { return "5 en ligne"; }
    @Override public int minPlayers() { return 2; }
    @Override public int maxPlayers() { return 2; }
    @Override public void addListener(Consumer<GameEvent> l) { listeners.add(l); }
    private void fire(GameEvent e) { listeners.forEach(l -> l.accept(e)); }

    @Override
    public void join(String playerName) {
        if (players.size() >= 2) throw new IllegalStateException("Partie pleine");
        players.add(playerName);
        fire(new Event.Joined(playerName, players.size() == 1 ? 'X' : 'O'));
    }

    @Override public boolean isFinished() { return winnerName != null || moves == N * N; }
    @Override public Optional<String> winner() { return Optional.ofNullable(winnerName); }
    @Override public String currentPlayer() { return players.get(current); }
    @Override public String moveHelp() { return "ligne,colonne (1 a " + N + "), exemple 6,6. Alignez 5 pierres"; }

    @Override
    public void play(String player, String move) {
        if (isFinished()) throw new IllegalStateException("Partie terminee");
        if (!player.equals(currentPlayer())) throw new IllegalStateException("Ce n'est pas ton tour");

        String[] p = move.trim().split("[ ,]+");
        if (p.length != 2) throw new IllegalArgumentException("Format attendu : ligne,colonne");
        int r, c;
        try {
            r = Integer.parseInt(p[0]) - 1;
            c = Integer.parseInt(p[1]) - 1;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Format attendu : ligne,colonne");
        }
        if (r < 0 || r >= N || c < 0 || c >= N) throw new IllegalArgumentException("Numeros de 1 a " + N);
        if (board[r][c] != '.') throw new IllegalArgumentException("Case deja prise");

        char s = current == 0 ? 'X' : 'O';
        board[r][c] = s;
        moves++;
        fire(new Event.Placed(player, r + 1, c + 1));

        if (hasWon(r, c, s)) {
            winnerName = player;
            fire(new Event.Won(player));
        } else if (moves == N * N) {
            fire(new Event.Draw());
        } else {
            current = 1 - current;
        }
    }

    private boolean hasWon(int r, int c, char s) {
        int[][] dirs = {{0, 1}, {1, 0}, {1, 1}, {1, -1}};
        for (int[] d : dirs) {
            int n = 1 + count(r, c, d[0], d[1], s) + count(r, c, -d[0], -d[1], s);
            if (n >= 5) return true;
        }
        return false;
    }

    private int count(int r, int c, int dr, int dc, char s) {
        int n = 0;
        r += dr;
        c += dc;
        while (r >= 0 && r < N && c >= 0 && c < N && board[r][c] == s) {
            n++;
            r += dr;
            c += dc;
        }
        return n;
    }

    @Override
    public String render() {
        var sb = new StringBuilder("   ");
        for (int c = 1; c <= N; c++) sb.append(String.format("%-2d", c % 100));
        sb.append('\n');
        for (int r = 0; r < N; r++) {
            sb.append(String.format("%2d ", r + 1));
            for (int c = 0; c < N; c++) sb.append(board[r][c]).append(' ');
            sb.append('\n');
        }
        if (players.size() == 2)
            sb.append("X = ").append(players.get(0)).append(" | O = ").append(players.get(1)).append('\n');
        return sb.toString();
    }
}
