package server;

import com.google.gson.*;
import shared.account;
import shared.order;

import java.io.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static server.serverMain.evasiFileName;

public class OrderBook {

    //IMPLEMENTAZIONE SINGLETON
    /*
        Come si fa? Da ingegneria:

        1) Si rende il costruttore della classe privato
            private ChocolateBoiler() = { ... }
        2) Si aggiunge un oggetto statico privato (che conterrà l’unica istanza disponibile)
            private static ChocolateBoiler _chocolateBoiler = new ChocolateBoiler()
        3) Si rende l’unica istanza disponibile accessibile solo attraverso un metodo statico
            public static ChocolateBoiler getChocolateBoiler() { return _chocolateBoiler; }
    */
    //costruttore privato per non essere richiamato
    private OrderBook(){}

    //creo unica istanza statica della classe
    private static final OrderBook instance = new OrderBook();

    //unico metodo per accedere alla classe
    public static OrderBook getInstance(){ return instance; }

    //-------------------------//

    //comparatore
    static Comparator<order> orderComparator = new Comparator<order>() {

        @Override
        public int compare(order o1, order o2) { //funzione per ordinare le code di priorità

            if(Objects.equals(o1.getOrderPrice(), o2.getOrderPrice())){ return Integer.compare(o1.getOrderId(), o2.getOrderId()); } //se il prezzo è uguale ritorna l'ordine più vecchio
            else if(Objects.equals(o1.getType(), "ask")){return Integer.compare(o1.getOrderPrice(), o2.getOrderPrice());}//chi vende viene ordinato in modo crescente
            else return Integer.compare(o2.getOrderPrice() , o1.getOrderPrice() );//chi acquista viene ordinato in modo decrescente
        }
    };

    //-----------------------//

    //contatore per ID
    public static AtomicInteger orderId = new AtomicInteger(0); //variabile atomica per contare l'Id

    //unica coda priority
    private static final PriorityBlockingQueue<order> buy = new PriorityBlockingQueue<order>(500 , orderComparator); //coda ordinata per priorità
    private static final PriorityBlockingQueue<order> sell = new PriorityBlockingQueue<order>(500 ,orderComparator);

    //metodo per accedere alla coda
    public static PriorityBlockingQueue<order> getBuyQueue(){return buy;}
    public static PriorityBlockingQueue<order> getSellQueue(){return sell;}

    //metodo per vedere il prezzo corrente
    public static Integer currentBuyPrice(){
        order peek = buy.peek();
        return peek != null ? peek.getOrderPrice() : null;
    }

    public static Integer currentSellPrice(){
        order peek = sell.peek();
        return peek != null ? peek.getOrderPrice() : null;
    }
    //-------------------------//{

    //metodo per inserire ordine di acquisto
    public static boolean addLimitOrder(order order){
        //System.out.println("[ORDER BOOK] : Ordine da aggiungere " + order);
        if(Objects.equals(order.getType(), "bid")) return buy.offer(order); //offer : inserisce un elemento, restituisce true se riesce
        else if(Objects.equals(order.getType(), "ask")) return sell.offer(order);
        return false; //caso errore
    }

    public static boolean removeLimitOrder(int orderId) {
        //cerco l'ordine nelle code di ask e bid
        for (order x : buy) {
            if (x.getOrderId() == orderId) {
                return buy.remove(x);
            }
        }

        for (order x : sell) {
            if (x.getOrderId() == orderId) {
                return sell.remove(x);
            }
        }

        return false; //ordine non trovato
    }
    //--------------------------------------////

    //unica chashmap per gestire stop order
    private static final ConcurrentHashMap<Integer , order > stopOrder = new ConcurrentHashMap<>();

    //metodo per acceddere alla mappa degli stop order
    public static ConcurrentHashMap<Integer , order> getStopOrder(){return stopOrder;}

    //metodo per aggiungere stop order alla mappa
    public static void addStopOrder(order order){ stopOrder.put(order.getOrderId(), order) ;}

    //metodo per rimuovere stop order dalla mappa
    public static boolean removeStopOrder(order order){return stopOrder.remove(order.getOrderId()) != null ;}

    //--------------------------------------------///

    //metodo per eseguire ordine ritorna 0/-1 ok/err
    public static List<order> executeOrder(order order){
        System.out.println("[ORDER BOOK] : Ordine che sta per essere eseguito " + order);
        int remainingSize = order.getSize(); //contatore per la grandezza

        //caso ordine limite che può essere parzialmente evaso
        if(order.getOrderType().equals("limit")){

            //creo lista degli ordini evasi
            List<order> executeOrders;

            //imposto coda corretta in base al tipo di ordine ask/bid
            if(order.getType().equals("ask")) {
                //ordine di vendita -> rimuovo dalla coda degli acquisti
                executeOrders = partialevaso(remainingSize , order.getOrderPrice() , "ask" ,  buy);

            }else{
                //ordine di acquisto -> rimuovo della coda delle vendite
                executeOrders = partialevaso(remainingSize , order.getOrderPrice() , "bid", sell);
            }

            if(executeOrders==null){ //caso errore non sono stati evasi ordini ritorno null
                System.out.println("[ORDER BOOK] : L'ordine limite non può essere evaso - prezzo non adeguato o nessun ordine corrispondente");

                //aggiungo comunque l'ordine alla coda giusta se non è stato evaso per prezzo errato
                addLimitOrder(order);

                return null;

            }else{

                //devo rimvuovere la size evase parzialmente dal mio ordine limite
                for(order evasi : executeOrders){
                    remainingSize-= evasi.getSize();
                }

                //se la size rimanente è 0 allora l'ordine è stato evaso completamente e non lo devo aggiungere alla coda di priorità
                if(remainingSize <= 0){
                    executeOrders.add(order); //caso ordine evaso completamente lo aggiungo alla lista degli ordini evasi
                    saveExecuteOrder(executeOrders , evasiFileName); //salvo ordini evasi nel file
                    return executeOrders; //ritorno la lista degli ordini evasi
                }

                //per la parte evasa dell'ordine faccio una copia e la aggiungo nella lista degli ordini evasi
                order orderEvasePart = new order(order);
                orderEvasePart.setSize(order.getSize() - remainingSize); //imposto la size correttamente per la parte evasa
                executeOrders.add(orderEvasePart);

                //per la parte non evasa la aggiungo alla coda di priorità
                order.setSize(remainingSize); //imposto la size corretta
                addLimitOrder(order);

                //salvo ordini evasi nel file
                saveExecuteOrder(executeOrders , evasiFileName);
                return executeOrders;
            }

        } else if (order.getOrderType().equals("market") || order.getOrderType().equals("stop")) {
            //altri casi (market, stop) evasi completamente
            //creo lista degli ordini evasi
            List<order> executeOrders;
            if(order.getType().equals("ask")){
                //ordine di vendita -> rimuovo dalla coda degli acquisti
                executeOrders = evaso(remainingSize , buy);

            }else{
                //ordine di acquisto -> rimuovo della coda delle vendite
                executeOrders = evaso(remainingSize , sell);
            }

            if(executeOrders==null){
                //caso errore non sono stati evasi ordini ritorno null
                return null;
            }else{
                //caso ok dove sono stati evasi gli ordini e gli aggiungo quello inziale
                executeOrders.add(order);
                saveExecuteOrder(executeOrders , evasiFileName);
                return executeOrders;
            }
        }
        return null;
    }

    //PER MARKET ORDER (STOP ORDER SI COMPORTANO COME I MARKET)
    //ritorno una lista di ordini evasi o null se non sono presenti abbastanza ordini per eseguire l'ordine principale
    static List<order> evaso(int remainingSize, PriorityBlockingQueue<order> queue) {
        List<order> takeOrders = new ArrayList<>(); //creo lista per gli ordini possibili da evadere

        try {
            while(remainingSize > 0) { //fino a che l'ordine non è stato controllato tutto

                order headOrder = queue.poll( 100 , TimeUnit.MILLISECONDS);  // potrei usare la poll con timeout (BLOCCANTE)

                if(headOrder == null) { //caso mancano gli ordini

                    queue.addAll(takeOrders); // Ripristino gli ordini già controllati
                    return null; //ritorno errore
                }

                if(remainingSize - headOrder.getSize() < 0) { //se la size rimanente dell'ordine da evadere è minore della controparte
                    //creo copia dell'ordine con size evasa
                    order partialOrder = new order(headOrder);
                    partialOrder.setSize(remainingSize);
                    //aggiungo ordine parziale nella lista degli ordini evasi
                    takeOrders.add(partialOrder);

                    //aggiorno la size dell'ordine originale da reinserire nella coda
                    int resize = headOrder.getSize() - remainingSize; //modifico la grandezza
                    headOrder.setSize(resize); //aggiorno la size del ordine da reinserire
                    queue.add(headOrder); //reinserisco nella coda

                    return takeOrders; //ok

                } else {
                    takeOrders.add(headOrder); //aggiungo ordine alla lista di quelli controllati
                    remainingSize -= headOrder.getSize(); //aggiorno la size rimanente da evadere
                }
            }

            return takeOrders; //ok

        } catch (InterruptedException e) {

            System.err.println("[ORDER BOOK] : Errore " + e.getMessage());

            // Ripristino ordini in caso di interruzione
            queue.addAll(takeOrders);
            Thread.currentThread().interrupt();  // Mantieni lo stato di interruzione
            return null;
        }
    }

    //PER ORDINI LIMIT
    //deve prelevare gli ordini dalla coda fino a che quest'ultima non sia vuota o il prezzo non sia più vantaggioso o la l'ordine principale è stato evaso per la sua intera grandezza
    private static List<order> partialevaso(int remainingSize, int limitPrice , String orderType,  PriorityBlockingQueue<order> queue) {
        List<order> takeOrders = new ArrayList<>();


            //ottengo l'ordine della testa senza estrarlo per verificare il prezzo
            order peekOrder = queue.peek();
            //controllo iniziale sul prezzo prima di iniziare l'esecuzione
            if (peekOrder != null) {
                //se il prezzo non è adeguato, ritorna null (nessun ordine da eseguire)
                if (Objects.equals(orderType, "ask") && peekOrder.getOrderPrice() < limitPrice) {
                    System.out.println("[ORDER BOOK] : Prezzo non adeguato per ordine di vendita - Richiesto: " + limitPrice + ", Offerto: " + peekOrder.getOrderPrice());
                    return null;
                } else if (Objects.equals(orderType, "bid") && peekOrder.getOrderPrice() > limitPrice) {
                    System.out.println("[ORDER BOOK] : Prezzo non adeguato per ordine di acquisto - Richiesto: " + limitPrice + ", Offerto: " + peekOrder.getOrderPrice());
                    return null;
                }
            }

        while (remainingSize > 0) { //fino a che non provo ad evadere tutto l'ordine

            order headOrder = queue.poll();// rimuovo dalla testa o ritorno null se la coda è vuota
            //se non ci sono più ordini
                if(headOrder == null) {
                    return takeOrders.isEmpty() ? null : takeOrders; //ritorno la lista di ordini evasi fino a questo momento o null se vuota (scrivo così perchè dava problemi)
                }

                int headSize = headOrder.getSize();

                //se il limite di prezzo non è soddisfatto ritorno la lista degli ordini evasi fino a questo momento
                //devo vendere ad un prezzo maggiore o uguale del prezzo limite non accetto il contrario
                if(Objects.equals(orderType, "ask") && headOrder.getOrderPrice() < limitPrice ) {
                    queue.put(headOrder); //inserisco di nuovo l'ordine non evaso in coda
                    return takeOrders.isEmpty() ? null : takeOrders;
                } else if (Objects.equals(orderType, "bid") && headOrder.getOrderPrice() > limitPrice) {
                    queue.put(headOrder); //inserisco di nuovo l'ordine non evaso in coda
                    return takeOrders.isEmpty() ? null : takeOrders;
                }

                //caso ordine principale più piccolo della controparte
                if (remainingSize - headOrder.getSize() < 0) { //controllo se l'ordine da evadere è più piccolo della controparte in modo tale da ridurre la controparte al posto di eliminarla
                    //creo copia dell'ordine con size evasa
                    order partialOrder = new order(headOrder);
                    partialOrder.setSize(remainingSize);
                    //aggiungo ordine parziale nella lista degli ordini evasi
                    takeOrders.add(partialOrder);

                    headOrder.setSize(headSize - remainingSize); //aggiorno la size rimanente dell'ordine originale
                    queue.put(headOrder); //inserisco di nuovo l'ordine in coda
                    return takeOrders; //ritorno gli ordini che coprono l'intera remaining size
                }

                remainingSize -= headOrder.getSize(); //aggiorno la size rimanente da evadere
                takeOrders.add(headOrder);


        }
        return takeOrders;
    }

    //salva ordine evaso e gli inserisce la data di evasione
    public static void saveExecuteOrder(List<order> evasi, String evasiFileName) {
        try {
            //leggo prima il file
            File file = new File(evasiFileName);

            //creo array per prendere ordini già esistenti
            JsonArray existingOrders = new JsonArray();

            //se il file esiste e non è vuoto
            if (file.exists() && file.length() > 0) {
                //leggo il file
                try (FileReader reader = new FileReader(evasiFileName)) {
                    //prendo primo elemento che sarebbe un array
                    JsonElement element = JsonParser.parseReader(reader);
                    //se è un array
                    if (element.isJsonArray()) {
                        //aggiungo l'array alla variabile
                        existingOrders = element.getAsJsonArray();
                    }
                } catch (Exception e) {
                    System.err.println("[ORDER BOOK] Errore lettura file " + e.getMessage());
                    // Se c'è un errore nella lettura, continuo con un array vuoto
                }
            }else{
                if (file.createNewFile()) {
                    System.out.println("File creato: " + file.getAbsolutePath());
                }
            }

            //aggiungo i nuovi ordini evasi all'array di quelli già esistenti
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            for (order order : evasi) {
                order.setTimestamp(System.currentTimeMillis()); //setto il timestamp perchè l'ordine e stato evaso
                existingOrders.add(gson.toJsonTree(order)); //aggiungo l'ordine
            }

            //scrivo l'array aggiornato nel file
            try (FileWriter writer = new FileWriter(evasiFileName)) {
                gson.toJson(existingOrders, writer);
            }

            System.out.println("[ORDER BOOK] Ordini evasi salvati nel file");
        } catch (IOException e) {
            System.err.println("[ORDER BOOK] Errore durante il salvataggio degli ordini evasi: " + e.getMessage());
        }
    }

    public static String findUserFromOrderId(int orderId){
        for(account user : CHashMap.getInstance().getUsers()){
            if(user.existOrder(orderId)){
                System.out.println("[FIND USER] : l'ordine con ID " + orderId + " appartiene a " + user);
                return user.getUsername();
            }
        }
        return null;
    }


}
