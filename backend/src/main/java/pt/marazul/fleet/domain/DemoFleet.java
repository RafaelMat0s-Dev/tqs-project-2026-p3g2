package pt.marazul.fleet.domain;

import java.util.HashSet;
import java.util.List;
import java.util.stream.IntStream;

public final class DemoFleet {
    public static final String E_BIKE = "E_BIKE";
    public static final String CARGO = "CARGO";

    private static final int MAX_SIZE = 999;
    private static final int SIMULATOR_HUB_OFFSET = 4;

    private DemoFleet() { }

    public static List<DemoVehicle> plan(int size, List<String> hubs) {
        if (size < 0 || size > MAX_SIZE) {
            throw new IllegalArgumentException("A frota de demonstração tem de ter entre 0 e " + MAX_SIZE + " veículos.");
        }
        if (hubs == null || hubs.isEmpty() || hubs.stream().anyMatch(hub -> hub == null || hub.isBlank())
                || new HashSet<>(hubs).size() != hubs.size()) {
            throw new IllegalArgumentException("A frota de demonstração precisa de hubs não vazios e sem repetições.");
        }
        boolean withCargo = size >= 2 * hubs.size();
        return IntStream.range(0, size).mapToObj(index -> new DemoVehicle(
                code(index + 1),
                withCargo && index >= size - hubs.size() ? CARGO : E_BIKE,
                hubs.get((index + SIMULATOR_HUB_OFFSET) % hubs.size()))).toList();
    }

    private static String code(int number) {
        return number < 10 ? "B-0" + number : "B-" + number;
    }
}
