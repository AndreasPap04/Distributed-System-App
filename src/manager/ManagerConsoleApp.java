package com.example.efood.manager;

import com.example.efood.Request;
import com.example.efood.Response;
import com.example.efood.model.Product;
import com.example.efood.model.Store;
import com.example.efood.util.JSONReader;

import java.io.*;
import java.net.Socket;
import java.util.Map;
import java.util.Scanner;

public class ManagerConsoleApp {
    private static final Scanner scanner = new Scanner(System.in);

    public static void main(String[] args) {
        while (true) {
            System.out.println("\n--- Manager Console ---");
            System.out.println("1) Add Store");
            System.out.println("2) Add Product");
            System.out.println("3) Remove Product");
            System.out.println("4) Update Stock");
            System.out.println("5) Exit");
            System.out.println("6) Get total sales by store type");
            System.out.println("7) Get total sales by product category");

            System.out.print("Choose an option: ");
            int choice = -1;
            try {
                choice = Integer.parseInt(scanner.nextLine());
            } catch (NumberFormatException e) {
                System.out.println("Invalid input.");
            }

            switch (choice) {
                case 1:
                    addStore();
                    break;
                case 2:
                    addProduct();
                    break;
                case 3:
                    removeProduct();
                    break;
                case 4:
                    updateStock();
                    break;
                case 5:
                    System.out.println("Goodbye!");
                    return;
                case 6:
                    getSalesByStoreType();
                    break;
                case 7:
                    getSalesByProductType();
                    break;

                default:
                    System.out.println("Invalid choice.");
            }
        }
    }

    private static void addStore() {
        System.out.print("Enter path to store JSON file: ");
        String filePath = scanner.nextLine();

        Store store = JSONReader.readStoreFromJson(filePath);
        if (store == null) {
            System.out.println("Failed to load store data from file.");
            return;
        }

        Request req = new Request("ADD_STORE", store);
        Response res = sendRequest(req);
        System.out.println("Server response: " + res.getMessage());
    }

    private static void addProduct() {
        System.out.print("Enter store name: ");
        String storeName = scanner.nextLine();

        System.out.print("Enter product name: ");
        String productName = scanner.nextLine();

        System.out.print("Enter product type: ");
        String productType = scanner.nextLine();

        System.out.print("Enter initial available amount: ");
        int amount = Integer.parseInt(scanner.nextLine());

        System.out.print("Enter product price: ");
        double price = Double.parseDouble(scanner.nextLine());

        Product product = new Product(productName, productType, amount, price);
        Request req = new Request("ADD_PRODUCT");
        req.setStoreName(storeName);
        req.setProduct(product);

        Response res = sendRequest(req);
        System.out.println("Server response: " + res.getMessage());
    }

    private static void removeProduct() {
        System.out.print("Enter store name: ");
        String storeName = scanner.nextLine();

        System.out.print("Enter product name to remove: ");
        String productName = scanner.nextLine();

        Request req = new Request("REMOVE_PRODUCT");
        req.setStoreName(storeName);
        req.setProductName(productName);

        Response res = sendRequest(req);
        System.out.println("Server response: " + res.getMessage());
    }

    private static void updateStock() {
        System.out.print("Enter store name: ");
        String storeName = scanner.nextLine();

        System.out.print("Enter product name: ");
        String productName = scanner.nextLine();

        System.out.print("Enter new stock amount: ");
        int amount = Integer.parseInt(scanner.nextLine());

        Request req = new Request("UPDATE_STOCK");
        req.setStoreName(storeName);
        req.setProductName(productName);
        req.setAmount(amount);

        Response res = sendRequest(req);
        System.out.println("Server response: " + res.getMessage());
    }


    private static void getSalesByStoreType() {
        System.out.print("Enter food category (e.g. 'pizzeria'): ");
        String cat = scanner.nextLine();

        Request req = new Request("GET_SALES_BY_STORETYPE");
        req.setSalesCategory(cat);

        Response res = sendRequest(req);
        if (res.isSuccess() && res.getSalesSummary() != null) {
            System.out.println("Sales Summary for store type = " + cat);
            Map<String,Integer> summary = res.getSalesSummary();
            int total = 0;
            for (Map.Entry<String,Integer> e : summary.entrySet()) {
                System.out.println(e.getKey() + ": " + e.getValue());
                total += e.getValue();
            }
            System.out.println("total: " + total);
        } else {
            System.out.println("Failed: " + res.getMessage());
        }
    }


    private static void getSalesByProductType() {
        System.out.print("Enter product category (e.g. 'salad'): ");
        String prodType = scanner.nextLine();

        Request req = new Request("GET_SALES_BY_PRODUCTTYPE");
        req.setSalesCategory(prodType);

        Response res = sendRequest(req);
        if (res.isSuccess() && res.getSalesSummary() != null) {
            System.out.println("Sales Summary for product type = " + prodType);
            Map<String,Integer> summary = res.getSalesSummary();
            int total = 0;
            for (Map.Entry<String,Integer> e : summary.entrySet()) {
                System.out.println(e.getKey() + ": " + e.getValue());
                total += e.getValue();
            }
            System.out.println("total: " + total);
        } else {
            System.out.println("Failed: " + res.getMessage());
        }
    }

    private static Response sendRequest(Request req) {
        try (
                Socket socket = new Socket("localhost", 7000);
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream in = new ObjectInputStream(socket.getInputStream())
        ) {
            out.writeObject(req);
            out.flush();
            return (Response) in.readObject();
        } catch (IOException | ClassNotFoundException e) {
            e.printStackTrace();
            return new Response(false, "ManagerConsoleApp Error: " + e.getMessage());
        }
    }
}
