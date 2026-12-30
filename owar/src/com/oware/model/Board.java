package com.oware.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Owari board composed of 12 HousePit objects and 2 StorePit objects.
 * Player 0 (South/Bottom): pits 0..5 (left to right)
 * Player 1 (North/Top):    pits 6..11 (right to left)
 */
public class Board {
    public static final int PITS_PER_PLAYER = 6;
    public static final int TOTAL_PITS = 12;
    public static final int INITIAL_SEEDS = 4;
    public static final int TOTAL_SEEDS = TOTAL_PITS * INITIAL_SEEDS; // 48

    private final HousePit[] houses;
    private final StorePit[] stores;
    private final List<Pit> allPits;

    public Board() {
        this.houses = new HousePit[TOTAL_PITS];
        this.stores = new StorePit[2];
        List<Pit> combined = new ArrayList<>(TOTAL_PITS + 2);

        for (int i = 0; i < TOTAL_PITS; i++) {
            int owner = i / PITS_PER_PLAYER;
            houses[i] = new HousePit(i, owner, INITIAL_SEEDS);
            combined.add(houses[i]);
        }
        for (int side = 0; side < 2; side++) {
            stores[side] = new StorePit(side, 0);
            combined.add(stores[side]);
        }
        this.allPits = Collections.unmodifiableList(combined);
    }

    /** Copy constructor for safe validation and rule simulation. */
    public Board(Board other) {
        if (other == null) {
            throw new IllegalArgumentException("Board to copy cannot be null.");
        }
        this.houses = new HousePit[TOTAL_PITS];
        this.stores = new StorePit[2];
        List<Pit> combined = new ArrayList<>(TOTAL_PITS + 2);

        for (int i = 0; i < TOTAL_PITS; i++) {
            HousePit src = other.houses[i];
            houses[i] = new HousePit(src.getPitIndex(), src.getOwnerSide(), src.getSeeds());
            combined.add(houses[i]);
        }
        for (int side = 0; side < 2; side++) {
            stores[side] = new StorePit(side, other.stores[side].getSeeds());
            combined.add(stores[side]);
        }
        this.allPits = Collections.unmodifiableList(combined);
    }

    public Board(int[] pitSeeds, int[] storeSeeds) {
        if (pitSeeds == null || pitSeeds.length != TOTAL_PITS) {
            throw new IllegalArgumentException("Board must have exactly 12 house pits.");
        }
        if (storeSeeds == null || storeSeeds.length != 2) {
            throw new IllegalArgumentException("Board must have exactly 2 stores.");
        }
        this.houses = new HousePit[TOTAL_PITS];
        this.stores = new StorePit[2];
        List<Pit> combined = new ArrayList<>(TOTAL_PITS + 2);

        for (int i = 0; i < TOTAL_PITS; i++) {
            int owner = i / PITS_PER_PLAYER;
            houses[i] = new HousePit(i, owner, pitSeeds[i]);
            combined.add(houses[i]);
        }
        for (int side = 0; side < 2; side++) {
            stores[side] = new StorePit(side, storeSeeds[side]);
            combined.add(stores[side]);
        }
        this.allPits = Collections.unmodifiableList(combined);
    }

    public HousePit getHouse(int pitIndex) {
        validatePitIndex(pitIndex);
        return houses[pitIndex];
    }

    public StorePit getStorePit(int playerSide) {
        validateSide(playerSide);
        return stores[playerSide];
    }

    /** Unmodifiable view containing all HousePits and StorePits as Pit references. */
    public List<Pit> getAllPits() {
        return allPits;
    }

    public int getSeeds(int pitIndex) {
        return getHouse(pitIndex).getSeeds();
    }

    public void setSeeds(int pitIndex, int count) {
        getHouse(pitIndex).setSeeds(count);
    }

    public int getStore(int playerSide) {
        return getStorePit(playerSide).getSeeds();
    }

    public void addToStore(int playerSide, int amount) {
        getStorePit(playerSide).addSeeds(amount);
    }

    public int[] getPitsSnapshot() {
        int[] snap = new int[TOTAL_PITS];
        for (int i = 0; i < TOTAL_PITS; i++) {
            snap[i] = houses[i].getSeeds();
        }
        return snap;
    }

    public int[] getStoresSnapshot() {
        return new int[]{stores[0].getSeeds(), stores[1].getSeeds()};
    }

    public int getSideTotal(int playerSide) {
        validateSide(playerSide);
        int start = playerSide * PITS_PER_PLAYER;
        int sum = 0;
        for (int i = start; i < start + PITS_PER_PLAYER; i++) {
            sum += houses[i].getSeeds();
        }
        return sum;
    }

    public boolean isPitOwnedBy(int pitIndex, int playerSide) {
        validatePitIndex(pitIndex);
        validateSide(playerSide);
        return houses[pitIndex].getOwnerSide() == playerSide;
    }

    /** Sums seeds polymorphically across all Pit subclasses. */
    public int totalSeedsInGame() {
        int sum = 0;
        for (Pit pit : allPits) {
            sum += pit.getSeeds();
        }
        return sum;
    }

    private void validatePitIndex(int index) {
        if (index < 0 || index >= TOTAL_PITS) {
            throw new IllegalArgumentException("Invalid pit index: " + index);
        }
    }

    private void validateSide(int side) {
        if (side != 0 && side != 1) {
            throw new IllegalArgumentException("Invalid player side: " + side);
        }
    }
}