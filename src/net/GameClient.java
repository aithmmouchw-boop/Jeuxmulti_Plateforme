package net;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.*;

// Client console : java -cp ... net.GameClient [adresse] [port]
public class GameClient {
    public static void main(String[] args) throws IOException {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 5000;
        // System.in est partagé avec d'autres composants : ne pas le fermer ici.
        var kb = new Scanner(System.in, StandardCharsets.UTF_8);

        try (Socket socket = new Socket(host, port)) {
            var in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            var out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            // 1. pseudo
            while (true) {
                System.out.print("Ton pseudo : ");
                out.println("HELLO " + kb.nextLine());
                String r = in.readLine();
                if (r == null) return;
                if (r.equals("OK")) break;
                System.out.println("! " + r.replaceFirst("^ERROR ", ""));
            }

            // 2. creer ou rejoindre
            while (true) {
                System.out.print("1 = creer une salle, 2 = rejoindre avec un code : ");
                String choix = kb.nextLine().trim();
                if (choix.equals("1")) {
                    var keys = new ArrayList<>(Catalog.GAMES.keySet());
                    for (int i = 0; i < keys.size(); i++) System.out.println((i + 1) + " - " + keys.get(i));
                    System.out.print("Numero du jeu : ");
                    try { out.println("CREATE " + keys.get(Integer.parseInt(kb.nextLine().trim()) - 1)); }
                    catch (RuntimeException e) { System.out.println("! Choix invalide"); continue; }
                } else if (choix.equals("2")) {
                    System.out.print("Code de la salle : ");
                    out.println("JOIN " + kb.nextLine().trim());
                } else continue;

                String r = in.readLine();
                if (r == null) return;
                if (r.startsWith("ROOM ")) {
                    System.out.println("Salle creee. DONNE CE CODE A TON AMI : " + r.split(" ")[1]);
                    break;
                }
                if (r.startsWith("JOINED ")) { System.out.println("Tu as rejoint la salle " + r.split(" ")[1]); break; }
                System.out.println("! " + r.replaceFirst("^ERROR ", ""));
            }

            // 3. un thread affiche ce que le serveur envoie, le principal envoie le clavier
            Thread reader = new Thread(() -> {
                try {
                    String l;
                    while ((l = in.readLine()) != null) {
                        if (l.startsWith("TXT ")) System.out.println(l.substring(4));
                        else if (l.startsWith("ERROR ")) System.out.println("! " + l.substring(6));
                        else if (l.equals("END")) { System.out.println("Partie terminee. Appuie sur Entree."); break; }
                    }
                } catch (IOException ignored) { }
                System.out.println("(connexion fermee)");
                System.exit(0);
            }, "reader");
            reader.setDaemon(true);
            reader.start();

            System.out.println("Commandes : /start (demarrer), /top (classement), /quit. Sinon tape ton coup.");
            while (kb.hasNextLine()) {
                String l = kb.nextLine();
                if (l.equalsIgnoreCase("/quit")) { out.println("QUIT"); break; }
                else if (l.equalsIgnoreCase("/start")) out.println("START");
                else if (l.equalsIgnoreCase("/top")) out.println("TOP");
                else out.println("MOVE " + l);
            }
        }
    }
}
