package com.example.efood.master;

import com.example.efood.Request;
import com.example.efood.Response;

import java.io.*;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * HeartbeatManager is a background thread in the Master
 * that periodically pings each Worker to see if it's alive.
 * If the worker responds with success to "HEARTBEAT", mark it as UP.
 * If no response or error, we mark it as DOWN.
 */
public class HeartbeatManager extends Thread {

    //Worker info
    private final Map<Integer, MasterServer.WorkerConnection> workerMap;
    //The shared array that indicates up/down status
    private final boolean[] workerStatus;

    //let us stop gracefully
    private final AtomicBoolean running = new AtomicBoolean(true);

    public HeartbeatManager(Map<Integer, MasterServer.WorkerConnection> workerMap,
                            boolean[] workerStatus) {
        this.workerMap = workerMap;
        this.workerStatus = workerStatus;
    }

    @Override
    public void run() {
        System.out.println("HeartbeatManager started. Checking workers every 5s.");
        //periodically ping workers until told to stop
        while (running.get()) {
            try {
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                // ignore
            }

            synchronized (workerMap) {
                for (Map.Entry<Integer, MasterServer.WorkerConnection> entry : workerMap.entrySet()) {
                    int id = entry.getKey();
                    MasterServer.WorkerConnection wc = entry.getValue();

                    //check if this worker is responsive
                    boolean alive = pingWorker(wc);

                    synchronized (workerStatus) {
                        workerStatus[id] = alive; // update its status
                    }

                    if (!alive) {
                        System.out.println("Heartbeat: Worker " + id + " is DOWN.");
                    }
                }
            }
        }
    }

    private boolean pingWorker(MasterServer.WorkerConnection wc) {
        //build a minimal "HEARTBEAT" request
        Request req = new Request("HEARTBEAT");
        try (
                Socket socket = new Socket(wc.host, wc.port);
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream in = new ObjectInputStream(socket.getInputStream())
        ) {
            //read timeout
            socket.setSoTimeout(2000);

            out.writeObject(req);
            out.flush();

            Response res = (Response) in.readObject();
            return (res != null && res.isSuccess());
        } catch (Exception e) {
            //timed out or refused => worker is considered DOWN
            return false;
        }
    }

    public void shutdown() {
        running.set(false);
        this.interrupt(); //in case it's sleeping
    }
}
