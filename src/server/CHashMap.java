package server;

import shared.*;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public class CHashMap {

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
    private CHashMap(){}

    //creo unica istanza statica della classe
    private static final CHashMap instance = new CHashMap();

    //unico metodo per accedere alla classe
    public static CHashMap getInstance (){ return CHashMap.instance;}

    //-------------------------//

    //unica hashmap
    private static final ConcurrentHashMap<String, account > accountHashMap = new ConcurrentHashMap<>(); //di questo tipo così posso gestire il "is logged"

    //metodo per accedere alla mappa
    public static ConcurrentHashMap<String,account> getUserHashMap(){ return accountHashMap;}

    //metodo per stampare tutti gli utenti
    public static void printAllUsers() {
        System.out.println("Lista di tutti gli utenti registrati: \n ++++++++++++++++++++++++++++++++\n ");

        if (accountHashMap.isEmpty()) {
            System.out.println("Nessun utente registrato.");
            return;
        }

        for (Map.Entry<String, account> entry : accountHashMap.entrySet()) {
            String username = entry.getKey();
            account userAccount = entry.getValue();
            System.out.println("Username: " + username + " - " +  userAccount.toString());
        }
    }


    //-------------------------//

    //metodo per aggiungere un utente
    public reply putUser (account user){

        String username = user.getUsername();
        String password = user.getPassword();

        //se la password è vuota ritorno errore
        if(password.isEmpty()){new reply(101, "invalide password");}

        //se l'username non è presente lo inserisco se no ritorno errore
        if(accountHashMap.putIfAbsent(username , user)!=null){
            return new reply(102, "username not available");
        }else{
            return new reply(100 , "ok");
        }

    }

    public Collection<account> getUsers (){ //ritorna tutti i valori della hash map (tutti gli account)
        return accountHashMap.values();
    }

    public reply updateUser (account oldUser){

        String username = oldUser.getUsername();
        String oldPassword = oldUser.getOldPassword();
        String newPassword = oldUser.getNewPassword();

        //se la nuova password è vuota ritorno errore
        if(newPassword.isEmpty()){return new reply(101, "invalide new password");}

        //se la password nuova è uguale a quella vecchia
        if(newPassword.equals(oldPassword)){return new reply(103 , "new password equal to old one");}

        //controllo se l'utente esiste
        if(!accountHashMap.containsKey(username)){return new reply(102 , "non existent username");}
        //controllo se l'utente è già loggato
        if(accountHashMap.get(username).isLogged()) return new reply(104 , "user currently logged");
        //controllo se la password vecchia è corretta
        if(!accountHashMap.get(username).getPassword().equals(oldPassword)) return new reply(102 , "username/old_password mismatch");


        //aggiorno account
        accountHashMap.get(username).setNewPassword(newPassword);
        return new reply(100 , "ok");

    }

    public reply loginUser (account user){

        String username = user.getUsername();
        String password = user.getPassword();


        //controllo se l'username è presente e se la password è corretta
        if(!accountHashMap.containsKey(username)){return new reply(101 , "non existent username");}
        if(!accountHashMap.get(username).getPassword().equals(password)){ return new reply(101 , "username/password mismatch"); }
        if(accountHashMap.get(username).isLogged()){return new reply(102 , "user already logged");}
        else{
            //se non ci sono errori setto l'account loggato
            accountHashMap.get(username).setLogged();
            return new reply(100 , "ok");
        }

    }

    public reply logoutUser (String username){

        //controllo se l'account esiste
        if(accountHashMap.get(username) != null) {

            //controllo se l'account è loggato in caso contrario faccio il logout
            if (!accountHashMap.get(username).isLogged()) {
                return new reply(101, "user not logged in");
            } else {
                accountHashMap.get(username).setNotLogged();
                return new reply(100, "ok");
            }

        }else {
            return new reply(101 , "other error cases");
        }
    }

}
