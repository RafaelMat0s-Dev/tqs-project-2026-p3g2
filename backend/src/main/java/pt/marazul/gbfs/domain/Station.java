package pt.marazul.gbfs.domain;

public record Station(String id, String name, double latitude, double longitude, int capacity, int docksAvailable,
                      int vehiclesAvailable) {

    public Station {
        if (docksAvailable < 0 || docksAvailable > capacity) {
            throw new IllegalArgumentException("Docas livres fora do intervalo 0 a " + capacity);
        }
        if (vehiclesAvailable < 0) {
            throw new IllegalArgumentException("O número de bicicletas disponíveis não pode ser negativo");
        }
    }
}
