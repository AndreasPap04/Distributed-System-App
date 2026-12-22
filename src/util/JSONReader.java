package com.example.efood.util;

import com.example.efood.model.Product;
import com.example.efood.model.Store;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class JSONReader {

    public static Store readStoreFromJson(String filePath) {
        //read entire file into one string (json).
        String json = readFileAsString(filePath);
        if (json == null) {
            return null;
        }

        //parse each required field with naive helper methods
        String storeName     = parseString(json, "storeName");
        double latitude      = parseDouble(json, "latitude");
        double longitude     = parseDouble(json, "longitude");
        String foodCategory  = parseString(json, "foodCategory");
        int stars           = parseInt(json, "stars");
        int numberOfVotes   = parseInt(json, "numberOfVotes");
        int sumOfVotes   = parseInt(json, "sumOfVotes");
        String storeLogoPath = parseString(json, "storeLogoPath");

        //parse the products array
        List<Product> products = parseProducts(json);

        //cConstruct the Store object
        return new Store(
                storeName,
                latitude,
                longitude,
                foodCategory,
                stars,
                numberOfVotes,
                sumOfVotes,
                storeLogoPath,
                products
        );
    }


     //Reads the entire file into a single String (removing newlines).

    private static String readFileAsString(String filePath) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line.trim()); // remove leading/trailing spaces
            }
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
        return sb.toString();
    }

    /**
     * Naive parser: finds a string field of the form:
     *   "key": "value"
     * and returns 'value'.
     */
    private static String parseString(String json, String key) {
        //e.g. key = "storeName"
        //we look for: "storeName" : " ... "
        String searchKey = "\"" + key + "\"";
        int startIndex = json.indexOf(searchKey);
        if (startIndex == -1) return null;

        //find the colon after "key"
        int colonIndex = json.indexOf(":", startIndex);
        //find the first quote after colon
        int firstQuote = json.indexOf("\"", colonIndex);
        //find the ending quote
        int secondQuote = json.indexOf("\"", firstQuote + 1);
        if (firstQuote == -1 || secondQuote == -1) {
            return null;
        }
        return json.substring(firstQuote + 1, secondQuote).trim();
    }

    /**
     * Similar to parseString, but extracts a double value:
     *  "key":  23.72
     */
    private static double parseDouble(String json, String key) {
        String searchKey = "\"" + key + "\"";
        int startIndex = json.indexOf(searchKey);
        if (startIndex == -1) return 0.0;

        int colonIndex = json.indexOf(":", startIndex);
        // read until next comma or end brace
        int commaIndex = json.indexOf(",", colonIndex);
        int braceIndex = json.indexOf("}", colonIndex);

        if (commaIndex == -1) commaIndex = json.length();
        if (braceIndex == -1) braceIndex = json.length();

        int endIndex = Math.min(commaIndex, braceIndex);
        String numberStr = json.substring(colonIndex + 1, endIndex).trim();
        //remove potential quotes if naive approach
        numberStr = numberStr.replace("\"", "");

        try {
            return Double.parseDouble(numberStr);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    /**
     * Similar to parseDouble, but for int fields:
     *  "stars": 4
     */
    private static int parseInt(String json, String key) {
        String searchKey = "\"" + key + "\"";
        int startIndex = json.indexOf(searchKey);
        if (startIndex == -1) return 0;

        int colonIndex = json.indexOf(":", startIndex);
        int commaIndex = json.indexOf(",", colonIndex);
        int braceIndex = json.indexOf("}", colonIndex);

        if (commaIndex == -1) commaIndex = json.length();
        if (braceIndex == -1) braceIndex = json.length();

        int endIndex = Math.min(commaIndex, braceIndex);
        String numberStr = json.substring(colonIndex + 1, endIndex).trim();
        numberStr = numberStr.replace("\"", "");

        try {
            return Integer.parseInt(numberStr);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Naive parse of products array:
     * "products": [
     *   { "productName": "...", "productType": "...", "availableAmount": X, "price": Y },
     *   { ... }
     * ]
     */
    private static List<Product> parseProducts(String json) {
        List<Product> products = new ArrayList<>();

        // find "products"
        String productsKey = "\"products\"";
        int productsIndex = json.indexOf(productsKey);
        if (productsIndex == -1) {
            return products; // no products
        }

        // find the '['
        int arrayStart = json.indexOf("[", productsIndex);
        // find the matching ']'
        int arrayEnd = json.indexOf("]", arrayStart);
        if (arrayStart == -1 || arrayEnd == -1) {
            return products;
        }

        // get the substring that contains everything between [ and ]
        String productsArrayContent = json.substring(arrayStart + 1, arrayEnd).trim();
        // { "productName": "Margherita", ... }, { ... }

        //split each product object by "}," - naive approach
        //first remove curly braces noise, or we do a more robust approach
        //We split by "}," as a delimiter
        String[] productObjects = productsArrayContent.split("\\},\\s*\\{");

        for (int i = 0; i < productObjects.length; i++) {
            String obj = productObjects[i].trim();
            //remove leading '{' if present
            if (obj.startsWith("{")) {
                obj = obj.substring(1);
            }
            //remove trailing '}' if present
            if (obj.endsWith("}")) {
                obj = obj.substring(0, obj.length() - 1);
            }
            //now parse productName, productType, availableAmount, price
            String fullObj = "{" + obj + "}"; // for debugging if needed

            String productName = parseString(obj, "productName");
            String productType = parseString(obj, "productType");
            int availableAmount = parseInt(obj, "availableAmount");
            double price = parseDouble(obj, "price");

            products.add(new Product(productName, productType, availableAmount, price));
        }

        return products;
    }
}
