package com.example.efood.reduce;

import com.example.efood.Response;
import com.example.efood.reduce.PartialSalesResult;
import com.example.efood.reduce.PartialSearchResult;
import com.example.efood.reduce.ReducerInitMessage;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.List;

public class ReducerHandler implements Runnable {

    private final Socket socket;
    private final ReducerServer reducerServer;

    public ReducerHandler(Socket socket, ReducerServer reducerServer) {
        this.socket = socket;
        this.reducerServer = reducerServer;
    }

    @Override
    public void run() {
        try (ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
             ObjectInputStream  in  = new ObjectInputStream(socket.getInputStream())) {

            Object received;
            try {
                received = in.readObject();
            } catch (EOFException | SocketException e) {
                System.err.println("Reducer: Connection lost: " + e.getClass());
                return;
            }

            /* ---------- 1. Initialisation message ---------- */
            if (received instanceof ReducerInitMessage) {
                ReducerInitMessage msg = (ReducerInitMessage) received;

                String mapID = msg.getMapID();
                int parts    = msg.getExpectedParts();

                synchronized (reducerServer.expectedParts) {
                    reducerServer.expectedParts.put(mapID, parts);
                }
                synchronized (reducerServer.mapLocks) {
                    reducerServer.mapLocks.putIfAbsent(mapID, new Object());
                }

                Response finalResponse;
                if (mapID.startsWith("search_")) {
                    finalResponse = reducerServer.ReduceSearch(mapID);
                } else if (mapID.startsWith("sales_")) {
                    finalResponse = reducerServer.ReduceSales(mapID);
                } else {
                    finalResponse = new Response(false, "Unknown mapID type: " + mapID);
                }

                out.writeObject(finalResponse);
                out.flush();

                /* ---------- 2. Partial search result ---------- */
            } else if (received instanceof PartialSearchResult) {
                PartialSearchResult part = (PartialSearchResult) received;
                String mapID = part.getMapID();

                synchronized (reducerServer.receivedData) {
                    reducerServer.receivedData
                            //now returns ArrayList<List<Store>>
                            .computeIfAbsent(mapID, k -> new ArrayList<>())
                            .add(part.getStores());
                }

                notifyWaitingReducers(mapID);

                out.writeObject(new Response(true, "Partial search received for " + mapID));
                out.flush();

                /* ---------- 3. Partial sales result ---------- */
            } else if (received instanceof PartialSalesResult) {
                PartialSalesResult part = (PartialSalesResult) received;
                String mapID = part.getMapID();

                synchronized (reducerServer.receivedSalesData) {
                    reducerServer.receivedSalesData
                            .computeIfAbsent(mapID, k -> new ArrayList<>())
                            .add(part);
                }

                notifyWaitingReducers(mapID);

                out.writeObject(new Response(true, "Partial sales received for " + mapID));
                out.flush();
            }

        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            try { socket.close(); } catch (IOException ignored) {}
        }
    }

    /** Wake up any thread that is blocked waiting for more parts of the same map-ID. */
    private void notifyWaitingReducers(String mapID) {
        synchronized (reducerServer.mapLocks) {
            reducerServer.mapLocks.putIfAbsent(mapID, new Object());
            Object lock = reducerServer.mapLocks.get(mapID);
            synchronized (lock) {
                lock.notifyAll();
            }
        }
    }
}
