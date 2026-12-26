package com.codingame.game;

public final class MoveParser {
    public static final int MAX_LINE_LENGTH = 256;
    public static final int MAX_MESSAGE_LENGTH = 32;

    public record ParsedMove(boolean valid, int x, int y, int dir, String message, String error) {
        public static ParsedMove ok(int x, int y, int dir, String message) {
            return new ParsedMove(true, x, y, dir, message, null);
        }

        public static ParsedMove fail(String error) {
            return new ParsedMove(false, -1, -1, GameEngine.DIR_NONE, "", error);
        }
    }

    private MoveParser() {}

    public static ParsedMove parse(String rawLine, int boardSize) {
        if (rawLine == null) {
            return ParsedMove.fail("Empty output");
        }
        if (rawLine.endsWith("\r")) {
            rawLine = rawLine.substring(0, rawLine.length() - 1);
        }
        if (rawLine.length() > MAX_LINE_LENGTH) {
            return ParsedMove.fail("Output exceeds " + MAX_LINE_LENGTH + " characters");
        }

        int len = rawLine.length();
        int pos = skipSpaces(rawLine, 0, len);
        if (pos >= len) {
            return ParsedMove.fail("Empty output");
        }

        int xEnd = nextSpace(rawLine, pos, len);
        String xTok = rawLine.substring(pos, xEnd);
        pos = skipSpaces(rawLine, xEnd, len);

        if (pos >= len) {
            return ParsedMove.fail("Expected 'x y H|V', missing y and direction");
        }
        int yEnd = nextSpace(rawLine, pos, len);
        String yTok = rawLine.substring(pos, yEnd);
        pos = skipSpaces(rawLine, yEnd, len);

        if (pos >= len) {
            return ParsedMove.fail("Expected 'x y H|V', missing direction");
        }
        int dirEnd = nextSpace(rawLine, pos, len);
        String dirTok = rawLine.substring(pos, dirEnd);

        int x = parseCoord(xTok, boardSize);
        if (x < 0) {
            return ParsedMove.fail("Invalid x coordinate (expected 0.." + (boardSize - 1) + ")");
        }
        int y = parseCoord(yTok, boardSize);
        if (y < 0) {
            return ParsedMove.fail("Invalid y coordinate (expected 0.." + (boardSize - 1) + ")");
        }

        int dir;
        if ("H".equals(dirTok)) {
            dir = GameEngine.DIR_ROW;
        } else if ("V".equals(dirTok)) {
            dir = GameEngine.DIR_COL;
        } else {
            return ParsedMove.fail("Invalid direction (expected H or V)");
        }

        String msg = "";
        int msgStart = skipSpaces(rawLine, dirEnd, len);
        if (msgStart < len) {
            msg = sanitizeMessage(rawLine.substring(msgStart));
        }
        return ParsedMove.ok(x, y, dir, msg);
    }

    private static int skipSpaces(String s, int i, int len) {
        while (i < len && (s.charAt(i) == ' ' || s.charAt(i) == '\t')) {
            i++;
        }
        return i;
    }

    private static int nextSpace(String s, int i, int len) {
        while (i < len && s.charAt(i) != ' ' && s.charAt(i) != '\t') {
            i++;
        }
        return i;
    }

    private static int parseCoord(String token, int boardSize) {
        if (token.isEmpty() || token.length() > 3) {
            return -1;
        }
        int val = 0;
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (c < '0' || c > '9') {
                return -1;
            }
            val = val * 10 + (c - '0');
        }
        return val < boardSize ? val : -1;
    }

    public static String sanitizeMessage(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(MAX_MESSAGE_LENGTH);
        boolean prevSpace = true;
        for (int i = 0; i < raw.length() && sb.length() < MAX_MESSAGE_LENGTH; i++) {
            char c = raw.charAt(i);
            // Strip '$' (viewer player token) and replace '\\' (SDK CommandParser backslash-quote hazard).
            if (c >= 0x20 && c <= 0x7E && c != '$') {
                if (c == ' ') {
                    if (!prevSpace) {
                        sb.append(' ');
                        prevSpace = true;
                    }
                } else {
                    sb.append(c == '\\' ? '/' : c);
                    prevSpace = false;
                }
            }
        }
        int end = sb.length();
        while (end > 0 && sb.charAt(end - 1) == ' ') {
            end--;
        }
        return sb.substring(0, end);
    }
}
