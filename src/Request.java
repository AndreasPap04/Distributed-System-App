package com.example.efood;

import com.example.efood.model.Product;
import com.example.efood.model.Store;

import java.io.Serializable;
import java.util.List;

/**
 * Represents a request coming from a client or manager, flowing through the master,
 * and eventually to a worker if needed.
 * Each request includes a type (e.g. "SEARCH", "BUY", "ADD_STORE") and optionally
 * additional fields depending on the type.
 */
public class Request implements Serializable {

    private static final long serialVersionUID = 1L;

    private String mapID;
    private String requestId;


    //which operation is being requested
    private String requestType;

    //full store data if needed (e.g. for ADD_STORE)
    private Store store;

    //a single product, e.g. for ADD_PRODUCT
    private Product product;

    //a list of products (used in "BUY" to represent a cart)
    private List<Product> products;

    //for requests referencing an existing store (e.g., BUY, ADD_PRODUCT)
    private String storeName;

    // For referencing a product by name
    private String productName;

    // Used in "UPDATE_STOCK" or for passing quantities in certain contexts
    private int amount;
    private int newRating;

    // Searching / Filtering fields
    private String filterCategory;   // e.g. "pizzeria"
    private double customerLat;      // user lat
    private double customerLon;      // user lon
    private double maxDistance = 5.0; // default 5 km
    private int minStars;            // rating filter (1-5)
    private String priceCategory;    //

    // For manager’s sales queries (Day 6):
    // e.g. "pizzeria" or "salad"
    private String salesCategory;
    private String orderId;          // which BUY this rating refers to

    // Constructors


    //minimal constructor with just the requestType
    public Request(String requestType) {
        this.requestType = requestType;
    }

    //constructor to add a store
    public Request(String requestType, Store store) {
        this.requestType = requestType;
        this.store = store;
    }

    //Constructor for eg, "BUY" with a store name + product list
    public Request(String requestType, String storeName, List<Product> products) {
        this.requestType = requestType;
        this.storeName = storeName;
        this.products = products;
    }

    // Getters & Setters

    public String getMapID() { return mapID; }
    public void setMapID(String mapID) { this.mapID = mapID; }

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    public String getRequestType() {
        return requestType;
    }
    public void setRequestType(String requestType) {
        this.requestType = requestType;
    }

    public String getOrderId() { return orderId; }
    public void   setOrderId(String orderId) { this.orderId = orderId; }

    public Store getStore() {
        return store;
    }
    public void setStore(Store store) {
        this.store = store;
    }

    public Product getProduct() {
        return product;
    }
    public void setProduct(Product product) {
        this.product = product;
    }

    public List<Product> getProducts() {
        return products;
    }
    public void setProducts(List<Product> products) {
        this.products = products;
    }

    public String getStoreName() {
        return storeName;
    }
    public void setStoreName(String storeName) {
        this.storeName = storeName;
    }

    public String getProductName() {
        return productName;
    }
    public void setProductName(String productName) {
        this.productName = productName;
    }

    public int getAmount() {
        return amount;
    }
    public void setAmount(int amount) {
        this.amount = amount;
    }

    public String getFilterCategory() {
        return filterCategory;
    }
    public void setFilterCategory(String filterCategory) {
        this.filterCategory = filterCategory;
    }

    public double getCustomerLat() {
        return customerLat;
    }
    public void setCustomerLat(double customerLat) {
        this.customerLat = customerLat;
    }

    public double getCustomerLon() {
        return customerLon;
    }
    public void setCustomerLon(double customerLon) {
        this.customerLon = customerLon;
    }

    public double getMaxDistance() {
        return maxDistance;
    }
    public void setMaxDistance(double maxDistance) {
        this.maxDistance = maxDistance;
    }

    public int getMinStars() {
        return minStars;
    }
    public void setMinStars(int minStars) {
        this.minStars = minStars;
    }

    public String getpriceCategory(){
        return priceCategory;
    }
    public void setpriceCategory(String priceCategory) {
        this.priceCategory = priceCategory;
    }


    public String getSalesCategory() {
        return salesCategory;
    }
    public void setSalesCategory(String salesCategory) {
        this.salesCategory = salesCategory;
    }
    // Getters/Setters for newRating
    public int getNewRating() {
        return newRating;
    }
    public void setNewRating(int newRating) {
        this.newRating = newRating;
    }
}
