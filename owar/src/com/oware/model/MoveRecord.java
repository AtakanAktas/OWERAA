package com.oware.model;

/**
 * Immutable record of a completed turn, shown in the Move History JTable and persisted.
 */
public final class MoveRecord {
    private final int turnNumber;
    private final String playerId;
    private final String playerName;
    private final int pitIndex;
    private final int seedsSown;
    private final int seedsCaptured;

    public MoveRecord(int turnNumber, String playerId, String playerName,
                      int pitIndex, int seedsSown, int seedsCaptured) {
        if (turnNumber < 1) {
            throw new IllegalArgumentException("Turn number must be >= 1.");
        }
        if (playerId == null || playerId.trim().isEmpty()) {
            throw new IllegalArgumentException("Player ID cannot be empty.");
        }
        if (playerName == null || playerName.trim().isEmpty()) {
            throw new IllegalArgumentException("Player name cannot be empty.");
        }
        if (pitIndex < 0 || pitIndex >= Board.TOTAL_PITS) {
            throw new IllegalArgumentException("Pit index out of range: " + pitIndex);
        }
        if (seedsSown < 1) {
            throw new IllegalArgumentException("Seeds sown must be >= 1.");
        }
        if (seedsCaptured < 0) {
            throw new IllegalArgumentException("Seeds captured cannot be negative.");
        }
        this.turnNumber = turnNumber;
        this.playerId = playerId;
        this.playerName = playerName;
        this.pitIndex = pitIndex;
        this.seedsSown = seedsSown;
        this.seedsCaptured = seedsCaptured;
    }

    public int getTurnNumber() { return turnNumber; }
    public String getPlayerId() { return playerId; }
    public String getPlayerName() { return playerName; }
    public int getPitIndex() { return pitIndex; }
    public int getSeedsSown() { return seedsSown; }
    public int getSeedsCaptured() { return seedsCaptured; }
}