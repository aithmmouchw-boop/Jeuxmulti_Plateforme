package core;

import java.util.Optional;
import java.util.function.Consumer;

public interface MiniGame {
    String name();
    int minPlayers();
    int maxPlayers();
    void join(String playerName);
    void addListener(Consumer<GameEvent> listener);
    boolean isFinished();
    Optional<String> winner();
    String render();
    String currentPlayer();
    String moveHelp();
    void play(String player, String move);

    // Vue personnalisee pour un joueur (par defaut : la meme pour tous)
    default String renderFor(String player) { return render(); }
}
