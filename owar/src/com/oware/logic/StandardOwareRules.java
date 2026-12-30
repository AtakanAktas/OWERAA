package com.oware.logic;

import com.oware.model.Board;
import com.oware.model.GameExceptions.InvalidMoveException;
import com.oware.model.Pit;

/**
 * Official Abapa Owari/Oware rules:
 * - Counter-clockwise sowing, skipping the starting pit when sowing 12+ seeds.
 * - Capture consecutive opponent pits ending with 2 or 3 seeds.
 * - Grand Slam protection: capturing all opponent seeds forfeits the capture.
 * - Must-feed rule: if the opponent has 0 seeds, you must feed them if possible.
 */
public class StandardOwareRules implements GameRuleSet {
    public static final String ID = "STANDARD";

    @Override
    public String getRuleId() {
        return ID;
    }

    @Override
    public String getDisplayName() {
        return "Standard (Grand Slam Protected + Must Feed)";
    }

    @Override
    public boolean isMoveLegal(Board board, int playerSide, int pitIndex) {
        if (pitIndex < 0 || pitIndex >= Board.TOTAL_PITS) return false;
        if (!board.isPitOwnedBy(pitIndex, playerSide)) return false;
        if (!board.getHouse(pitIndex).canSow()) return false;

        int opponent = 1 - playerSide;
        if (board.getSideTotal(opponent) == 0) {
            Board sim = new Board(board);
            sowOnly(sim, pitIndex);
            return sim.getSideTotal(opponent) > 0;
        }
        return true;
    }

    @Override
    public boolean hasAnyLegalMove(Board board, int playerSide) {
        int start = playerSide * Board.PITS_PER_PLAYER;
        for (int i = start; i < start + Board.PITS_PER_PLAYER; i++) {
            if (isMoveLegal(board, playerSide, i)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public int applyMove(Board board, int playerSide, int pitIndex) {
        if (!isMoveLegal(board, playerSide, pitIndex)) {
            throw new InvalidMoveException("Illegal move for pit #" + (pitIndex + 1) + ".");
        }

        int opponent = 1 - playerSide;
        int lastPit = sowOnly(board, pitIndex);

        // Simulate capture first to enforce Grand Slam protection.
        Board afterCapture = new Board(board);
        int captured = 0;
        int pos = lastPit;
        while (afterCapture.isPitOwnedBy(pos, opponent)) {
            int count = afterCapture.getSeeds(pos);
            if (count == 2 || count == 3) {
                captured += count;
                afterCapture.setSeeds(pos, 0);
                pos = (pos - 1 + Board.TOTAL_PITS) % Board.TOTAL_PITS;
            } else {
                break;
            }
        }

        if (captured > 0 && afterCapture.getSideTotal(opponent) == 0) {
            return 0; // Grand Slam: keep sown seeds, forfeit capture.
        }

        if (captured > 0) {
            int[] snap = afterCapture.getPitsSnapshot();
            for (int i = 0; i < Board.TOTAL_PITS; i++) {
                board.setSeeds(i, snap[i]);
            }
            board.addToStore(playerSide, captured);
        }
        return captured;
    }

    @Override
    public void collectRemainingSeeds(Board board) {
        for (Pit pit : board.getAllPits()) {
            int harvested = pit.clearForEndgame();
            if (harvested > 0) {
                board.addToStore(pit.getOwnerSide(), harvested);
            }
        }
    }

    private int sowOnly(Board board, int pitIndex) {
        int seeds = board.getHouse(pitIndex).takeAllSeeds();
        int current = pitIndex;
        while (seeds > 0) {
            current = (current + 1) % Board.TOTAL_PITS;
            if (current == pitIndex) continue; // Skip starting pit on full lap.
            board.getHouse(current).addSeeds(1);
            seeds--;
        }
        return current;
    }
}
