
package com.example.efood.reduce;

import com.example.efood.Response;
import com.example.efood.model.Store;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.*;

public class ReducerServer {

    private final int port = 6000;

    public final Map<String, Integer> expectedParts = new HashMap<>();
    public final Map<String, List<List<Store>>> receivedData = new HashMap<>();
    public final Map<String, List<PartialSalesResult>> receivedSalesData = new HashMap<>();
    public final Map<String, Object> mapLocks = new HashMap<>();
    private final Map<String, Set<String>> processedRequestIdsPerMap = new HashMap<>();

    public void start() {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Reducer listening on port " + port);

            while (true) {
                Socket socket = serverSocket.accept();
                new Thread(new ReducerHandler(socket, this)).start();
            }

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public Response ReduceSearch(String mapID) throws InterruptedException {
        Object lock;

        synchronized (mapLocks) {
            mapLocks.putIfAbsent(mapID, new Object());
            lock = mapLocks.get(mapID);
        }

        while (true) {
            synchronized (lock) {
                boolean ready;
                synchronized (expectedParts) {
                    ready = expectedParts.containsKey(mapID);
                }
                synchronized (receivedData) {
                    ready = ready && receivedData.containsKey(mapID)
                            && receivedData.get(mapID).size() >= expectedParts.get(mapID);
                }

                if (ready) break;
                lock.wait();
            }
        }

        List<List<Store>> allParts;
        synchronized (receivedData) {
            allParts = receivedData.remove(mapID);
        }
        synchronized (expectedParts) {
            expectedParts.remove(mapID);
        }
        synchronized (mapLocks) {
            mapLocks.remove(mapID);
        }

        Map<String, Store> uniqueStores = new HashMap<>();
        for (List<Store> part : allParts) {
            for (Store s : part) {
                uniqueStores.putIfAbsent(s.getStoreName(), s);
            }
        }

        return new Response(true, "Search results combined", new ArrayList<>(uniqueStores.values()));
    }

    public Response ReduceSales(String mapID) throws InterruptedException {
        Object lock;

        synchronized (mapLocks) {
            mapLocks.putIfAbsent(mapID, new Object());
            lock = mapLocks.get(mapID);
        }

        while (true) {
            synchronized (lock) {
                boolean ready;
                synchronized (expectedParts) {
                    ready = expectedParts.containsKey(mapID);
                }
                synchronized (receivedSalesData) {
                    ready = ready &&
                            receivedSalesData.containsKey(mapID) &&
                            receivedSalesData.get(mapID).size() >= expectedParts.get(mapID);
                }

                if (ready) break;
                lock.wait();
            }
        }

        List<PartialSalesResult> allParts;
        synchronized (receivedSalesData) {
            allParts = receivedSalesData.remove(mapID);
        }
        synchronized (expectedParts) {
            expectedParts.remove(mapID);
        }
        synchronized (mapLocks) {
            mapLocks.remove(mapID);
        }

        Map<String, Integer> merged = new HashMap<>();
        Set<String> seenRequestIds = new HashSet<>();

        for (PartialSalesResult part : allParts) {
            for (Map.Entry<String, Map<String, Integer>> entry : part.getSalesPerRequestId().entrySet()) {
                String reqId = entry.getKey();

                if (seenRequestIds.contains(reqId)) {
                    System.out.println("Request ID " + reqId + " already processed.");
                    continue;
                }
                seenRequestIds.add(reqId);


                Map<String, Integer> storeSales = entry.getValue();
                for (Map.Entry<String, Integer> storeEntry : storeSales.entrySet()) {
                    System.out.println(storeEntry.getKey() + " " + storeEntry.getValue());
                    merged.merge(storeEntry.getKey(), storeEntry.getValue(), Integer::sum);
                }
            }
        }

        return new Response(true, "Sales results combined", merged);
    }


    public static void main(String[] args) {
        new ReducerServer().start();
    }
}
