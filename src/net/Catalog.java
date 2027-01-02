package net;

import core.MiniGame;
import games.*;
import java.util.*;
import java.util.function.Supplier;

// La liste des jeux disponibles : cle -> constructeur
public class Catalog {
    public static final Map<String, Supplier<MiniGame>> GAMES = new LinkedHashMap<>();
    static {
        GAMES.put("morpion", TicTacToe::new);
        GAMES.put("puissance4", ConnectFour::new);
        GAMES.put("dice", DiceGame::new);
        GAMES.put("uno", Uno::new);
        GAMES.put("pfc", RockPaperScissors::new);
        GAMES.put("devine", GuessNumber::new);
        GAMES.put("nim", Nim::new);
        GAMES.put("pendu", Hangman::new);
        GAMES.put("memory", Memory::new);
        GAMES.put("cochon", Pig::new);
        GAMES.put("bataille", BattleShip::new);
        GAMES.put("blackjack", Blackjack::new);
        GAMES.put("mastermind", Mastermind::new);
        GAMES.put("gomoku", Gomoku::new);
        GAMES.put("serpents", SnakesLadders::new);
        GAMES.put("othello", Othello::new);
    }
}
