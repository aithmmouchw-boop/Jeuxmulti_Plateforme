import core.*;
import games.*;
import java.util.*;
import java.util.function.Supplier;

public class Main {
    public static void main(String[] args) {
        Map<String, Supplier<MiniGame>> jeux = new LinkedHashMap<>();
        jeux.put("1", TicTacToe::new);
        jeux.put("2", ConnectFour::new);
        jeux.put("3", DiceGame::new);
        jeux.put("4", Uno::new);
        jeux.put("5", RockPaperScissors::new);
        jeux.put("6", GuessNumber::new);
        jeux.put("7", Nim::new);
        jeux.put("8", Hangman::new);
        jeux.put("9", Memory::new);
        jeux.put("10", Pig::new);
        jeux.put("11", BattleShip::new);
        jeux.put("12", Blackjack::new);
        jeux.put("13", Mastermind::new);
        jeux.put("14", Gomoku::new);
        jeux.put("15", SnakesLadders::new);
        jeux.put("16", Othello::new);

        // System.in est partagé avec d'autres composants : ne pas le fermer ici.
        var scanner = new Scanner(System.in);
        System.out.println("=== Choisis un jeu ===");
        jeux.forEach((k, v) -> System.out.println(k + " - " + v.get().name()));

        Supplier<MiniGame> choix = jeux.get(scanner.nextLine().trim());
        if (choix == null) {
            System.out.println("Choix invalide");
            return;
        }
        MiniGame game = choix.get();
        game.addListener(e -> System.out.println("[evenement] " + e));

        int nb = game.minPlayers();
        if (game.maxPlayers() > game.minPlayers()) {
            System.out.print("Nombre de joueurs (" + game.minPlayers() + " a "
                    + game.maxPlayers() + ") : ");
            try {
                nb = Integer.parseInt(scanner.nextLine().trim());
            } catch (NumberFormatException e) {
                nb = game.minPlayers();
            }
            nb = Math.max(game.minPlayers(), Math.min(game.maxPlayers(), nb));
        }

        for (int i = 1; i <= nb; i++) {
            System.out.print("Nom du joueur " + i + " : ");
            game.join(scanner.nextLine().trim());
        }

        while (!game.isFinished()) {
            System.out.println("\n" + game.render());
            System.out.print(game.currentPlayer() + " (" + game.moveHelp()
                    + ", ou 'quit') : ");
            String saisie = scanner.nextLine();
            if (saisie.trim().equalsIgnoreCase("quit")) {
                System.out.println("Partie arretee.");
                return;
            }
            try {
                game.play(game.currentPlayer(), saisie);
            } catch (RuntimeException ex) {
                System.out.println("Erreur : " + ex.getMessage());
            }
        }

        System.out.println("\n" + game.render());
        System.out.println(game.winner().map(w -> "Gagnant : " + w).orElse("Fin de partie (pas de gagnant)"));
    }
}
