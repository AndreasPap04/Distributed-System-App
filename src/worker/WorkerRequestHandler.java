package com.example.efood.worker;

import com.example.efood.Request;
import com.example.efood.Response;
import com.example.efood.model.Product;
import com.example.efood.model.Store;
import com.example.efood.reduce.PartialSalesResult;
import com.example.efood.reduce.PartialSearchResult;

import java.io.*;
import java.net.Socket;
import java.util.*;
import java.util.stream.Collectors;

/**
 * WorkerRequestHandler processes requests from the Master:
 *  Replication logic (ADD_STORE, ADD_PRODUCT, etc.)
 * Star rating (RATE_STORE)
 * Heartbeats (HEARTBEAT)
 * Searching, Sales queries
 * wait/notify:
 * If "BUY" sees not enough stock, it waits for "UPDATE_STOCK" to notify before re-checking.
 */
public class WorkerRequestHandler extends Thread {

    private final Socket socket;

    //storeData: storeName -> Store
    private static final Map<String, Store> storeData = new HashMap<>();

    //track total units sold by store -> (productType -> units)
    private static final Map<String, Map<String, Integer>> storeSalesMap = new HashMap<>();
    private static final Map<String, Map<String, Map<String, Integer>>> storeSalesRequests = new HashMap<>();
    private static final Set<String> ratedOrders = new HashSet<>();
    // storeName → requestId → productType → quantity
    //global lock used to coordinate stock updates and purchases across all stores
    private static final Object storeLock = new Object();


    public WorkerRequestHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        //set up input/output streams to talk to the master over this socket
        try (
                ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())
        ) {
            //read the incoming request from the master
            Request req = (Request) in.readObject();
            System.out.println("Worker received: " + req.getRequestType());

            //process the request and get the appropriate response
            Response response = handleRequest(req);
            //send the response back to the master
            out.writeObject(response);
            out.flush();

        } catch (IOException | ClassNotFoundException e) {
            e.printStackTrace();
        } finally {
            //close the socket when done
            try { socket.close(); } catch (IOException ignore) {}
        }
    }

    //handles all incoming request types from the master.
    //uses a single synchronized block to make sure only one thread touches shared data at a time.
    //some request types (like BUY and UPDATE_STOCK) rely on wait/notify for coordination.
    private Response handleRequest(Request req) {
        // We lock on storeLock so that BUY or UPDATE_STOCK can coordinate
        //synchronized (storeLock) {
            switch (req.getRequestType()) {

                case "ADD_STORE":
                    return handleAddStore(req);

                case "ADD_PRODUCT":
                    return handleAddProduct(req);

                case "REMOVE_PRODUCT":
                    return handleRemoveProduct(req);

                case "UPDATE_STOCK":

                    return handleUpdateStock(req);

                case "SEARCH":
                    return handleSearch(req);

                case "BUY":
                    return handleBuy(req);

                case "GET_SALES_BY_STORETYPE":
                    return handleSalesByStoreType(req);

                case "GET_SALES_BY_PRODUCTTYPE":
                    return handleSalesByProductType(req);

                case "RATE_STORE":
                    return handleRateStore(req);

                case "HEARTBEAT":
                    return new Response(true, "I am alive!");

                default:
                    return new Response(false, "Unsupported request: " + req.getRequestType());
            }
        //}
    }

    private Response handleAddStore(Request req) {
        Store store = req.getStore();
        if (store == null) {
            return new Response(false, "No store data provided.");
        }
        //pre-compute the store’s average product price
        store.calc_mean_prices();
        //add the store to the main store map
        storeData.put(store.getStoreName(), store);
        //initialize the sales map for this store if it doesn't exist yet
        storeSalesMap.putIfAbsent(store.getStoreName(), new HashMap<>());
        return new Response(true, "Store added: " + store.getStoreName());
    }

    private Response handleAddProduct(Request req) {
        String storeName = req.getStoreName();
        Product newProduct = req.getProduct();
        //check we have both the store name and the product to add
        if (storeName == null || newProduct == null) {
            return new Response(false, "Missing storeName or product data.");
        }
        //search the store by name
        Store store = storeData.get(storeName);
        if (store == null) {
            return new Response(false, "Store not found: " + storeName);
        }
        //add new product to the store
        store.addProduct(newProduct);
        //recalculate the average prod price
        store.calc_mean_prices();
        return new Response(true, "Product added: " + newProduct.getProductName());
    }

    private Response handleRemoveProduct(Request req) {
        String storeName = req.getStoreName();
        String productName = req.getProductName();
        //check both the store and product name are provided
        if (storeName == null || productName == null) {
            return new Response(false, "Missing storeName or productName.");
        }
        //look up the store by name
        Store store = storeData.get(storeName);
        if (store == null) {
            return new Response(false, "Store not found: " + storeName);
        }
        //remove the product from the store (an yparxei)
        store.removeProduct(productName);
        //update the store’s average price after the product removal
        store.calc_mean_prices();
        return new Response(true, "Product removed: " + productName);
    }

    /**
     * Updates the stock amount for a specific product in a store.
     * If any BUY requests are waiting due to low stock, we notify them after the update.
     */
    private Response handleUpdateStock(Request req) {
        String storeName = req.getStoreName();
        String productName = req.getProductName();
        int amount = req.getAmount();

        //check both the store and product name are provided

        if (storeName == null || productName == null) {
            return new Response(false, "Missing storeName or productName.");
        }
        //look up the store by name
        Store store = storeData.get(storeName);
        if (store == null) {
            return new Response(false, "Store not found: " + storeName);
        }

        // Use synchronized updateStock method in Store
        boolean updated = store.updateStock(productName, amount);
        if (!updated) {
            return new Response(false, "Product not found: " + productName);
        }

        return new Response(true, "Stock updated for product: " + productName);
    }

    private Response handleSearch(Request req) {

        String categoryFilter = req.getFilterCategory();
        double userLat = req.getCustomerLat();
        double userLon = req.getCustomerLon();
        double maxDist = req.getMaxDistance();
        int minStars = req.getMinStars();
        String priceCategory = req.getpriceCategory();

        List<Store> results = storeData.values().stream()
                .filter(s -> isWithinDistance(s.getLatitude(), s.getLongitude(), userLat, userLon, maxDist))
                .filter(s -> s.getStars() >= minStars)
                .filter(s -> {
                    double price = s.getMeanPrices();
                    return ("$".equals(priceCategory) && price <= 5)
                            || ("$$".equals(priceCategory) && price > 5 && price <= 15)
                            || ("$$$".equals(priceCategory) && price > 15);
                })
                .filter(s -> categoryFilter == null || categoryFilter.isEmpty()
                        || s.getFoodCategory().equalsIgnoreCase(categoryFilter))
                .collect(Collectors.toList());


        PartialSearchResult partial = new PartialSearchResult(req.getMapID(), results);


        try (
                Socket socket = new Socket("localhost", 6000); //IP Reducer
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
        ) {
            out.writeObject(partial);
            out.flush();
            Thread.sleep(50);

            System.out.println("Worker sent partial result for mapID: " + req.getMapID());
            return (Response) in.readObject();

        } catch (IOException e) {
            System.err.println("Failed to send partial result to Reducer: " + e.getMessage());
            return new Response(false, "Failed to send partial search result to Reducer: " + e.getMessage());
        } catch (ClassNotFoundException | InterruptedException e) {
            throw new RuntimeException(e);
        }
    }



    private Response handleBuy(Request req) {
        String storeName = req.getStoreName();
        List<Product> cart = req.getProducts();
        String requestID = req.getRequestId();

        if (storeName == null || cart == null || cart.isEmpty()) {
            return new Response(false, "Missing store name or empty cart.");
        }

        Store store = storeData.get(storeName);
        if (store == null) {
            return new Response(false, "Store not found: " + storeName);
        }

        double userLat = req.getCustomerLat();
        double userLon = req.getCustomerLon();
        double maxDistKm = 5.0;

        if (!isWithinDistance(store.getLatitude(), store.getLongitude(), userLat, userLon, maxDistKm)) {
            return new Response(false, "Store is farther than " + maxDistKm + " km – purchase not allowed.");
        }

        double totalCost = 0.0;
        int totalUnitsBought = 0;

        for (Product item : cart) {
            String itemName = item.getProductName();
            int wantedQty = item.getAvailableAmount();

            // use synchronized Store method for atomic purchase
            // Get actual Product object from Store
            Product storeProduct = store.purchaseProduct(itemName, wantedQty);
            if (storeProduct == null) {
                return new Response(false, "Insufficient stock for " + itemName);
            }
            double itemCost = storeProduct.getPrice() * wantedQty;

            totalCost += itemCost;
            totalUnitsBought += wantedQty;

            // update sales statistics using real product info from Store
            storeSalesMap
                    .computeIfAbsent(storeName, k -> new HashMap<>())
                    .merge(storeProduct.getProductType(), wantedQty, Integer::sum);

            storeSalesRequests
                    .computeIfAbsent(storeName, k -> new HashMap<>())
                    .computeIfAbsent(requestID, k -> new HashMap<>())
                    .merge(storeProduct.getProductType(), wantedQty, Integer::sum);

        }
        return new Response(true, "Purchase successful! Total cost: €" + totalCost, totalCost,requestID);
    }



    private Response handleSalesByStoreType(Request req) {
        String targetCategory = req.getSalesCategory();
        if (targetCategory == null || targetCategory.isEmpty())
            return new Response(false, "Missing target category.");

        Map<String, Map<String, Integer>> salesPerRequest = new HashMap<>();

        for (Store st : storeData.values()) {
            if (st.getFoodCategory().equalsIgnoreCase(targetCategory)) {
                String sName = st.getStoreName();


                Map<String, Map<String, Integer>> reqs = storeSalesRequests.getOrDefault(sName, new HashMap<>());

                for (Map.Entry<String, Map<String, Integer>> entry : reqs.entrySet()) {
                    String reqId = entry.getKey();
                    int totalUnits = entry.getValue().values().stream().mapToInt(Integer::intValue).sum();

                    salesPerRequest
                            .computeIfAbsent(reqId, k -> new HashMap<>())
                            .merge(sName, totalUnits, Integer::sum);
                }
            }
        }

        try (
                Socket socket = new Socket("localhost", 6000);
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
        ) {
            PartialSalesResult result = new PartialSalesResult(req.getMapID(), salesPerRequest);
            out.writeObject(result);
            out.flush();
            Thread.sleep(50); // ή 100ms
            System.out.println("Worker sent partial store-type sales for mapID: " + req.getMapID());
            return new Response(true, "Worker sent partial sales result for mapID: " + req.getMapID());
        } catch (IOException e) {
            System.err.println("Failed to send sales result to Reducer: " + e.getMessage());
            return new Response(false, "Failed to send partial sales result to Reducer: " + e.getMessage());
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    private Response handleSalesByProductType(Request req) {
        String targetProdType = req.getSalesCategory();
        if (targetProdType == null || targetProdType.isEmpty()) {
            return new Response(false, "Missing product type.");
        }

        Map<String, Map<String, Integer>> salesPerRequest = new HashMap<>();

        for (String storeName : storeSalesRequests.keySet()) {
            Map<String, Map<String, Integer>> requestMap = storeSalesRequests.get(storeName);

            for (Map.Entry<String, Map<String, Integer>> reqEntry : requestMap.entrySet()) {
                String reqId = reqEntry.getKey();
                Map<String, Integer> productMap = reqEntry.getValue();

                int units = productMap.getOrDefault(targetProdType, 0);
                if (units > 0) {
                    salesPerRequest
                            .computeIfAbsent(reqId, k -> new HashMap<>())
                            .merge(storeName, units, Integer::sum);
                }
            }
        }

        try (
                Socket socket = new Socket("localhost", 6000);
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
        ) {
            PartialSalesResult result = new PartialSalesResult(req.getMapID(), salesPerRequest);
            out.writeObject(result);
            out.flush();
            Thread.sleep(50);
            System.out.println("Worker sent partial product-type sales for mapID: " + req.getMapID());
            return new Response(true, "Worker sent partial product-type sales result for mapID: " + req.getMapID());
        } catch (IOException e) {
            System.err.println("Failed to send product-type sales result to Reducer: " + e.getMessage());
            return new Response(false, "Failed to send partial product-type sales result to Reducer: " + e.getMessage());
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }


    private Response handleRateStore(Request req) {

        String orderId   = req.getOrderId();      // ★ NEW
        String storeName = req.getStoreName();
        int    rating    = req.getNewRating();

        if (orderId == null || storeName == null
                || rating < 1 || rating > 5) {
            return new Response(false,
                    "Rating must reference a valid order");
        }

        synchronized (ratedOrders) {
            if (ratedOrders.contains(orderId)) {
                return new Response(false,
                        "This order was already rated");
            }
            ratedOrders.add(orderId);             // mark as used
        }

        Store store = storeData.get(storeName);
        if (store == null)
            return new Response(false, "Store not found");

        store.rate(rating);                       // same as before
        return new Response(true, "Thanks for rating!");
    }

    // distance helper
    private boolean isWithinDistance(double storeLat, double storeLon,
                                     double userLat, double userLon,
                                     double maxDistKm) {
        double earthRadius = 6371.0;
        double dLat = Math.toRadians(storeLat - userLat);
        double dLon = Math.toRadians(storeLon - userLon);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(userLat)) * Math.cos(Math.toRadians(storeLat))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        double distance = earthRadius * c;
        return distance <= maxDistKm;
    }

}
