package com.oware.model;

/**
 * Encapsulated domain model for a human Owari player.
 */
public class Player {
    private final String id;
    private String name;
    private final int side; // 0 = South, 1 = North

    public Player(String id, String name, int side) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Player ID cannot be empty.");
        }
        if (side != 0 && side != 1) {
            throw new IllegalArgumentException("Player side must be 0 or 1.");
        }
        this.id = id.trim();
        setName(name);
        this.side = side;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public final void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Player name cannot be empty.");
        }
        this.name = name.trim();
    }

    public int getSide() {
        return side;
    }
}