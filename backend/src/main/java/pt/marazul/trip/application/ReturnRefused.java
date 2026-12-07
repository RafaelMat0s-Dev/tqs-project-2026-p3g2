package pt.marazul.trip.application;

import pt.marazul.shared.domain.BusinessRuleViolation;

import java.util.Optional;

/** Devolução recusada pela BR12, com a proposta de hub alternativo ou o contacto do operador. */
public class ReturnRefused extends BusinessRuleViolation {
    public static final String RULE = "BR12";

    private final transient ReturnHubPort.AlternativeHub alternative;
    private final String operatorContact;

    private ReturnRefused(String message, ReturnHubPort.AlternativeHub alternative, String operatorContact) {
        super(RULE, message);
        this.alternative = alternative;
        this.operatorContact = operatorContact;
    }

    public static ReturnRefused withAlternative(String hubName, ReturnHubPort.AlternativeHub alternative) {
        return new ReturnRefused("O hub " + hubName + " não tem docas livres. O hub " + alternative.name() + ", a "
                + alternative.distanceMeters() + " m, tem docas livres.", alternative, null);
    }

    public static ReturnRefused withoutAlternative(String hubName, String operatorContact) {
        return new ReturnRefused("O hub " + hubName + " não tem docas livres e não há outro hub com docas livres perto. "
                + "Contacte o operador: " + operatorContact + ".", null, operatorContact);
    }

    public Optional<ReturnHubPort.AlternativeHub> alternative() {
        return Optional.ofNullable(alternative);
    }

    public String operatorContact() {
        return operatorContact;
    }
}
