package com.oware.model;

/**
 * Scoring bank for a player. Stores cannot be sown from and retain seeds at endgame.
 */
public class StorePit extends Pit {
    public StorePit(int ownerSide, int initialSeeds) {
        super(ownerSide, initialSeeds);
    }

    @Override
    public boolean canSow() {
        return false;
    }

    @Override
    public String getLabel() {
        return "Store P" + (getOwnerSide() + 1);
    }

    @Override
    public String getKind() {
        return "Store";
    }

    @Override
    public int clearForEndgame() {
        return 0;
    }
}
