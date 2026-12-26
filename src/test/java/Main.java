import java.nio.file.Files;
import java.nio.file.Path;

import com.codingame.game.FirstLegalBot;
import com.codingame.gameengine.runner.MultiplayerGameRunner;

public class Main {
    public static void main(String[] args) {
        int league = Integer.parseInt(System.getProperty("guessline.league", "2"));
        int port = Integer.parseInt(System.getProperty("guessline.port", "8888"));
        String bossPath = (league <= 1) ? "config/level1/Boss.py" : "config/level2/Boss.py";

        MultiplayerGameRunner gameRunner = new MultiplayerGameRunner();
        gameRunner.setLeagueLevel(league);
        if (Files.exists(Path.of(bossPath))) {
            gameRunner.addAgent("python3 " + bossPath, "Blue Boss");
            gameRunner.addAgent("python3 " + bossPath, "Red Boss");
        } else {
            gameRunner.addAgent(FirstLegalBot.class, "Blue Sample");
            gameRunner.addAgent(FirstLegalBot.class, "Red Sample");
        }
        gameRunner.start(port);
    }
}
