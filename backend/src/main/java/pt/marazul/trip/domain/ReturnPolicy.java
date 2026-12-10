package pt.marazul.trip.domain;

public record ReturnPolicy(long alternativeHubRadiusMeters, String operatorContact) {
    public ReturnPolicy {
        if (alternativeHubRadiusMeters <= 0) {
            throw new IllegalArgumentException("O raio do hub alternativo tem de ser positivo.");
        }
        if (operatorContact == null || operatorContact.isBlank()) {
            throw new IllegalArgumentException("O contacto do operador é obrigatório.");
        }
    }
}
