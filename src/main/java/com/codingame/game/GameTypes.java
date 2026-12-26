package com.codingame.game;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class GameTypes {
    private GameTypes() {}

    public record MoveEvent(
        int ply,
        int by,
        int x,
        int y,
        int chosenDir,
        int result,
        boolean hitShielded,
        boolean changedDir,
        int[] healedCells
    ) {}

    public record TurnObservation(
        int ply,
        int constraintDir,
        int constraintCoord,
        int block,
        int protDir,
        int protCoord,
        int oppResult,
        int oppX,
        int oppY,
        int myPrevResult,
        int myDroppedClueDir,
        int[] rawRow,
        int[] rawCol,
        String[] boardRows,
        List<int[]> legalCells
    ) {
        public List<String> toInputLines() {
            int n = rawRow.length;
            List<String> lines = new ArrayList<>(6 + n + legalCells.size());
            lines.add(ply + " " + constraintDir + " " + constraintCoord + " "
                + block + " " + protDir + " " + protCoord);
            lines.add(oppResult + " " + oppX + " " + oppY);
            lines.add(myPrevResult + " " + myDroppedClueDir);
            lines.add(joinInts(rawRow));
            lines.add(joinInts(rawCol));
            lines.addAll(Arrays.asList(boardRows));
            lines.add(Integer.toString(legalCells.size()));
            for (int[] cell : legalCells) {
                lines.add(cell[0] + " " + cell[1]);
            }
            return lines;
        }

        private static String joinInts(int[] arr) {
            StringBuilder sb = new StringBuilder(arr.length * 3);
            for (int i = 0; i < arr.length; i++) {
                if (i > 0) sb.append(' ');
                sb.append(arr[i]);
            }
            return sb.toString();
        }
    }
}
