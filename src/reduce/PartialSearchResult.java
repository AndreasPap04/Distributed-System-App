package com.example.efood.reduce;

import com.example.efood.model.Store;

import java.io.Serializable;
import java.util.List;

public class PartialSearchResult implements Serializable {

    private final String mapID;
    private final List<Store> stores;

    public PartialSearchResult(String mapID, List<Store> stores) {
        this.mapID = mapID;
        this.stores = stores;
    }

    public String getMapID() {
        return mapID;
    }

    public List<Store> getStores() {
        return stores;
    }
}

