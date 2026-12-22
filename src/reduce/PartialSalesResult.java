package com.example.efood.reduce;

import java.io.Serializable;
import java.util.Map;

public class PartialSalesResult implements Serializable {

    private final String mapID;
    private Map<String, Map<String, Integer>> salesPerRequestId;

    public PartialSalesResult(String mapID, Map<String, Map<String, Integer>> salesPerRequestId) {
        this.mapID = mapID;
        this.salesPerRequestId = salesPerRequestId;
    }


    public String getMapID() {
        return mapID;
    }

    public Map<String, Map<String, Integer>> getSalesPerRequestId() {
        return salesPerRequestId;
    }
}

