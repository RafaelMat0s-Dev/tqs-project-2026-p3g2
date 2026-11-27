package pt.marazul.identity.api;

class InvalidAdminKey extends RuntimeException {
    InvalidAdminKey() {
        super("Chave de administração inválida.");
    }
}
