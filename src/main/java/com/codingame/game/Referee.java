package com.codingame.game;

import java.util.List;

import com.codingame.game.GameTypes.MoveEvent;
import com.codingame.game.GameTypes.TurnObservation;
import com.codingame.gameengine.core.AbstractPlayer.TimeoutException;
import com.codingame.gameengine.core.AbstractReferee;
import com.codingame.gameengine.core.GameManager;
import com.codingame.gameengine.core.MultiplayerGameManager;
import com.codingame.gameengine.module.endscreen.EndScreenModule;
import com.codingame.gameengine.module.entities.GraphicEntityModule;
import com.codingame.gameengine.module.toggle.ToggleModule;
import com.codingame.gameengine.module.tooltip.TooltipModule;
import com.google.inject.Inject;

public class Referee extends AbstractReferee {
    private static final int FIRST_TURN_MAX_TIME_MS = 1000;
    private static final int TURN_MAX_TIME_MS = 50;
    private static final int FRAME_DURATION_MS = 600;
    private static final int TERMINAL_FRAME_DURATION_MS = 1800;

    @Inject private MultiplayerGameManager<Player> gameManager;
    @Inject private GraphicEntityModule graphicEntityModule;
    @Inject private TooltipModule tooltipModule;
    @Inject private ToggleModule toggleModule;
    @Inject private EndScreenModule endScreenModule;

    private int boardSize;
    private GameEngine engine;
    private ViewerController viewer;
    private final boolean[] initSent = { false, false };
    private Outcome outcome = null;

    private record Outcome(int[] scores, String[] labels) {}

    @Override
    public void init() {
        int league = gameManager.getLeagueLevel();
        boardSize = (league <= 1) ? 4 : 6;

        gameManager.setFirstTurnMaxTime(FIRST_TURN_MAX_TIME_MS);
        gameManager.setTurnMaxTime(TURN_MAX_TIME_MS);
        gameManager.setMaxTurns(GameEngine.maxPlies(boardSize));
        gameManager.setFrameDuration(FRAME_DURATION_MS);

        engine = new GameEngine(boardSize);
        viewer = new ViewerController(graphicEntityModule, tooltipModule, toggleModule);
        viewer.init(boardSize, league, gameManager.getPlayers(), engine);
    }

    @Override
    public void gameTurn(int turn) {
        int ply = turn - 1;
        int seat = ply & 1;
        Player active = gameManager.getPlayer(seat);
        Player opponent = gameManager.getPlayer(1 - seat);

        if (!initSent[seat]) {
            active.sendInputLine(boardSize + " " + seat);
            initSent[seat] = true;
        }

        TurnObservation obs = engine.observe(seat);
        for (String line : obs.toInputLines()) {
            active.sendInputLine(line);
        }
        active.execute();

        List<String> outputs;
        try {
            outputs = active.getOutputs();
        } catch (TimeoutException e) {
            disqualify(active, opponent, "Timed out");
            return;
        }

        if (outputs == null || outputs.isEmpty()) {
            disqualify(active, opponent, "No output");
            return;
        }

        MoveParser.ParsedMove parsed = MoveParser.parse(outputs.get(0), boardSize);
        if (!parsed.valid()) {
            disqualify(active, opponent, parsed.error());
            return;
        }
        if (!engine.isLegalCell(parsed.x(), parsed.y())) {
            disqualify(active, opponent, "Illegal move (" + parsed.x() + ", " + parsed.y() + ")");
            return;
        }

        active.setMessage(parsed.message());
        MoveEvent event = engine.play(parsed.x(), parsed.y(), parsed.dir());
        String summary = formatMoveSummary(active, event);
        gameManager.addToGameSummary(summary);

        if (engine.isFinished()) {
            finalizeNaturalOutcome();
            viewer.renderTurn(engine, gameManager.getPlayers());
            endMatch();
        } else {
            viewer.renderTurn(engine, gameManager.getPlayers());
        }
    }

    @Override
    public void onEnd() {
        if (outcome == null) {
            throw new IllegalStateException("Game ended without terminal outcome or disqualification");
        }
        gameManager.getPlayer(0).setScore(outcome.scores()[0]);
        gameManager.getPlayer(1).setScore(outcome.scores()[1]);
        endScreenModule.setTitleRankingsSprite("logo.png");
        endScreenModule.setScores(outcome.scores(), outcome.labels());
    }

    private void finalizeNaturalOutcome() {
        int w = engine.getWinner();
        if (w == GameEngine.WIN_DRAW) {
            outcome = new Outcome(new int[] { 0, 0 }, new String[] { "DRAW (Dead Board)", "DRAW (Dead Board)" });
            gameManager.getPlayer(0).setScore(0);
            gameManager.getPlayer(1).setScore(0);
            gameManager.addToGameSummary("Draw: dead board (every row and column locked by both players).");
            return;
        }

        int loser = 1 - w;
        int[] scores = new int[2];
        String[] labels = new String[2];
        scores[w] = 1;
        scores[loser] = 0;

        boolean lineWin = engine.getTermKind() == GameEngine.TERM_LINE;
        String winDetail = lineWin
            ? ((engine.getWinDir() == GameEngine.DIR_ROW ? "Row " : "Col ") + engine.getWinCoord())
            : "Immobilization";
        String winSummary = lineWin
            ? ("completing " + winDetail)
            : "Immobilization";
        labels[w] = "WIN (" + winDetail + ")";
        labels[loser] = "LOSS";

        outcome = new Outcome(scores, labels);
        gameManager.getPlayer(w).setScore(1);
        gameManager.getPlayer(loser).setScore(0);

        Player winPlayer = gameManager.getPlayer(w);
        gameManager.addTooltip(winPlayer, winPlayer.getNicknameToken() + " wins by " + winSummary);
        gameManager.addToGameSummary(GameManager.formatSuccessMessage(
            winPlayer.getNicknameToken() + " wins by " + winSummary + "!"
        ));
    }

    private void disqualify(Player offender, Player winner, String reason) {
        offender.deactivate(reason);
        int offIdx = offender.getIndex();
        int winIdx = winner.getIndex();
        int[] scores = new int[2];
        String[] labels = new String[2];
        scores[offIdx] = -1;
        scores[winIdx] = 1;
        labels[offIdx] = "DQ (" + reason + ")";
        labels[winIdx] = "WIN (Opponent DQ)";

        outcome = new Outcome(scores, labels);
        offender.setScore(-1);
        winner.setScore(1);

        engine.revealAllForPresentation();
        viewer.renderDisqualification(engine, gameManager.getPlayers(), offIdx, reason);
        gameManager.addToGameSummary(GameManager.formatErrorMessage(
            offender.getNicknameToken() + " disqualified: " + reason
        ));
        endMatch();
    }

    private void endMatch() {
        gameManager.setFrameDuration(TERMINAL_FRAME_DURATION_MS);
        graphicEntityModule.commitWorldState(0.01);
        gameManager.endGame();
    }

    private static String formatMoveSummary(Player active, MoveEvent e) {
        String who = active.getNicknameToken();
        String coord = "(" + e.x() + ", " + e.y() + ")";
        String dStr = (e.chosenDir() == GameEngine.DIR_ROW) ? "H" : "V";
        return switch (e.result()) {
            case GameEngine.RES_PLACED -> {
                if (e.ply() == 0) {
                    yield who + " opened at " + coord + " [Revealed]";
                }
                if (e.changedDir()) {
                    yield who + " placed " + coord + " " + dStr + " [Revealed + Shield]";
                }
                yield who + " placed " + coord + " " + dStr;
            }
            case GameEngine.RES_CAPTURED -> {
                int h = e.healedCells().length;
                yield who + " captured " + coord + " " + dStr + (h > 0 ? " [Cross-Heal +" + h + "]" : "");
            }
            case GameEngine.RES_REVEALED -> who + " revealed " + coord + " [Shielded]";
            default -> who + (e.hitShielded() ? " hit " + coord + " [Shielded]" : " cracked " + coord);
        };
    }
}
