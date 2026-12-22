package com.example.efood.master;

import com.example.efood.Request;
import com.example.efood.Response;
import com.example.efood.model.Store;
import com.example.efood.reduce.ReducerInitMessage;
import com.example.efood.util.HashUtil;

import java.io.*;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.*;

/**
 * MasterClientHandler handles a single connection from either a Worker or a Client/Manager.
 *
 * - If it sees a REGISTER_WORKER message, it sets up a new Worker in the system.
 * - If it sees serialized Request objects, it processes them (e.g., BUY, SEARCH).
 * - Uses a replication map to track which workers are responsible for which stores.
 * - If a primary worker is down, it promotes the replica automatically.
 */
public class MasterClientHandler extends Thread {

    private final Socket clientSocket;
    private final Map<Integer, MasterServer.WorkerConnection> workerMap;
    private final boolean[] workerStatus; // from Day 9 heartbeat array
    private final int numWorkers;
    //maps storeName -> assigned primary and replica workers
    private static final Map<String, ReplicationPair> replicationMap = new HashMap<>();

    public MasterClientHandler(Socket clientSocket,
                               Map<Integer, MasterServer.WorkerConnection> workerMap,
                               boolean[] workerStatus, int NUM_WORKERS) {
        this.clientSocket = clientSocket;
        this.workerMap = workerMap;
        this.workerStatus = workerStatus;
        this.numWorkers = NUM_WORKERS;
    }

    @Override
    public void run() {
        try {
            //set timeout for initial detection of client type
            clientSocket.setSoTimeout(1000);

            InputStream rawStream = clientSocket.getInputStream();
            rawStream.mark(1); // Mark position in case we need to reset stream
            int peekByte = rawStream.read(); // Peek first byte

            //handle REGISTER_WORKER (text-based registration)
            if (peekByte == 'R') {
                BufferedReader rawIn = new BufferedReader(new InputStreamReader(
                        new SequenceInputStream(new ByteArrayInputStream(new byte[]{(byte) peekByte}), rawStream)
                ));
                PrintWriter rawOut = new PrintWriter(clientSocket.getOutputStream(), true);

                String firstLine = rawIn.readLine();
                if (firstLine != null && firstLine.startsWith("REGISTER_WORKER")) {
                    String[] parts = firstLine.split(" ");
                    if (parts.length != 2) {
                        rawOut.println("ERROR_INVALID_REGISTER_MESSAGE");
                        return;
                    }

                    int workerPort;
                    try {
                        workerPort = Integer.parseInt(parts[1]);
                    } catch (NumberFormatException e) {
                        rawOut.println("ERROR_INVALID_PORT");
                        return;
                    }

                    synchronized (workerStatus) {
                        int assignedId = -1;
                        int reusingId = -1;

                        for (int i = 0; i < workerStatus.length; i++) {
                            MasterServer.WorkerConnection conn = workerMap.get(i);
                            if (conn != null && conn.getPort() == workerPort) {
                                if (!workerStatus[i]) {
                                    reusingId = i; // Allow re-registration of DOWN worker
                                } else {
                                    rawOut.println("ERROR_PORT_IN_USE");
                                    return;
                                }
                            }
                            if (!workerStatus[i] && assignedId == -1) {
                                assignedId = i;
                            }
                        }

                        int finalId = (reusingId != -1) ? reusingId : assignedId;

                        if (finalId == -1) {
                            rawOut.println("FULL");
                            return;
                        }

                        synchronized (workerMap) {
                            workerMap.put(finalId, new MasterServer.WorkerConnection("localhost", workerPort));
                            workerStatus[finalId] = true;
                        }

                        rawOut.println("OK");
                        System.out.println("Registered worker on port " + workerPort);
                    }

                    return; // Registration handled, stop here
                }
            }

            //assume object-based client (Manager/Client)
            clientSocket.setSoTimeout(0); //clear timeout for ongoing object I/O

            ObjectOutputStream out = new ObjectOutputStream(clientSocket.getOutputStream());
            ObjectInputStream in = new ObjectInputStream(new SequenceInputStream(
                    new ByteArrayInputStream(new byte[]{(byte) peekByte}), rawStream
            ));

            //read the serialized Request object
            Request req = (Request) in.readObject();
            System.out.println("Master received request: " + req.getRequestType());

            //handle the request
            Response response = handleRequest(req);
            if (response == null) {
                response = new Response(false, "Null response from master.");
            }

            //send back the response
            out.writeObject(response);
            out.flush();

        } catch (SocketTimeoutException e) {
            System.err.println("Initial read timed out.");
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Error in MasterClientHandler:");
            e.printStackTrace();
        } finally {
            try {
                clientSocket.close();
            } catch (IOException ignore) {}
        }
    }





    private Response handleRequest(Request req) {
        String reqType = req.getRequestType();

        switch (reqType) {
            case "ADD_STORE":
                return handleAddStore(req);

            case "ADD_PRODUCT":
            case "REMOVE_PRODUCT":
            case "UPDATE_STOCK":
            case "BUY":
            case "RATE_STORE":
                return handleStoreUpdate(req);

            case "SEARCH":
                return handleSearch(req);

            case "GET_SALES_BY_STORETYPE":
            case "GET_SALES_BY_PRODUCTTYPE":
                return handleSalesRequest(req);

            default:
                return new Response(false, "Unsupported request: " + reqType);
        }
    }

    //adds a new store and sets up replication
    private Response handleAddStore(Request req) {
        Store store = req.getStore();
        if (store == null) {
            return new Response(false, "Missing store data.");
        }
        String sName = store.getStoreName();

        //If not in replicationMap, create new pair
        if (!replicationMap.containsKey(sName)) {
            //hashed primary
            int primaryId = HashUtil.getWorkerId(sName, numWorkers);
            //pick a living worker if hashed primary is down
            int tries = 0;
            while (!workerStatus[primaryId] && tries < numWorkers) {
                primaryId = (primaryId + 1) % numWorkers;
                tries++;
            }
            if (!workerStatus[primaryId]) {
                //found no alive worker
                return new Response(false, "All workers are down - can't store " + sName);
            }

            // pick replica (next in ring)
            int replicaId = (primaryId + 1) % numWorkers;
            replicationMap.put(sName, new ReplicationPair(primaryId, replicaId));
        }

        ReplicationPair pair = replicationMap.get(sName);

        //"Synchronous" add to both
        Response r1 = sendRequestToWorker(pair.primary, req);
        if (r1 == null || !r1.isSuccess()) {
            System.out.println("Primary is down for store=" + sName + ". Promoting replica...");
            pair.promoteReplica();
            r1 = sendRequestToWorker(pair.primary, req);
            if (r1 == null || !r1.isSuccess()) {
                return new Response(false, "Failed to add store on new primary either.");
            }
        }

        // replicate to second node
        if (pair.primary != pair.replica) {
            Response r2 = sendRequestToWorker(pair.replica, req);
            if (r2 == null || !r2.isSuccess()) {
                return new Response(false, "Failed to replicate store on second node.");
            }
        }

        return new Response(true, "Store added: " + sName);
    }


    // handleStoreUpdate():
    // "BUY", "ADD_PRODUCT", "REMOVE_PRODUCT", "UPDATE_STOCK", "RATE_STORE"

    private Response handleStoreUpdate(Request req) {
        String sName = req.getStoreName();
        if (sName == null) {
            return new Response(false, "Missing storeName.");
        }

        ReplicationPair pair = replicationMap.get(sName);
        if (pair == null) {
            // if we never added this store, we can't update it
            return new Response(false, "No replication info for store: " + sName);
        }
        req.setRequestId(req.getRequestType()+ "_" + UUID.randomUUID().toString());

        // 1) attempt on current primary
        Response r1 = sendRequestToWorker(pair.primary, req);
        if (r1 == null || !r1.isSuccess()) {
            System.out.println("Primary down for store=" + sName + ", promoting replica...");
            pair.promoteReplica();
            r1 = sendRequestToWorker(pair.primary, req);
            if (r1 == null || !r1.isSuccess()) {
                return new Response(false, "Failed on new primary too.");
            }
        }

        // 2) replicate if different
        if (pair.primary != pair.replica) {
            Response r2 = sendRequestToWorker(pair.replica, req);
            if (r2 == null || !r2.isSuccess()) {
                return new Response(false, "Failed replicating update to second node for store=" + sName);
            }
        }
        return r1; // success from primary
    }


        private Response handleSearch(Request req){
            String mapID = MapID(req, "search");

            int up_workers = 0;

            for (int i = 0; i < this.numWorkers; i++) {
                if (!workerStatus[i]) {
                    System.out.println("Skipping worker " + i + " (DOWN) in search broadcast.");
                    continue;
                }

                Response part = sendRequestToWorker(i, req);
                if (part != null && part.isSuccess()) {
                    up_workers++;
                }
            }

            if (up_workers == 0) {
                return new Response(false, "No active workers to perform search");
            }

            try (
                    Socket socket = new Socket("localhost", 6000); // Reducer
                    ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                    ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
            ) {

                out.writeObject(new ReducerInitMessage(mapID, up_workers));
                out.flush();
                System.out.println("I sent the reducer init message.");


                Response reducedResponse = (Response) in.readObject();
                return reducedResponse;

            } catch (Exception e) {
                e.printStackTrace();
                return new Response(false, "Reducer communication failed");
            }
        }

    //return new Response(true, "Search results combined", new ArrayList<>(seen.values()));


    private Response handleSalesRequest(Request req) {
        String mapID = MapID(req, "sales");

        int upWorkers = 0;

        for (int i = 0; i < this.numWorkers; i++) {
            if (!workerStatus[i]) continue;
            Response part = sendRequestToWorker(i, req);
            if (part != null && part.isSuccess()) upWorkers++;
        }

        if (upWorkers == 0) return new Response(false, "No active workers");

        try (
                Socket socket = new Socket("localhost", 6000);
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
        ) {
            out.writeObject(new ReducerInitMessage(mapID, upWorkers));
            out.flush();

            return (Response) in.readObject();

        } catch (Exception e) {
            e.printStackTrace();
            return new Response(false, "Reducer communication error");
        }
    }



    //actually send a request to a single worker (by ID)
    //returns null if the worker is unreachable
    private Response sendRequestToWorker(int workerId, Request req) {
        MasterServer.WorkerConnection wc = workerMap.get(workerId);
        if (wc == null) {
            System.err.println("No WorkerConnection for workerId=" + workerId);
            return null;
        }
        try (
                Socket socket = new Socket(wc.host, wc.port);
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream in = new ObjectInputStream(socket.getInputStream())
        ) {
            out.writeObject(req);
            out.flush();
            return (Response) in.readObject();
        } catch (Exception e) {
            System.err.println("Worker unreachable: " + wc.host + ":" + wc.port);
            return null;
        }
    }

    private String MapID(Request req, String taskPrefix) {
        String uniqueID = UUID.randomUUID().toString();
        String mapID = taskPrefix + "_" + uniqueID;
        req.setMapID(mapID);
        return mapID;
    }

    //replication pair
    private static class ReplicationPair {
        int primary;
        int replica;

        ReplicationPair(int p, int r) {
            this.primary = p;
            this.replica = r;
        }

        void promoteReplica() {
            int oldPrimary = this.primary;
            this.primary = this.replica;
            this.replica = oldPrimary;
        }
    }
}
