package net;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

// Un seul port pour tout : la page du site (HTTP) et les parties (WebSocket sur /ws).
// Tout est fait avec des ServerSocket / Socket : pas de bibliotheque.
//   Variable : PORT (defaut 8080)
public class WebSocketServer {
    private static final Path ROOT = Path.of("public").toAbsolutePath().normalize();
    private static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
    private static final Semaphore SLOTS = new Semaphore(400);   // connexions simultanees maximum

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        RoomServer.initDb();
        ExecutorService pool = Executors.newCachedThreadPool();   // un thread par connexion
        try (ServerSocket server = new ServerSocket(port)) {
            System.out.println("Site + WebSocket : http://localhost:" + port);
            while (true) {
                Socket s = server.accept();
                if (!SLOTS.tryAcquire()) { s.close(); continue; }
                pool.execute(() -> {
                    try { serve(s); } finally { SLOTS.release(); }
                });
            }
        }
    }

    private static String readHttpLine(InputStream in) throws IOException {
        var sb = new StringBuilder();
        int ch;
        while ((ch = in.read()) != -1) {
            if (ch == '\n') return sb.toString().replace("\r", "");
            if (sb.length() > 4096) throw new IOException("Ligne trop longue");
            sb.append((char) ch);
        }
        return null;
    }

    private static void serve(Socket s) {
        boolean keepOpen = false;
        try {
            s.setSoTimeout(10_000);                               // delai pour envoyer la requete
            InputStream in = new BufferedInputStream(s.getInputStream());
            String request = readHttpLine(in);
            if (request == null || request.isEmpty()) return;

            Map<String, String> h = new HashMap<>();
            String l;
            int count = 0;
            while ((l = readHttpLine(in)) != null && !l.isEmpty()) {
                if (++count > 60) throw new IOException("Trop d'en-tetes");
                int i = l.indexOf(':');
                if (i > 0) h.put(l.substring(0, i).trim().toLowerCase(), l.substring(i + 1).trim());
            }

            String[] parts = request.split(" ");
            if (parts.length < 2 || !parts[0].equals("GET")) {
                respond(s, 405, "text/plain; charset=utf-8", "Methode non permise".getBytes(StandardCharsets.UTF_8));
                return;
            }
            String path = parts[1];
            int q = path.indexOf('?');
            if (q >= 0) path = path.substring(0, q);

            if (path.equals("/ws") && "websocket".equalsIgnoreCase(h.getOrDefault("upgrade", ""))) {
                keepOpen = websocket(s, in, h);
            } else {
                staticFile(s, path);
            }
        } catch (IOException e) {
            // connexion coupee ou requete invalide
        } finally {
            if (!keepOpen) try { s.close(); } catch (IOException ignored) { }
        }
    }

    // Poignee de main WebSocket : reponse = base64(sha1(cle + GUID))
    private static boolean websocket(Socket s, InputStream in, Map<String, String> h) throws IOException {
        String key = h.get("sec-websocket-key");
        if (key == null) { respond(s, 400, "text/plain; charset=utf-8", "Cle manquante".getBytes()); return false; }

        String accept;
        try {
            byte[] sha = MessageDigest.getInstance("SHA-1").digest((key + GUID).getBytes(StandardCharsets.UTF_8));
            accept = Base64.getEncoder().encodeToString(sha);
        } catch (Exception e) { throw new IOException(e); }

        OutputStream out = s.getOutputStream();
        out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                + "Sec-WebSocket-Accept: " + accept + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.flush();
        System.out.println("WebSocket : " + s.getInetAddress());
        new WsClient(s, in).run();                                  // ce thread sert ce navigateur
        return true;
    }

    private static void staticFile(Socket s, String rawPath) throws IOException {
        String path = URLDecoder.decode(rawPath, StandardCharsets.UTF_8);
        if (path.equals("/")) path = "/index.html";
        Path file;
        try {
            file = ROOT.resolve(path.substring(1)).normalize();
        } catch (InvalidPathException e) {
            respond(s, 404, "text/plain; charset=utf-8", "Introuvable".getBytes(StandardCharsets.UTF_8));
            return;
        }
        if (!file.startsWith(ROOT)) {                               // empeche ../../
            respond(s, 403, "text/plain; charset=utf-8", "Interdit".getBytes(StandardCharsets.UTF_8));
            return;
        }
        if (!Files.isRegularFile(file) || Files.size(file) > 5_000_000) {
            respond(s, 404, "text/plain; charset=utf-8", "Introuvable".getBytes(StandardCharsets.UTF_8));
            return;
        }
        respond(s, 200, type(file.toString()), Files.readAllBytes(file));
    }

    private static String type(String n) {
        if (n.endsWith(".html")) return "text/html; charset=utf-8";
        if (n.endsWith(".css")) return "text/css; charset=utf-8";
        if (n.endsWith(".js")) return "text/javascript; charset=utf-8";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".webp")) return "image/webp";
        if (n.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }

    private static void respond(Socket s, int status, String type, byte[] body) throws IOException {
        String reason = switch (status) {
            case 200 -> "OK"; case 400 -> "Bad Request"; case 403 -> "Forbidden";
            case 404 -> "Not Found"; default -> "Method Not Allowed";
        };
        OutputStream out = s.getOutputStream();
        out.write(("HTTP/1.1 " + status + " " + reason + "\r\nContent-Type: " + type
                + "\r\nContent-Length: " + body.length
                + "\r\nX-Content-Type-Options: nosniff\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(body);
        out.flush();
    }
}
