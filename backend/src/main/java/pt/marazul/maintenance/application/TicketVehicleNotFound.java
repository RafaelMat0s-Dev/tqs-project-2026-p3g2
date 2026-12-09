package pt.marazul.maintenance.application;

public class TicketVehicleNotFound extends RuntimeException {
    public TicketVehicleNotFound(String vehicleCode) {
        super("A bicicleta " + vehicleCode + " não existe.");
    }
}
