package com.example.efood.model;

import java.io.Serializable;
import java.util.List;

public class Store implements Serializable {

    private static final long serialVersionUID = 1L;

    private String storeName;
    private final double latitude;
    private final double longitude;
    private final String foodCategory;
    private float stars;
    private int sumOfVotes;
    private int numberOfVotes;
    private final String storeLogoPath;
    private List<Product> products;
    private double totalRevenue;
    private double mean_prices;

    public Store(String storeName, double latitude, double longitude,
                 String foodCategory, float stars, int numberOfVotes, int sumOfVotes,
                 String storeLogoPath, List<Product> products) {
        this.storeName = storeName;
        this.latitude = latitude;
        this.longitude = longitude;
        this.foodCategory = foodCategory;
        this.stars = stars;
        this.numberOfVotes = numberOfVotes;
        this.sumOfVotes = sumOfVotes;
        this.storeLogoPath = storeLogoPath;
        this.products = products;
        this.totalRevenue = 0.0;
    }


    public String getStoreName() {
        return storeName;
    }
    public void setStoreName(String storeName) {
        this.storeName = storeName;
    }

    public double getLatitude() {
        return latitude;
    }
    public double getLongitude() {
        return longitude;
    }
    public String getFoodCategory() {
        return foodCategory;
    }

    public float getStars() {
        return stars;
    }
    public void setStars(float stars) {
        this.stars = stars;
    }

    public int getSumOfVotes() {
        return sumOfVotes;
    }
    public void setSumOfVotes(int sumOfVotes) { this.sumOfVotes = sumOfVotes; }

    public int getNumberOfVotes() {
        return numberOfVotes;
    }
    public void setNumberOfVotes(int numberOfVotes) { this.numberOfVotes = numberOfVotes; }

    public String getStoreLogoPath() {
        return storeLogoPath;
    }

    public List<Product> getProducts() {
        return products;
    }
    public void setProducts(List<Product> products) {
        this.products = products;
    }

    public synchronized double getTotalRevenue() {
        return totalRevenue;
    }
    public synchronized void addRevenue(double revenue) {
        this.totalRevenue += revenue;
    }


    public synchronized void addProduct(Product p) {
        products.add(p);
    }

    public synchronized void removeProduct(String productName) {
        products.removeIf(p -> p.getProductName().equalsIgnoreCase(productName));
    }

    public synchronized void calc_mean_prices(){
        double s = 0;
        for(Product p: products){
            s += p.getPrice();
        }
        this.mean_prices = (double) s /products.size();
    }

    public double getMeanPrices(){ return mean_prices; }

    //  thread-safe and returns the actual Product reference for price access
    public synchronized Product purchaseProduct(String productName, int quantity) {
        for (Product p : products) {
            if (p.getProductName().equalsIgnoreCase(productName)) {
                if (p.getAvailableAmount() >= quantity) {
                    p.setAvailableAmount(p.getAvailableAmount() - quantity);
                    double cost = p.getPrice() * quantity;
                    totalRevenue += cost;
                    return p; // return reference to the actual store product
                }
                return null; // not enough stock
            }
        }
        return null; // product not found
    }


    public synchronized boolean updateStock(String productName, int newAmount) {
        for (Product p : products) {
            if (p.getProductName().equalsIgnoreCase(productName)) {
                p.setAvailableAmount(newAmount);
                return true;
            }
        }
        return false;
    }

    // encapsulated rating logic inside Store
    public synchronized void rate(int ratingValue) {
        int oldSum = this.sumOfVotes;
        int oldVotes = this.numberOfVotes;
        float newAvg = (float) (oldSum + ratingValue) / (oldVotes + 1);
        int t = (int) Math.round(newAvg * 100.0);

        this.stars = (float)(t / 100.0);
        this.numberOfVotes = oldVotes + 1;
        this.sumOfVotes = oldSum + ratingValue;
    }


}
