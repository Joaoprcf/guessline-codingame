package com.codingame.game;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import com.codingame.game.MoveParser.ParsedMove;

class MoveParserTest {
    @Test
    void parsesValidMovesAndSanitizesMessages() {
        ParsedMove m1 = MoveParser.parse("2 3 H", 6);
        assertTrue(m1.valid());
        assertEquals(2, m1.x());
        assertEquals(3, m1.y());
        assertEquals(GameEngine.DIR_ROW, m1.dir());
        assertEquals("", m1.message());

        ParsedMove m2 = MoveParser.parse("  0\t5  V   hello   world!\r", 6);
        assertTrue(m2.valid());
        assertEquals(0, m2.x());
        assertEquals(5, m2.y());
        assertEquals(GameEngine.DIR_COL, m2.dir());
        assertEquals("hello world!", m2.message());

        // Strips '$' tokens ($0/$9), normalizes '\\' to '/', strips non-ASCII/control chars, caps at 32 chars.
        ParsedMove m3 = MoveParser.parse("1 1 H $0 attack\u0007\u0080 $9 12345678901234567890123456789012345", 6);
        assertTrue(m3.valid());
        assertFalse(m3.message().contains("$"));
        assertTrue(m3.message().length() <= MoveParser.MAX_MESSAGE_LENGTH);

        // Regression for SDK CommandParser backslash-apostrophe hazard (H1).
        ParsedMove m4 = MoveParser.parse("0 0 H it\\'s my \\\"move\\\"", 6);
        assertTrue(m4.valid());
        assertFalse(m4.message().contains("\\"));
        assertEquals("it/'s my /\"move/\"", m4.message());
    }

    @Test
    void rejectsMalformedOversizedAndOutOfBoundsOutputsWithoutThrowing() {
        String[] badInputs = {
            null,
            "",
            "   \t  ",
            "0",
            "0 1",
            "0 1 h",
            "0 1 v",
            "0 1 0",
            "-1 0 H",
            "6 0 H",
            "0 6 V",
            "4 0 H",
            "a b H",
            "999999999999 0 H",
            "0 0 H" + "x".repeat(300),
            "\u0080".repeat(9999),
            "0\u0000 1 H"
        };
        for (String raw : badInputs) {
            ParsedMove res = MoveParser.parse(raw, 4);
            assertFalse(res.valid(), "Expected invalid for input len=" + (raw == null ? -1 : raw.length()));
            assertNotNull(res.error());
        }
    }
}
