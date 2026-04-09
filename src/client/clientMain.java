package client;

import java.io.*;
import java.lang.reflect.Type;
import java.net.*;
import java.util.*;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import shared.*;


//cose da sistemaer
// se il serve chiude il client smette di funzionare
public class clientMain {

    private static Boolean register = false;

    // Nome e host del server
    private static  String HOST;
    private static  int PORT;
    private static  int UDP_PORT;

    // Scanner per input da tastiera
    private static Scanner scanner = new Scanner(System.in);
    private static Socket socket;
    private static DatagramSocket datagramSocket;
    private static BufferedReader input;
    private static PrintWriter output;

    private static boolean logged = false;

    public static void main(String[] args){

            readConfig("clientConfig.properties");
            while (true) {
                System.out.println("\n--- BINANCE ---");
                System.out.println("1. Registrazione");
                System.out.println("2. Aggiornamento Credenziali");
                System.out.println("3. Login");
                System.out.println("4. Logout");
                System.out.println("5. Inserisci Ordine Limite");
                System.out.println("6. Inserisci Ordine di Mercato");
                System.out.println("7. Inserisci Ordine Stop");
                System.out.println("8. Cancella Ordine");
                System.out.println("9. Storico prezzi");
                System.out.println("10. Esci");
                System.out.print("Seleziona un'opzione: ");

                int scelta;

                try {
                    scelta = scanner.nextInt();
                    scanner.nextLine();  //per errore scanner

                } catch (InputMismatchException e) {
                    System.err.println("[CLIENT] : Non è stato inserito un numero");
                    scanner.nextLine(); //per errore scanner
                    continue;
                }

                switch (scelta) {
                    case 1:
                        register();
                        break;
                    case 2:
                        updateCredentials();
                        break;
                    case 3:
                        login();
                        break;
                    case 4:
                        logout();
                        break;
                    case 5:
                        insertLimitOrder();
                        break;
                    case 6:
                        insertMarketOrder();
                        break;
                    case 7:
                        insertStopOrder();
                        break;
                    case 8:
                        cancelOrder();
                        break;
                    case 9:
                        getPriceHistory();
                        break;
                    case 10:
                        System.out.println("Buonanotte...");
                        closeResources();
                        return;
                    default:
                        System.out.println("Opzione non valida!");
                }
            }

    }

    private static void register() {

        if(register){System.out.println("[CLIENT] : Utente già registrato"); return;}

        try {
            socket = new Socket(HOST, PORT);
            input = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            output = new PrintWriter(socket.getOutputStream(), true);
            datagramSocket = new DatagramSocket(); //server UDP in porta casuale
            UDP_PORT = datagramSocket.getLocalPort();

        } catch (Exception e) {
            System.err.println("Errore di connessione: " + e.getMessage());
        }


        System.out.print("Inserisci un nome utente: ");
        String username = scanner.nextLine();
        System.out.print("Inserisci una password: ");
        String password = scanner.nextLine();

        //mando messaggio
        try {
            InetAddress clientAddress = InetAddress.getByName("localhost");
            sendRequest("register", new account(username, password, clientAddress, UDP_PORT));
        }catch(UnknownHostException e){
            System.err.println("Errore nell'indirizzo");
        }

        //ricevo risposta
        try{
            reply reply = receiveReply(input.readLine());

            if(Objects.equals(reply.getResponse(), 100)){

                register = true;
                System.out.println("[CLIENT] : Account registrato correttamente ");
                //creo thread per ricevere notifiche UDP
                Thread thread = new Thread(new UDP_reciver());
                thread.start();



            }else{
                System.out.println("[CLIENT] : " + reply.getErrorMessage());
            }

        }catch(IOException e){
            System.err.println("Errore durante la lettura del buffer: " + e.getMessage());
        }


    }

    private static void updateCredentials() {
        if(!register){System.out.println("[CLIENT] : Utente non registrato"); return;}
        if(logged){System.out.println("[CLIENT] : Utente loggato impossibile aggiornare le credenziali"); return;}

        System.out.print("Inserisci un nome utente: ");
        String username = scanner.nextLine();
        System.out.print("Inserisci la password corrente: ");
        String currentPassword = scanner.nextLine();
        System.out.print("Inserisci la nuova password: ");
        String newPassword = scanner.nextLine();
        sendRequest("updateCredentials", new account(username, currentPassword, newPassword));

        //ricevo risposta
        try{
            reply reply = receiveReply(input.readLine());

            if(Objects.equals(reply.getResponse(), 100)){
                System.out.println("[CLIENT] : Password aggiornato correttamente ");
            }else{
                System.out.println("[CLIENT] : " + reply.getErrorMessage());
            }
        }catch(IOException e){
            System.err.println("Errore durante la lettura del buffer: " + e.getMessage());
        }
    }

    private static void login() {

        if(!register){System.out.println("[CLIENT] : Utente non registrato"); return;}
        //if(logged){System.out.println("[CLIENT] : Utente già loggato "); return;} gestito nella CHashMap

        System.out.print("Inserisci un nome utente: ");
        String username = scanner.nextLine();
        System.out.print("Inserisci una password: ");
        String password = scanner.nextLine();
        sendRequest("login", new account(username, password));

        //ricevo risposta
        try{
            reply reply = receiveReply(input.readLine());

            if(Objects.equals(reply.getResponse(), 100)){
                logged = true;
                System.out.println("[CLIENT] : Account loggato");
            }else{
                System.out.println("[CLIENT] : " + reply.getErrorMessage());
            }

        }catch(IOException e){
            System.err.println("Errore durante la lettura del buffer: " + e.getMessage());
        }
    }

    private static void logout() {

        if(!register){System.out.println("[CLIENT] : Utente non registrato"); return;}
        //if(!logged){System.out.println("[CLIENT] : Utente non loggato"); return;}

        System.out.print("Inserisci un nome utente: ");
        String username = scanner.nextLine();
        sendRequest("logout", new account(null, null));

        //ricevo risposta
        try{
            reply reply = receiveReply(input.readLine());

            if(Objects.equals(reply.getResponse(), 100)){
                System.out.println("[CLIENT] : Logout eseguito correttamente");
                logged = false;

            }else{
                    System.out.println("[CLIENT] : " + reply.getErrorMessage());
            }

        }catch(IOException e){
            System.err.println("Errore durante la lettura del buffer: " + e.getMessage());
        }
    }

    //--------devo cambiare i double in number
    private static void insertLimitOrder() {
        if(!register){System.out.println("[CLIENT] : Utente non registrato"); return;}
        if(!logged){System.out.println("[CLIENT] : Utente non loggato "); return;}

        System.out.print("Inserisci il tipo ask/bid: ");
        String type = scanner.nextLine();
        System.out.print("Inserisci la dimensione: ");
        Integer size = scanner.nextInt();
        System.out.print("Inserisci prezzo limite: ");
        Integer price = scanner.nextInt();
        scanner.nextLine(); // per errore nextInt
        sendRequest("insertLimitOrder", new order(type, size, price));

        //ricevo risposta
        try{
            reply reply = receiveReply(input.readLine());
        }catch(IOException e){
            System.err.println("Errore durante la lettura del buffer: " + e.getMessage());
        }
    }

    private static void insertMarketOrder() {

        if(!register){System.out.println("[CLIENT] : Utente non registrato"); return;}
        if(!logged){System.out.println("[CLIENT] : Utente non loggato "); return;}

        System.out.print("Inserisci il tipo ask/bid: ");
        String type = scanner.nextLine();
        System.out.print("Inserisci la dimensione: ");
        Integer size = scanner.nextInt();
        scanner.nextLine(); // per errore nextInt
        sendRequest("insertMarketOrder", new order(type, size));

        //ricevo risposta
        try{
            reply reply = receiveReply(input.readLine());
        }catch(IOException e){
            System.err.println("Errore durante la lettura del buffer: " + e.getMessage());
        }
    }

    private static void insertStopOrder() {
        if(!register){System.out.println("[CLIENT] : Utente non registrato"); return;}
        if(!logged){System.out.println("[CLIENT] : Utente non loggato "); return;}

        System.out.print("Inserisci il tipo ask/bid: ");
        String type = scanner.nextLine();
        System.out.print("Inserisci la dimensione: ");
        Integer size = scanner.nextInt();
        System.out.print("Inserisci prezzo di stop: ");
        Integer price = scanner.nextInt();
        scanner.nextLine(); // per errore nextInt

        sendRequest("insertStopOrder", new order(type, size, price));

        //ricevo risposta
        try{
            reply reply = receiveReply(input.readLine());
        }catch(IOException e){
            System.err.println("Errore durante la lettura del buffer: " + e.getMessage());
        }
    }

    private static void cancelOrder() {
        if(!register){System.out.println("[CLIENT] : Utente non registrato"); return;}
        if(!logged){System.out.println("[CLIENT] : Utente non loggato "); return;}

        System.out.print("Inserisci l'ID dell'ordine: ");
        Integer orderId = scanner.nextInt();
        scanner.nextLine(); // per errore nextInt

        sendRequest("cancelOrder", new order(orderId));

        //ricevo risposta
        try{
            reply reply = receiveReply(input.readLine());

        }catch(IOException e){
            System.err.println("Errore durante la lettura del buffer: " + e.getMessage());
        }
    }

    public static void getPriceHistory() {
        if(!register){System.out.println("[CLIENT] : Utente non registrato"); return;}
        if(!logged){System.out.println("[CLIENT] : Utente non loggato "); return;}

        System.out.print("Inserisci mese richiesto: ");
        String month = scanner.nextLine();
        System.out.print("Inserisci anno richiesto: ");
        String year = scanner.nextLine();

        try{
            //formatto la string MMYYYY
            String date = String.format("%02d%04d", Integer.parseInt(month), Integer.parseInt(year));

            sendRequest("getPriceHistory", new date(date));

            //ricevo risposta
            reply reply = receiveReply(input.readLine());
        } catch (Exception e){
            System.err.println("Errore durante la lettura del buffer: " + e.getMessage());
        }
    }

    private static void sendRequest(String operation, Object values) {
        try {

            //creo oggetto gson per serializzazione
            Gson gson = new GsonBuilder().create();

            operation<?> request = null;

            //vedo qual'è il tipo di valore order,account,date e serealizzo in base al tipo corretto
            if(values instanceof account) {
                request = new operation<>(operation, (account)values);
            } else if (values instanceof order) {
                request = new operation<>(operation, (order)values);
            } else if (values instanceof date) {
                request = new operation<>(operation, (date)values);
            } else {
                System.err.println("Errore: tipo di 'values' non riconosciuto");
            }


            //serializzazione dell'oggetto e indico il tipo della richiesta
            Type type = new TypeToken<operation<?>>() {}.getType();
            String requestJson = gson.toJson(request , type);

            //controllo oggetto da inviare
            System.out.println("[CLIENT] : Messaggio inviato : " + requestJson);

            //scrittura nello stream dell'oggetto serializzato
            output.println(requestJson);

            output.flush();


        } catch (Exception e) {
            System.err.println("Errore durante l'invio della richiesta: " + e.getMessage());
        }
    }

    //funzione per deserealizzare le richieste in arrivo dal server
    public static reply receiveReply(String request){

        //creo oggetto gson
        Gson gson = new Gson();

        //converto la stringa Json in un oggetto operation usando gson
        reply newRequest = gson.fromJson(request, reply.class);

        //stampo oggetto


        if(newRequest.getResponse() == 0) {
            System.out.println("[CLIENT] : Ordine " + newRequest.getOrderId() + " richiesto");

        }else if(newRequest.getErrorMessage().contains("statistics")) { //caso getPriceHistory

            //parsing del JSON in oggetto
                JsonObject jsonObject = JsonParser.parseString(newRequest.getErrorMessage()).getAsJsonObject();

                //estraggo l'array delle statistiche
                JsonArray tradesArray = jsonObject.getAsJsonArray("statistics");

                System.out.println("\n [CLIENT] : STORICO TRADES: ");

                //itero su ogni statistica
                for (JsonElement tradeElement : tradesArray) {
                    //creo un oggetto per ogni elemento
                    JsonObject trade = tradeElement.getAsJsonObject();

                    System.out.println("Statistic: " + trade.get("data").getAsString() +
                            " prezzoApertura: " + trade.get("prezzoApertura").getAsInt() +
                            " prezzoChiusura: " + trade.get("prezzoChiusura").getAsInt() +
                            " prezzoMassimo: " + trade.get("prezzoMassimo").getAsInt() +
                            " prezzoMinimo: " + trade.get("prezzoMinimo").getAsInt());
                }
                System.out.println("\n");

            }else {

            System.out.println("[CLIENT] : Messaggio ricevuto : " + newRequest.getResponse() + " " + newRequest.getErrorMessage());
        }


        //ritorno oggetto
        return newRequest;
    }


    //funzione per chiudere tutte le risorse alla chiusura del client
    private static void closeResources() {
        try {
            if (datagramSocket != null) datagramSocket.close();
            if (socket != null) socket.close();
            if (scanner != null) scanner.close();
            if (input != null) input.close();
            if (output != null) output.close();
        } catch (Exception e) {
            System.err.println("Errore nella chiusura delle risorse: " + e.getMessage());
        }
    }

    // Metodo che legge il file di configurazione del client
    public static void readConfig(String configFile) {
        try (InputStream input = clientMain.class.getClassLoader().getResourceAsStream(configFile)){ //se va male ritorna null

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
            HOST = prop.getProperty("host");

            //maxDelay = Integer.parseInt(prop.getProperty("maxDelay"));


        } catch (FileNotFoundException e) {
            System.err.println("Errore: file di configurazione non trovato.");
        } catch (IOException e) {
            System.err.println("Errore durante la lettura del file di configurazione.");
        }
    }




    //thread per ricevere notifiche UDP
    public static class UDP_reciver implements Runnable{

        private final byte[] buffer = new byte[1024];
        private final Gson gson = new Gson();

        public void run(){
            System.out.println("\n[UDP RECIVER] : in attesa di notifiche");
            System.out.print("Seleziona un'opzione: ");

                while(true){
                    //pacchetto per ricevere dati
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

                    try{
                        //thread sta in attesa di ricevere un pacchetto
                        datagramSocket.receive(packet);

                        //elaboro i dati ricevuti
                        String jsonResponse = new String(packet.getData(), packet.getOffset(), packet.getLength());
                        //System.out.println("[UDP RECIVER] : notifica arrivata \n" + jsonResponse);

                        //parsing del JSON in oggetto
                        JsonObject jsonObject = JsonParser.parseString(jsonResponse).getAsJsonObject();

                        //estraggo l'array dei trades
                        JsonArray tradesArray = jsonObject.getAsJsonArray("trades");

                        System.out.println("\n [UDP RECIVER] : TRADE ESEGUITI: ");

                        //itero su ogni trade
                        for (JsonElement tradeElement : tradesArray) {
                            //creo un oggetto per ogni elemento
                            JsonObject trade = tradeElement.getAsJsonObject();

                            System.out.println("Order ID: " + trade.get("orderId").getAsInt() +
                                " Type: " + trade.get("type").getAsString() +
                                " Order Type: " + trade.get("orderType").getAsString() +
                                " Size: " + trade.get("size").getAsInt() +
                                " Price: " + trade.get("price").getAsInt() +
                                " Timestamp: " + trade.get("timestamp").getAsLong());
                        }
                        System.out.println("\n");
                        System.out.print("Seleziona un'opzione: ");
                    } catch (SocketException e) {
                        //socket chiuso, il thread termina
                        System.out.println("[UDP RECEIVER] : Ricevitore fermato");
                        break;
                    } catch (IOException e) {
                        System.err.println("[UDP RECEIVER] :" + e.getMessage());
                    }
                }

        }
    }
}
