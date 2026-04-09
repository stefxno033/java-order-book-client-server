package shared;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import java.io.FileReader;
import java.lang.reflect.Type;
import java.util.List;

//classe dell'ordine
public class order  {
    private int orderId;
    private String type;
    private String orderType;
    private int size;
    private int price;
    private long timestamp;


    public order(int orderId){
        this.orderId = orderId;
    } //per cancelOrder

    public order(String type , int size){ //per marketOrder
        this.type = type;
        this.size = size;
    }

    public order(String type , int size , int price){//per gli altri ordini
        this.type = type;
        this.size = size;
        this.price = price;
    }

    //copia ordine da altro ordine
    public order(order copyorder){
        this.orderId = copyorder.orderId;
        this.type = copyorder.type;
        this.orderType = copyorder.orderType;
        this.size = copyorder.size;
        this.price = copyorder.price;
        this.timestamp = copyorder.timestamp;
    }

    public int getOrderId() { return orderId; }
    public String getType() { return type; }
    public String getOrderType() { return orderType; }
    public int getSize() { return size; }
    public int getOrderPrice() { return price; }
    public long getTimestamp() { return timestamp; }

    public void setOrderId(int orderId) { this.orderId = orderId; }
    public void setSize(int size) { this.size = size; }
    public void setType(String type) { this.type = type; }
    public void setOrderType(String orderType) { this.orderType = orderType; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    public void setPrice(int price) { this.price = price; }

    public String toString() {
        return "Order{" +
                "orderId=" + orderId +
                ", type='" + type + '\'' +
                ", orderType='" + orderType + '\'' +
                ", size=" + size +
                ", price=" + price +
                ", timestamp=" + timestamp +
                '}';
    }



}
