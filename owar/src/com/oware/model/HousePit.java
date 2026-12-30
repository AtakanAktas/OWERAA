package com.oware.model;

/**
 * Playable pit on the board (indices 0..11).
 */
public class HousePit extends Pit {
    private final int pitIndex;

    public HousePit(int pitIndex, int ownerSide, int initialSeeds) {
        super(ownerSide, initialSeeds);
        if (pitIndex < 0 || pitIndex >= Board.TOTAL_PITS) {
            throw new IllegalArgumentException("Pit index out of range: " + pitIndex);
        }
        this.pitIndex = pitIndex;
    }

    public int getPitIndex() {
        return pitIndex;
    }

    public int takeAllSeeds() {
        int current = getSeeds();
        setSeeds(0);
        return current;
    }

    @Override
    public boolean canSow() {
        return getSeeds() > 0;
    }

    @Override
    public String getLabel() {
        return "#" + (pitIndex + 1);
    }

    @Override
    public String getKind() {
        return "House";
    }

    @Override
    public int clearForEndgame() {
        return takeAllSeeds();
    }
}