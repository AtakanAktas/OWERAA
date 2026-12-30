package com.oware.logic;

import com.oware.model.Board;
import com.oware.model.GameExceptions.InvalidMoveException;
import com.oware.model.Pit;

/**
 * Second GameRuleSet implementation for casual/relaxed Owari:
 * - Counter-clockwise sowing, skipping the starting pit when sowing 12+ seeds.
 * - Capture consecutive opponent pits ending with 2 or 3 seeds.
 * - Grand Slam IS allowed (capturing all opponent seeds is permitted).
 * - Must-feed rule is NOT enforced (any non-empty owned pit is legal).
 */
public class RelaxedOwareRules implements GameRuleSet {
    public static final String ID = "RELAXED";

    @Override
    public String getRuleId() {
        return ID;
    }

    @Override
    public String getDisplayName() {
        return "Relaxed (Grand Slam Allowed + Free Sowing)";
    }

    @Override
    public boolean isMoveLegal(Board board, int playerSide, int pitIndex) {
        if (pitIndex < 0 || pitIndex >= Board.TOTAL_PITS) return false;
        if (!board.isPitOwnedBy(pitIndex, playerSide)) return false;
        return board.getHouse(pitIndex).canSow();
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

        int captured = 0;
        int pos = lastPit;
        while (board.isPitOwnedBy(pos, opponent)) {
            int count = board.getSeeds(pos);
            if (count == 2 || count == 3) {
                captured += count;
                board.setSeeds(pos, 0);
                pos = (pos - 1 + Board.TOTAL_PITS) % Board.TOTAL_PITS;
            } else {
                break;
            }
        }

        if (captured > 0) {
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
            if (current == pitIndex) continue;
            board.getHouse(current).addSeeds(1);
            seeds--;
        }
        return current;
    }
}