package shared;

//classe delle operazioni
public class operation<T> {

    private String operation;
    private T values;

    public operation(String operation , T values){

        this.operation = operation;
        this.values = values;
    }

    //getter
    public String getOperation(){
        return operation;
    }

    //getter
    public T getValues(){
        return values;
    }
}







