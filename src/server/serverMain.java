package server;

import com.google.gson.*;
import org.json.JSONArray;
import org.json.JSONObject;
import shared.*;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

import static server.OrderBook.*;

public class serverMain {

    public static int PORT;
    public static int maxDelay;
    //public static String HOST
    public static String fileName;
    public static String orderFileName;
    public static String evasiFileName;


    //creo cached thread pool
    public static final ExecutorService pool = Executors.newCachedThreadPool();
    public static ServerSocket serverSocket;
    public static DatagramSocket datagramSocket;
    private static final byte[] bufferUDP = new byte[1024];


    public static void main(String[] args){

        try{

            //leggo dati dal file di configurazione
            readConfig("serverConfig.properties");

            //carico hashmap da file
            try {
                //leggo il file users
                File file = new File(fileName);

                //creo l'istanza singleton della mappa degli utenti
                CHashMap istanceCHashMap = CHashMap.getInstance();

                //se il file esiste e non è vuoto
                if (file.exists() && file.length() > 0) {
                    //leggo il file come un array JSON
                    try (FileReader reader = new FileReader(fileName)) {
                        //parso il file in un elemento JSON
                        JsonElement element = JsonParser.parseReader(reader);

                        //se è un array lo converto in un array
                        if (element.isJsonArray()) {
                            JsonArray usersArray = element.getAsJsonArray();
                            Gson gson = new Gson();

                            //converto ogni elemento in un account e lo aggiungo alla mappa
                            for (JsonElement userElement : usersArray) {
                                account user = gson.fromJson(userElement, account.class);
                                istanceCHashMap.putUser(user);
                            }
                        }
                    }

                    System.out.println("CHash map caricata: " + CHashMap.getUserHashMap());

                } else {

                    //se il file non esiste lo creo
                    try {
                        if (file.createNewFile()) {
                            System.out.println("File creato: " + file.getAbsolutePath());
                            //inizializza con un array vuoto
                            try (FileWriter writer = new FileWriter(file)) {
                                writer.write("[]");
                            }
                        }
                    } catch (IOException ex) {
                        System.err.println("Errore durante la creazione del file: " + ex.getMessage());
                    }
                }
            } catch (IOException ex) {
                System.err.println("Errore durante il caricamento degli utenti: " + ex.getMessage());
            }

            //carico orderBook da file (ordini limit e ordini stop)
            try {
                File orderFile = new File(orderFileName);

                //se il file esiste e non è vuoto
                if (orderFile.exists() && orderFile.length() > 0) {
                    //leggo il file come un oggetto JSON
                    try (FileReader reader = new FileReader(orderFileName)) {
                        //parso il file in un elemento JSON
                        JsonElement element = JsonParser.parseReader(reader);

                        //se è un oggetto lo salvo
                        if (element.isJsonObject()) {
                            JsonObject ordersObject = element.getAsJsonObject();
                            Gson gson = new Gson();

                            //imposto il contatore orderID che si trova come primo elemento
                            if (ordersObject.has("orderIdCounter")) {
                                int savedOrderId = ordersObject.get("orderIdCounter").getAsInt();
                                OrderBook.orderId.set(savedOrderId);
                                System.out.println("[ORDER BOOK] : OrderID counter ripristinato a " + savedOrderId);
                            }

                            //processo gli ordini
                            if (ordersObject.has("Trades")) { //se esiste l'oggetto Trades
                                JsonArray orders = ordersObject.getAsJsonArray("Trades"); //lo salvo in un array JSON
                                for (JsonElement orderElement : orders) { //per ogni ordine
                                    order order = gson.fromJson(orderElement, order.class);

                                    if (Objects.equals(order.getOrderType(), "limit")) {
                                        OrderBook.addLimitOrder(order);
                                    } else if (Objects.equals(order.getOrderType(), "stop")) {
                                        OrderBook.addStopOrder(order);
                                    }


                                }
                            }


                        }
                    }

                }else {
                    //se il file non esiste lo creo
                    try {
                        if (orderFile.createNewFile()) {
                            System.out.println("File creato: " + orderFile.getAbsolutePath());
                        }
                    } catch (IOException ex) {
                        System.err.println("Errore durante la creazione del file: " + ex.getMessage());
                    }
                }
            } catch (IOException ex) {
                System.err.println("Errore durante il caricamento degli ordini: " + ex.getMessage());
            }


            System.out.println("Order book caricato con gli ordini limit bid:" + OrderBook.getBuyQueue() +"\n ask :"+ OrderBook.getSellQueue());
            System.out.println("Order book caricato con gli ordini Stop:" + OrderBook.getStopOrder());

            //creo socket che sta in attesa delle connessioni TCP
            serverSocket = new ServerSocket(PORT);
            //creo socket per connessioni UDP
            datagramSocket = new DatagramSocket(PORT);

            //controllo
            System.out.printf("[SERVER] Server TCP in ascolto sulla porta %d\n" , PORT);

            //creo thread che termina il pool e salva utenti nel file utenti.json
            Runtime.getRuntime().addShutdownHook( new TerminationHandler(maxDelay, pool, serverSocket, fileName,orderFileName,datagramSocket) ); //ottiene l'istanza del programma in esecuzione, addShut... registra un thread che termina il pool di thread con ctrl c

            //creo thread per stopOrder
            Thread stopOrderThread = new Thread(new stopOrderThread());
            stopOrderThread.start();

            while(true){

                //creo socket per nuova connessione
                Socket socket = null;

                try {
                    //accetto la nuovo connessione TCP
                    socket = serverSocket.accept();
                }catch(SocketException e){break;}

                System.out.println("[SERVER] : connessione TCP con successo al cliente " + socket.getInetAddress().getHostAddress());


                //creo nuovo thread nel pool e gli passo il socket
                pool.execute(new Worker(socket, maxDelay , datagramSocket));
            }

        } catch (SocketException e) {
            System.err.println("[SERVER] : Errore durante la creazione del socket: " + e.getMessage());
        }catch(Exception e){
            System.err.printf("[SERVER] : %s\n" , e.getMessage());
            System.exit(1);
        }
    }

    // Metodo che legge il file di configurazione del server
    public static void readConfig(String configFile) {
        try (InputStream input = serverMain.class.getClassLoader().getResourceAsStream(configFile)){ //se va male ritorna null

            // carico il file di configurazione
            if(input == null) {
                throw new FileNotFoundException(configFile);
            }

            // creo oggetto Properties per memorizzare le coppie chiave-valore
            Properties prop = new Properties();

            // carico le proprietà del file in input
            prop.load(input);

            // recupero i valori e li converto nel tipo corretto
            PORT = Integer.parseInt(prop.getProperty("port"));
            //HOST = prop.getProperty("host");
            maxDelay = Integer.parseInt(prop.getProperty("maxDelay"));
            fileName = prop.getProperty("fileName");
            orderFileName = prop.getProperty("orderFileName");
            evasiFileName = prop.getProperty("evasiFileName");


        } catch (FileNotFoundException e) {
            System.err.println("Errore: file di configurazione non trovato.");
        } catch (IOException e) {
            System.err.println("Errore durante la lettura del file di configurazione.");
        }
    }

    public static Boolean sendNotification(List<order> orders){

        if(orders==null){
            System.err.println("[Notification] : Impossibilie eseguire l'evasione");
            return false;
        }

        try{

            HashMap<String , List<order>> allNotifications = new HashMap<>();

            //per ogni ordine inserisco in una mappa gli user associati a quell'order ID
            for(order order : orders) {

                //cerco l'user associato all'ordine
                String user = findUserFromOrderId(order.getOrderId());

                if (user != null) {
                    //se l'utente non è stato inserito nella mappa lo inserisco associandogli una lista vuota
                    //se l'utente è presente inserisco l'ordine nella mappa
                    allNotifications.computeIfAbsent(user, k->new ArrayList<>()).add(order);
                } else {
                    System.err.println("[NOTIFICATION] : Non è stato trovato un utente associato all'ordine ID: " + order.getOrderId());
                }

            }

            //devo ciclare le entry in modo tale da inserire l'username nella creazione del pacchetto
            //per ogni utente creo un pacchetto e gli inserisco i suoi ordini evasi
            for(Map.Entry<String, List<order>> entry : allNotifications.entrySet()){

                //creo oggetto JSON, ho cambiato libreria perchè più comoda di GSON in questo caso
                JSONObject notification = new JSONObject();
                //aggiungo il primo elemento dell'oggetto
                notification.put("notification", "closedTrades");
                //creo array di ordini
                JSONArray trades = new JSONArray();

                for(order order : entry.getValue()){
                    //costruisco messaggio JSON
                    JSONObject orderJSON = new JSONObject();
                    orderJSON.put("orderId", order.getOrderId());
                    orderJSON.put("type", order.getType());
                    orderJSON.put("orderType", order.getOrderType());
                    orderJSON.put("size", order.getSize());
                    orderJSON.put("price", order.getOrderPrice());
                    orderJSON.put("timestamp", order.getTimestamp());
                    trades.put(orderJSON);
                }

                notification.put("trades", trades);
                System.out.println("[NOTIFICATION] : " + notification);

                //scrivo il messaggio in un buffer
                byte[] buffer = notification.toString().getBytes();

                //prendo l'ip e la porta per costruire pacchetto
                InetAddress clientAddress = CHashMap.getUserHashMap().get(entry.getKey()).getClientAddress();
                int clientPort = CHashMap.getUserHashMap().get(entry.getKey()).getClientPort();

                //check
                System.out.println("[NOTIFICATION] Tentativo di invio a: " + clientAddress + ":" + clientPort);

                //creo pacchetto
                DatagramPacket packet = new DatagramPacket(buffer , buffer.length , clientAddress , clientPort) ;
                System.out.println("[NOTIFICATION] : DatagramPacket -> " + packet);

                //invio il pacchetto al destinatario
                datagramSocket.send(packet);


            }

        }catch(Exception e){
            System.err.println("[NOTIFICATION] : Errore durante l'invio della notifica : " + e.getMessage());
        }
        return true;
    }

    public static class stopOrderThread implements Runnable{

        public void run() {
            System.out.println("[STOP ORDER THREAD] : Pronto ad eseguire gli ordini");
            System.out.println("[STOP ORDER THREAD] : Ordini stop in memoria: " + getStopOrder().size());

            while(!Thread.currentThread().isInterrupted()){
                try {
                    for (Map.Entry<Integer , order> entry : getStopOrder().entrySet()) {

                        Integer orderId = entry.getKey();
                        order stopOrder = entry.getValue();
                        Integer currentBuyPrice = currentBuyPrice();
                        Integer currentSellPrice = currentSellPrice();


                        if(Objects.equals(stopOrder.getType(), "ask")){
                            //System.out.println("[STOP ORDER THREAD] : Attivo - vedo se ordine stop di vendita " + orderId + "  con il prezzo corrente di acquisto " + currentBuyPrice);
                            if(currentBuyPrice != null){
                                if(stopOrder.getOrderPrice() >= currentBuyPrice) { //se il prezzo cala troppo vendo in automatico (rispetto al prezzo di acquisto)

                                    List<order> executedOrders = executeOrder(stopOrder); //salvo gli ordini eseguiti
                                    if (executedOrders != null) {
                                        sendNotification(executedOrders);
                                        getStopOrder().remove(orderId); //se l'esecuzione è avvenuta posso rimuovere l'ordine dalla lista degli ordini
                                        System.out.println("L'ordine di stop è stato eseguito correttamente : " + stopOrder);
                                    }
                                }
                            }
                        }else if(Objects.equals(stopOrder.getType(), "bid")) { //se il prezzo sale troppo compro in automatico (rispetto al prezzo di vendita)
                            //System.out.println("[STOP ORDER THREAD] : Attivo - vedo se ordine stop di acquisto " + orderId + "  con il prezzo corrente di vendita " + currentSellPrice);
                            if (currentSellPrice != null) {
                                if (stopOrder.getOrderPrice() <= currentSellPrice) {

                                    List<order> executedOrders = executeOrder(stopOrder);
                                    if (executedOrders != null) {
                                        sendNotification(executedOrders);
                                        getStopOrder().remove(orderId); //se l'esecuzione è avvenuta posso rimuovere l'ordine dalla lista degli ordini
                                        System.out.println("L'ordine di stop è stato eseguito correttamente : " + stopOrder);
                                    }
                                }
                            }
                        }
                    }
                    //aspetta prima di ricontrollare
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    System.err.printf("[STOP ORDER THREAD] : %s\n", e.getMessage());
                }
            }
        }
    }
}







