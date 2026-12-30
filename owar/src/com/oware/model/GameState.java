package com.oware.model;

import com.oware.logic.GameRuleSet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Complete game state using composition (Board, two Players, GameRuleSet, MoveRecord list).
 */
public class GameState {
    private final Board board;
    private final Player[] players;
    private final GameRuleSet rules;
    private int currentSide;
    private boolean gameOver;
    private int winnerSide; // -1 = draw or ongoing, 0 = South, 1 = North
    private final List<MoveRecord> history;
    private boolean dirty;

    public GameState(Player southPlayer, Player northPlayer, GameRuleSet rules) {
        this(new Board(), southPlayer, northPlayer, rules, 0, false, -1, Collections.emptyList());
    }

    public GameState(Board board, Player southPlayer, Player northPlayer, GameRuleSet rules,
                     int currentSide, boolean gameOver, int winnerSide,
                     List<MoveRecord> history) {
        if (board == null) {
            throw new IllegalArgumentException("Board cannot be null.");
        }
        if (southPlayer == null || northPlayer == null) {
            throw new IllegalArgumentException("Both players are required.");
        }
        if (rules == null) {
            throw new IllegalArgumentException("GameRuleSet cannot be null.");
        }
        if (southPlayer.getSide() != 0 || northPlayer.getSide() != 1) {
            throw new IllegalArgumentException("Player sides must be 0 (South) and 1 (North).");
        }
        if (southPlayer.getId().equals(northPlayer.getId())) {
            throw new IllegalArgumentException("Player IDs must be unique.");
        }
        if (southPlayer.getName().equalsIgnoreCase(northPlayer.getName())) {
            throw new IllegalArgumentException("Player names must be different.");
        }
        if (currentSide != 0 && currentSide != 1) {
            throw new IllegalArgumentException("Invalid current side: " + currentSide);
        }
        if (winnerSide < -1 || winnerSide > 1) {
            throw new IllegalArgumentException("Invalid winner side: " + winnerSide);
        }
        if (!gameOver && winnerSide != -1) {
            throw new IllegalArgumentException("Ongoing game cannot already have a winner.");
        }

        this.board = new Board(board);
        this.players = new Player[]{southPlayer, northPlayer};
        this.rules = rules;
        this.currentSide = currentSide;
        this.gameOver = gameOver;
        this.winnerSide = winnerSide;
        this.history = new ArrayList<>();
        if (history != null) {
            this.history.addAll(history);
        }
        this.dirty = false;
    }

    public Board getBoard() { return board; }
    public Player getPlayer(int side) { return players[side]; }
    public Player getCurrentPlayer() { return players[currentSide]; }
    public GameRuleSet getRules() { return rules; }

    public int getCurrentSide() { return currentSide; }
    public void setCurrentSide(int side) {
        if (side != 0 && side != 1) {
            throw new IllegalArgumentException("Invalid side: " + side);
        }
        this.currentSide = side;
    }

    public boolean isGameOver() { return gameOver; }
    public void setGameOver(boolean gameOver, int winnerSide) {
        if (winnerSide < -1 || winnerSide > 1) {
            throw new IllegalArgumentException("Invalid winner side: " + winnerSide);
        }
        if (!gameOver && winnerSide != -1) {
            throw new IllegalArgumentException("Ongoing game cannot have a winner.");
        }
        this.gameOver = gameOver;
        this.winnerSide = winnerSide;
    }

    public int getWinnerSide() { return winnerSide; }

    public List<MoveRecord> getHistory() {
        return Collections.unmodifiableList(history);
    }

    public void addMoveRecord(MoveRecord record) {
        if (record == null) {
            throw new IllegalArgumentException("MoveRecord cannot be null.");
        }
        history.add(record);
    }

    public boolean isDirty() { return dirty; }
    public void setDirty(boolean dirty) { this.dirty = dirty; }
}