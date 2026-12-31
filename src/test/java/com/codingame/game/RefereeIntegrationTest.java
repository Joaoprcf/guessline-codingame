package com.codingame.game;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.codingame.gameengine.runner.MultiplayerGameRunner;
import com.codingame.gameengine.runner.simulate.GameResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

class RefereeIntegrationTest {
    public static class BadOutputBot {
        public static void main(String[] args) {
            Scanner sc = new Scanner(System.in);
            int n = sc.nextInt();
            sc.nextInt();
            for (int i = 0; i < 11; i++) sc.nextInt();
            for (int i = 0; i < 2 * n; i++) sc.nextInt();
            for (int i = 0; i < n; i++) sc.next();
            int count = sc.nextInt();
            for (int i = 0; i < count; i++) { sc.nextInt(); sc.nextInt(); }
            System.out.println("NOT_A_MOVE");
            System.out.flush();
        }
    }

    public static class IllegalTurn1Bot {
        public static void main(String[] args) {
            Scanner sc = new Scanner(System.in);
            int n = sc.nextInt();
            sc.nextInt();
            for (int i = 0; i < 6; i++) sc.nextInt();
            sc.nextInt(); // oppResult
            int ox = sc.nextInt();
            int oy = sc.nextInt();
            for (int i = 0; i < 2; i++) sc.nextInt(); // myPrevResult, myDroppedClueDir
            for (int i = 0; i < 2 * n; i++) sc.nextInt();
            for (int i = 0; i < n; i++) sc.next();
            int count = sc.nextInt();
            for (int i = 0; i < count; i++) { sc.nextInt(); sc.nextInt(); }
            // Attempt to hit P0's protected Turn-0 opening square!
            System.out.println(ox + " " + oy + " H");
            System.out.flush();
        }
    }

    public static class LongShieldHitBot {
        public static void main(String[] args) {
            Scanner sc = new Scanner(System.in);
            int n = sc.nextInt();
            int myId = sc.nextInt();
            while (sc.hasNextInt()) {
                int ply = sc.nextInt();
                int cdir = sc.nextInt();
                sc.nextInt(); // ccoord
                int block = sc.nextInt();
                int pdir = sc.nextInt();
                int pcoord = sc.nextInt();
                for (int i = 0; i < 5; i++) sc.nextInt(); // oppResult..myDroppedClueDir
                for (int i = 0; i < 2 * n; i++) sc.nextInt();
                String[] rows = new String[n];
                for (int i = 0; i < n; i++) rows[i] = sc.next();
                int count = sc.nextInt();
                int[][] legal = new int[count][2];
                for (int i = 0; i < count; i++) {
                    legal[i][0] = sc.nextInt();
                    legal[i][1] = sc.nextInt();
                }

                // Stress long legal games: prefer shielded hits and slow spread before winning.
                int bx = legal[0][0], by = legal[0][1];
                char bdir = (cdir == 0) ? 'V' : 'H';
                int bestRank = Integer.MIN_VALUE;
                for (int[] c : legal) {
                    int x = c[0], y = c[1];
                    char ch = rows[y].charAt(x);
                    boolean sh = block == 1 || (pdir == 0 && y == pcoord) || (pdir == 1 && x == pcoord);
                    int rank = 0;
                    if (sh && (ch == 'E' || ch == 'c' || ch == 'C')) rank = 1000;
                    else if (!sh && (ch == 'E' || ch == 'c')) rank = 500;
                    else if (ch == '.') {
                        int rMine = 0, cMine = 0;
                        for (int k = 0; k < n; k++) {
                            if ("MV12L".indexOf(rows[y].charAt(k)) >= 0) rMine++;
                            if ("MV12L".indexOf(rows[k].charAt(x)) >= 0) cMine++;
                        }
                        // Avoid completing a line early to stretch the game length.
                        rank = 200 - 40 * Math.max(rMine, cMine) + ((x * 7 + y * 13 + ply + myId) % 11);
                    } else if (ch == 'C') {
                        rank = 300;
                    }
                    if (rank > bestRank) {
                        bestRank = rank;
                        bx = x;
                        by = y;
                    }
                }
                System.out.println(bx + " " + by + " " + bdir + " ply" + ply);
                System.out.flush();
            }
        }
    }

    public static class BackslashQuoteMessageBot {
        public static void main(String[] args) {
            Scanner sc = new Scanner(System.in);
            int n = sc.nextInt();
            sc.nextInt();
            while (sc.hasNextInt()) {
                for (int i = 0; i < 11; i++) sc.nextInt();
                for (int i = 0; i < 2 * n; i++) sc.nextInt();
                for (int i = 0; i < n; i++) sc.next();
                int count = sc.nextInt();
                int fx = 0, fy = 0;
                for (int i = 0; i < count; i++) {
                    int vx = sc.nextInt();
                    int vy = sc.nextInt();
                    if (i == 0) { fx = vx; fy = vy; }
                }
                System.out.println(fx + " " + fy + " H it\\'s my move");
                System.out.flush();
            }
        }
    }

    public static class LongMessageBot {
        public static void main(String[] args) {
            Scanner sc = new Scanner(System.in);
            int n = sc.nextInt();
            sc.nextInt();
            while (sc.hasNextInt()) {
                for (int i = 0; i < 11; i++) sc.nextInt();
                for (int i = 0; i < 2 * n; i++) sc.nextInt();
                for (int i = 0; i < n; i++) sc.next();
                int count = sc.nextInt();
                int fx = 0, fy = 0;
                for (int i = 0; i < count; i++) {
                    int vx = sc.nextInt();
                    int vy = sc.nextInt();
                    if (i == 0) { fx = vx; fy = vy; }
                }
                System.out.println(fx + " " + fy + " H forcing column 3 for the capture");
                System.out.flush();
            }
        }
    }

    public static class TimeoutBot {
        public static void main(String[] args) throws Exception {
            new CountDownLatch(1).await();
        }
    }

    @Test
    void backslashApostropheMessageNeverEmitsBackslashQuoteInViewData() {
        MultiplayerGameRunner runner = new MultiplayerGameRunner();
        runner.setLeagueLevel(1);
        runner.addAgent(BackslashQuoteMessageBot.class, "MsgP0");
        runner.addAgent(FirstLegalBot.class, "GoodP1");
        GameResult res = runner.simulate();
        assertNull(res.failCause);
        boolean sawNormalized = false;
        for (String frame : res.views) {
            int brace = frame.indexOf('{');
            if (brace < 0) continue;
            JsonObject obj = JsonParser.parseString(frame.substring(brace)).getAsJsonObject();
            JsonElement em = obj.get("entitymodule");
            if (em != null && em.isJsonPrimitive()) {
                String cmds = em.getAsString();
                assertFalse(cmds.contains("\\\\'"), "Decoded entitymodule contained double-backslash-quote hazard");
                assertFalse(cmds.contains("\"it/\\'s my move\""), "Viewer message should not be wrapped in quotation marks");
                if (cmds.contains("it/\\'s my move")) sawNormalized = true;
            }
        }
        assertTrue(sawNormalized, "Expected normalized message in decoded entitymodule commands");
    }

    @Test
    void fullLengthMessageWrapsOntoMultipleLinesWithoutQuotes() {
        String wrapped = ViewerController.wrapMessage("forcing column 3 for the capture");
        assertEquals("forcing column 3\nfor the capture", wrapped);
        String wide = ViewerController.wrapMessage("WWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWW");
        assertTrue(wide.contains("\n"), "Expected wide unbroken 32-char message to hard-wrap");
        for (String line : wide.split("\n")) {
            assertTrue(line.length() <= 12, "Wide line exceeded safe width: " + line);
        }

        MultiplayerGameRunner runner = new MultiplayerGameRunner();
        runner.setLeagueLevel(1);
        runner.addAgent(LongMessageBot.class, "VeryLongCodinGamerNickname");
        runner.addAgent(FirstLegalBot.class, "AnotherLongNickname123");
        GameResult res = runner.simulate();
        assertNull(res.failCause);
        boolean sawWrapped = false;
        for (String frame : res.views) {
            if (frame.contains("forcing column 3\\nfor the capture")
                || frame.contains("forcing column 3\\\\nfor the capture")) {
                sawWrapped = true;
            }
        }
        assertTrue(sawWrapped, "Expected wrapped 32-char message in viewer frames");
    }

    @Test
    void timeoutDisqualificationAwardsWinToOpponent() {
        MultiplayerGameRunner runner = new MultiplayerGameRunner();
        runner.setLeagueLevel(1);
        runner.addAgent(TimeoutBot.class, "SlowP0");
        runner.addAgent(FirstLegalBot.class, "FastP1");
        GameResult res = runner.simulate();
        assertNull(res.failCause);
        assertEquals(-1, res.scores.get(0));
        assertEquals(1, res.scores.get(1));
    }

    @Test
    void bothLeagueBossMatchesFinishCleanly() {
        for (int league : new int[] { 1, 2 }) {
            String boss = (league == 1) ? "config/level1/Boss.py" : "config/level2/Boss.py";
            Assumptions.assumeTrue(Files.exists(Path.of(boss)), "Boss script omitted from public referee repo: " + boss);
            MultiplayerGameRunner runner = new MultiplayerGameRunner();
            runner.setLeagueLevel(league);
            runner.addAgent("python3 " + boss, "BlueBoss");
            runner.addAgent("python3 " + boss, "RedBoss");
            GameResult res = runner.simulate();

            assertNull(res.failCause, "League " + league + " failed: " + res.failCause);
            int s0 = res.scores.get(0);
            int s1 = res.scores.get(1);
            assertTrue((s0 == 1 && s1 == 0) || (s0 == 0 && s1 == 1) || (s0 == 0 && s1 == 0),
                "Unexpected scores: " + res.scores);
            if (s0 != s1) {
                boolean hasWinSummary = res.summaries.stream()
                    .anyMatch(s -> s != null && (s.contains("wins by completing Row ")
                        || s.contains("wins by completing Col ")
                        || s.contains("wins by Immobilization!")));
                assertTrue(hasWinSummary, "Expected updated console win summary in league " + league);
            }
            assertNoQuotaWarnings(res);
        }
    }

    @Test
    void disqualificationScoresSurviveOnEndForBothSeats() {
        // Player 0 malformed output -> P0 = -1, P1 = 1
        MultiplayerGameRunner r0 = new MultiplayerGameRunner();
        r0.setLeagueLevel(1);
        r0.addAgent(BadOutputBot.class, "BadP0");
        r0.addAgent(FirstLegalBot.class, "GoodP1");
        GameResult res0 = r0.simulate();
        assertNull(res0.failCause);
        assertEquals(-1, res0.scores.get(0));
        assertEquals(1, res0.scores.get(1));

        // Player 1 illegal Turn-1 attack on P0 opening -> P0 = 1, P1 = -1
        MultiplayerGameRunner r1 = new MultiplayerGameRunner();
        r1.setLeagueLevel(2);
        r1.addAgent(FirstLegalBot.class, "GoodP0");
        r1.addAgent(IllegalTurn1Bot.class, "BadP1");
        GameResult res1 = r1.simulate();
        assertNull(res1.failCause);
        assertEquals(1, res1.scores.get(0));
        assertEquals(-1, res1.scores.get(1));
    }

    @Test
    void longSixBySixStressGameStaysWellBelowViewDataSoftQuota() {
        MultiplayerGameRunner runner = new MultiplayerGameRunner();
        runner.setLeagueLevel(2);
        runner.addAgent(LongShieldHitBot.class, "Stretch0");
        runner.addAgent(LongShieldHitBot.class, "Stretch1");
        GameResult res = runner.simulate();

        assertNull(res.failCause, "Stress game failed: " + res.failCause);
        long totalViewChars = res.views.stream().mapToLong(String::length).sum();
        int frames = res.views.size();
        assertTrue(frames >= 40, "Expected long stress game, got frames=" + frames);
        // Project worst-case 433 frames from measured average delta frame size (excluding init frame 0).
        long initChars = res.views.get(0).length();
        long deltaChars = totalViewChars - initChars;
        double avgDelta = deltaChars / (double) Math.max(1, frames - 1);
        long projected433 = initChars + Math.round(avgDelta * 432);
        System.out.printf("VIEW_QUOTA_METRIC frames=%d init=%d total=%d avgDelta=%.1f projected433=%d%n",
            frames, initChars, totalViewChars, avgDelta, projected433);

        assertTrue(totalViewChars < 524_288, "Actual viewData exceeded 512 KiB: " + totalViewChars);
        assertTrue(projected433 < 524_288,
            "Projected 433-frame viewData (" + projected433 + ", init=" + initChars
                + ", avgDelta=" + String.format("%.1f", avgDelta) + ") exceeded 512 KiB");
        String lastView = res.views.get(res.views.size() - 1);
        assertTrue(lastView.contains("endScreen") && lastView.contains("logo.png"),
            "Expected EndScreenModule payload with logo.png in final view frame");
        assertNoQuotaWarnings(res);
    }

    private static void assertNoQuotaWarnings(GameResult res) {
        List<String> refErrs = res.errors.get("referee");
        if (refErrs != null) {
            for (String line : refErrs) {
                if (line != null && (line.contains("too long") || line.contains("summary is full")
                    || line.contains("view data") || line.contains("Warning:"))) {
                    fail("SDK quota warning emitted: " + line);
                }
            }
        }
    }
}
