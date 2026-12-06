package pt.marazul.trip.application;

public class UnknownDestination extends RuntimeException {
    public UnknownDestination() {
        super("Destino desconhecido.");
    }
}
