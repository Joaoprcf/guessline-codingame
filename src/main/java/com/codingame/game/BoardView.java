package com.codingame.game;

import java.util.Arrays;

import com.codingame.game.GameTypes.MoveEvent;
import com.codingame.gameengine.module.entities.Curve;
import com.codingame.gameengine.module.entities.GraphicEntityModule;
import com.codingame.gameengine.module.entities.Group;
import com.codingame.gameengine.module.entities.Line;
import com.codingame.gameengine.module.entities.RoundedRectangle;
import com.codingame.gameengine.module.entities.Text;
import com.codingame.gameengine.module.toggle.ToggleModule;
import com.codingame.gameengine.module.tooltip.TooltipModule;

final class BoardView {
    static final int BOARD_X = 612;
    static final int BOARD_Y = 172;
    static final int BOARD_PX = 696;

    private static final int BG_TILE_A = 0x162238;
    private static final int BG_TILE_B = 0x1A2842;
    private static final int STROKE_TILE = 0x293A56;
    private static final int BLUE_FILL = 0x2563EB;
    private static final int BLUE_SOFT = 0x1E40AF;
    private static final int RED_FILL = 0xDC2626;
    private static final int RED_SOFT = 0x991B1B;
    private static final int GOLD = 0xF59E0B;
    private static final int AMBER = 0xFBBF24;
    private static final int CRACK_CRIT = 0xF97316;
    private static final int EMERALD = 0x10B981;
    private static final int WHITE = 0xF8FAFC;
    private static final int MUTED = 0x94A3B8;

    private final GraphicEntityModule gem;
    private final TooltipModule tooltips;
    private final ToggleModule toggles;
    private final int size;
    private final int cellPx;

    private RoundedRectangle[] tiles;
    private RoundedRectangle[] pieceBgs;
    private Text[] pieceGlyphs;
    private Text[] clueBadges;
    private Text[] statusBadges;
    private Line[] crackA;
    private Line[] crackB;
    private RoundedRectangle[] fxRings;
    private BoardOverlays overlays;

    private int[] prevOwner;
    private int[] prevCracks;
    private boolean[] prevLocked;
    private int[] prevOppKnow;
    private int[] prevFx;

    BoardView(GraphicEntityModule gem, TooltipModule tooltips, ToggleModule toggles, int size) {
        this.gem = gem;
        this.tooltips = tooltips;
        this.toggles = toggles;
        this.size = size;
        this.cellPx = BOARD_PX / size;
    }

    void init(GameEngine engine) {
        int n2 = size * size;
        tiles = new RoundedRectangle[n2];
        pieceBgs = new RoundedRectangle[n2];
        pieceGlyphs = new Text[n2];
        clueBadges = new Text[n2];
        statusBadges = new Text[n2];
        crackA = new Line[n2];
        crackB = new Line[n2];
        fxRings = new RoundedRectangle[n2];

        prevOwner = new int[n2];
        Arrays.fill(prevOwner, -9);
        prevCracks = new int[n2];
        Arrays.fill(prevCracks, -9);
        prevLocked = new boolean[n2];
        prevOppKnow = new int[n2];
        Arrays.fill(prevOppKnow, -9);
        prevFx = new int[n2];

        gem.createRoundedRectangle()
            .setX(BOARD_X - 10).setY(BOARD_Y - 10)
            .setWidth(BOARD_PX + 20).setHeight(BOARD_PX + 20)
            .setRadius(16)
            .setFillColor(0x0F172A)
            .setLineColor(0x334155).setLineWidth(3)
            .setZIndex(1);

        for (int i = 0; i < size; i++) {
            int cx = BOARD_X + i * cellPx + cellPx / 2;
            int cy = BOARD_Y + i * cellPx + cellPx / 2;
            gem.createText(Integer.toString(i))
                .setX(cx).setY(BOARD_Y - 30).setAnchor(0.5)
                .setFontSize(28).setFontWeight(Text.FontWeight.BOLD).setFillColor(0xCBD5E1).setZIndex(2);
            gem.createText(Integer.toString(i))
                .setX(BOARD_X - 30).setY(cy).setAnchor(0.5)
                .setFontSize(28).setFontWeight(Text.FontWeight.BOLD).setFillColor(0xCBD5E1).setZIndex(2);
        }

        Group clueToggleGroup = gem.createGroup().setZIndex(25);
        toggles.displayOnToggleState(clueToggleGroup, "clueTags", true);

        int pad = Math.max(8, cellPx / 12);
        int inner = cellPx - 2 * pad;
        int glyphSize = (size == 4) ? 62 : 44;
        int badgeSize = (size == 4) ? 22 : 19;

        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int idx = y * size + x;
                int tx = BOARD_X + x * cellPx;
                int ty = BOARD_Y + y * cellPx;

                tiles[idx] = gem.createRoundedRectangle()
                    .setX(tx + 2).setY(ty + 2)
                    .setWidth(cellPx - 4).setHeight(cellPx - 4)
                    .setRadius(8)
                    .setFillColor(((x + y) & 1) == 0 ? BG_TILE_A : BG_TILE_B)
                    .setLineColor(STROKE_TILE).setLineWidth(2)
                    .setZIndex(3);

                pieceBgs[idx] = gem.createRoundedRectangle()
                    .setX(tx + pad).setY(ty + pad)
                    .setWidth(inner).setHeight(inner)
                    .setRadius(12)
                    .setFillColor(BLUE_FILL)
                    .setLineColor(WHITE).setLineWidth(3)
                    .setAlpha(0).setZIndex(12);

                pieceGlyphs[idx] = gem.createText("")
                    .setX(tx + cellPx / 2).setY(ty + cellPx / 2 - 2)
                    .setAnchor(0.5)
                    .setFontSize(glyphSize).setFontWeight(Text.FontWeight.BOLD)
                    .setFillColor(WHITE).setAlpha(0).setZIndex(15);

                clueBadges[idx] = gem.createText("")
                    .setX(tx + pad + 8).setY(ty + pad + 6)
                    .setAnchorX(0).setAnchorY(0)
                    .setFontSize(badgeSize).setFontWeight(Text.FontWeight.BOLD)
                    .setFillColor(AMBER).setAlpha(0);
                clueToggleGroup.add(clueBadges[idx]);

                statusBadges[idx] = gem.createText("")
                    .setX(tx + cellPx / 2).setY(ty + cellPx - pad - 12)
                    .setAnchor(0.5)
                    .setFontSize(badgeSize - 1).setFontWeight(Text.FontWeight.BOLD)
                    .setFillColor(AMBER).setAlpha(0).setZIndex(22);

                crackA[idx] = gem.createLine()
                    .setX(tx + pad + 8).setY(ty + pad + 8)
                    .setX2(tx + cellPx - pad - 8).setY2(ty + cellPx - pad - 8)
                    .setLineColor(AMBER).setLineWidth(4).setAlpha(0).setZIndex(18);
                crackB[idx] = gem.createLine()
                    .setX(tx + cellPx - pad - 8).setY(ty + pad + 8)
                    .setX2(tx + pad + 8).setY2(ty + cellPx - pad - 8)
                    .setLineColor(CRACK_CRIT).setLineWidth(4).setAlpha(0).setZIndex(19);

                fxRings[idx] = gem.createRoundedRectangle()
                    .setX(tx + 5).setY(ty + 5)
                    .setWidth(cellPx - 10).setHeight(cellPx - 10)
                    .setRadius(10)
                    .setFillAlpha(0).setLineColor(WHITE).setLineWidth(4)
                    .setAlpha(0).setZIndex(28);
            }
        }

        overlays = new BoardOverlays(gem, clueToggleGroup, size, cellPx);
        sync(engine, false, false);
    }

    void sync(GameEngine engine, boolean showLastMoveFx, boolean suppressOverlays) {
        MoveEvent lm = showLastMoveFx ? engine.getLastMove() : null;
        int targetIdx = (lm != null) ? (lm.y() * size + lm.x()) : -1;
        boolean[] isHealed = new boolean[size * size];
        if (lm != null) {
            for (int h : lm.healedCells()) {
                isHealed[h] = true;
            }
        }

        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int idx = y * size + x;
                int own = engine.getOwner(x, y);
                int cr = engine.getCracks(x, y);
                boolean lk = engine.isLocked(x, y);
                int oppKnow = (own == GameEngine.EMPTY) ? GameEngine.KNOW_NONE : engine.getKnowledge(1 - own, x, y);

                if (own != prevOwner[idx] || cr != prevCracks[idx] || lk != prevLocked[idx] || oppKnow != prevOppKnow[idx]) {
                    updateCellVisual(idx, x, y, own, cr, lk, oppKnow);
                    prevOwner[idx] = own;
                    prevCracks[idx] = cr;
                    prevLocked[idx] = lk;
                    prevOppKnow[idx] = oppKnow;
                }

                int fx = isHealed[idx] ? 2 : (idx == targetIdx ? 1 : 0);
                if (fx != prevFx[idx]) {
                    updateCellFx(idx, fx);
                    prevFx[idx] = fx;
                }
            }
        }

        overlays.sync(engine, suppressOverlays);
    }

    private void updateCellVisual(int idx, int x, int y, int own, int cr, boolean lk, int oppKnow) {
        if (own == GameEngine.EMPTY) {
            pieceBgs[idx].setAlpha(0, Curve.NONE);
            pieceGlyphs[idx].setAlpha(0, Curve.NONE);
            clueBadges[idx].setAlpha(0, Curve.NONE);
            statusBadges[idx].setAlpha(0, Curve.NONE);
            crackA[idx].setAlpha(0, Curve.NONE);
            crackB[idx].setAlpha(0, Curve.NONE);
            tooltips.setTooltipText(tiles[idx], "(" + x + ", " + y + ") Empty");
            return;
        }

        boolean hidden = (oppKnow == GameEngine.KNOW_ROW || oppKnow == GameEngine.KNOW_COL);
        int fill = (own == 0) ? (hidden ? BLUE_SOFT : BLUE_FILL) : (hidden ? RED_SOFT : RED_FILL);
        int border = lk ? GOLD : (hidden ? AMBER : WHITE);
        double borderWidth = lk ? 5.0 : (hidden ? 2.5 : 3.0);

        pieceBgs[idx].setFillColor(fill, Curve.NONE)
            .setLineColor(border, Curve.NONE)
            .setLineWidth(borderWidth, Curve.NONE)
            .setAlpha(hidden ? 0.72 : 1.0, Curve.NONE);
        pieceGlyphs[idx].setText(own == 0 ? "X" : "O").setAlpha(1.0, Curve.NONE);

        if (hidden) {
            clueBadges[idx].setText(oppKnow == GameEngine.KNOW_ROW ? "H" : "V").setAlpha(1.0, Curve.NONE);
        } else {
            clueBadges[idx].setAlpha(0, Curve.NONE);
        }

        if (lk) {
            statusBadges[idx].setText("LOCK").setFillColor(AMBER, Curve.NONE).setAlpha(1.0, Curve.NONE);
        } else if (cr == 2) {
            statusBadges[idx].setText("2/3").setFillColor(CRACK_CRIT, Curve.NONE).setAlpha(1.0, Curve.NONE);
        } else if (cr == 1) {
            statusBadges[idx].setText("1/3").setFillColor(AMBER, Curve.NONE).setAlpha(1.0, Curve.NONE);
        } else {
            statusBadges[idx].setAlpha(0, Curve.NONE);
        }

        crackA[idx].setAlpha(cr >= 1 ? 0.9 : 0.0, Curve.NONE);
        crackB[idx].setAlpha(cr >= 2 ? 0.95 : 0.0, Curve.NONE);

        String who = (own == 0) ? "P0 (X)" : "P1 (O)";
        String dur = lk ? "Locked" : (cr == 0 ? "Intact" : (cr + "/3 cracks"));
        String vis = hidden
            ? (oppKnow == GameEngine.KNOW_ROW ? "Hidden (row clue)" : "Hidden (col clue)")
            : "Revealed";
        tooltips.setTooltipText(tiles[idx], "(" + x + ", " + y + ") " + who + "\n" + dur + " | " + vis);
    }

    private void updateCellFx(int idx, int fx) {
        if (fx == 0) fxRings[idx].setAlpha(0, Curve.NONE);
        else if (fx == 1) fxRings[idx].setLineColor(WHITE, Curve.NONE).setAlpha(0.95, Curve.NONE);
        else fxRings[idx].setLineColor(EMERALD, Curve.NONE).setAlpha(0.95, Curve.NONE);
    }
}
