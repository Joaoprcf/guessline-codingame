package com.codingame.game;

import java.util.Arrays;

import com.codingame.gameengine.module.entities.Curve;
import com.codingame.gameengine.module.entities.GraphicEntityModule;
import com.codingame.gameengine.module.entities.Group;
import com.codingame.gameengine.module.entities.RoundedRectangle;
import com.codingame.gameengine.module.entities.Text;

final class BoardOverlays {
    private static final int BLUE_FILL = 0x2563EB;
    private static final int RED_FILL = 0xDC2626;
    private static final int GOLD = 0xF59E0B;
    private static final int AMBER = 0xFBBF24;
    private static final int EMERALD = 0x10B981;
    private static final int SKY = 0x38BDF8;
    private static final int WHITE = 0xF8FAFC;

    private final int size;
    private final int cellPx;

    private final RoundedRectangle constraintBar;
    private final RoundedRectangle protectedBar;
    private final RoundedRectangle winBar;
    private final RoundedRectangle[][] rowClueBg;
    private final Text[][] rowClueTxt;
    private final RoundedRectangle[][] colClueBg;
    private final Text[][] colClueTxt;

    private final int[][] prevRowClues;
    private final int[][] prevColClues;
    private int prevCDir = -9, prevCCoord = -9;
    private boolean prevCBlock = false;
    private int prevPDir = -9, prevPCoord = -9;
    private boolean prevWinShown = false;

    BoardOverlays(GraphicEntityModule gem, Group clueToggleGroup, int size, int cellPx) {
        this.size = size;
        this.cellPx = cellPx;

        constraintBar = gem.createRoundedRectangle()
            .setRadius(10).setFillAlpha(0.18).setLineWidth(4).setAlpha(0).setZIndex(6);
        protectedBar = gem.createRoundedRectangle()
            .setRadius(10).setFillColor(EMERALD).setFillAlpha(0.14)
            .setLineColor(EMERALD).setLineWidth(5).setAlpha(0).setZIndex(7);
        winBar = gem.createRoundedRectangle()
            .setRadius(12).setFillColor(AMBER).setFillAlpha(0.24)
            .setLineColor(0xFDE047).setLineWidth(6).setAlpha(0).setZIndex(35);

        rowClueBg = new RoundedRectangle[2][size];
        rowClueTxt = new Text[2][size];
        colClueBg = new RoundedRectangle[2][size];
        colClueTxt = new Text[2][size];
        prevRowClues = new int[2][size];
        prevColClues = new int[2][size];
        for (int p = 0; p < 2; p++) {
            Arrays.fill(prevRowClues[p], -1);
            Arrays.fill(prevColClues[p], -1);
        }

        int pillW = 46;
        int pillH = 28;
        int[] pillColors = { BLUE_FILL, RED_FILL };

        for (int y = 0; y < size; y++) {
            int cy = BoardView.BOARD_Y + y * cellPx + cellPx / 2;
            for (int p = 0; p < 2; p++) {
                int rx = BoardView.BOARD_X + BoardView.BOARD_PX + 18 + p * (pillW + 8);
                int ry = cy - pillH / 2;
                rowClueBg[p][y] = gem.createRoundedRectangle()
                    .setX(rx).setY(ry).setWidth(pillW).setHeight(pillH).setRadius(7)
                    .setFillColor(pillColors[p]).setLineColor(WHITE).setLineAlpha(0.35).setLineWidth(1.5)
                    .setAlpha(0);
                rowClueTxt[p][y] = gem.createText("")
                    .setX(rx + pillW / 2).setY(cy).setAnchor(0.5)
                    .setFontSize(17).setFontWeight(Text.FontWeight.BOLD).setFillColor(WHITE).setAlpha(0);
                clueToggleGroup.add(rowClueBg[p][y], rowClueTxt[p][y]);
            }
        }

        for (int x = 0; x < size; x++) {
            int cx = BoardView.BOARD_X + x * cellPx + cellPx / 2;
            for (int p = 0; p < 2; p++) {
                int bx = cx - pillW / 2;
                int by = BoardView.BOARD_Y + BoardView.BOARD_PX + 16 + p * (pillH + 6);
                colClueBg[p][x] = gem.createRoundedRectangle()
                    .setX(bx).setY(by).setWidth(pillW).setHeight(pillH).setRadius(7)
                    .setFillColor(pillColors[p]).setLineColor(WHITE).setLineAlpha(0.35).setLineWidth(1.5)
                    .setAlpha(0);
                colClueTxt[p][x] = gem.createText("")
                    .setX(cx).setY(by + pillH / 2).setAnchor(0.5)
                    .setFontSize(17).setFontWeight(Text.FontWeight.BOLD).setFillColor(WHITE).setAlpha(0);
                clueToggleGroup.add(colClueBg[p][x], colClueTxt[p][x]);
            }
        }
    }

    void sync(GameEngine engine, boolean suppressOverlays) {
        // Blue hidden pieces appear in Red's (seat 1) raw clues; Red hidden pieces in Blue's (seat 0).
        int[][] rClues = { engine.rawRowClues(1), engine.rawRowClues(0) };
        int[][] cClues = { engine.rawColClues(1), engine.rawColClues(0) };

        for (int p = 0; p < 2; p++) {
            for (int y = 0; y < size; y++) {
                int v = rClues[p][y];
                if (v != prevRowClues[p][y]) {
                    prevRowClues[p][y] = v;
                    rowClueBg[p][y].setAlpha(v > 0 ? 0.92 : 0.0, Curve.NONE);
                    rowClueTxt[p][y].setText(v > 0 ? ("H" + v) : "").setAlpha(v > 0 ? 1.0 : 0.0, Curve.NONE);
                }
            }
            for (int x = 0; x < size; x++) {
                int v = cClues[p][x];
                if (v != prevColClues[p][x]) {
                    prevColClues[p][x] = v;
                    colClueBg[p][x].setAlpha(v > 0 ? 0.92 : 0.0, Curve.NONE);
                    colClueTxt[p][x].setText(v > 0 ? ("V" + v) : "").setAlpha(v > 0 ? 1.0 : 0.0, Curve.NONE);
                }
            }
        }

        boolean showWin = !suppressOverlays && engine.isFinished() && engine.getTermKind() == GameEngine.TERM_LINE;
        if (showWin && !prevWinShown) {
            positionLineBar(winBar, engine.getWinDir(), engine.getWinCoord());
            winBar.setAlpha(1.0, Curve.NONE);
            prevWinShown = true;
        }

        int cd = (suppressOverlays || showWin) ? GameEngine.DIR_NONE : engine.getConstraintDir();
        int cc = (suppressOverlays || showWin) ? -1 : engine.getConstraintCoord();
        boolean cb = !suppressOverlays && !showWin && engine.isBlockActive();
        if (cd != prevCDir || cc != prevCCoord || cb != prevCBlock) {
            prevCDir = cd;
            prevCCoord = cc;
            prevCBlock = cb;
            if (cd == GameEngine.DIR_NONE) {
                constraintBar.setAlpha(0, Curve.NONE);
            } else {
                positionLineBar(constraintBar, cd, cc);
                constraintBar.setFillColor(cb ? SKY : GOLD, Curve.NONE)
                    .setLineColor(cb ? SKY : GOLD, Curve.NONE)
                    .setAlpha(1.0, Curve.NONE);
            }
        }

        int pd = suppressOverlays ? GameEngine.DIR_NONE : engine.getProtectedDir();
        int pc = suppressOverlays ? -1 : engine.getProtectedCoord();
        if (pd != prevPDir || pc != prevPCoord) {
            prevPDir = pd;
            prevPCoord = pc;
            if (pd == GameEngine.DIR_NONE) {
                protectedBar.setAlpha(0, Curve.NONE);
            } else {
                positionLineBar(protectedBar, pd, pc);
                protectedBar.setAlpha(1.0, Curve.NONE);
            }
        }
    }

    private void positionLineBar(RoundedRectangle bar, int dir, int coord) {
        if (dir == GameEngine.DIR_ROW) {
            bar.setX(BoardView.BOARD_X + 2, Curve.NONE)
                .setY(BoardView.BOARD_Y + coord * cellPx + 2, Curve.NONE)
                .setWidth(BoardView.BOARD_PX - 4, Curve.NONE)
                .setHeight(cellPx - 4, Curve.NONE);
        } else {
            bar.setX(BoardView.BOARD_X + coord * cellPx + 2, Curve.NONE)
                .setY(BoardView.BOARD_Y + 2, Curve.NONE)
                .setWidth(cellPx - 4, Curve.NONE)
                .setHeight(BoardView.BOARD_PX - 4, Curve.NONE);
        }
    }
}
