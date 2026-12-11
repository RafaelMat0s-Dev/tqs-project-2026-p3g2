package pt.marazul.network.application;

public class LocationNotFound extends RuntimeException {
    public LocationNotFound(String code) {
        super("Não existe nenhum local com o código " + code + ".");
    }
}
