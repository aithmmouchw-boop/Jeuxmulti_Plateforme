package net;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

// Un navigateur connecte par WebSocket (RFC 6455), ecrit a la main avec des sockets.
// Les messages sont les memes lignes de texte que le protocole TCP.
public class WsClient extends ClientHandler {
    private static final int MAX_PAYLOAD = 2048;
    private final InputStream wsIn;

    public WsClient(Socket socket, InputStream in) throws IOException {
        super(socket, false);
        this.wsIn = in;
    }

    @Override public boolean json() { return true; }

    @Override
    public void send(String line) {
        try { frame(0x1, line.getBytes(StandardCharsets.UTF_8)); }
        catch (IOException ignored) { }                         // le client est parti
    }

    // Trame serveur -> navigateur : jamais masquee
    private synchronized void frame(int opcode, byte[] p) throws IOException {
        var b = new ByteArrayOutputStream();
        b.write(0x80 | opcode);
        if (p.length < 126) {
            b.write(p.length);
        } else if (p.length < 65536) {
            b.write(126);
            b.write(p.length >> 8);
            b.write(p.length & 255);
        } else {
            b.write(127);
            for (int i = 7; i >= 0; i--) b.write((int) (((long) p.length >>> (8 * i)) & 255));
        }
        b.write(p);
        OutputStream o = socket.getOutputStream();
        o.write(b.toByteArray());
        o.flush();
    }

    @Override
    public void run() {
        try {
            socket.setSoTimeout(5 * 60 * 1000);                 // le navigateur envoie un PING toutes les 25 s
            while (true) {
                int b0 = wsIn.read(), b1 = wsIn.read();
                if (b0 < 0 || b1 < 0) break;
                int op = b0 & 0x0f;
                boolean fin = (b0 & 0x80) != 0, masked = (b1 & 0x80) != 0;
                long len = b1 & 0x7f;
                if (len == 126) len = (wsIn.read() << 8) | wsIn.read();
                else if (len == 127) { len = 0; for (int i = 0; i < 8; i++) len = (len << 8) | wsIn.read(); }
                if (!masked || len < 0 || len > MAX_PAYLOAD) break;   // un navigateur masque toujours ses trames

                byte[] mask = wsIn.readNBytes(4);
                byte[] data = wsIn.readNBytes((int) len);
                if (mask.length < 4 || data.length < len) break;
                for (int i = 0; i < data.length; i++) data[i] ^= mask[i % 4];

                if (op == 0x1 && fin) process(new String(data, StandardCharsets.UTF_8).trim());
                else if (op == 0x8) { frame(0x8, data); break; }   // fermeture
                else if (op == 0x9) frame(0xA, data);              // ping -> pong
                else if (op == 0xA) { /* pong : rien a faire */ }
                else break;                                        // fragments et binaire non geres
            }
        } catch (IOException e) {
            // connexion coupee
        } finally {
            cleanup();
        }
    }
}
