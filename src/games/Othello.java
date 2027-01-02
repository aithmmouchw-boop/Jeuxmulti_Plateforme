package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;

public class Othello implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name, char symbol) implements Event {}
        record Placed(String name, int row, int col, int flipped) implements Event {}
        record Passed(String name) implements Event {}
        record Won(String name) implements Event {}
        record Draw() implements Event {}
    }

    private static final int[][] DIRS = {{-1,-1},{-1,0},{-1,1},{0,-1},{0,1},{1,-1},{1,0},{1,1}};

    private final char[][] board = new char[8][8];
    private final List<String> players = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private int current = 0;
    private boolean finished = false;
    private String winnerName = null;

    public Othello() {
        for (char[] row : board) Arrays.fill(row, '.');
        board[3][3] = 'O'; board[4][4] = 'O';
        board[3][4] = 'X'; board[4][3] = 'X';
    }

    @Override public String name() { return "Othello"; }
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

    @Override public boolean isFinished() { return finished; }
    @Override public Optional<String> winner() { return Optional.ofNullable(winnerName); }
    @Override public String currentPlayer() { return players.get(current); }
    @Override public String moveHelp() { return "ligne,colonne (1 a 8). Les cases * sont jouables"; }

    private char sym(int i) { return i == 0 ? 'X' : 'O'; }
    private boolean in(int r, int c) { return r >= 0 && r < 8 && c >= 0 && c < 8; }

    private List<int[]> flips(int r, int c, char me) {
        List<int[]> out = new ArrayList<>();
        if (board[r][c] != '.') return out;
        char op = me == 'X' ? 'O' : 'X';
        for (int[] d : DIRS) {
            List<int[]> line = new ArrayList<>();
            int rr = r + d[0], cc = c + d[1];
            while (in(rr, cc) && board[rr][cc] == op) {
                line.add(new int[]{rr, cc});
                rr += d[0];
                cc += d[1];
            }
            if (!line.isEmpty() && in(rr, cc) && board[rr][cc] == me) out.addAll(line);
        }
        return out;
    }

    private boolean hasMove(char s) {
        for (int r = 0; r < 8; r++)
            for (int c = 0; c < 8; c++)
                if (!flips(r, c, s).isEmpty()) return true;
        return false;
    }

    @Override
    public void play(String player, String move) {
        if (finished) throw new IllegalStateException("Partie terminee");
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
        if (!in(r, c)) throw new IllegalArgumentException("Numeros de 1 a 8");

        char me = sym(current);
        List<int[]> f = flips(r, c, me);
        if (f.isEmpty()) throw new IllegalArgumentException("Coup interdit : il doit retourner au moins un pion");

        board[r][c] = me;
        for (int[] x : f) board[x[0]][x[1]] = me;
        fire(new Event.Placed(player, r + 1, c + 1, f.size()));

        char other = sym(1 - current);
        if (hasMove(other)) {
            current = 1 - current;
        } else if (hasMove(me)) {
            fire(new Event.Passed(players.get(1 - current)));
        } else {
            finish();
        }
    }

    private int count(char s) {
        int n = 0;
        for (char[] row : board) for (char ch : row) if (ch == s) n++;
        return n;
    }

    private void finish() {
        finished = true;
        int x = count('X'), o = count('O');
        if (x > o) winnerName = players.get(0);
        else if (o > x) winnerName = players.get(1);
        if (winnerName != null) fire(new Event.Won(winnerName)); else fire(new Event.Draw());
    }

    @Override
    public String render() {
        var sb = new StringBuilder("   1 2 3 4 5 6 7 8\n");
        char me = sym(current);
        for (int r = 0; r < 8; r++) {
            sb.append(r + 1).append("  ");
            for (int c = 0; c < 8; c++) {
                char ch = board[r][c];
                if (!finished && ch == '.' && !flips(r, c, me).isEmpty()) ch = '*';
                sb.append(ch).append(' ');
            }
            sb.append('\n');
        }
        if (players.size() == 2)
            sb.append("X (").append(players.get(0)).append(") : ").append(count('X'))
              .append("   O (").append(players.get(1)).append(") : ").append(count('O')).append('\n');
        return sb.toString();
    }
}
