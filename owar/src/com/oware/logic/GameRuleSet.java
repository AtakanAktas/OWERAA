package com.oware.logic;

import com.oware.model.Board;

/**
 * Application-defined interface for interchangeable Owari/Oware rule sets.
 */
public interface GameRuleSet {
    String getRuleId();
    String getDisplayName();
    boolean isMoveLegal(Board board, int playerSide, int pitIndex);
    boolean hasAnyLegalMove(Board board, int playerSide);
    int applyMove(Board board, int playerSide, int pitIndex);
    void collectRemainingSeeds(Board board);
}