package pt.marazul.trip.domain;

import java.util.List;
import java.util.Objects;

public record GuestTripHistory(
        List<TripHistoryEntry> entries,
        long totalPendingCents,
        int ongoingCount,
        int finishedCount) {

    public GuestTripHistory {
        Objects.requireNonNull(entries, "A lista de viagens é obrigatória.");
        entries = List.copyOf(entries);
    }

    public static GuestTripHistory of(List<TripHistoryEntry> entries) {
        Objects.requireNonNull(entries, "A lista de viagens é obrigatória.");
        List<TripHistoryEntry> copy = List.copyOf(entries);
        long pending = 0;
        int ongoing = 0;
        int finished = 0;
        for (TripHistoryEntry entry : copy) {
            pending = Math.addExact(pending, entry.pendingCents());
            if (entry.status() == TripHistoryEntry.Status.IN_PROGRESS) {
                ongoing++;
            } else {
                finished++;
            }
        }
        return new GuestTripHistory(copy, pending, ongoing, finished);
    }

    public boolean hasPendingCharges() {
        return totalPendingCents > 0;
    }

    public List<TripHistoryEntry> pendingEntries() {
        return entries.stream().filter(TripHistoryEntry::hasPendingCharge).toList();
    }
}
