package net;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.List;
import java.util.regex.Pattern;

// Un client connecte. Protocole : une commande par ligne.
//   HELLO pseudo | CREATE jeu | JOIN code | START | MOVE coup | TOP | PING | QUIT
// Deux transports : TCP brut (cette classe) et WebSocket (WsClient, pour le navigateur).
public class ClientHandler implements Runnable {
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N} _-]{1,20}");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_LINE = 200;

    protected final Socket socket;
    private final PrintWriter out;          // null pour un client WebSocket
    private final Reader in;                // null pour un client WebSocket
    protected volatile String name;
    protected volatile NetRoom room;

    public ClientHandler(Socket socket) throws IOException { this(socket, true); }

    protected ClientHandler(Socket socket, boolean tcp) throws IOException {
        this.socket = socket;
        if (tcp) {
            this.in = new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8);
            this.out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        } else {
            this.in = null;
            this.out = null;
        }
    }

    public String name() { return name; }
    public boolean json() { return false; }                 // true : le client est un navigateur
    public synchronized void send(String line) { out.println(line); }
    public void leftRoom() { room = null; }

    // Lecture d'une ligne avec une taille maximale (protege le serveur)
    private String readLine() throws IOException {
        var sb = new StringBuilder();
        int ch;
        while ((ch = in.read()) != -1) {
            if (ch == '\n') return sb.toString().replace("\r", "");
            if (sb.length() >= MAX_LINE) throw new IOException("Ligne trop longue");
            sb.append((char) ch);
        }
        return null;
    }

    @Override
    public void run() {
        try {
            socket.setSoTimeout(15 * 60 * 1000);               // coupe les clients inactifs
            String line;
            while ((line = readLine()) != null) {
                process(line.trim());
                if (line.trim().equalsIgnoreCase("QUIT")) break;
            }
        } catch (IOException e) {
            // client parti ou inactif
        } finally {
            cleanup();
        }
    }

    protected void process(String line) {
        try {
            handle(line);
        } catch (IllegalArgumentException | IllegalStateException e) {
            send("ERROR " + e.getMessage());
        } catch (SQLException e) {
            e.printStackTrace();
            send("ERROR Erreur de base de donnees");
        }
    }

    protected void cleanup() {
        NetRoom r = room;
        if (r != null) r.leave(this);
        try { socket.close(); } catch (IOException ignored) { }
        System.out.println("Deconnecte : " + (name != null ? name : socket.getInetAddress()));
    }

    private void handle(String line) throws SQLException {
        int sp = line.indexOf(' ');
        String cmd = (sp < 0 ? line : line.substring(0, sp)).toUpperCase();
        String arg = sp < 0 ? "" : line.substring(sp + 1).trim();

        if (cmd.equals("PING")) { send("PONG"); return; }
        if (cmd.equals("TOP")) { sendTop(); return; }           // le classement est public
        if (cmd.equals("HELLO")) {
            if (!NAME.matcher(arg).matches())
                throw new IllegalArgumentException("Pseudo invalide (1 a 20 lettres, chiffres, espace, _ ou -)");
            name = arg;
            send("OK");
            return;
        }
        if (name == null) throw new IllegalStateException("Envoie d'abord HELLO <pseudo>");

        switch (cmd) {
            case "CREATE" -> {
                if (room != null) throw new IllegalStateException("Tu es deja dans une salle");
                var supplier = Catalog.GAMES.get(arg);
                if (supplier == null) throw new IllegalArgumentException("Jeu inconnu");
                if (RoomServer.rooms().size() >= 500) throw new IllegalStateException("Trop de salles");
                String code = newCode();
                RoomServer.db().createRoom(code, arg);
                NetRoom r = new NetRoom(code, arg, supplier.get());
                RoomServer.rooms().put(code, r);
                try {
                    room = r;
                    r.join(this, "ROOM " + code + " " + arg);
                } catch (RuntimeException e) {
                    room = null;
                    RoomServer.rooms().remove(code);
                    throw e;
                }
            }
            case "JOIN" -> {
                if (room != null) throw new IllegalStateException("Tu es deja dans une salle");
                NetRoom r = RoomServer.rooms().get(arg.toUpperCase());
                if (r == null) throw new IllegalArgumentException("Salle introuvable");
                room = r;
                try {
                    r.join(this, "JOINED " + r.code() + " " + r.key());
                } catch (RuntimeException e) {
                    room = null;
                    throw e;
                }
            }
            case "START" -> need().start(this);
            case "MOVE" -> need().move(this, arg);
            case "QUIT" -> send("OK");
            default -> throw new IllegalArgumentException("Commande inconnue");
        }
    }

    private void sendTop() throws SQLException {
        if (json()) {
            var sb = new StringBuilder("[");
            List<String[]> rows = RoomServer.db().top(10);
            for (int i = 0; i < rows.size(); i++)
                sb.append(i > 0 ? "," : "").append("{\"name\":").append(web.Room.q(rows.get(i)[0]))
                  .append(",\"wins\":").append(rows.get(i)[1]).append('}');
            send("TOP " + sb.append(']'));
        } else {
            for (String s : RoomServer.db().topWinners(10)) send("TXT " + s);
            send("TXT (fin du classement)");
        }
    }

    private NetRoom need() {
        NetRoom r = room;
        if (r == null) throw new IllegalStateException("Tu n'es dans aucune salle");
        return r;
    }

    // Le code de salle que le premier joueur donne au deuxieme
    private String newCode() throws SQLException {
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        String code;
        do {
            var sb = new StringBuilder();
            for (int i = 0; i < 4; i++) sb.append(alphabet.charAt(RANDOM.nextInt(alphabet.length())));
            code = sb.toString();
        } while (RoomServer.rooms().containsKey(code) || RoomServer.db().roomExists(code));
        return code;
    }
}
