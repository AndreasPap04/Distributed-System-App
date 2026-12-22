package com.example.efood.master;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * MasterServer listens for connections from workers and clients,
 * keeps track of registered workers, and monitors them using heartbeats.
 */
public class MasterServer {

    private final int port;
    private static int NUM_WORKERS;


    //workerId -> WorkerConnection (host + port)
    protected static final Map<Integer,WorkerConnection> workerMap = new HashMap<>();
    //Tracks which workers are currently alive (false = down)
    protected static boolean[] workerStatus;

    //thread that periodically pings workers to check if they’re alive
    public HeartbeatManager heartbeatManager;

    public MasterServer(int port) {
        this.port = port;
    }


    /**
     * Starts the master server:
     *Begins listening on the given port
     *Spawns a thread to monitor worker heartbeats
     *Accepts new incoming connections from clients or workers
     */
    public void startServer() {
        System.out.println("Master Server starting on port " + port);

        //start heartbeat checker thread
        heartbeatManager = new HeartbeatManager(workerMap, workerStatus);
        heartbeatManager.start();

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Master Server started on port " + port);

            //accept connections in an infinite loop
            while (true) {
                Socket socket = serverSocket.accept();
                //spawn a new MasterClientHandler thread to handle this connection (worker or client)
                MasterClientHandler handler = new MasterClientHandler(socket, workerMap, workerStatus,NUM_WORKERS);
                handler.start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            // if we ever break out of the loop or shut down
            if (heartbeatManager != null) {
                heartbeatManager.shutdown();
            }
        }
    }

    public static void main(String[] args) {
        if (args.length < 1) {
            System.out.println("Need the number of workers as argument");
            return;
        }

        //store the configured number of workers
        int numWorkers = Integer.parseInt(args[0]);
        setNumWorkers(numWorkers);

        //initialize worker status array with all workers initially marked as DOWN
        workerStatus = new boolean[numWorkers];
        Arrays.fill(workerStatus, false);

        //MasterServer on fixed port 7000
        MasterServer server = new MasterServer(7000);
        server.startServer();
    }

    //utility to set number of workers from main
    static void setNumWorkers(int num_workers){
        NUM_WORKERS = num_workers;
    }

    static int getNumWorkers(){
        return NUM_WORKERS;
    }

    //represents how to contact a registered worker
    public static class WorkerConnection {
        String host;
        int port;

        public int getPort() {
            return port;
        }

        public WorkerConnection(String host, int port) {
            this.host = host;
            this.port = port;
        }
    }
}
