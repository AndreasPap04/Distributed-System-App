package com.example.efood;

import com.example.efood.model.Store;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * Response is what gets sent back from Worker → Master → Client/Manager.
 *
 * Depending on the request type, it can include:
 * success/failure info
 * a message
 *  a list of stores (for search)
 *  a sales summary (for analytics)
 *  or a total cost (for purchases)
 */
public class Response implements Serializable {

    private static final long serialVersionUID = 1L;

    //success/failure and message
    private boolean success;
    private String message;

    //used when the response is returning search results
    private List<Store> stores;

    //If the response includes manager sales summary
    // (storeName -> units sold)
    private Map<String, Integer> salesSummary;

    //if the response includes total purchase cost
    //(e.g. "BUY" request)
    private double purchaseTotal;
    private String orderId;          // sent back after BUY

    // Constructors


    //success/failure constructor
    public Response(boolean success, String message) {
        this.success = success;
        this.message = message;
    }

    //for a search or anything returning a List<Store>
    public Response(boolean success, String message, List<Store> stores) {
        this.success = success;
        this.message = message;
        this.stores = stores;
    }

    //for manager queries returning a sales summary
    public Response(boolean success, String message, Map<String, Integer> salesSummary) {
        this.success = success;
        this.message = message;
        this.salesSummary = salesSummary;
    }

    //for a "BUY" request returning the total purchase cost
    public Response(boolean success, String message, double purchaseTotal) {
        this.success = success;
        this.message = message;
        this.purchaseTotal = purchaseTotal;
    }


    // Getters & Setters


    public boolean isSuccess() {
        return success;
    }
    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getMessage() {
        return message;
    }
    public void setMessage(String message) {
        this.message = message;
    }

    public List<Store> getStores() {
        return stores;
    }
    public void setStores(List<Store> stores) {
        this.stores = stores;
    }

    public Map<String, Integer> getSalesSummary() {
        return salesSummary;
    }
    public void setSalesSummary(Map<String, Integer> salesSummary) {
        this.salesSummary = salesSummary;
    }

    public double getPurchaseTotal() {
        return purchaseTotal;
    }
    public void setPurchaseTotal(double purchaseTotal) {
        this.purchaseTotal = purchaseTotal;
    }
    public String getOrderId() { return orderId; }

    // ② new constructor for BUY
    public Response(boolean ok,
                    String msg,
                    double purchaseTotal,
                    String orderId) {
        this.success       = ok;
        this.message       = msg;
        this.purchaseTotal = purchaseTotal;
        this.orderId       = orderId;
    }
}
