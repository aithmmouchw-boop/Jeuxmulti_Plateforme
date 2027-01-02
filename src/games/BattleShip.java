package games;

import core.*;
import java.util.*;
import java.util.function.Consumer;

public class BattleShip implements MiniGame {

    public sealed interface Event extends GameEvent {
        record Joined(String name) implements Event {}
        record Shot(String name, String cell, boolean hit) implements Event {}
        record Won(String name) implements Event {}
    }

    private static final int N = 6;
    private final boolean[][][] ship = new boolean[2][N][N];
    private final char[][][] shot = new char[2][N][N];   // tirs recus par le plateau i
    private final Random rnd = new Random();
    private final List<String> players = new ArrayList<>();
    private final List<Consumer<GameEvent>> listeners = new ArrayList<>();
    private int current = 0;
    private String winnerName = null;

    public BattleShip() {
        for (int p = 0; p < 2; p++) {
            for (char[] row : shot[p]) Arrays.fill(row, '.');
            for (int size : new int[]{3, 2, 2}) place(p, size);
        }
    }

    private void place(int p, int size) {
        while (true) {
            boolean h = rnd.nextBoolean();
            int r = rnd.nextInt(h ? N : N - size + 1), c = rnd.nextInt(h ? N - size + 1 : N);
            boolean free = true;
            for (int i = 0; i < size; i++) if (ship[p][h ? r : r + i][h ? c + i : c]) free = false;
            if (!free) continue;
            for (int i = 0; i < size; i++) ship[p][h ? r : r + i][h ? c + i : c] = true;
            return;
        }
    }

    @Override public String name() { return "Bataille navale"; }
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
    @Override public String currentPlayer() { return players.get(current); }
    @Override public String moveHelp() { return "case a viser, ex : B3 (lignes A-F, colonnes 1-6)"; }

    private int remaining(int p) {
        int n = 0;
        for (int r = 0; r < N; r++) for (int c = 0; c < N; c++) if (ship[p][r][c] && shot[p][r][c] != 'x') n++;
        return n;
    }

    @Override
    public void play(String player, String move) {
        if (isFinished()) throw new IllegalStateException("Partie terminee");
        if (players.size() < 2) throw new IllegalStateException("En attente d'un adversaire");
        if (!player.equals(currentPlayer())) throw new IllegalStateException("Ce n'est pas ton tour");
        String m = move.trim().toUpperCase();
        if (m.length() != 2) throw new IllegalArgumentException("Tape une case, ex : B3");
        int r = m.charAt(0) - 'A', c = m.charAt(1) - '1';
        if (r < 0 || r >= N || c < 0 || c >= N) throw new IllegalArgumentException("Case entre A1 et F6");
        int opp = 1 - current;
        if (shot[opp][r][c] != '.') throw new IllegalArgumentException("Tu as deja tire ici");
        boolean hit = ship[opp][r][c];
        shot[opp][r][c] = hit ? 'x' : 'o';
        fire(new Event.Shot(player, m, hit));
        if (remaining(opp) == 0) {
            winnerName = player;
            fire(new Event.Won(player));
        } else {
            current = 1 - current;
        }
    }

    @Override
    public String render() {
        return renderFor(players.isEmpty() ? "" : players.get(current));
    }

    @Override
    public String renderFor(String player) {
        int me = Math.max(0, players.indexOf(player)), opp = 1 - me;
        var sb = new StringBuilder("Tes tirs\n   1 2 3 4 5 6\n");
        for (int r = 0; r < N; r++) {
            sb.append((char) ('A' + r)).append("  ");
            for (int c = 0; c < N; c++) sb.append(shot[opp][r][c]).append(' ');
            sb.append('\n');
        }
        sb.append("Ta flotte\n   1 2 3 4 5 6\n");
        for (int r = 0; r < N; r++) {
            sb.append((char) ('A' + r)).append("  ");
            for (int c = 0; c < N; c++) {
                char ch = shot[me][r][c] != '.' ? shot[me][r][c] : (ship[me][r][c] ? '#' : '.');
                sb.append(ch).append(' ');
            }
            sb.append('\n');
        }
        sb.append("Cases ennemies restantes : ").append(remaining(opp)).append('\n');
        return sb.toString();
    }
}
