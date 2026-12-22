package com.example.efood.client;

import com.example.efood.Request;
import com.example.efood.Response;
import com.example.efood.model.Product;
import com.example.efood.model.Store;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class DummyClientApp {

    private static final Scanner scanner = new Scanner(System.in);

    /* remember last coords so user doesn’t re-type them every time */
    private static Double lastLat = null;
    private static Double lastLon = null;

    /* remember the most recent order so we can rate it exactly once */
    private static String lastOrderId = null;

    public static void main(String[] args) {

        while (true) {
            System.out.println("\n---- Dummy Client Menu ----");
            System.out.println("1) Search for Stores");
            System.out.println("2) Buy Products");
            System.out.println("3) Exit");
            System.out.println("4) Rate a Store (last order only)");
            System.out.print("Choose an option: ");

            int choice = -1;
            try { choice = Integer.parseInt(scanner.nextLine()); }
            catch (NumberFormatException ignore) {}

            switch (choice) {
                case 1:
                    doSearch();
                    break;
                case 2:
                    doBuy();
                    break;
                case 3:
                    System.out.println("Goodbye!");
                    return;
                case 4:
                    doRateStore();
                    break;
                default:
                    System.out.println("Invalid choice.");
            }
        }
    }

    /* ---------- 1. SEARCH ---------- */
    private static void doSearch() {
        System.out.print("Enter your latitude: ");
        double lat = Double.parseDouble(scanner.nextLine());

        System.out.print("Enter your longitude: ");
        double lon = Double.parseDouble(scanner.nextLine());

        System.out.print("Enter food category (or empty): ");
        String category = scanner.nextLine();

        System.out.print("Enter min stars (0-5): ");
        int minStars = Integer.parseInt(scanner.nextLine());

        System.out.println("$  : mean price <  5€");
        System.out.println("$$ : mean price ≤ 15€");
        System.out.println("$$$: mean price  > 15€");
        String priceCategory = scanner.nextLine();

        Request req = new Request("SEARCH");
        req.setCustomerLat(lat);
        req.setCustomerLon(lon);
        req.setFilterCategory(category);
        req.setMinStars(minStars);
        req.setpriceCategory(priceCategory);

        Response res = sendRequestToMaster(req);
        if (res != null && res.isSuccess() && res.getStores() != null) {
            List<Store> stores = res.getStores();
            System.out.println("Found " + stores.size() + " matching stores:");
            for (Store s : stores) {
                System.out.println(" - " + s.getStoreName()
                        + " (stars: " + s.getStars()
                        + ", votes " + s.getNumberOfVotes()
                        + ", " + s.getFoodCategory() + ")");
            }
            lastLat = lat;
            lastLon = lon;
        } else if (res != null) {
            System.out.println("Search failed: " + res.getMessage());
        }
    }

    /* ---------- 2. BUY ---------- */
    private static void doBuy() {

        System.out.print("Enter store name to purchase from: ");
        String storeName = scanner.nextLine().trim();

        /* build a tiny cart */
        List<Product> cart = new ArrayList<>();
        while (true) {
            System.out.print("Enter product name (or 'done'): ");
            String prodName = scanner.nextLine().trim();
            if ("done".equalsIgnoreCase(prodName)) break;

            System.out.print("Enter quantity: ");
            int qty = Integer.parseInt(scanner.nextLine().trim());
            cart.add(new Product(prodName, "N/A", qty, 0.0));
        }
        if (cart.isEmpty()) {
            System.out.println("No items. Cancelled.");
            return;
        }

        /* coords */
        double lat, lon;
        if (lastLat != null && lastLon != null) {
            System.out.println("Using last known location ("+lastLat+", "+lastLon+")");
            lat = lastLat; lon = lastLon;
        } else {
            System.out.print("Enter your latitude : ");
            lat = Double.parseDouble(scanner.nextLine());
            System.out.print("Enter your longitude: ");
            lon = Double.parseDouble(scanner.nextLine());
        }

        Request req = new Request("BUY", storeName, cart);
        req.setCustomerLat(lat);
        req.setCustomerLon(lon);

        Response res = sendRequestToMaster(req);
        if (res == null) return;

        if (res.isSuccess()) {
            System.out.printf("Purchase successful! Total cost: €%.2f%n",
                    res.getPurchaseTotal());
            /* remember this order so we can rate exactly once */
            lastOrderId = res.getOrderId();        // requires updated Response
            System.out.println("(You can now rate this order via menu option 4)");
        } else {
            System.out.println("Purchase failed: " + res.getMessage());
        }
    }

    /* ---------- 3. RATE ---------- */
    private static void doRateStore() {

        if (lastOrderId == null) {
            System.out.println("You must make a purchase before rating.");
            return;
        }

        System.out.print("Enter store name to rate: ");
        String storeName = scanner.nextLine();

        System.out.print("Enter rating (1-5): ");
        int rating = Integer.parseInt(scanner.nextLine());

        Request req = new Request("RATE_STORE");
        req.setStoreName(storeName);
        req.setNewRating(rating);
        req.setOrderId(lastOrderId);              // tie rating to the order

        Response res = sendRequestToMaster(req);
        if (res == null) return;

        if (res.isSuccess()) {
            System.out.println("Rating success: " + res.getMessage());
            lastOrderId = null;                   // prevent re-rating
        } else {
            System.out.println("Rating failed: " + res.getMessage());
        }
    }

    /* ---------- helper: call master on port 7000 ---------- */
    private static Response sendRequestToMaster(Request req) {
        try (Socket socket = new Socket("localhost", 7000);
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
             ObjectInputStream  in  = new ObjectInputStream(socket.getInputStream())) {

            out.writeObject(req);
            out.flush();
            return (Response) in.readObject();

        } catch (Exception e) {
            e.printStackTrace();
            return new Response(false, "DummyClient error: " + e.getMessage());
        }
    }
}
