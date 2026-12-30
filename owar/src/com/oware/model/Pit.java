package com.oware.model;

/**
 * Abstract domain superclass representing any seed container on an Owari board.
 */
public abstract class Pit {
    private final int ownerSide; // 0 = South (P1), 1 = North (P2)
    private int seeds;

    protected Pit(int ownerSide, int initialSeeds) {
        if (ownerSide != 0 && ownerSide != 1) {
            throw new IllegalArgumentException("Owner side must be 0 or 1.");
        }
        if (initialSeeds < 0) {
            throw new IllegalArgumentException("Initial seed count cannot be negative: " + initialSeeds);
        }
        this.ownerSide = ownerSide;
        this.seeds = initialSeeds;
    }

    public int getOwnerSide() {
        return ownerSide;
    }

    public int getSeeds() {
        return seeds;
    }

    public void setSeeds(int seeds) {
        if (seeds < 0) {
            throw new IllegalArgumentException("Seed count cannot be negative: " + seeds);
        }
        this.seeds = seeds;
    }

    public void addSeeds(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Cannot add negative seeds: " + amount);
        }
        this.seeds += amount;
    }

    public abstract boolean canSow();

    public abstract String getLabel();

    public abstract String getKind();

    /**
     * Removes and returns seeds that should be swept to the owner's store at endgame.
     */
    public abstract int clearForEndgame();
}
