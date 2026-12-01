package pt.marazul.identity.application;

public class GuestNotFound extends RuntimeException {
    public GuestNotFound() {
        super("Hóspede não encontrado.");
    }
}
