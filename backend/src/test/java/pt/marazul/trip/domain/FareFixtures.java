package pt.marazul.trip.domain;

public final class FareFixtures {
    public static final Surcharge SURCHARGE_V1 = new Surcharge(240, 5, 10, 2500);
    public static final Fare CONTRACT_V1 = new Fare(100, 5, SURCHARGE_V1);

    private FareFixtures() {
    }
}
