package pt.marazul.trip.application;

public class ReturnHubNotFound extends RuntimeException {
    public ReturnHubNotFound(String hubCode) {
        super("Não existe nenhum local com o código " + hubCode + ".");
    }
}
