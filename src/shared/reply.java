package shared;

public class reply{
    
    private int response;
    private String errorMessage;
    private int orderId;

    public reply() {} //per Gson

    public reply(int orderID){
        this.response = 0;
        this.orderId = orderID;
    }

    public reply(int response, String errorMessage){
        
        this.response = response;
        this.errorMessage = errorMessage;
    }
    
    //getter risposta
    public int getResponse(){
        return response;
    }
    
    //getter messaggio
    public String getErrorMessage(){return errorMessage;}

    //getter orderId
    public int getOrderId(){return orderId;}
}
