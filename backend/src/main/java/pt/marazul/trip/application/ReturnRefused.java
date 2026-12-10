package pt.marazul.trip.application;

import pt.marazul.shared.domain.BusinessRuleViolation;

import java.util.Optional;

public class ReturnRefused extends BusinessRuleViolation {
    public static final String HUB_CAPACITY_RULE = "BR12";

    private final transient ReturnHubPort.AlternativeHub alternative;
    private final String operatorContact;

    private ReturnRefused(String message, ReturnHubPort.AlternativeHub alternative, String operatorContact) {
        super(HUB_CAPACITY_RULE, message);
        this.alternative = alternative;
        this.operatorContact = operatorContact;
    }

    public static ReturnRefused withAlternative(ReturnHubPort.ReturnHub hub, ReturnHubPort.AlternativeHub alternative) {
        return new ReturnRefused(reason(hub) + " O hub " + alternative.name() + ", a " + alternative.distanceMeters()
                + " m, tem docas livres.", alternative, null);
    }

    public static ReturnRefused withoutAlternative(ReturnHubPort.ReturnHub hub, String operatorContact) {
        return new ReturnRefused(reason(hub) + " Não há outro hub com docas livres perto. Contacte o operador: "
                + operatorContact + ".", null, operatorContact);
    }

    private static String reason(ReturnHubPort.ReturnHub hub) {
        return hub.acceptsReturns() ? "O hub " + hub.name() + " não tem docas livres."
                : hub.name() + " não é um hub e não aceita devoluções.";
    }

    public Optional<ReturnHubPort.AlternativeHub> alternative() {
        return Optional.ofNullable(alternative);
    }

    public String operatorContact() {
        return operatorContact;
    }
}
