package pt.marazul.trip.application;

public class NotTheGuestsHistory extends RuntimeException {
    public NotTheGuestsHistory() {
        super("Não tem permissão para consultar o histórico de outro hóspede.");
    }
}
