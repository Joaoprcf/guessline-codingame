package com.codingame.game;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.codingame.game.GameTypes.MoveEvent;
import com.codingame.game.GameTypes.TurnObservation;

class GameEngineTest {
    @Test
    void openingSentinelsAndTurn1Protection() {
        for (int n : new int[] { 4, 6 }) {
            GameEngine g = new GameEngine(n);
            TurnObservation o0 = g.observe(0);
            assertEquals("0 -1 -1 0 -1 -1", o0.toInputLines().get(0));
            assertEquals("-1 -1 -1", o0.toInputLines().get(1));
            assertEquals("-1 -1", o0.toInputLines().get(2));
            assertEquals(n * n, o0.legalCells().size());

            // Player 0 opening at (1, 2): revealed, Free constraint, dir ignored.
            MoveEvent e0 = g.play(1, 2, GameEngine.DIR_COL);
            assertEquals(GameEngine.RES_PLACED, e0.result());
            assertEquals(GameEngine.KNOW_REV, g.getKnowledge(1, 1, 2));
            assertEquals(GameEngine.DIR_NONE, g.getConstraintDir());
            assertFalse(g.isLegalCell(1, 2), "Turn 0 opening must be protected on Turn 1");

            TurnObservation o1 = g.observe(1);
            assertEquals("1 -1 -1 0 -1 -1", o1.toInputLines().get(0));
            assertEquals("0 1 2", o1.toInputLines().get(1));
            assertEquals("-1 -1", o1.toInputLines().get(2));
            assertEquals('E', o1.boardRows()[2].charAt(1));
            assertEquals(n * n - 1, o1.legalCells().size());
            assertFalse(o1.legalCells().stream().anyMatch(c -> c[0] == 1 && c[1] == 2));

            // Player 1 replies at (0, 0) H: hidden, forces Row 0 on Turn 2, Turn 0 piece now targetable.
            MoveEvent e1 = g.play(0, 0, GameEngine.DIR_ROW);
            assertEquals(GameEngine.RES_PLACED, e1.result());
            assertEquals(GameEngine.KNOW_ROW, g.getKnowledge(0, 0, 0));

            TurnObservation o2 = g.observe(0);
            assertEquals("2 0 0 0 -1 -1", o2.toInputLines().get(0));
            assertEquals("0 -1 -1", o2.toInputLines().get(1));
            assertEquals("0 -1", o2.toInputLines().get(2));
            assertEquals(1, o2.rawRow()[0]);
            assertEquals('.', o2.boardRows()[0].charAt(0));
            assertEquals('V', o2.boardRows()[2].charAt(1));
        }
    }

    @Test
    void directionSwitchRevealsAndActivatesOneTurnShield() {
        GameEngine g = new GameEngine(4);
        g.play(0, 0, GameEngine.DIR_ROW); // P0 opening
        g.play(2, 1, GameEngine.DIR_ROW); // P1 hidden on row 1
        // P0 switches to V at (3, 1): revealed + block=1, forces col 3.
        MoveEvent e2 = g.play(3, 1, GameEngine.DIR_COL);
        assertTrue(e2.changedDir());
        assertEquals(GameEngine.KNOW_REV, g.getKnowledge(1, 3, 1));
        assertEquals(GameEngine.DIR_COL, g.getConstraintDir());
        assertEquals(3, g.getConstraintCoord());
        assertTrue(g.isBlockActive());

        // P1 attacks revealed (3, 1) under shield -> hit, 0 cracks, frees board.
        MoveEvent e3 = g.play(3, 1, GameEngine.DIR_ROW);
        assertEquals(GameEngine.RES_HIT, e3.result());
        assertTrue(e3.hitShielded());
        assertEquals(0, g.getCracks(3, 1));
        assertEquals(GameEngine.DIR_NONE, g.getConstraintDir());
        assertFalse(g.isBlockActive());
    }

    @Test
    void constrainedPlacementLeavesNewPieceTargetable() {
        GameEngine g = new GameEngine(4);
        // When P1 owns (0,2),(1,2),(2,2) and P0 places at (3,2) H, (3,2) is unlocked and legal for P1.
        g.setCellForTest(0, 2, 1, 0, false, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        g.setCellForTest(1, 2, 1, 0, false, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        g.setCellForTest(2, 2, 1, 0, false, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        g.setStateForTest(4, GameEngine.DIR_ROW, 2, false, GameEngine.DIR_NONE, -1);

        g.play(3, 2, GameEngine.DIR_ROW);
        assertEquals(GameEngine.DIR_ROW, g.getConstraintDir());
        assertEquals(2, g.getConstraintCoord());
        assertEquals(1, g.rawRowClues(1)[2]);
        assertEquals(1, g.legalCells().size());
        assertArrayEquals(new int[] { 3, 2 }, g.legalCells().get(0));
    }

    @Test
    void shieldedHiddenRevealAndThreeHitCaptureCrossHealProtectedLine() {
        GameEngine g = new GameEngine(4);
        // Directly construct a clean legal state for shielded hidden reveal:
        // P0 owns hidden (1, 2) with row clue; P1 faces constraint Col 1 with block=1.
        g.setCellForTest(1, 2, 0, 0, false, GameEngine.KNOW_NONE, GameEngine.KNOW_ROW);
        g.setCellForTest(1, 0, 0, 0, false, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        g.setStateForTest(3, GameEngine.DIR_COL, 1, true, GameEngine.DIR_NONE, -1);

        assertEquals(1, g.rawRowClues(1)[2]);
        MoveEvent rev = g.play(1, 2, GameEngine.DIR_ROW);
        assertEquals(GameEngine.RES_REVEALED, rev.result());
        assertTrue(rev.hitShielded());
        assertEquals(0, g.getCracks(1, 2));
        assertEquals(GameEngine.KNOW_REV, g.getKnowledge(1, 1, 2));
        assertEquals(0, g.rawRowClues(1)[2]);
        assertEquals(GameEngine.RES_REVEALED, g.getSeatOwnRes(1));
        assertEquals(GameEngine.DIR_ROW, g.getSeatOwnDropDir(1));

        // Now test 3-hit capture + Cross-Heal + 1-turn Protected Line (non-winning capture).
        GameEngine c = new GameEngine(4);
        // P1 piece at (2, 2) with 2 cracks; P0 has cracked pieces at (0, 2) [visible] and (2, 0) [visible] and (3, 3) [not on cross].
        c.setCellForTest(2, 2, 1, 2, false, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        c.setCellForTest(0, 2, 0, 1, false, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        c.setCellForTest(2, 0, 0, 2, false, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        c.setCellForTest(3, 3, 0, 1, false, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        c.setStateForTest(4, GameEngine.DIR_NONE, -1, false, GameEngine.DIR_NONE, -1);

        MoveEvent cap = c.play(2, 2, GameEngine.DIR_COL);
        assertEquals(GameEngine.RES_CAPTURED, cap.result());
        assertEquals(0, c.getOwner(2, 2));
        assertEquals(0, c.getCracks(2, 2));
        assertTrue(c.isLocked(2, 2));
        assertEquals(GameEngine.KNOW_REV, c.getKnowledge(1, 2, 2));
        // Cross-Heal healed (2,0) and (0,2), preserved visibility, did NOT heal (3,3).
        assertEquals(0, c.getCracks(0, 2));
        assertEquals(0, c.getCracks(2, 0));
        assertEquals(GameEngine.KNOW_REV, c.getKnowledge(1, 0, 2));
        assertEquals(1, c.getCracks(3, 3));
        assertEquals(2, cap.healedCells().length);
        // Protected line set to Col 2 for P1's next turn only.
        assertEquals(GameEngine.DIR_COL, c.getProtectedDir());
        assertEquals(2, c.getProtectedCoord());

        // Empty placement on protected line (2, 1) IS legal, and expires protectedLine!
        assertTrue(c.isLegalCell(2, 1));
        MoveEvent emptyOnProt = c.play(2, 1, GameEngine.DIR_ROW);
        assertEquals(GameEngine.RES_PLACED, emptyOnProt.result());
        assertEquals(GameEngine.DIR_NONE, c.getProtectedDir());
    }

    @Test
    void winningCaptureSkipsCrossHealAndProtectedLine() {
        GameEngine g = new GameEngine(4);
        // P0 owns (0,0), (1,0), (2,0) [cracked]; P1 has critical (3,0) -> capturing (3,0) wins Row 0.
        g.setCellForTest(0, 0, 0, 0, false, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        g.setCellForTest(1, 0, 0, 1, false, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        g.setCellForTest(2, 0, 0, 2, false, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        g.setCellForTest(3, 0, 1, 2, false, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        g.setCellForTest(3, 2, 0, 1, false, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        g.setCellForTest(0, 3, 1, 0, false, GameEngine.KNOW_ROW, GameEngine.KNOW_NONE);
        g.setStateForTest(6, GameEngine.DIR_NONE, -1, false, GameEngine.DIR_NONE, -1);

        MoveEvent win = g.play(3, 0, GameEngine.DIR_COL);
        assertTrue(g.isFinished());
        assertEquals(0, g.getWinner());
        assertEquals(GameEngine.TERM_LINE, g.getTermKind());
        assertEquals(GameEngine.DIR_ROW, g.getWinDir());
        assertEquals(0, g.getWinCoord());
        assertEquals(0, win.healedCells().length, "Winning capture must skip Cross-Heal");
        assertEquals(1, g.getCracks(1, 0), "Cracks must remain unhealed on winning capture");
        assertEquals(2, g.getCracks(2, 0));
        assertEquals(1, g.getCracks(3, 2));
        assertEquals(GameEngine.DIR_NONE, g.getProtectedDir());
        // Terminal full reveal reveals hidden P1 piece at (0,3) and clears clues.
        assertEquals(GameEngine.KNOW_REV, g.getKnowledge(0, 0, 3));
        assertEquals(0, g.rawRowClues(0)[3]);
    }

    @Test
    void simultaneousRowAndColumnWinSelectsRowFirst() {
        GameEngine g = new GameEngine(4);
        for (int i = 0; i < 3; i++) {
            g.setCellForTest(i, 3, 0, 0, false, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
            g.setCellForTest(3, i, 0, 0, false, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        }
        g.setStateForTest(6, GameEngine.DIR_NONE, -1, false, GameEngine.DIR_NONE, -1);
        g.play(3, 3, GameEngine.DIR_COL);
        assertTrue(g.isFinished());
        assertEquals(0, g.getWinner());
        assertEquals(GameEngine.DIR_ROW, g.getWinDir());
        assertEquals(3, g.getWinCoord());
    }

    @Test
    void deadBoardDrawAppliesCrossHealFirstWithEmptySquares() {
        GameEngine g = new GameEngine(3);
        // Diagonal 0,0 / 1,1 / 2,2 locked by P1; (0,1), (1,2) locked by P0; (2,0) is critical P1.
        // Capturing (2,0) gives P0 locked pieces in every row (0,1,2) and col (0,1,2) -> Dead Board with empty squares!
        g.setCellForTest(0, 0, 1, 0, true, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        g.setCellForTest(1, 1, 1, 0, true, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        g.setCellForTest(2, 2, 1, 0, true, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        g.setCellForTest(0, 1, 0, 0, true, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        g.setCellForTest(1, 2, 0, 0, true, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        g.setCellForTest(2, 0, 1, 2, false, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        // Cracked P0 piece on row 0 should be healed before dead-board finish!
        g.setCellForTest(1, 0, 0, 1, false, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        g.setStateForTest(6, GameEngine.DIR_NONE, -1, false, GameEngine.DIR_NONE, -1);

        MoveEvent ev = g.play(2, 0, GameEngine.DIR_ROW);
        assertTrue(g.isFinished());
        assertEquals(GameEngine.WIN_DRAW, g.getWinner());
        assertEquals(GameEngine.TERM_DEAD_BOARD, g.getTermKind());
        assertEquals(1, ev.healedCells().length, "Cross-Heal must execute before Dead-Board check");
        assertEquals(0, g.getCracks(1, 0));
    }

    @Test
    void immobilizationWinFromReachablePosition() {
        GameEngine g = new GameEngine(3);
        // Reachable 3x3 board with no pre-existing winning line:
        // Row 0: (0,0)=P0 lock, (1,0)=P1 intact, (2,0)=P1 lock
        // Row 1: (0,1)=P1 lock, (1,1)=P0 lock,   (2,1)=P1 critical
        // Row 2: (0,2)=P1 intact, (1,2)=P1 intact, (2,2)=P0 lock
        // Capturing (2,1) locks it for P0 so every square is P1-owned or P0-locked (0 legal moves for P1),
        // while Row 2 has no P1 lock so the board is not a Dead-Board Draw.
        g.setCellForTest(0, 0, 0, 0, true, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        g.setCellForTest(1, 0, 1, 0, false, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        g.setCellForTest(2, 0, 1, 0, true, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        g.setCellForTest(0, 1, 1, 0, true, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        g.setCellForTest(1, 1, 0, 0, true, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        g.setCellForTest(2, 1, 1, 2, false, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        g.setCellForTest(0, 2, 1, 0, false, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        g.setCellForTest(1, 2, 1, 0, false, GameEngine.KNOW_REV, GameEngine.KNOW_NONE);
        g.setCellForTest(2, 2, 0, 0, true, GameEngine.KNOW_NONE, GameEngine.KNOW_REV);
        g.setStateForTest(10, GameEngine.DIR_NONE, -1, false, GameEngine.DIR_NONE, -1);

        g.play(2, 1, GameEngine.DIR_COL);
        assertTrue(g.isFinished());
        assertEquals(0, g.getWinner());
        assertEquals(GameEngine.TERM_IMMOBILIZED, g.getTermKind());
    }

    @Test
    void offTurnObservationIsRejected() {
        GameEngine g = new GameEngine(4);
        assertThrows(IllegalArgumentException.class, () -> g.observe(1));
        g.play(0, 0, GameEngine.DIR_ROW);
        assertThrows(IllegalArgumentException.class, () -> g.observe(0));
    }

    @Test
    void zeroLeakagePairedHiddenHistoriesProduceIdenticalStdin() {
        // Two games where P1 places hidden on row 0 at DIFFERENT columns (1,0) vs (3,0), both keeping H.
        // P0 must receive byte-for-byte identical stdin lines!
        GameEngine a = new GameEngine(4);
        GameEngine b = new GameEngine(4);
        a.play(0, 0, GameEngine.DIR_ROW);
        b.play(0, 0, GameEngine.DIR_COL); // Turn 0 dir must also not leak!
        assertEquals(a.observe(1).toInputLines(), b.observe(1).toInputLines());

        a.play(1, 0, GameEngine.DIR_ROW);
        b.play(3, 0, GameEngine.DIR_ROW);
        assertEquals(a.observe(0).toInputLines(), b.observe(0).toInputLines());

        // Even when saturation makes hidden pieces privately deducible (4x4: V.M. with rawRow[0]=2),
        // raw observation must still show '.' and oppX=-1, oppY=-1!
        GameEngine satA = new GameEngine(4);
        GameEngine satB = new GameEngine(4);
        satA.play(0, 0, GameEngine.DIR_ROW);
        satB.play(0, 0, GameEngine.DIR_ROW);
        satA.play(1, 0, GameEngine.DIR_ROW);
        satB.play(3, 0, GameEngine.DIR_ROW);
        satA.play(2, 0, GameEngine.DIR_ROW);
        satB.play(2, 0, GameEngine.DIR_ROW);
        satA.play(3, 0, GameEngine.DIR_ROW);
        satB.play(1, 0, GameEngine.DIR_ROW);

        TurnObservation oa = satA.observe(0);
        TurnObservation ob = satB.observe(0);
        assertEquals("V.M.", oa.boardRows()[0]);
        assertEquals(2, oa.rawRow()[0]);
        assertEquals(-1, oa.oppX());
        assertEquals(-1, oa.oppY());
        assertEquals(oa.toInputLines(), ob.toInputLines());
    }

    @Test
    void constraintAndProtectedDirAreMutuallyExclusiveAndReconstructOutgoingDir() {
        Random rng = new Random(20261226L);
        for (int n : new int[] { 4, 6 }) {
            for (int gameIdx = 0; gameIdx < 30; gameIdx++) {
                GameEngine g = new GameEngine(n);
                while (!g.isFinished()) {
                    List<int[]> legal = g.legalCells();
                    assertFalse(legal.isEmpty(), "Non-finished game must have at least one legal cell");
                    int[] cell = legal.get(rng.nextInt(legal.size()));
                    int dir = rng.nextBoolean() ? GameEngine.DIR_ROW : GameEngine.DIR_COL;
                    MoveEvent ev = g.play(cell[0], cell[1], dir);
                    if (g.isFinished()) break;

                    TurnObservation obs = g.observe(g.getActiveSeat());
                    List<String> lines = obs.toInputLines();
                    assertEquals(6 + n + obs.legalCells().size(), lines.size());
                    assertEquals(6, lines.get(0).split(" ").length);
                    assertEquals(3, lines.get(1).split(" ").length);
                    assertEquals(2, lines.get(2).split(" ").length);

                    assertFalse(
                        obs.constraintDir() != GameEngine.DIR_NONE && obs.protDir() != GameEngine.DIR_NONE,
                        "constraintDir and protDir must be mutually exclusive"
                    );
                    int expectedOutgoing = (ev.result() == GameEngine.RES_PLACED && ev.ply() > 0)
                        || ev.result() == GameEngine.RES_CAPTURED
                        ? ev.chosenDir()
                        : GameEngine.DIR_NONE;
                    assertEquals(expectedOutgoing, Math.max(obs.constraintDir(), obs.protDir()));
                }
                assertTrue(g.getPly() <= GameEngine.maxPlies(n));
            }
        }
    }
}
