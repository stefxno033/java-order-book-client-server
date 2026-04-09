package shared;

public class PriceStatistic {
    private int prezzoApertura;
    private int prezzoChiusura;
    private int prezzoMassimo;
    private int prezzoMinimo;

    //
    public PriceStatistic(int prezzoApertura, int prezzoChiusura, int prezzoMassimo, int prezzoMinimo) {
        this.prezzoApertura = prezzoApertura;
        this.prezzoChiusura = prezzoChiusura;
        this.prezzoMassimo = prezzoMassimo;
        this.prezzoMinimo = prezzoMinimo;
    }

    public void aggiornaPrezzi(int prezzo) {
        //aggiornamento del prezzo di chiusura
        this.prezzoChiusura = prezzo;

        //aggiornamento del prezzo massimo
        if (prezzo > this.prezzoMassimo) {
            this.prezzoMassimo = prezzo;
        }

        //aggiornamento del prezzo minimo
        if (prezzo < this.prezzoMinimo) {
            this.prezzoMinimo = prezzo;
        }
    }
    public int getPrezzoApertura() {
        return prezzoApertura;
    }
    public int getPrezzoChiusura() {
        return prezzoChiusura;
    }
    public int getPrezzoMassimo() {
        return prezzoMassimo;
    }
    public int getPrezzoMinimo() {
        return prezzoMinimo;
    }
}
