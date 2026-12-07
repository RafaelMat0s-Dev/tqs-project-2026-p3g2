package pt.marazul.trip.domain;

/**
 * Valores da devolução que não vêm do contrato: o raio até onde se propõe um hub alternativo (BR12)
 * e o contacto do operador quando não há alternativa. Vêm da configuração, nunca do código.
 */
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
