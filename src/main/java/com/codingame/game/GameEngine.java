package com.codingame.game;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.codingame.game.GameTypes.MoveEvent;
import com.codingame.game.GameTypes.TurnObservation;

public final class GameEngine {
    public static final int EMPTY = -1;
    public static final int DIR_NONE = -1;
    public static final int DIR_ROW = 0;
    public static final int DIR_COL = 1;

    public static final int RES_NONE = -1;
    public static final int RES_PLACED = 0;
    public static final int RES_HIT = 1;
    public static final int RES_CAPTURED = 2;
    public static final int RES_REVEALED = 3;

    public static final int KNOW_NONE = 0;
    public static final int KNOW_ROW = 1;
    public static final int KNOW_COL = 2;
    public static final int KNOW_REV = 3;

    public static final int WIN_NONE = -2;
    public static final int WIN_DRAW = -1;
    public static final int WIN_P0 = 0;
    public static final int WIN_P1 = 1;

    public static final int TERM_NONE = 0;
    public static final int TERM_LINE = 1;
    public static final int TERM_DEAD_BOARD = 2;
    public static final int TERM_IMMOBILIZED = 3;

    private final int size;
    private final int[] owner;
    private final int[] cracks;
    private final boolean[] locked;
    private final int[][] knowledge;
    private final int[] seatOwnRes = { RES_NONE, RES_NONE };
    private final int[] seatOwnDropDir = { DIR_NONE, DIR_NONE };

    private int ply = 0;
    private int cdir = DIR_NONE;
    private int ccoord = -1;
    private boolean cblock = false;
    private int pdir = DIR_NONE;
    private int pcoord = -1;
    private int winner = WIN_NONE;
    private int termKind = TERM_NONE;
    private int winDir = DIR_NONE;
    private int winCoord = -1;
    private MoveEvent lastMove = null;

    public GameEngine(int size) {
        if (size < 3) throw new IllegalArgumentException("Board size must be >= 3");
        this.size = size;
        int n2 = size * size;
        this.owner = new int[n2];
        Arrays.fill(this.owner, EMPTY);
        this.cracks = new int[n2];
        this.locked = new boolean[n2];
        this.knowledge = new int[2][n2];
    }

    public static int maxPlies(int n) {
        return 6 * n * n + 4 * n * ((n * n) / 4);
    }

    public int getSize() { return size; }
    public int getPly() { return ply; }
    public int getActiveSeat() { return ply & 1; }
    public int getConstraintDir() { return cdir; }
    public int getConstraintCoord() { return ccoord; }
    public boolean isBlockActive() { return cblock; }
    public int getProtectedDir() { return pdir; }
    public int getProtectedCoord() { return pcoord; }
    public int getWinner() { return winner; }
    public int getTermKind() { return termKind; }
    public int getWinDir() { return winDir; }
    public int getWinCoord() { return winCoord; }
    public boolean isFinished() { return winner != WIN_NONE; }
    public MoveEvent getLastMove() { return lastMove; }
    public int getSeatOwnRes(int seat) { return seatOwnRes[seat]; }
    public int getSeatOwnDropDir(int seat) { return seatOwnDropDir[seat]; }
    public int getOwner(int x, int y) { return owner[y * size + x]; }
    public int getCracks(int x, int y) { return cracks[y * size + x]; }
    public boolean isLocked(int x, int y) { return locked[y * size + x]; }
    public int getKnowledge(int viewerSeat, int x, int y) { return knowledge[viewerSeat][y * size + x]; }

    public boolean isLegalCell(int x, int y) {
        if (winner != WIN_NONE || x < 0 || x >= size || y < 0 || y >= size) return false;
        if ((cdir == DIR_ROW && y != ccoord) || (cdir == DIR_COL && x != ccoord)) return false;
        int side = ply & 1;
        int idx = y * size + x;
        return owner[idx] != side && !locked[idx] && !(ply == 1 && owner[idx] != EMPTY);
    }

    public List<int[]> legalCells() {
        List<int[]> cells = new ArrayList<>();
        if (winner != WIN_NONE) return cells;
        for (int y = 0; y < size; y++) {
            if (cdir == DIR_ROW && y != ccoord) continue;
            for (int x = 0; x < size; x++) {
                if (cdir == DIR_COL && x != ccoord) continue;
                if (isLegalCell(x, y)) cells.add(new int[] { x, y });
            }
        }
        return cells;
    }

    public MoveEvent play(int x, int y, int dir) {
        if (winner != WIN_NONE) throw new IllegalStateException("Game is already finished");
        if (dir != DIR_ROW && dir != DIR_COL) throw new IllegalArgumentException("Invalid direction: " + dir);
        if (!isLegalCell(x, y)) throw new IllegalArgumentException("Illegal cell (" + x + "," + y + ") at ply " + ply);

        int side = ply & 1;
        int opp = 1 - side;
        int idx = y * size + x;
        boolean changedDir = (cdir != DIR_NONE) && (dir != cdir);
        boolean onProt = (pdir == DIR_ROW && y == pcoord) || (pdir == DIR_COL && x == pcoord);
        boolean hitShielded = cblock || onProt;
        int prevK = knowledge[side][idx];
        int dropDir = DIR_NONE;
        pdir = DIR_NONE;
        pcoord = -1;

        int res;
        if (owner[idx] != EMPTY) {
            if (!hitShielded) {
                if (cracks[idx] == 2) {
                    owner[idx] = side;
                    cracks[idx] = 0;
                    locked[idx] = true;
                    knowledge[side][idx] = KNOW_NONE;
                    knowledge[opp][idx] = KNOW_REV;
                    res = RES_CAPTURED;
                } else {
                    if (prevK == KNOW_ROW) dropDir = DIR_ROW;
                    else if (prevK == KNOW_COL) dropDir = DIR_COL;
                    cracks[idx]++;
                    knowledge[side][idx] = KNOW_REV;
                    res = RES_HIT;
                }
            } else if (prevK == KNOW_ROW || prevK == KNOW_COL) {
                dropDir = (prevK == KNOW_ROW) ? DIR_ROW : DIR_COL;
                knowledge[side][idx] = KNOW_REV;
                res = RES_REVEALED;
            } else {
                res = RES_HIT;
            }
            cdir = DIR_NONE;
            ccoord = -1;
            cblock = false;
        } else {
            owner[idx] = side;
            cracks[idx] = 0;
            locked[idx] = false;
            if (ply == 0) {
                knowledge[opp][idx] = KNOW_REV;
                cdir = DIR_NONE;
                ccoord = -1;
                cblock = false;
            } else {
                knowledge[opp][idx] = changedDir ? KNOW_REV : (dir == DIR_COL ? KNOW_COL : KNOW_ROW);
                cdir = dir;
                ccoord = (dir == DIR_COL) ? x : y;
                cblock = changedDir;
            }
            res = RES_PLACED;
        }

        seatOwnRes[side] = res;
        seatOwnDropDir[side] = dropDir;
        int movePly = ply++;

        int[] healed = new int[0];
        if (checkAndFinishLineWin()) {
            lastMove = new MoveEvent(movePly, side, x, y, dir, res, hitShielded, changedDir, healed);
            return lastMove;
        }

        if (res == RES_CAPTURED) {
            healed = applyCrossHeal(side, x, y);
            pdir = dir;
            pcoord = (dir == DIR_COL) ? x : y;
        }

        if (isDeadBoard()) {
            finish(WIN_DRAW, TERM_DEAD_BOARD, DIR_NONE, -1);
        } else if (isGloballyImmobilized(opp)) {
            finish(side, TERM_IMMOBILIZED, DIR_NONE, -1);
        }

        lastMove = new MoveEvent(movePly, side, x, y, dir, res, hitShielded, changedDir, healed);
        return lastMove;
    }

    public int[] rawRowClues(int viewerSeat) {
        int[] rows = new int[size];
        int[] k = knowledge[viewerSeat];
        for (int i = 0; i < k.length; i++) {
            if (k[i] == KNOW_ROW) rows[i / size]++;
        }
        return rows;
    }

    public int[] rawColClues(int viewerSeat) {
        int[] cols = new int[size];
        int[] k = knowledge[viewerSeat];
        for (int i = 0; i < k.length; i++) {
            if (k[i] == KNOW_COL) cols[i % size]++;
        }
        return cols;
    }

    public TurnObservation observe(int seat) {
        if (!isFinished() && seat != getActiveSeat()) {
            throw new IllegalArgumentException("Only the active seat receives turn input");
        }
        int opp = 1 - seat;
        int[] rawRow = rawRowClues(seat);
        int[] rawCol = rawColClues(seat);
        String[] rows = new String[size];
        for (int y = 0; y < size; y++) {
            char[] line = new char[size];
            for (int x = 0; x < size; x++) {
                int idx = y * size + x;
                int o = owner[idx];
                if (o == seat) {
                    line[x] = locked[idx] ? 'L' : cracks[idx] == 2 ? '2' : cracks[idx] == 1 ? '1'
                        : knowledge[opp][idx] == KNOW_REV ? 'V' : 'M';
                } else if (o == opp && knowledge[seat][idx] == KNOW_REV) {
                    line[x] = locked[idx] ? 'X' : cracks[idx] == 2 ? 'C' : cracks[idx] == 1 ? 'c' : 'E';
                } else {
                    line[x] = '.';
                }
            }
            rows[y] = new String(line);
        }

        int oppRes = RES_NONE, oppX = -1, oppY = -1;
        if (lastMove != null) {
            oppRes = lastMove.result();
            boolean hideCoord = oppRes == RES_PLACED
                && lastMove.by() != seat
                && knowledge[seat][lastMove.y() * size + lastMove.x()] != KNOW_REV;
            oppX = hideCoord ? -1 : lastMove.x();
            oppY = hideCoord ? -1 : lastMove.y();
        }

        return new TurnObservation(
            ply, cdir, ccoord, cblock ? 1 : 0, pdir, pcoord,
            oppRes, oppX, oppY, seatOwnRes[seat], seatOwnDropDir[seat],
            rawRow, rawCol, rows, legalCells()
        );
    }

    public void revealAllForPresentation() {
        Arrays.fill(knowledge[0], KNOW_NONE);
        Arrays.fill(knowledge[1], KNOW_NONE);
        for (int i = 0; i < owner.length; i++) {
            if (owner[i] != EMPTY) knowledge[1 - owner[i]][i] = KNOW_REV;
        }
    }

    void setCellForTest(int x, int y, int cellOwner, int cellCracks, boolean cellLocked, int k0, int k1) {
        int idx = y * size + x;
        owner[idx] = cellOwner;
        cracks[idx] = cellCracks;
        locked[idx] = cellLocked;
        knowledge[0][idx] = k0;
        knowledge[1][idx] = k1;
    }

    void setStateForTest(int ply, int cdir, int ccoord, boolean cblock, int pdir, int pcoord) {
        this.ply = ply;
        this.cdir = cdir;
        this.ccoord = ccoord;
        this.cblock = cblock;
        this.pdir = pdir;
        this.pcoord = pcoord;
    }

    private boolean checkAndFinishLineWin() {
        for (int y = 0; y < size; y++) {
            int base = y * size;
            int p0 = owner[base];
            if (p0 == EMPTY) continue;
            boolean all = true;
            for (int x = 1; x < size; x++) {
                if (owner[base + x] != p0) { all = false; break; }
            }
            if (all) { finish(p0, TERM_LINE, DIR_ROW, y); return true; }
        }
        for (int x = 0; x < size; x++) {
            int p0 = owner[x];
            if (p0 == EMPTY) continue;
            boolean all = true;
            for (int y = 1; y < size; y++) {
                if (owner[y * size + x] != p0) { all = false; break; }
            }
            if (all) { finish(p0, TERM_LINE, DIR_COL, x); return true; }
        }
        return false;
    }

    private int[] applyCrossHeal(int side, int x, int y) {
        int[] buf = new int[size * 2];
        int count = 0;
        for (int i = 0; i < owner.length; i++) {
            if ((i % size == x || i / size == y) && owner[i] == side && cracks[i] > 0) {
                cracks[i] = 0;
                buf[count++] = i;
            }
        }
        return Arrays.copyOf(buf, count);
    }

    private boolean isDeadBoard() {
        for (int seat = 0; seat < 2; seat++) {
            int opp = 1 - seat;
            for (int y = 0; y < size; y++) {
                int base = y * size;
                boolean blocked = false;
                for (int x = 0; x < size; x++) {
                    if (owner[base + x] == opp && locked[base + x]) { blocked = true; break; }
                }
                if (!blocked) return false;
            }
            for (int x = 0; x < size; x++) {
                boolean blocked = false;
                for (int y = 0; y < size; y++) {
                    int idx = y * size + x;
                    if (owner[idx] == opp && locked[idx]) { blocked = true; break; }
                }
                if (!blocked) return false;
            }
        }
        return true;
    }

    private boolean isGloballyImmobilized(int seat) {
        for (int i = 0; i < owner.length; i++) {
            if (owner[i] != seat && !locked[i]) return false;
        }
        return true;
    }

    private void finish(int win, int kind, int wdir, int wcoord) {
        this.winner = win;
        this.termKind = kind;
        this.winDir = wdir;
        this.winCoord = wcoord;
        this.cdir = wdir;
        this.ccoord = wcoord;
        this.cblock = false;
        this.pdir = DIR_NONE;
        this.pcoord = -1;
        revealAllForPresentation();
    }
}
