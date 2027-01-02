package net;

import db.Database;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.SQLException;
import java.util.Map;
import java.util.concurrent.*;

// Serveur de salles par sockets TCP.
//   Variables : SOCKET_PORT (defaut 5000), DB_URL (defaut jdbc:h2:./data/jeux)
public class RoomServer {
    private static final Map<String, NetRoom> ROOMS = new ConcurrentHashMap<>();
    private static Database db;

    public static Map<String, NetRoom> rooms() { return ROOMS; }
    public static Database db() { return db; }

    // Ouvre la base de donnees (utilise aussi par WebSocketServer)
    public static void initDb() throws SQLException {
        String url = System.getenv().getOrDefault("DB_URL", "jdbc:h2:./data/jeux");
        db = new Database(url);
        int n = db.abandonOpenRooms();
        System.out.println("Base de donnees : " + url + " (" + n + " ancienne(s) salle(s) marquee(s) abandonnee(s))");
    }

    public static void main(String[] args) throws IOException, SQLException {
        int port = Integer.parseInt(System.getenv().getOrDefault("SOCKET_PORT", "5000"));
        initDb();

        ExecutorService pool = Executors.newCachedThreadPool();   // un thread par client
        try (ServerSocket server = new ServerSocket(port)) {
            System.out.println("Serveur de salles en ecoute sur le port " + port);
            while (true) {
                Socket s = server.accept();
                System.out.println("Connexion : " + s.getInetAddress());
                pool.execute(new ClientHandler(s));
            }
        }
    }
}
