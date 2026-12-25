package core;

public record Player(String name, int score) {
    public Player withScore(int newScore) {
        return new Player(name, newScore);
    }
}
