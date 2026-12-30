package com.oware.logic;

import com.oware.model.*;
import com.oware.model.GameExceptions.InvalidMoveException;

import java.util.ArrayList;
import java.util.List;

/**
 * Core game orchestration layer, completely independent of Swing.
 */
public class GameService {
    private GameState state;

    public GameState getState() {
        return state;
    }

    public void setState(GameState state) {
        if (state == null) {
            throw new IllegalArgumentException("GameState cannot be null.");
        }
        this.state = state;
    }

    public GameState startNewGame(Player south, Player north, GameRuleSet rules) {
        this.state = new GameState(south, north, rules);
        this.state.setDirty(false);
        return this.state;
    }

    public MoveRecord playMove(int pitIndex) {
        if (state == null) {
            throw new InvalidMoveException("No active game.");
        }
        if (state.isGameOver()) {
            throw new InvalidMoveException("The game is already over.");
        }
        if (pitIndex < 0 || pitIndex >= Board.TOTAL_PITS) {
            throw new InvalidMoveException("Pit index out of range.");
        }

        int side = state.getCurrentSide();
        Player current = state.getCurrentPlayer();
        Board board = state.getBoard();
        GameRuleSet rules = state.getRules();

        if (!board.isPitOwnedBy(pitIndex, side)) {
            throw new InvalidMoveException("Please choose one of " + current.getName() + "'s pits.");
        }
        if (!board.getHouse(pitIndex).canSow()) {
            throw new InvalidMoveException("Cannot sow from an empty pit.");
        }
        if (!rules.isMoveLegal(board, side, pitIndex)) {
            throw new InvalidMoveException("Illegal move: opponent has no seeds, so you must feed them.");
        }

        int seedsSown = board.getSeeds(pitIndex);
        int captured = rules.applyMove(board, side, pitIndex);

        int turnNumber = state.getHistory().size() + 1;
        MoveRecord record = new MoveRecord(
                turnNumber, current.getId(), current.getName(), pitIndex, seedsSown, captured
        );
        state.addMoveRecord(record);
        state.setDirty(true);

        evaluateTurnAndEndConditions();
        return record;
    }

    /**
     * Safely undoes the most recent move by replaying history on a fresh board.
     */
    public MoveRecord undoLastMove() {
        if (state == null) {
            throw new InvalidMoveException("No active game.");
        }
        List<MoveRecord> history = state.getHistory();
        if (history.isEmpty()) {
            throw new InvalidMoveException("There are no moves to undo.");
        }

        MoveRecord removed = history.get(history.size() - 1);
        List<MoveRecord> remaining = new ArrayList<>(history.subList(0, history.size() - 1));
        GameRuleSet rules = state.getRules();

        Board rebuilt = new Board();
        for (int i = 0; i < remaining.size(); i++) {
            int turnSide = i % 2;
            rules.applyMove(rebuilt, turnSide, remaining.get(i).getPitIndex());
        }

        int nextSide = remaining.size() % 2;
        GameState restored = new GameState(
                rebuilt,
                state.getPlayer(0),
                state.getPlayer(1),
                rules,
                nextSide,
                false,
                -1,
                remaining
        );
        restored.setDirty(true);
        this.state = restored;
        return removed;
    }

    private void evaluateTurnAndEndConditions() {
        Board board = state.getBoard();
        GameRuleSet rules = state.getRules();

        if (board.getStore(0) >= 25 || board.getStore(1) >= 25) {
            finishGame();
            return;
        }

        int nextSide = 1 - state.getCurrentSide();
        if (!rules.hasAnyLegalMove(board, nextSide)) {
            rules.collectRemainingSeeds(board);
            finishGame();
            return;
        }

        state.setCurrentSide(nextSide);
    }

    private void finishGame() {
        Board board = state.getBoard();
        int southScore = board.getStore(0);
        int northScore = board.getStore(1);
        int winner = (southScore > northScore) ? 0 : (northScore > southScore ? 1 : -1);
        state.setGameOver(true, winner);
    }
}
