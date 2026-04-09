package server;

import com.google.gson.*;
import shared.account;
import shared.order;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.net.DatagramSocket;
import java.net.ServerSocket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

/*
 Classe che implementa l'handler di terminazione per il server.
 Lo scopo è quello di far terminare il main del server bloccato sulla accept() in attesa di nuove connessioni e chiudere il pool di thread.
 */
public class TerminationHandler extends Thread {
    private int maxDelay;
    private ExecutorService pool;
    private ServerSocket serverSocket;
    private String fileName;
    private String orderFileName;
    private final CHashMap istanceCHashMap = CHashMap.getInstance();
    private DatagramSocket datagramSocket;
    public TerminationHandler(int maxDelay, ExecutorService pool, ServerSocket serverSocket, String fileName ,String orderFileName, DatagramSocket datagramSocket) {
        this.maxDelay = maxDelay;
        this.pool = pool;
        this.serverSocket = serverSocket;
        this.fileName = fileName;
        this.orderFileName = orderFileName;
        this.datagramSocket = datagramSocket;
    }

    public void run() {
        //avvio la procedura di terminazione del server.
        System.out.println("[SERVER] Avvio terminazione...");

        //faccio terminare il pool di thread.
        pool.shutdown(); //non accetto più task
        try {
            if (!pool.awaitTermination(maxDelay/100, TimeUnit.MILLISECONDS)) //attendo che i thread terminino
                pool.shutdownNow(); //arresto forzato
        } catch (InterruptedException e) {
            pool.shutdownNow();
        }

        //salvataggio account
        try (FileWriter writer = new FileWriter(fileName, false)) {
            Gson gson = new GsonBuilder().setPrettyPrinting().create();

            //creo un array JSON con tutti gli utenti
            JsonArray usersArray = new JsonArray();
            for (account user : istanceCHashMap.getUsers()) {
                JsonElement userElement = gson.toJsonTree(user); //creo elemento JSON per ogni utente
                usersArray.add(userElement); //lo aggiungo all'array
            }

            //scrivo l'array sul file
            gson.toJson(usersArray, writer);
            System.out.println("[SERVER] Utenti salvati con successo");

        } catch (IOException e) {
            System.err.println("[SERVER] Errore durante il salvataggio degli utenti: " + e.getMessage());
        }

        //salvataggio ordini
        try (FileWriter writer = new FileWriter(orderFileName, false)) {
            Gson gson = new GsonBuilder().setPrettyPrinting().create();

            //creo un oggetto JSON principale
            JsonObject Object = new JsonObject();

            //aggiungo l'orderIdCounter come primo elemento
            Object.addProperty("orderIdCounter", OrderBook.orderId.get());

            //creo array per i diversi tipi di ordini
            JsonArray Orders = new JsonArray();

            //inserisco ordini
            for (order order : OrderBook.getBuyQueue()) {
                Orders.add(gson.toJsonTree(order));
            }

            for (order order : OrderBook.getSellQueue()) {
                Orders.add(gson.toJsonTree(order));
            }

            for (order order : OrderBook.getStopOrder().values()) {
                Orders.add(gson.toJsonTree(order));
            }

            //aggiungo gli array all'oggetto JSON
            Object.add("Trades", Orders);

            //scrivo l'oggetto sul file
            gson.toJson(Object, writer);
            System.out.println("[ORDER BOOK] Ordini salvati con successo");

        } catch (IOException e) {
            System.err.println("[ORDER BOOK] Errore durante il salvataggio degli ordini: " + e.getMessage());
        }



        //Chiudo la ServerSocket in modo tale da non accettare piu' nuove richieste.
        //Chiudo la porta UDP
        try {
            serverSocket.close();
            datagramSocket.close();
        } catch (IOException e) {
            System.err.printf("[SERVER] Errore: %s\n", e.getMessage());
        }

        System.out.println("[SERVER] Terminato.");
    }
}
