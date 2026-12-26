package com.codingame.game;

import java.util.List;

import com.codingame.gameengine.module.entities.Curve;
import com.codingame.gameengine.module.entities.GraphicEntityModule;
import com.codingame.gameengine.module.entities.Group;
import com.codingame.gameengine.module.entities.RoundedRectangle;
import com.codingame.gameengine.module.entities.Text;
import com.codingame.gameengine.module.toggle.ToggleModule;
import com.codingame.gameengine.module.tooltip.TooltipModule;

final class ViewerController {
    private static final int BG_DARK = 0x0B1220;
    private static final int CARD_BG = 0x111C31;
    private static final int CARD_BORDER = 0x24344D;
    private static final int BLUE = 0x3B82F6;
    private static final int RED = 0xEF4444;
    private static final int GOLD = 0xF59E0B;
    private static final int EMERALD = 0x10B981;
    private static final int WHITE = 0xF8FAFC;
    private static final int MUTED = 0x94A3B8;

    private final GraphicEntityModule gem;
    private final TooltipModule tooltips;
    private final ToggleModule toggles;

    private BoardView boardView;
    private Text statusHeader;
    private Text actionTicker;
    private RoundedRectangle[] hudCards = new RoundedRectangle[2];
    private Text[] turnBadges = new Text[2];
    private Text[] statsTexts = new Text[2];
    private Text[] msgTexts = new Text[2];

    private int prevActiveSeat = -1;
    private String prevStatus = "";
    private String prevTicker = "";
    private final String[] prevStats = { "", "" };
    private final String[] prevMsg = { null, null };

    ViewerController(GraphicEntityModule gem, TooltipModule tooltips, ToggleModule toggles) {
        this.gem = gem;
        this.tooltips = tooltips;
        this.toggles = toggles;
    }

    void init(int boardSize, int leagueLevel, List<Player> players, GameEngine engine) {
        gem.createRectangle()
            .setX(0).setY(0).setWidth(1920).setHeight(1080)
            .setFillColor(BG_DARK).setZIndex(0);

        // Top bar.
        gem.createRectangle()
            .setX(0).setY(0).setWidth(1920).setHeight(102)
            .setFillColor(CARD_BG).setZIndex(1);
        gem.createLine()
            .setX(0).setY(102).setX2(1920).setY2(102)
            .setLineColor(CARD_BORDER).setLineWidth(2).setZIndex(2);

        gem.createText("GUESSLINE")
            .setX(40).setY(51).setAnchorY(0.5)
            .setFontSize(40).setFontWeight(Text.FontWeight.BOLD).setFillColor(WHITE).setZIndex(3);

        String leagueTag = (leagueLevel <= 1) ? "WOOD 2  4x4" : "WOOD 1  6x6";
        gem.createText(leagueTag)
            .setX(300).setY(53).setAnchorY(0.5)
            .setFontSize(22).setFontWeight(Text.FontWeight.BOLD).setFillColor(GOLD).setZIndex(3);

        statusHeader = gem.createText("")
            .setX(960).setY(51).setAnchor(0.5)
            .setFontSize(26).setFontWeight(Text.FontWeight.BOLD).setFillColor(WHITE).setMaxWidth(820).setZIndex(3);

        gem.createText("H/V: Hidden Clue  |  1/3, 2/3: Cracks  |  LOCK: Sealed")
            .setX(1884).setY(53).setAnchorX(1.0).setAnchorY(0.5)
            .setFontSize(19).setFillColor(0xCBD5E1).setZIndex(3);

        // Bottom ticker bar.
        gem.createRoundedRectangle()
            .setX(540).setY(996).setWidth(840).setHeight(56).setRadius(12)
            .setFillColor(CARD_BG).setLineColor(CARD_BORDER).setLineWidth(2).setZIndex(2);
        actionTicker = gem.createText("Game start: Blue opening move")
            .setX(960).setY(1024).setAnchor(0.5)
            .setFontSize(22).setFontWeight(Text.FontWeight.BOLD).setFillColor(WHITE).setMaxWidth(800).setZIndex(3);

        initPlayerCards(players);

        boardView = new BoardView(gem, tooltips, toggles, boardSize);
        boardView.init(engine);
        syncHud(engine, players, "Opening turn: Free Move", false);
    }

    private void initPlayerCards(List<Player> players) {
        int[] cardX = { 36, 1448 };
        int[] accents = { BLUE, RED };
        String[] roleLabels = { "X  |  FIRST PLAYER", "O  |  SECOND PLAYER" };

        Group msgGroup = gem.createGroup().setZIndex(10);
        toggles.displayOnToggleState(msgGroup, "messages", true);

        for (int p = 0; p < 2; p++) {
            Player player = players.get(p);
            int x = cardX[p];
            int y = 172;
            int w = 436;
            int h = 440;

            hudCards[p] = gem.createRoundedRectangle()
                .setX(x).setY(y).setWidth(w).setHeight(h).setRadius(16)
                .setFillColor(CARD_BG).setLineColor(CARD_BORDER).setLineWidth(3).setZIndex(2);

            gem.createRoundedRectangle()
                .setX(x).setY(y).setWidth(w).setHeight(10).setRadius(6)
                .setFillColor(accents[p]).setZIndex(3);

            gem.createSprite()
                .setImage(player.getAvatarToken())
                .setX(x + 24).setY(y + 34)
                .setBaseWidth(72).setBaseHeight(72)
                .setZIndex(4);

            gem.createText(player.getNicknameToken())
                .setX(x + 114).setY(y + 46)
                .setFontSize(26).setFontWeight(Text.FontWeight.BOLD)
                .setFillColor(WHITE).setMaxWidth(295).setZIndex(4);

            gem.createText(roleLabels[p])
                .setX(x + 114).setY(y + 82)
                .setFontSize(17).setFontWeight(Text.FontWeight.BOLD)
                .setFillColor(accents[p]).setZIndex(4);

            turnBadges[p] = gem.createText("")
                .setX(x + 24).setY(y + 132)
                .setFontSize(20).setFontWeight(Text.FontWeight.BOLD)
                .setFillColor(GOLD).setZIndex(4);

            statsTexts[p] = gem.createText("")
                .setX(x + 24).setY(y + 178)
                .setFontSize(21).setFillColor(WHITE).setZIndex(4);

            gem.createRoundedRectangle()
                .setX(x + 20).setY(y + 324).setWidth(w - 40).setHeight(92).setRadius(10)
                .setFillColor(0x0F172A).setLineColor(CARD_BORDER).setLineWidth(1.5).setZIndex(3);

            msgTexts[p] = gem.createText("")
                .setX(x + 36).setY(y + 370).setAnchorY(0.5)
                .setFontSize(20).setFillColor(0xCBD5E1).setMaxWidth(w - 72);
            msgGroup.add(msgTexts[p]);
        }

        // Compact rules legend under left/right cards (static, emitted once at init).
        gem.createRoundedRectangle()
            .setX(36).setY(636).setWidth(436).setHeight(232).setRadius(14)
            .setFillColor(CARD_BG).setLineColor(CARD_BORDER).setLineWidth(2).setZIndex(2);
        gem.createText("LEGEND")
            .setX(58).setY(656).setFontSize(20).setFontWeight(Text.FontWeight.BOLD)
            .setFillColor(GOLD).setZIndex(3);
        gem.createText(
            "Amber: Forced row or col\n"
            + "Sky: Forced + 1-turn Shield\n"
            + "Green: Capture Protected Line\n"
            + "White / Green ring: Target / Heal\n"
            + "H / V badges: Hidden piece clues"
        ).setX(58).setY(690).setFontSize(20).setFillColor(0xCBD5E1).setZIndex(3);

        gem.createRoundedRectangle()
            .setX(1448).setY(636).setWidth(436).setHeight(232).setRadius(14)
            .setFillColor(CARD_BG).setLineColor(CARD_BORDER).setLineWidth(2).setZIndex(2);
        gem.createText("WIN CONDITIONS")
            .setX(1470).setY(656).setFontSize(20).setFontWeight(Text.FontWeight.BOLD)
            .setFillColor(EMERALD).setZIndex(3);
        gem.createText(
            "1. Own a full row or column\n"
            + "2. Leave enemy 0 legal squares\n"
            + "Draw: All lines locked by both\n"
            + "3 unshielded hits -> Lock\n"
            + "+ Cross-Heal + Protected line"
        ).setX(1470).setY(690).setFontSize(20).setFillColor(0xCBD5E1).setZIndex(3);
    }

    void renderTurn(GameEngine engine, List<Player> players, String tickerText) {
        boardView.sync(engine, true, false);
        syncHud(engine, players, tickerText, engine.isFinished());
    }

    void renderDisqualification(GameEngine engine, List<Player> players, int offenderSeat, String reason) {
        boardView.sync(engine, false, true);
        String name = players.get(offenderSeat).getNicknameToken();
        setStatus("After " + formatTurnCount(engine.getPly()) + "  |  " + name + " DQ: " + reason);
        setTicker(name + " forfeited: " + reason);
        syncPlayerStatsAndMessages(engine, players, -1);
    }

    private void syncHud(GameEngine engine, List<Player> players, String tickerText, boolean finished) {
        setStatus(buildStatusHeader(engine, players, finished));
        setTicker(tickerText);
        syncPlayerStatsAndMessages(engine, players, finished ? -1 : engine.getActiveSeat());
    }

    private String buildStatusHeader(GameEngine engine, List<Player> players, boolean finished) {
        if (finished) {
            if (engine.getWinner() == GameEngine.WIN_DRAW) {
                return "After " + formatTurnCount(engine.getPly()) + "  |  DRAW: Dead Board";
            }
            String wName = players.get(engine.getWinner()).getNicknameToken();
            String how = (engine.getTermKind() == GameEngine.TERM_LINE)
                ? ((engine.getWinDir() == GameEngine.DIR_ROW ? "Row " : "Col ") + engine.getWinCoord())
                : "Immobilization";
            return "After " + formatTurnCount(engine.getPly()) + "  |  " + wName + " WINS: " + how;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Turn ").append(engine.getPly()).append("  |  ");
        if (engine.getConstraintDir() == GameEngine.DIR_NONE) {
            sb.append("Free Move");
        } else {
            sb.append(engine.getConstraintDir() == GameEngine.DIR_ROW ? "Row " : "Col ")
              .append(engine.getConstraintCoord());
            if (engine.isBlockActive()) sb.append(" [SHIELD]");
        }
        if (engine.getProtectedDir() != GameEngine.DIR_NONE) {
            sb.append("  |  Prot ")
              .append(engine.getProtectedDir() == GameEngine.DIR_ROW ? "Row " : "Col ")
              .append(engine.getProtectedCoord());
        }
        return sb.toString();
    }

    private void syncPlayerStatsAndMessages(GameEngine engine, List<Player> players, int activeSeat) {
        int n = engine.getSize();
        int[] pieces = new int[2];
        int[] locked = new int[2];
        int[] hidden = new int[2];
        int[] cracks = new int[2];

        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int o = engine.getOwner(x, y);
                if (o == GameEngine.EMPTY) continue;
                pieces[o]++;
                if (engine.isLocked(x, y)) locked[o]++;
                cracks[o] += engine.getCracks(x, y);
                int k = engine.getKnowledge(1 - o, x, y);
                if (k == GameEngine.KNOW_ROW || k == GameEngine.KNOW_COL) hidden[o]++;
            }
        }

        int[] accents = { BLUE, RED };
        if (activeSeat != prevActiveSeat) {
            prevActiveSeat = activeSeat;
            for (int p = 0; p < 2; p++) {
                boolean active = (p == activeSeat);
                hudCards[p].setLineColor(active ? accents[p] : CARD_BORDER, Curve.NONE)
                    .setLineWidth(active ? 4 : 2, Curve.NONE);
                turnBadges[p]
                    .setText(active ? "ACTIVE TURN" : (activeSeat == -1 ? "MATCH ENDED" : "WAITING"))
                    .setFillColor(active ? GOLD : MUTED, Curve.NONE);
            }
        }

        for (int p = 0; p < 2; p++) {
            String st = "Pieces: " + pieces[p] + "   Locked: " + locked[p]
                + "\nHidden: " + hidden[p] + "   Cracks: " + cracks[p];
            if (!st.equals(prevStats[p])) {
                prevStats[p] = st;
                statsTexts[p].setText(st);
            }
            String m = players.get(p).getMessage();
            String disp = m.isEmpty() ? "" : ("\"" + m + "\"");
            if (!disp.equals(prevMsg[p])) {
                prevMsg[p] = disp;
                msgTexts[p].setText(disp);
            }
        }
    }

    private static String formatTurnCount(int n) {
        return n + (n == 1 ? " turn" : " turns");
    }

    private void setStatus(String s) {
        if (!s.equals(prevStatus)) {
            prevStatus = s;
            statusHeader.setText(s);
        }
    }

    private void setTicker(String s) {
        if (!s.equals(prevTicker)) {
            prevTicker = s;
            actionTicker.setText(s);
        }
    }
}
