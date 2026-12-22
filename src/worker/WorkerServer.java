package com.example.efood.worker;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
/**
 * WorkerServer listens for incoming requests (from MasterServer)
 * and handles them using WorkerRequestHandler threads.
 * It first connects to the Master to register itself using the
 * provided port number.
 */
public class WorkerServer {

    private final int port;

    public WorkerServer(int port) {
        this.port = port;
    }

    /**
     * Starts the worker's server socket and waits for incoming requests.
     * Each connection is handled in a separate thread using WorkerRequestHandler.
     */
    public void startWorker() {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Worker Server started on port: " + port);
            while (true) {
                //accepts connections and handles each request in a separate thread
                Socket socket = serverSocket.accept();
                new WorkerRequestHandler(socket).start();
            }
        } catch (IOException e) {
            System.err.println("Worker Server Error: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("Please provide a port number as an argument.");
            return;
        }

        int port = Integer.parseInt(args[0]);

        //try to connect to MasterServer (on port 7000) and register
        try (Socket socket = new Socket("localhost", 7000); // 7000 = masterPort
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {

            //send a registration message with this worker's listening port
            out.println("REGISTER_WORKER " + port);

            String response = in.readLine();
            if ("FULL".equalsIgnoreCase(response)) {
                //master rejected registration because max workers already registered
                System.out.println("The workers are full. This worker will shut down.");
                return;
            }

        } catch (IOException e) {
            //connection to master failed
            System.err.println("Failed to contact MasterServer: " + e.getMessage());
            return;
        }

        //start this worker only if registration with master was successful
        WorkerServer workerServer = new WorkerServer(port);
        workerServer.startWorker();
    }

}
