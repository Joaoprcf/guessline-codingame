package com.codingame.game;

import java.util.Arrays;

import com.codingame.game.GameTypes.MoveEvent;
import com.codingame.gameengine.module.entities.Curve;
import com.codingame.gameengine.module.entities.GraphicEntityModule;
import com.codingame.gameengine.module.entities.Group;
import com.codingame.gameengine.module.entities.Line;
import com.codingame.gameengine.module.entities.RoundedRectangle;
import com.codingame.gameengine.module.entities.Sprite;
import com.codingame.gameengine.module.entities.Text;
import com.codingame.gameengine.module.toggle.ToggleModule;
import com.codingame.gameengine.module.tooltip.TooltipModule;

final class BoardView {
    static final int BOARD_X = 600;
    static final int BOARD_Y = 216;
    static final int BOARD_PX = 720;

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
    private static final int SKY = 0x38BDF8;
    private static final int WHITE = 0xF8FAFC;

    private final GraphicEntityModule gem;
    private final TooltipModule tooltips;
    private final ToggleModule toggles;
    private final int size;
    private final int cellPx;
    private final int glyphCenterOffset;
    private final int glyphShiftedOffset;

    private RoundedRectangle[] tiles;
    private RoundedRectangle[] pieceBgs;
    private Text[] pieceGlyphs;
    private Text[] clueBadges;
    private Text[] statusBadges;
    private Sprite[] lockIcons;
    private Sprite[] healIcons;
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
        this.glyphCenterOffset = -2;
        this.glyphShiftedOffset = (size == 4) ? -17 : -12;
    }

    void init(GameEngine engine) {
        int n2 = size * size;
        tiles = new RoundedRectangle[n2];
        pieceBgs = new RoundedRectangle[n2];
        pieceGlyphs = new Text[n2];
        clueBadges = new Text[n2];
        statusBadges = new Text[n2];
        lockIcons = new Sprite[n2];
        healIcons = new Sprite[n2];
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
                .setX(cx).setY(BOARD_Y - 32).setAnchor(0.5)
                .setFontSize(30).setFontWeight(Text.FontWeight.BOLD).setFillColor(0xCBD5E1).setZIndex(2);
            gem.createText(Integer.toString(i))
                .setX(BOARD_X - 34).setY(cy).setAnchor(0.5)
                .setFontSize(30).setFontWeight(Text.FontWeight.BOLD).setFillColor(0xCBD5E1).setZIndex(2);
        }

        Group clueToggleGroup = gem.createGroup().setZIndex(25);
        toggles.displayOnToggleState(clueToggleGroup, "clueTags", true);

        int pad = Math.max(9, cellPx / 12);
        int inner = cellPx - 2 * pad;
        int glyphSize = (size == 4) ? 68 : 48;
        int clueSize = (size == 4) ? 26 : 22;
        int statusSize = (size == 4) ? 26 : 23;
        int lockPx = (size == 4) ? 38 : 28;
        int healPx = (size == 4) ? 36 : 26;
        int crackBottomGap = (size == 4) ? 40 : 32;

        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int idx = y * size + x;
                int tx = BOARD_X + x * cellPx;
                int ty = BOARD_Y + y * cellPx;

                tiles[idx] = gem.createRoundedRectangle()
                    .setX(tx + 2).setY(ty + 2)
                    .setWidth(cellPx - 4).setHeight(cellPx - 4)
                    .setRadius(9)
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
                    .setX(tx + cellPx / 2).setY(ty + cellPx / 2 + glyphCenterOffset)
                    .setAnchor(0.5)
                    .setFontSize(glyphSize).setFontWeight(Text.FontWeight.BOLD)
                    .setFillColor(WHITE).setAlpha(0).setZIndex(15);

                clueBadges[idx] = gem.createText("")
                    .setX(tx + pad + 8).setY(ty + pad + 5)
                    .setAnchorX(0).setAnchorY(0)
                    .setFontSize(clueSize).setFontWeight(Text.FontWeight.BOLD)
                    .setFillColor(AMBER).setStrokeColor(0x0B1220).setStrokeThickness(3)
                    .setAlpha(0);
                clueToggleGroup.add(clueBadges[idx]);

                statusBadges[idx] = gem.createText("")
                    .setX(tx + cellPx / 2).setY(ty + cellPx - pad - (size == 4 ? 17 : 13))
                    .setAnchor(0.5)
                    .setFontSize(statusSize).setFontWeight(Text.FontWeight.BOLD)
                    .setFillColor(AMBER).setStrokeColor(0x0B1220).setStrokeThickness(4)
                    .setAlpha(0).setZIndex(22);

                lockIcons[idx] = gem.createSprite()
                    .setImage("icon_lock.png")
                    .setX(tx + cellPx / 2).setY(ty + cellPx - pad - lockPx / 2 - 4)
                    .setAnchor(0.5)
                    .setBaseWidth(lockPx).setBaseHeight(lockPx)
                    .setVisible(false).setZIndex(23);

                healIcons[idx] = gem.createSprite()
                    .setImage("icon_heal.png")
                    .setX(tx + cellPx - pad - healPx / 2 + 2).setY(ty + pad + healPx / 2 - 2)
                    .setAnchor(0.5)
                    .setBaseWidth(healPx).setBaseHeight(healPx)
                    .setVisible(false).setZIndex(29);

                crackA[idx] = gem.createLine()
                    .setX(tx + pad + 8).setY(ty + pad + 8)
                    .setX2(tx + cellPx - pad - 8).setY2(ty + cellPx - pad - crackBottomGap)
                    .setLineColor(AMBER).setLineWidth(4).setAlpha(0).setZIndex(18);
                crackB[idx] = gem.createLine()
                    .setX(tx + cellPx - pad - 8).setY(ty + pad + 8)
                    .setX2(tx + pad + 8).setY2(ty + cellPx - pad - crackBottomGap)
                    .setLineColor(CRACK_CRIT).setLineWidth(4).setAlpha(0).setZIndex(19);

                fxRings[idx] = gem.createRoundedRectangle()
                    .setX(tx + 5).setY(ty + 5)
                    .setWidth(cellPx - 10).setHeight(cellPx - 10)
                    .setRadius(10)
                    .setFillAlpha(0).setLineColor(WHITE).setLineWidth(4)
                    .setAlpha(0.95).setVisible(false).setZIndex(28);
            }
        }

        overlays = new BoardOverlays(gem, tooltips, clueToggleGroup, size, cellPx);
        sync(engine, false, false);
    }

    void sync(GameEngine engine, boolean showLastMoveFx, boolean suppressOverlays) {
        MoveEvent lm = showLastMoveFx ? engine.getLastMove() : null;
        int targetIdx = (lm != null) ? (lm.y() * size + lm.x()) : -1;
        boolean shieldedTarget = (lm != null) && lm.hitShielded()
            && (lm.result() == GameEngine.RES_HIT || lm.result() == GameEngine.RES_REVEALED);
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

                // fx codes: 0 none, 1 last move target, 2 cross-healed, 3 shielded hit target
                int fx = isHealed[idx] ? 2 : (idx == targetIdx ? (shieldedTarget ? 3 : 1) : 0);

                boolean visualChanged = own != prevOwner[idx] || cr != prevCracks[idx]
                    || lk != prevLocked[idx] || oppKnow != prevOppKnow[idx];
                boolean fxChanged = fx != prevFx[idx];

                if (visualChanged) {
                    updateCellVisual(idx, y, own, cr, lk, oppKnow);
                    prevOwner[idx] = own;
                    prevCracks[idx] = cr;
                    prevLocked[idx] = lk;
                    prevOppKnow[idx] = oppKnow;
                }

                if (fxChanged) {
                    updateCellFx(idx, fx);
                    prevFx[idx] = fx;
                }

                if (visualChanged || fxChanged) {
                    tooltips.setTooltipText(tiles[idx], buildTileTooltip(x, y, own, cr, lk, oppKnow, fx));
                }
            }
        }

        overlays.sync(engine, suppressOverlays);
    }

    private void updateCellVisual(int idx, int y, int own, int cr, boolean lk, int oppKnow) {
        int ty = BOARD_Y + y * cellPx;
        if (own == GameEngine.EMPTY) {
            pieceBgs[idx].setAlpha(0, Curve.NONE);
            pieceGlyphs[idx].setAlpha(0, Curve.NONE);
            clueBadges[idx].setAlpha(0, Curve.NONE);
            statusBadges[idx].setAlpha(0, Curve.NONE);
            lockIcons[idx].setVisible(false);
            crackA[idx].setAlpha(0, Curve.NONE);
            crackB[idx].setAlpha(0, Curve.NONE);
            return;
        }

        boolean hidden = (oppKnow == GameEngine.KNOW_ROW || oppKnow == GameEngine.KNOW_COL);
        int fill = (own == 0) ? (hidden ? BLUE_SOFT : BLUE_FILL) : (hidden ? RED_SOFT : RED_FILL);
        int border = lk ? GOLD : (hidden ? AMBER : WHITE);
        double borderWidth = lk ? 5.0 : (hidden ? 2.5 : 3.0);

        pieceBgs[idx].setFillColor(fill, Curve.NONE)
            .setLineColor(border, Curve.NONE)
            .setLineWidth(borderWidth, Curve.NONE)
            .setAlpha(hidden ? 0.75 : 1.0, Curve.NONE);

        int gy = ty + cellPx / 2 + ((lk || cr > 0) ? glyphShiftedOffset : glyphCenterOffset);
        pieceGlyphs[idx].setText(own == 0 ? "X" : "O").setY(gy, Curve.NONE).setAlpha(1.0, Curve.NONE);

        if (hidden) {
            clueBadges[idx].setText(oppKnow == GameEngine.KNOW_ROW ? "H" : "V").setAlpha(1.0, Curve.NONE);
        } else {
            clueBadges[idx].setAlpha(0, Curve.NONE);
        }

        if (lk) {
            lockIcons[idx].setVisible(true);
            statusBadges[idx].setAlpha(0, Curve.NONE);
        } else {
            lockIcons[idx].setVisible(false);
            if (cr == 2) {
                statusBadges[idx].setText("2/3").setFillColor(CRACK_CRIT, Curve.NONE).setAlpha(1.0, Curve.NONE);
            } else if (cr == 1) {
                statusBadges[idx].setText("1/3").setFillColor(AMBER, Curve.NONE).setAlpha(1.0, Curve.NONE);
            } else {
                statusBadges[idx].setAlpha(0, Curve.NONE);
            }
        }

        crackA[idx].setAlpha(cr >= 1 ? 0.9 : 0.0, Curve.NONE);
        crackB[idx].setAlpha(cr >= 2 ? 0.95 : 0.0, Curve.NONE);
    }

    private void updateCellFx(int idx, int fx) {
        if (fx == 0) {
            fxRings[idx].setVisible(false);
            healIcons[idx].setVisible(false);
        } else if (fx == 1) {
            fxRings[idx].setLineColor(WHITE, Curve.NONE).setVisible(true);
            healIcons[idx].setVisible(false);
        } else if (fx == 2) {
            fxRings[idx].setLineColor(EMERALD, Curve.NONE).setVisible(true);
            healIcons[idx].setVisible(true);
        } else {
            fxRings[idx].setLineColor(SKY, Curve.NONE).setVisible(true);
            healIcons[idx].setVisible(false);
        }
    }

    private static String buildTileTooltip(int x, int y, int own, int cr, boolean lk, int oppKnow, int fx) {
        if (own == GameEngine.EMPTY) {
            return "(" + x + ", " + y + ") Empty";
        }
        String who = (own == 0) ? "Blue (X)" : "Red (O)";
        String dur;
        if (lk) {
            dur = "Locked (permanent & immune)";
        } else if (cr == 2) {
            dur = "Critical (2/3 cracks)\nNext unshielded hit captures";
        } else if (cr == 1) {
            dur = "Cracked (1/3 cracks)\n2 unshielded hits to capture";
        } else {
            dur = "Intact (3 hits to capture)";
        }

        String vis;
        if (oppKnow == GameEngine.KNOW_ROW) {
            vis = "Hidden (Row " + y + " H-clue)";
        } else if (oppKnow == GameEngine.KNOW_COL) {
            vis = "Hidden (Col " + x + " V-clue)";
        } else {
            vis = "Revealed";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("(").append(x).append(", ").append(y).append(") ").append(who)
          .append('\n').append(dur)
          .append('\n').append(vis);
        if (fx == 1) {
            sb.append("\nLast move target");
        } else if (fx == 2) {
            sb.append("\nCross-Healed (0 cracks)");
        } else if (fx == 3) {
            sb.append("\nShielded hit (no damage)");
        }
        return sb.toString();
    }
}
