package com.example.efood.util;

/**
 * HashUtil provides a utility method to consistently assign a store
 * to a specific worker, based on the store's name and total number of workers.
 */
public class HashUtil {

    /**
     * with a store name and the total number of workers,
     * returns a worker ID in the range [0, numWorkers - 1].
     * makes sure the same store name always maps to the same worker.
     */
    public static int getWorkerId(String storeName, int numWorkers) {
        if (storeName == null || storeName.isEmpty() || numWorkers <= 0) {
            return 0; // fallback
        }
        int hash = Math.abs(storeName.hashCode());
        return hash % numWorkers;
    }
}
