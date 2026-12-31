package com.codingame.game;

import java.util.List;

import com.codingame.game.GameTypes.MoveEvent;
import com.codingame.gameengine.module.entities.Curve;
import com.codingame.gameengine.module.entities.GraphicEntityModule;
import com.codingame.gameengine.module.entities.Group;
import com.codingame.gameengine.module.entities.RoundedRectangle;
import com.codingame.gameengine.module.entities.Sprite;
import com.codingame.gameengine.module.entities.Text;
import com.codingame.gameengine.module.toggle.ToggleModule;
import com.codingame.gameengine.module.tooltip.TooltipModule;

final class ViewerController {
    private static final int BG_DARK = 0x0B1220;
    private static final int CARD_BG = 0x111C31;
    private static final int CARD_BORDER = 0x24344D;
    private static final int INSET_BG = 0x0C1526;
    private static final int BLUE = 0x3B82F6;
    private static final int BLUE_LIGHT = 0x60A5FA;
    private static final int RED = 0xEF4444;
    private static final int RED_LIGHT = 0xF87171;
    private static final int GOLD = 0xF59E0B;
    private static final int AMBER = 0xFBBF24;
    private static final int EMERALD = 0x10B981;
    private static final int EMERALD_LIGHT = 0x34D399;
    private static final int EMERALD_BG = 0x0A2922;
    private static final int SKY = 0x38BDF8;
    private static final int SKY_BG = 0x0C2340;
    private static final int WHITE = 0xF8FAFC;
    private static final int SLATE = 0xCBD5E1;
    private static final int MUTED = 0x94A3B8;
    private static final int DIM = 0x64748B;

    private static final int FX_NONE = 0;
    private static final int FX_SHIELD_GRANTED = 1;
    private static final int FX_SHIELD_BLOCKED = 2;
    private static final int FX_SHIELD_REVEAL = 3;
    private static final int FX_HEAL = 4;
    private static final int FX_PROTECTED = 5;

    private static final double MSG_WRAP_UNITS = 17.5;

    private final GraphicEntityModule gem;
    private final TooltipModule tooltips;
    private final ToggleModule toggles;

    private BoardView boardView;
    private Text turnHeader;
    private RoundedRectangle subHeaderBg;
    private Sprite subHeaderIcon;
    private Text subHeaderText;

    private final RoundedRectangle[] hudCards = new RoundedRectangle[2];
    private final Text[] turnBadges = new Text[2];
    private final Text[] statsLine1 = new Text[2];
    private final Text[] statsLine2 = new Text[2];
    private final Text[] lastActionTexts = new Text[2];
    private final RoundedRectangle[][] lastFxBg = new RoundedRectangle[2][2];
    private final Sprite[][] lastFxIcon = new Sprite[2][2];
    private final Text[][] lastFxText = new Text[2][2];
    private final Text[] msgTexts = new Text[2];

    private int prevActiveSeat = -9;
    private int prevTerminalWinner = -9;
    private int prevDqSeat = -9;
    private String prevTurnHeader = "";
    private String prevSubKey = "";
    private final String[] prevStats1 = { "", "" };
    private final String[] prevStats2 = { "", "" };
    private final String[] prevLastAction = { "", "" };
    private final String[][] prevLastFxKey = { { "", "" }, { "", "" } };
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

        // Top bar: GUESSLINE (left) | Turn N (centered) | WOOD 2 • 4×4 (right)
        gem.createRectangle()
            .setX(0).setY(0).setWidth(1920).setHeight(84)
            .setFillColor(CARD_BG).setZIndex(1);
        gem.createLine()
            .setX(0).setY(84).setX2(1920).setY2(84)
            .setLineColor(CARD_BORDER).setLineWidth(2).setZIndex(2);

        gem.createText("GUESSLINE")
            .setX(40).setY(42).setAnchorY(0.5)
            .setFontSize(42).setFontWeight(Text.FontWeight.BOLD).setFillColor(WHITE).setZIndex(3);

        turnHeader = gem.createText("")
            .setX(960).setY(42).setAnchor(0.5)
            .setFontSize(40).setFontWeight(Text.FontWeight.BOLD).setFillColor(WHITE).setZIndex(3);

        String leagueTag = (leagueLevel <= 1) ? "WOOD 2  •  4×4" : "WOOD 1  •  6×6";
        gem.createText(leagueTag)
            .setX(1880).setY(42).setAnchorX(1.0).setAnchorY(0.5)
            .setFontSize(28).setFontWeight(Text.FontWeight.BOLD).setFillColor(GOLD).setZIndex(3);

        // Centered sub-header pill: Free Move / Forced line (+ active Shield / Protected Line icon)
        subHeaderBg = gem.createRoundedRectangle()
            .setX(BoardView.BOARD_X).setY(98).setWidth(BoardView.BOARD_PX).setHeight(56).setRadius(14)
            .setFillColor(CARD_BG).setLineColor(CARD_BORDER).setLineWidth(2.5).setZIndex(2);
        subHeaderIcon = gem.createSprite()
            .setImage("icon_shield.png")
            .setX(BoardView.BOARD_X + 34).setY(126).setAnchor(0.5)
            .setBaseWidth(36).setBaseHeight(36)
            .setVisible(false).setZIndex(4);
        subHeaderText = gem.createText("")
            .setX(960).setY(126).setAnchor(0.5)
            .setFontSize(30).setFontWeight(Text.FontWeight.BOLD).setFillColor(WHITE)
            .setMaxWidth(BoardView.BOARD_PX - 40).setZIndex(4);

        initPlayerCards(players);

        boardView = new BoardView(gem, tooltips, toggles, boardSize);
        boardView.init(engine);
        syncHud(engine, players, false, -1, null);
    }

    private void initPlayerCards(List<Player> players) {
        int[] cardX = { 36, 1468 };
        int[] accents = { BLUE, RED };
        int[] symColors = { BLUE_LIGHT, RED_LIGHT };
        String[] symbols = { "• X", "• O" };
        int y = BoardView.BOARD_Y;
        int w = 416;
        int h = BoardView.BOARD_PX;

        Group msgGroup = gem.createGroup().setZIndex(10);
        toggles.displayOnToggleState(msgGroup, "messages", true);

        for (int p = 0; p < 2; p++) {
            Player player = players.get(p);
            int x = cardX[p];

            hudCards[p] = gem.createRoundedRectangle()
                .setX(x).setY(y).setWidth(w).setHeight(h).setRadius(16)
                .setFillColor(CARD_BG).setLineColor(CARD_BORDER).setLineWidth(2).setZIndex(2);

            gem.createRoundedRectangle()
                .setX(x).setY(y).setWidth(w).setHeight(10).setRadius(6)
                .setFillColor(accents[p]).setZIndex(3);

            gem.createSprite()
                .setImage(player.getAvatarToken())
                .setX(x + 22).setY(y + 32)
                .setBaseWidth(80).setBaseHeight(80)
                .setZIndex(4);

            // Keep nickname and X/O symbol separate so long nicknames never truncate the player's symbol.
            gem.createText(player.getNicknameToken())
                .setX(x + 116).setY(y + 52).setAnchorY(0.5)
                .setFontSize(28).setFontWeight(Text.FontWeight.BOLD)
                .setFillColor(WHITE).setMaxWidth(216).setZIndex(4);

            gem.createText(symbols[p])
                .setX(x + w - 22).setY(y + 52).setAnchorX(1.0).setAnchorY(0.5)
                .setFontSize(28).setFontWeight(Text.FontWeight.BOLD)
                .setFillColor(symColors[p]).setZIndex(4);

            turnBadges[p] = gem.createText("")
                .setX(x + 116).setY(y + 92).setAnchorY(0.5)
                .setFontSize(24).setFontWeight(Text.FontWeight.BOLD)
                .setFillColor(GOLD).setZIndex(4);

            gem.createLine()
                .setX(x + 22).setY(y + 136).setX2(x + w - 22).setY2(y + 136)
                .setLineColor(CARD_BORDER).setLineWidth(1.5).setZIndex(3);

            statsLine1[p] = gem.createText("")
                .setX(x + 22).setY(y + 184).setAnchorY(0.5)
                .setFontSize(28).setFontWeight(Text.FontWeight.BOLD)
                .setFillColor(WHITE).setMaxWidth(w - 44).setZIndex(4);

            statsLine2[p] = gem.createText("")
                .setX(x + 22).setY(y + 234).setAnchorY(0.5)
                .setFontSize(28).setFontWeight(Text.FontWeight.BOLD)
                .setFillColor(SLATE).setMaxWidth(w - 44).setZIndex(4);

            gem.createLine()
                .setX(x + 22).setY(y + 278).setX2(x + w - 22).setY2(y + 278)
                .setLineColor(CARD_BORDER).setLineWidth(1.5).setZIndex(3);

            gem.createText("LAST ACTION")
                .setX(x + 22).setY(y + 314).setAnchorY(0.5)
                .setFontSize(20).setFontWeight(Text.FontWeight.BOLD)
                .setFillColor(MUTED).setZIndex(4);

            lastActionTexts[p] = gem.createText("—")
                .setX(x + 22).setY(y + 362).setAnchorY(0.5)
                .setFontSize(30).setFontWeight(Text.FontWeight.BOLD)
                .setFillColor(DIM).setMaxWidth(w - 44).setZIndex(4);
            prevLastAction[p] = "—";

            // Up to 2 crisp icon+label badges for the player's last action (Shield, Cross-Heal, Protected Line)
            int[] fxX = { x + 22, x + 214 };
            int[] fxW = { 180, 180 };
            for (int k = 0; k < 2; k++) {
                lastFxBg[p][k] = gem.createRoundedRectangle()
                    .setX(fxX[k]).setY(y + 404).setWidth(fxW[k]).setHeight(48).setRadius(11)
                    .setFillColor(SKY_BG).setLineColor(SKY).setLineWidth(2)
                    .setVisible(false).setZIndex(3);
                lastFxIcon[p][k] = gem.createSprite()
                    .setImage("icon_shield.png")
                    .setX(fxX[k] + 25).setY(y + 428).setAnchor(0.5)
                    .setBaseWidth(30).setBaseHeight(30)
                    .setVisible(false).setZIndex(4);
                lastFxText[p][k] = gem.createText("")
                    .setX(fxX[k] + 48).setY(y + 428).setAnchorY(0.5)
                    .setFontSize(23).setFontWeight(Text.FontWeight.BOLD)
                    .setFillColor(WHITE).setMaxWidth(fxW[k] - 58)
                    .setVisible(false).setZIndex(4);
            }

            // Message area (inside messages toggle group, multi-line wrapped, no quotation marks)
            RoundedRectangle msgBox = gem.createRoundedRectangle()
                .setX(x + 22).setY(y + 492).setWidth(w - 44).setHeight(200).setRadius(12)
                .setFillColor(INSET_BG).setLineColor(CARD_BORDER).setLineWidth(1.5);
            Text msgCaption = gem.createText("MESSAGE")
                .setX(x + 40).setY(y + 518).setAnchorY(0.5)
                .setFontSize(19).setFontWeight(Text.FontWeight.BOLD)
                .setFillColor(MUTED);
            msgTexts[p] = gem.createText("")
                .setX(x + 40).setY(y + 548).setAnchorY(0.0)
                .setFontSize(23).setFillColor(WHITE).setMaxWidth(w - 80);
            msgGroup.add(msgBox, msgCaption, msgTexts[p]);
        }
    }

    void renderTurn(GameEngine engine, List<Player> players) {
        boardView.sync(engine, true, false);
        syncHud(engine, players, engine.isFinished(), -1, null);
    }

    void renderDisqualification(GameEngine engine, List<Player> players, int offenderSeat, String reason) {
        boardView.sync(engine, false, true);
        syncHud(engine, players, true, offenderSeat, reason);
    }

    private void syncHud(GameEngine engine, List<Player> players, boolean finished, int dqSeat, String dqReason) {
        String turnText = finished
            ? ("After " + formatTurnCount(engine.getPly()))
            : ("Turn " + engine.getPly());
        if (!turnText.equals(prevTurnHeader)) {
            prevTurnHeader = turnText;
            turnHeader.setText(turnText);
        }

        syncSubHeader(engine, players, finished, dqSeat, dqReason);
        syncPlayerPanels(engine, players, finished, dqSeat);
    }

    private void syncSubHeader(GameEngine engine, List<Player> players, boolean finished, int dqSeat, String dqReason) {
        String text;
        int borderColor;
        int textColor;
        int fontSize = 30;
        String iconImage = null;
        String tip;

        String activeName = seatName(engine.getActiveSeat());
        String defenderName = seatName(1 - engine.getActiveSeat());

        if (dqSeat >= 0) {
            String name = players.get(dqSeat).getNicknameToken();
            text = name + " disqualified";
            borderColor = RED;
            textColor = WHITE;
            fontSize = 27;
            tip = seatName(dqSeat) + " disqualified:\n" + wrapText(dqReason == null ? "" : dqReason, 32.0);
        } else if (finished) {
            if (engine.getWinner() == GameEngine.WIN_DRAW) {
                text = "Draw  •  Dead Board";
                borderColor = MUTED;
                textColor = WHITE;
                tip = "Every row & column locked\nby both players";
            } else {
                String wName = players.get(engine.getWinner()).getNicknameToken();
                fontSize = 25;
                if (engine.getTermKind() == GameEngine.TERM_LINE) {
                    String line = (engine.getWinDir() == GameEngine.DIR_ROW ? "Row " : "Col ") + engine.getWinCoord();
                    text = wName + " wins by completing " + line + "!";
                    tip = seatName(engine.getWinner()) + " completed " + line;
                } else {
                    text = wName + " wins by Immobilization!";
                    tip = seatName(1 - engine.getWinner()) + " has 0 legal squares left";
                }
                borderColor = GOLD;
                textColor = AMBER;
            }
        } else if (engine.getConstraintDir() != GameEngine.DIR_NONE) {
            String line = (engine.getConstraintDir() == GameEngine.DIR_ROW ? "Row " : "Col ") + engine.getConstraintCoord();
            if (engine.isBlockActive()) {
                text = "Forced: " + line + "  •  1-Turn Shield";
                borderColor = SKY;
                textColor = SKY;
                iconImage = "icon_shield.png";
                tip = activeName + " must play on " + line + "\n1-Turn Shield: all " + defenderName
                    + "\npieces take no damage this turn";
            } else {
                text = "Forced: " + line;
                borderColor = GOLD;
                textColor = AMBER;
                tip = activeName + " must play on " + line;
            }
        } else if (engine.getProtectedDir() != GameEngine.DIR_NONE) {
            String line = (engine.getProtectedDir() == GameEngine.DIR_ROW ? "Row " : "Col ") + engine.getProtectedCoord();
            text = "Free Move  •  Protected " + line;
            borderColor = EMERALD;
            textColor = EMERALD_LIGHT;
            iconImage = "icon_protected.png";
            tip = activeName + " has a Free Move\n" + defenderName + " pieces on " + line
                + "\ntake no damage this turn";
        } else {
            text = "Free Move";
            borderColor = CARD_BORDER;
            textColor = WHITE;
            tip = activeName + " may play on any legal square";
        }

        String key = text + "|" + borderColor + "|" + fontSize + "|" + (iconImage == null ? "" : iconImage) + "|" + tip;
        if (!key.equals(prevSubKey)) {
            prevSubKey = key;
            subHeaderBg.setLineColor(borderColor, Curve.NONE);
            subHeaderText.setText(text).setFillColor(textColor, Curve.NONE).setFontSize(fontSize);
            if (iconImage != null) {
                subHeaderIcon.setImage(iconImage).setVisible(true);
                subHeaderText.setX(976, Curve.NONE).setMaxWidth(BoardView.BOARD_PX - 104);
            } else {
                subHeaderIcon.setVisible(false);
                subHeaderText.setX(960, Curve.NONE).setMaxWidth(BoardView.BOARD_PX - 36);
            }
            tooltips.setTooltipText(subHeaderBg, tip);
        }
    }

    private void syncPlayerPanels(GameEngine engine, List<Player> players, boolean finished, int dqSeat) {
        int n = engine.getSize();
        int[] pieces = new int[2];
        int[] locked = new int[2];
        int[] hidden = new int[2];
        int[] cracked = new int[2];

        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int o = engine.getOwner(x, y);
                if (o == GameEngine.EMPTY) continue;
                pieces[o]++;
                if (engine.isLocked(x, y)) locked[o]++;
                if (engine.getCracks(x, y) > 0) cracked[o]++;
                int k = engine.getKnowledge(1 - o, x, y);
                if (k == GameEngine.KNOW_ROW || k == GameEngine.KNOW_COL) hidden[o]++;
            }
        }

        int activeSeat = finished ? -1 : engine.getActiveSeat();
        int winner = (dqSeat >= 0) ? (1 - dqSeat) : (finished ? engine.getWinner() : -2);
        int[] accents = { BLUE, RED };

        if (activeSeat != prevActiveSeat || winner != prevTerminalWinner || dqSeat != prevDqSeat) {
            prevActiveSeat = activeSeat;
            prevTerminalWinner = winner;
            prevDqSeat = dqSeat;
            for (int p = 0; p < 2; p++) {
                boolean active = (p == activeSeat);
                boolean isWinner = finished && winner == p;
                hudCards[p]
                    .setLineColor((active || isWinner) ? accents[p] : CARD_BORDER, Curve.NONE)
                    .setLineWidth((active || isWinner) ? 4 : 2, Curve.NONE);

                String badge;
                int badgeColor;
                if (!finished) {
                    badge = active ? "Active" : "Waiting";
                    badgeColor = active ? GOLD : DIM;
                } else if (dqSeat == p) {
                    badge = "Disqualified";
                    badgeColor = RED;
                } else if (winner == GameEngine.WIN_DRAW) {
                    badge = "Draw";
                    badgeColor = MUTED;
                } else if (winner == p) {
                    badge = "Winner";
                    badgeColor = EMERALD_LIGHT;
                } else {
                    badge = "Match Ended";
                    badgeColor = MUTED;
                }
                turnBadges[p].setText(badge).setFillColor(badgeColor, Curve.NONE);
            }
        }

        for (int p = 0; p < 2; p++) {
            String s1 = pieces[p] + (pieces[p] == 1 ? " piece" : " pieces") + "  •  " + locked[p] + " locked";
            String s2 = hidden[p] + " hidden  •  " + cracked[p] + " cracked";
            if (!s1.equals(prevStats1[p])) {
                prevStats1[p] = s1;
                statsLine1[p].setText(s1);
            }
            if (!s2.equals(prevStats2[p])) {
                prevStats2[p] = s2;
                statsLine2[p].setText(s2);
            }

            String wrapped = wrapMessage(players.get(p).getMessage());
            if (!wrapped.equals(prevMsg[p])) {
                prevMsg[p] = wrapped;
                msgTexts[p].setText(wrapped);
            }
        }

        MoveEvent lm = engine.getLastMove();
        if (lm != null && dqSeat < 0) {
            syncLastAction(lm, finished);
        }
    }

    private void syncLastAction(MoveEvent e, boolean finished) {
        int p = e.by();
        String coord = "(" + e.x() + ", " + e.y() + ")";
        String dStr = (e.chosenDir() == GameEngine.DIR_ROW) ? "H" : "V";
        String line = (e.chosenDir() == GameEngine.DIR_ROW ? "Row " + e.y() : "Col " + e.x());

        String action;
        int fx0 = FX_NONE, fx1 = FX_NONE;
        String arg0 = "", arg1 = "";

        switch (e.result()) {
            case GameEngine.RES_PLACED -> {
                if (e.ply() == 0) {
                    action = "Opened " + coord;
                } else {
                    action = "Placed " + coord + " " + dStr;
                    if (e.changedDir() && !finished) {
                        fx0 = FX_SHIELD_GRANTED;
                    }
                }
            }
            case GameEngine.RES_CAPTURED -> {
                action = "Captured " + coord + " " + dStr;
                int h = e.healedCells().length;
                if (h > 0) {
                    fx0 = FX_HEAL;
                    arg0 = Integer.toString(h);
                    if (!finished) {
                        fx1 = FX_PROTECTED;
                        arg1 = line;
                    }
                } else if (!finished) {
                    fx0 = FX_PROTECTED;
                    arg0 = line;
                }
            }
            case GameEngine.RES_REVEALED -> {
                action = "Revealed " + coord;
                fx0 = FX_SHIELD_REVEAL;
            }
            default -> {
                if (e.hitShielded()) {
                    action = "Hit " + coord;
                    fx0 = FX_SHIELD_BLOCKED;
                } else {
                    action = "Cracked " + coord;
                }
            }
        }

        if (!action.equals(prevLastAction[p])) {
            prevLastAction[p] = action;
            lastActionTexts[p].setText(action).setFillColor(WHITE, Curve.NONE);
        }

        applyLastFxBadge(p, 0, fx0, arg0);
        applyLastFxBadge(p, 1, fx1, arg1);
    }

    private void applyLastFxBadge(int p, int slot, int kind, String arg) {
        String key = kind + ":" + arg;
        if (key.equals(prevLastFxKey[p][slot])) {
            return;
        }
        prevLastFxKey[p][slot] = key;

        if (kind == FX_NONE) {
            lastFxBg[p][slot].setVisible(false);
            lastFxIcon[p][slot].setVisible(false);
            lastFxText[p][slot].setVisible(false);
            tooltips.setTooltipText(lastFxBg[p][slot], "");
            return;
        }

        String owner = seatName(p);
        String icon;
        String label;
        String tip;
        int bg;
        int border;
        int txtCol;

        switch (kind) {
            case FX_SHIELD_GRANTED -> {
                icon = "icon_shield.png";
                label = "Shield";
                tip = "Direction switch\nRevealed piece + 1-turn Shield\nfor all " + owner + " pieces";
                bg = SKY_BG;
                border = SKY;
                txtCol = SKY;
            }
            case FX_SHIELD_BLOCKED -> {
                icon = "icon_shield.png";
                label = "Shielded";
                tip = "Target was shielded\nNo damage dealt";
                bg = SKY_BG;
                border = SKY;
                txtCol = SKY;
            }
            case FX_SHIELD_REVEAL -> {
                icon = "icon_shield.png";
                label = "Shielded";
                tip = "Shielded hidden target\nRevealed with 0 cracks";
                bg = SKY_BG;
                border = SKY;
                txtCol = SKY;
            }
            case FX_HEAL -> {
                icon = "icon_heal.png";
                label = "Heal +" + arg;
                int cnt = Integer.parseInt(arg);
                tip = "Cross-Heal repaired " + cnt + " " + owner
                    + (cnt == 1 ? "\npiece" : "\npieces") + " in the captured row & col";
                bg = EMERALD_BG;
                border = EMERALD;
                txtCol = EMERALD_LIGHT;
            }
            default -> {
                icon = "icon_protected.png";
                label = arg;
                tip = "Protected Line (" + arg + ")\nShields " + owner + " pieces on " + arg + "\nfor 1 turn";
                bg = EMERALD_BG;
                border = EMERALD;
                txtCol = EMERALD_LIGHT;
            }
        }

        lastFxBg[p][slot].setFillColor(bg, Curve.NONE).setLineColor(border, Curve.NONE).setVisible(true);
        lastFxIcon[p][slot].setImage(icon).setVisible(true);
        lastFxText[p][slot].setText(label).setFillColor(txtCol, Curve.NONE).setVisible(true);
        tooltips.setTooltipText(lastFxBg[p][slot], tip);
    }

    static String wrapMessage(String msg) {
        return wrapText(msg, MSG_WRAP_UNITS);
    }

    static String wrapText(String raw, double maxUnits) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(raw.length() + 4);
        double lineUnits = 0.0;
        String[] words = raw.split(" ");
        for (String word : words) {
            if (word.isEmpty()) continue;
            double wUnits = measureUnits(word);
            if (lineUnits > 0.0 && lineUnits + 0.5 + wUnits > maxUnits) {
                out.append('\n');
                lineUnits = 0.0;
            }
            if (wUnits <= maxUnits) {
                if (lineUnits > 0.0) {
                    out.append(' ');
                    lineUnits += 0.5;
                }
                out.append(word);
                lineUnits += wUnits;
            } else {
                // Hard-break long tokens so no single line overflows the box width.
                if (lineUnits > 0.0) {
                    out.append('\n');
                    lineUnits = 0.0;
                }
                for (int i = 0; i < word.length(); i++) {
                    char c = word.charAt(i);
                    double cu = charUnits(c);
                    if (lineUnits > 0.0 && lineUnits + cu > maxUnits) {
                        out.append('\n');
                        lineUnits = 0.0;
                    }
                    out.append(c);
                    lineUnits += cu;
                }
            }
        }
        return out.toString();
    }

    private static double measureUnits(String s) {
        double sum = 0.0;
        for (int i = 0; i < s.length(); i++) {
            sum += charUnits(s.charAt(i));
        }
        return sum;
    }

    private static double charUnits(char c) {
        if (c == 'W' || c == 'M' || c == '@' || c == '%') return 1.55;
        if (c == 'w' || c == 'm' || (c >= 'A' && c <= 'Z')) return 1.25;
        if (c == 'i' || c == 'l' || c == 'I' || c == '1' || c == '.' || c == ',' || c == '!' || c == ':' || c == ';') {
            return 0.55;
        }
        return 1.0;
    }

    private static String seatName(int seat) {
        return (seat == 0) ? "Blue (X)" : "Red (O)";
    }

    private static String formatTurnCount(int n) {
        return n + (n == 1 ? " turn" : " turns");
    }
}
