package server;

import com.google.gson.*;

import java.io.*;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.Socket;


import java.text.SimpleDateFormat;
import java.util.*;

import shared.*;

import static server.OrderBook.*;
import static server.serverMain.evasiFileName;
import static server.serverMain.sendNotification;

public class Worker implements Runnable{
    private final Socket socket;
    private BufferedReader input;
    private PrintWriter output;
    private final CHashMap istanceCHashMap = CHashMap.getInstance();
    private String username; //per il logout
    private int maxDelay; //millisecondi prima di chiudere la connessione con il client
    private InetAddress clientAddress;
    private int UDP_PORT;
    private DatagramSocket datagramSocket;

    //costruttore
    public Worker(Socket socket , int maxDelay , DatagramSocket datagramSocket){
        this.socket = socket;
        this.maxDelay = maxDelay;
        this.datagramSocket = datagramSocket;
    }

    public void run(){
        try{
            input = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            output = new PrintWriter(socket.getOutputStream(), true);

            String inputLine;

            while((inputLine = input.readLine()) != null){ //fino a che il client non manda null, cioè la connessione è stata chiusa correttamente

                System.out.println("[WORKER] : In attesa di richieste ");
                socket.setSoTimeout(maxDelay);  //limite massimo di attesa della read prima di chiudere il socket

                //ricevo/deserealizzo richiesta
                operation<?> newRequest = receiveRequest(inputLine);

                //stampo oggetto
                System.out.println("[WORKER] Messaggio ricevuto : " + newRequest.getOperation());

                //controllo il tipo di operazione della richiesta
                switch (newRequest.getOperation()){

                    case "register":

                        //cast della richiesta in tipo accoount
                        account newAccount = (account) newRequest.getValues();

                        //caso errore richiesta vuota
                        if(newAccount == null){
                            sendReply(new reply(103 , "other error cases"));
                            break;
                        }

                        System.out.println("[WORKER] : Valore ricevuto "+ newAccount.getUsername() + " " + newAccount.getPassword());

                        //mi salvo l'username che associo a questo thrade
                        username = newAccount.getUsername();

                        //mi salvo i dati del client per la connessione UDP
                        clientAddress = newAccount.getClientAddress();
                        UDP_PORT = newAccount.getClientPort();

                        //inserisco utente nella mappa e mando risposta al client
                        sendReply(istanceCHashMap.putUser(newAccount));

                        //visualizzo la hash map aggiornata - da eliminare
                        System.out.println("[WORKER] : Ecco la mappa");
                        CHashMap.printAllUsers();

                        break;
                    case "updateCredentials":

                        //cast della richiesta in tipo account
                        account updateAccount = (account) newRequest.getValues();

                        //caso errore richiesta vuota
                        if(updateAccount == null){
                            sendReply(new reply(105 , "other error cases"));
                            break;
                        }

                        System.out.println("[WORKER] : Valore ricevuto "+ updateAccount.getUsername() + " " + updateAccount.getOldPassword() + " " + updateAccount.getNewPassword() );

                        //aggiorno credenziali e mando risposta al client
                        sendReply(istanceCHashMap.updateUser(updateAccount));

                        //visualizzo la hash map aggiornata - da eliminare
                        System.out.println("[WORKER] : Ecco la mappa aggiornata");
                        CHashMap.printAllUsers();

                        break;
                    case "login":

                        //cast della richiesta in tipo accoount
                        account loginAccount = (account) newRequest.getValues();

                        //caso errore richiesta vuota
                        if(loginAccount == null){
                            sendReply(new reply(103 , "other error cases"));
                            break;
                        }

                        System.out.println("[WORKER] : Valore ricevuto "+ loginAccount.getUsername() + " " + loginAccount.getPassword());

                        //eseguo il login e mando risposta al client
                        sendReply(istanceCHashMap.loginUser(loginAccount));

                        break;

                    case "logout":

                        //eseguo il logout e mando risposta al client
                        sendReply(istanceCHashMap.logoutUser(username));

                        break;

                    case "insertLimitOrder":

                        //cast della richiesta in tipo order
                        order limitOrder = (order) newRequest.getValues();

                        //caso errore richiesta vuota
                        if(limitOrder == null){
                            sendReply(new reply(-1));
                            break;
                        }


                        //aggiorno il contatore e setto l'id all'ordine
                        limitOrder.setOrderId(orderId.incrementAndGet());
                        //inserisco l'orderType (market,limit,stop)
                        limitOrder.setOrderType("limit");

                        System.out.println("[WORKER] : Ordine limit ricevuto  | Price " + limitOrder.getOrderPrice() + " OrderType " + limitOrder.getOrderType() + " Type " + limitOrder.getType() + " Size  "+ limitOrder.getSize() + " ID "+ limitOrder.getOrderId() + " | ");

                        //salvo ordine nella mappa degli ordini dell'utente
                        CHashMap.getUserHashMap().get(username).addOrder(orderId.intValue());
                        System.out.println("[WORKER] : ordini dell'utente " + username + " sono :" + CHashMap.getUserHashMap().get(username).allOrders());

                        //verifico se l'ordine può essere eseguito immediatamente
                        List<order> matchedOrders = null; //lista degli ordini eseguiti


                        //se ci sono degli ordini nelle code eseguo immediatamente
                        if( (limitOrder.getType().equals("bid") && currentSellPrice() != null) || (limitOrder.getType().equals("ask") && currentBuyPrice() != null) ){

                            //eseguo l'ordine immediatamente (la funzione in automatico aggiunge la parte rimanente da evadere nella coda di priorità)
                            matchedOrders = OrderBook.executeOrder(limitOrder);

                            if(matchedOrders != null) {
                                // Notifica l'utente dell'esecuzione dell'ordine
                                sendNotification(matchedOrders);

                                // Mando risposta al client
                                sendReply(new reply(limitOrder.getOrderId()));
                                break;
                            }

                            //se non vengono eseguiti ordini vuol dire che il prezzo non era adeguato, la funzione aggiunge in automatico l'ordine all'orderbook
                            sendReply(new reply(limitOrder.getOrderId()));
                            break;
                        }

                        // Se l'ordine non può essere eseguito immediatamente, aggiungo l'ordine al libro ordini
                        if(OrderBook.addLimitOrder(limitOrder)){
                            // Mando risposta al client
                            sendReply(new reply(limitOrder.getOrderId()));
                        } else {
                            // Mando risposta al client di errore
                            sendReply(new reply(-1));
                        }



                        break;

                    case "insertMarketOrder": //eseguito immediatamente

                        //cast della richiesta in tipo order
                        order marketOrder = (order) newRequest.getValues();

                        //caso errore richiesta vuota
                        if(marketOrder == null){
                            sendReply(new reply(-1));
                            break;
                        }

                        //aggiorno il contatore e setto l'id all'ordine
                        marketOrder.setOrderId(orderId.incrementAndGet());
                        //inserisco l'orderType (market,limit,stop)
                        marketOrder.setOrderType("market");

                        //imposta il prezzo di mercato in base al tipo di ordine
                        Integer price = null;
                        if (marketOrder.getType().equals("bid")) {
                            price = OrderBook.currentSellPrice(); //miglior prezzo di vendita per un acquisto
                        } else {
                            price = OrderBook.currentBuyPrice(); //miglior prezzo di acquisto per una vendita
                        }

                        //se non ci sono ordini disponibili, rifiuta l'ordine
                        if (price == null) {
                            sendReply(new reply(-1));
                            break;
                        }
                        marketOrder.setPrice(price);

                        System.out.println("[WORKER] : Ordine Market ricevuto  | Price " + marketOrder.getOrderPrice() + " OrderType " + marketOrder.getOrderType() + " Type " + marketOrder.getType() + " Size  "+ marketOrder.getSize() + " ID "+ marketOrder.getOrderId() + " | ");

                        //salvo ordine nella mappa degli ordini dell'utente
                        CHashMap.getUserHashMap().get(username).addOrder(orderId.intValue());
                        System.out.println("[WORKER] : ordini dell'utente " + username + " sono :" + CHashMap.getUserHashMap().get(username).allOrders());

                        //eseguo l'ordine con la funzione dell'OrdeBook
                        List<order> trades;
                        if((trades = executeOrder(marketOrder)) != null){ //esegue l'ordine ritornando la lista di ordini eseguiti

                            //mando risposta al client
                            sendReply(new reply(marketOrder.getOrderId()));

                            //mando notifica al client
                            sendNotification(trades);


                        }else{

                            //mando risposta al client di errore
                            sendReply(new reply(-1));
                        }

                        break;

                    case "insertStopOrder": //eseguito al prezzo indicato

                        //cast della richiesta in tipo order
                        order stopOrder = (order) newRequest.getValues();

                        //caso errore richiesta vuota
                        if(stopOrder == null){
                            sendReply(new reply(-1));
                            break;
                        }

                        //aggiorno il contatore e setto l'id all'ordine
                        stopOrder.setOrderId(orderId.incrementAndGet());
                        //inserisco l'orderType (market,limit,stop)
                        stopOrder.setOrderType("stop");

                        System.out.println("[WORKER] : Ordine stop ricevuto  | StopPrice " + stopOrder.getOrderPrice() + " OrderType " + stopOrder.getOrderType() + " Type " + stopOrder.getType() + " Size  "+ stopOrder.getSize() + " ID "+ stopOrder.getOrderId() + " | ");


                        //salvo ordine nella mappa degli ordini dell'utente
                        CHashMap.getUserHashMap().get(username).addOrder(orderId.intValue());
                        System.out.println("[WORKWE] : ordini dell'utente " + username + " sono :" + CHashMap.getUserHashMap().get(username).allOrders());


                        //inserisco ordine nella mappa degli stop order
                        OrderBook.addStopOrder(stopOrder);

                        //mando risposta al client
                        sendReply(new reply(stopOrder.getOrderId()));


                        break;

                    case "cancelOrder":

                        //cast della richiesta in tipo order
                        order cancelOrder = (order) newRequest.getValues();

                        //caso errore richiesta vuota
                        if(cancelOrder == null){
                            sendReply(new reply(101 , "other error cases"));
                            break;
                        }


                        System.out.println("[WORKER] : Richiesta di cancella l'ordine di ID: " + cancelOrder.getOrderId());

                        //controllo se ho effettuato questo ordine
                        if(!CHashMap.getUserHashMap().get(username).existOrder(cancelOrder.getOrderId())){
                            sendReply(new reply(101 , "order does not exist or belongs to different user"));
                            break;
                        }


                        //provo a rimuovere l'ordine dagli stopOrder
                        if(OrderBook.removeStopOrder(cancelOrder)){

                            //rimuovo l'ordine dalla mappa degli ordini del cliente
                            CHashMap.getUserHashMap().get(username).removeOrder(cancelOrder.getOrderId());

                            sendReply(new reply(100 , "OK"));
                            break;
                        };

                        //provoa a rimuovere l'ordine dai limit order
                        if(OrderBook.removeLimitOrder(cancelOrder.getOrderId())){

                            //rimuovo l'ordine dalla mappa degli ordini del cliente
                            CHashMap.getUserHashMap().get(username).removeOrder(cancelOrder.getOrderId());

                            sendReply(new reply(100 , "OK"));
                            break;
                        }

                        //mando messaggio di insuccesso
                        sendReply(new reply(101 , "order does not exist"));

                        break;

                    case "getPriceHistory":

                        //cast della richiesta in tipo date
                        date date = (date) newRequest.getValues();

                        //caso errore richiesta vuota
                        if(date == null){
                            sendReply(new reply(101 , "other error cases"));
                            break;
                        }


                        try {
                            //prendo il file degli ordini evasi
                            File file = new File(evasiFileName);

                            //Creo struttura per memorizzare le statistiche, con stringa = gg/mm/aaaa
                            Map<String, PriceStatistic> statisticheGiornaliere = new HashMap<>();

                            //creo array di risposta da riempire con le statistiche
                            JsonArray responseTradesArray = new JsonArray();

                            //se il file esiste e non è vuoto
                            if (file.exists() && file.length() > 0) {
                                //leggo il file
                                try (FileReader reader = new FileReader(evasiFileName)) {
                                    //prendo oggetto all'interno del file JSON cioè un array di ordini
                                    JsonElement element = JsonParser.parseReader(reader);

                                    //se l'elemento è un array
                                    if (element.isJsonArray()) {
                                        //metto tutti gli ordini in un array Json
                                        JsonArray allOrders = element.getAsJsonArray();
                                        Gson gson = new Gson();

                                        //formatto date per estrarre il mese e l'anno corretto
                                        SimpleDateFormat formatterMese = new SimpleDateFormat("MMyyyy");
                                        SimpleDateFormat formatterGiorno = new SimpleDateFormat("dd/MM/yyyy");

                                        //itero su tutti gli ordini dell'array
                                        for (JsonElement orderElement : allOrders) {
                                            //deserializzo in tipo ordine
                                            order order = gson.fromJson(orderElement, order.class);

                                            //converto timestamp in formato date
                                            Date orderDate = new Date(order.getTimestamp());

                                            //verifico se l'ordine appartiene al mese richiesto
                                            if (formatterMese.format(orderDate).equals(date.getDate())) {
                                                String giornoFormattato = formatterGiorno.format(orderDate);

                                                //inizializzazione delle statistiche giornaliere se non esistono
                                                statisticheGiornaliere.putIfAbsent(giornoFormattato,new PriceStatistic(order.getOrderPrice(), order.getOrderPrice(),order.getOrderPrice(), order.getOrderPrice()));

                                                //aggiornamento delle statistiche prendo le statistiche di quel giorno e le aggiorno con il prezzo dell'ordine
                                                PriceStatistic stats = statisticheGiornaliere.get(giornoFormattato);
                                                stats.aggiornaPrezzi(order.getOrderPrice());
                                            }
                                        }
                                    }
                                }
                            }

                            //creo risposta
                            JsonObject obj = new JsonObject();

                            //conversione delle statistiche in formato JSON e creazione oggetto con statistiche per ogni giorno
                            for (Map.Entry<String, PriceStatistic> entry : statisticheGiornaliere.entrySet()) {
                                JsonObject statGiornaliere = new JsonObject();
                                statGiornaliere.addProperty("data", entry.getKey());
                                statGiornaliere.addProperty("prezzoApertura", entry.getValue().getPrezzoApertura());
                                statGiornaliere.addProperty("prezzoChiusura", entry.getValue().getPrezzoChiusura());
                                statGiornaliere.addProperty("prezzoMassimo", entry.getValue().getPrezzoMassimo());
                                statGiornaliere.addProperty("prezzoMinimo", entry.getValue().getPrezzoMinimo());

                                responseTradesArray.add(statGiornaliere);
                            }

                            obj.add("statistics", responseTradesArray );

                            sendReply(new reply(100, obj.toString()));

                        } catch (Exception e) {
                            System.err.println("[WORKER] : getPriceHistory errore " + e);
                            sendReply(new reply(101, "Errore richiesta getPriceHistory"));
                        }

                        break;

                    default:

                        System.out.println("Operazione non valida");
                        break;
                }


            }

            System.out.println("[WORKER] : Client disconnesso");


        }catch(Exception e){
            System.err.println("[WORKER] Errore: " + e.getMessage());
        }finally {
            //chiudo le risorse anche in caso di errore
            //non faccio try with resources perchè creo conflitti con send reply

            try {
                if (input != null) input.close();
                if (output != null) output.close();
                if (socket != null && !socket.isClosed()) socket.close();
            } catch (Exception e) {
                System.err.println("Errore durante la chiusura delle risorse: " + e.getMessage());
            }
        }
    }

    //funzione per deserealizzare le richieste in arrivo dai client
    public operation<?> receiveRequest(String request) {
        try {
            //creo oggetto gson
            Gson gson = new Gson();

            //prima analizzo il JSON come JsonObject per determinare l'operazione
            JsonObject jsonObject = JsonParser.parseString(request).getAsJsonObject();
            String operationType = jsonObject.get("operation").getAsString();

            //deserializzo values con il tipo corretto
            Object values = null;
            switch (operationType) {
                case "register":
                case "login":
                case "updateCredentials":
                    values = gson.fromJson(jsonObject.get("values"), account.class);
                    break;
                case "insertLimitOrder":
                case "insertMarketOrder":
                case "insertStopOrder":
                case "cancelOrder":
                    values = gson.fromJson(jsonObject.get("values"), order.class);
                    break;
                case "getPriceHistory":
                    values = gson.fromJson(jsonObject.get("values"), date.class);
                    break;
            }

            //restituisco l'oggetto operation con il tipo values corretto
            return new operation<>(operationType, values);

        } catch (Exception e) {
            System.err.println("Errore durante la deserializzazione della richiesta: " + e.getMessage());
            return null;
        }
    }

    //funzione per serializzare le risposte ed inviarle ai client
    private void sendReply(reply request) {
        try {

            //creo oggetto gson per serializzazione
            Gson gson = new GsonBuilder().create();

            //serializzazione dell'oggetto
            String requestJson = gson.toJson(request);

            //controllo oggetto da inviare
            System.out.println("[WORKER] Messaggio inviato : "+requestJson);

            //scrittura nello stream dell'oggetto serializzato
            output.println(requestJson);

        } catch (Exception e) {
            System.err.println("Errore durante l'invio della richiesta: " + e.getMessage());
        }
    }


}


