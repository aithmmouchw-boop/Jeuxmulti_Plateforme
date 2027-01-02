package net;

import core.MiniGame;
import java.sql.SQLException;
import web.Room;
import java.util.*;

// Une salle : un jeu + les joueurs connectes par socket.
// Toutes les methodes sont synchronized : plusieurs threads (un par client) y entrent.
public class NetRoom {
    private final String code, key;
    private final MiniGame game;
    private final List<ClientHandler> players = new ArrayList<>();
    private boolean started = false, closed = false;
    private int seq = 0;
    private final List<String> log = new ArrayList<>();

    public NetRoom(String code, String key, MiniGame game) {
        this.code = code;
        this.key = key;
        this.game = game;
        game.addListener(e -> log.add(e.toString()));
    }

    public String code() { return code; }
    public String key() { return key; }

    private void broadcast(String line) { players.forEach(p -> p.send(line)); }

    public synchronized void join(ClientHandler c, String reply) throws SQLException {
        if (closed) throw new IllegalStateException("Salle fermee");
        if (started) throw new IllegalStateException("La partie a deja commence");
        if (players.size() >= game.maxPlayers()) throw new IllegalStateException("Salle pleine");
        if (players.stream().anyMatch(p -> p.name().equalsIgnoreCase(c.name())))
            throw new IllegalStateException("Ce pseudo est deja pris dans la salle");

        game.join(c.name());
        players.add(c);
        c.send(reply);                                           // ROOM ou JOINED en premier
        RoomServer.db().addPlayer(code, c.name(), players.size());
        broadcast("TXT " + c.name() + " est dans la salle (" + players.size() + "/" + game.maxPlayers() + ")");
        pushWaiting();
        if (players.size() == game.maxPlayers()) begin();
        else if (players.size() >= game.minPlayers() && players.get(0) == c)
            c.send("TXT Tu peux taper /start pour demarrer sans attendre les autres");
        else if (players.size() >= game.minPlayers())
            players.get(0).send("TXT Tape /start pour demarrer la partie");
    }

    public synchronized void start(ClientHandler c) throws SQLException {
        if (started) throw new IllegalStateException("Deja demarree");
        if (players.get(0) != c) throw new IllegalStateException("Seul le createur peut demarrer");
        if (players.size() < game.minPlayers()) throw new IllegalStateException("Pas assez de joueurs");
        begin();
    }

    private void begin() throws SQLException {
        started = true;
        RoomServer.db().setStatus(code, "playing");
        broadcast("TXT === La partie commence ! ===");
        pushState();
    }

    public synchronized void move(ClientHandler c, String text) throws SQLException {
        if (!started) throw new IllegalStateException("La partie n'a pas commence");
        if (game.isFinished()) throw new IllegalStateException("Partie terminee");
        game.play(c.name(), text);                       // peut lancer une exception : renvoyee au joueur
        RoomServer.db().addMove(code, ++seq, c.name(), text);
        if (game.isFinished()) finish(); else pushState();
    }

    // Envoie a chaque joueur SA vue du jeu (UNO : chacun ne voit que sa main)
    // Salle d'attente : seuls les navigateurs ont besoin de l'etat
    private void pushWaiting() {
        for (ClientHandler p : players) if (p.json()) p.send("STATE " + stateJson(p.name()));
    }

    // Meme format que le serveur HTTP : la page web n'a pas besoin de changer pour l'affichage
    private String stateJson(String me) {
        boolean finished = started && game.isFinished();
        String status = finished ? "finished" : started ? "playing" : "waiting";
        var sb = new StringBuilder("{");
        sb.append("\"code\":").append(Room.q(code));
        sb.append(",\"key\":").append(Room.q(key));
        sb.append(",\"game\":").append(Room.q(game.name()));
        sb.append(",\"me\":").append(Room.q(me));
        sb.append(",\"host\":").append(Room.q(players.get(0).name()));
        sb.append(",\"min\":").append(game.minPlayers());
        sb.append(",\"max\":").append(game.maxPlayers());
        sb.append(",\"status\":").append(Room.q(status));
        sb.append(",\"players\":[");
        for (int i = 0; i < players.size(); i++) sb.append(i > 0 ? "," : "").append(Room.q(players.get(i).name()));
        sb.append("],\"current\":").append(Room.q(started && !finished ? game.currentPlayer() : ""));
        sb.append(",\"help\":").append(Room.q(game.moveHelp()));
        sb.append(",\"board\":").append(Room.q(started ? game.renderFor(me) : ""));
        sb.append(",\"winner\":").append(Room.q(finished ? game.winner().orElse("") : ""));
        int from = Math.max(0, log.size() - 15);
        sb.append(",\"log\":[");
        for (int i = from; i < log.size(); i++) sb.append(i > from ? "," : "").append(Room.q(log.get(i)));
        return sb.append("]}").toString();
    }

    private void pushState() {
        for (ClientHandler p : players) {
            if (p.json()) { p.send("STATE " + stateJson(p.name())); continue; }
            for (String line : game.renderFor(p.name()).split("\n")) p.send("TXT " + line);
            p.send(game.currentPlayer().equals(p.name())
                    ? "TXT >>> A toi de jouer (" + game.moveHelp() + ")"
                    : "TXT ... en attente de " + game.currentPlayer());
        }
    }

    private void finish() throws SQLException {
        for (ClientHandler p : players) {
            if (p.json()) { p.send("STATE " + stateJson(p.name())); continue; }
            for (String line : game.renderFor(p.name()).split("\n")) p.send("TXT " + line);
        }
        String winner = game.winner().orElse(null);
        broadcast("TXT " + (winner != null ? "Gagnant : " + winner : "Fin de partie (pas de gagnant)"));
        RoomServer.db().setStatus(code, "finished");
        RoomServer.db().saveResult(code, game.name(), winner);
        close("END");
    }

    // Un joueur part : la partie s'arrete pour tout le monde
    public synchronized void leave(ClientHandler c) {
        if (closed || !players.contains(c)) return;
        broadcastExcept(c, "TXT " + c.name() + " a quitte la salle. Partie arretee.");
        try { RoomServer.db().setStatus(code, started && game.isFinished() ? "finished" : "abandoned"); }
        catch (SQLException e) { System.err.println("BD : " + e.getMessage()); }
        close("END");
    }

    private void broadcastExcept(ClientHandler c, String line) {
        players.stream().filter(p -> p != c).forEach(p -> p.send(line));
    }

    private void close(String lastLine) {
        closed = true;
        broadcast(lastLine);
        players.forEach(ClientHandler::leftRoom);
        RoomServer.rooms().remove(code);
    }
}
