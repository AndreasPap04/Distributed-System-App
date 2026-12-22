package com.example.efood.reduce;

import java.io.Serializable;

public class ReducerInitMessage implements Serializable {
    private final String mapID;
    private int expectedParts;

    public ReducerInitMessage(String mapID, int expectedParts) {
        this.mapID = mapID;
        this.expectedParts = expectedParts;
    }

    public String getMapID() {
        return mapID;
    }

    public int getExpectedParts() {
        return expectedParts;
    }
}

