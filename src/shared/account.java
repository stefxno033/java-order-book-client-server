package shared;

import java.net.InetAddress;
import java.util.Collection;
import java.util.HashMap;
import java.util.Set;

//classe degli account
public class account {

    private final String username;
    private String password;
    private String old_password;
    private String new_password;
    private InetAddress clientAddress;
    private int clientPort;
    private final HashMap<Integer,Boolean> orders = new HashMap<Integer,Boolean>();

    //transient evita la serializzazione automatica della classe gson
    private transient boolean logged = false;


    public account(String username ,String password){
        this.username = username;
        this.password = password;

    }

    public account(String username ,String old_password , String password){
        this.username = username;
        this.old_password = old_password;
        this.new_password = password;

    }

    public account(String username ,String password , InetAddress clientAddress , int clientPort ){
        this.username = username;
        this.password = password;
        this.clientAddress = clientAddress;
        this.clientPort = clientPort;

    }

    public String getUsername() { return username; }

    public String getPassword() {
        return password;
    }

    public String getOldPassword() {return old_password; }

    public String getNewPassword() {return new_password; }

    public boolean isLogged() { return logged; }

    public void setLogged(){
        logged = true;
    }

    public void setNotLogged(){
        logged = false;
    }

    public void setNewPassword(String password){ this.password = password; }

    public String toString() {
        return "{" +
                "username='" + username + '\'' +
                ", password='" + password + '\'' +
                ", clientAddress=" + (clientAddress != null ? clientAddress.getHostAddress() : "null") +
                ", clientPort=" + clientPort +
                ", logged=" + logged +
                ", ordini=" + orders.size() +
                "}";
    }

    //parte UDP
    public InetAddress getClientAddress() {return clientAddress; }
    public int getClientPort() {return clientPort; }

    //mappa ordini singolo utente
    public void addOrder(int orderId){
        orders.put(orderId,false);
    }
    public Boolean checkOrder(int orderId){return orders.containsKey(orderId);}
    public void isEvaso(int orderId){
        orders.replace(orderId,true);
    }
    public boolean existOrder(int orderId){
        return orders.containsKey(orderId);
    }
    public void removeOrder(int orderId){
        orders.remove(orderId);
    }
    public HashMap<Integer,Boolean> allOrders(){return orders;}


}
