package pt.marazul.booking.infrastructure;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pt.marazul.booking.domain.Reservation;

public interface ReservationJpaRepository extends JpaRepository<ReservationEntity, UUID> {
    @Query("select r from ReservationEntity r where r.vehicleId = :vehicleId and r.status in :statuses "
            + "and r.startsAt < :endsAt and :startsAt < r.endsAt")
    List<ReservationEntity> findOverlapping(@Param("vehicleId") UUID vehicleId, @Param("statuses") Collection<Reservation.Status> statuses,
                                            @Param("startsAt") Instant startsAt, @Param("endsAt") Instant endsAt);

    @Query("select r from ReservationEntity r where r.status in :statuses and r.startsAt < :endsAt and :startsAt < r.endsAt")
    List<ReservationEntity> findOverlapping(@Param("statuses") Collection<Reservation.Status> statuses,
                                            @Param("startsAt") Instant startsAt, @Param("endsAt") Instant endsAt);

    Optional<ReservationEntity> findFirstByGuestIdAndStatusIn(String guestId, Collection<Reservation.Status> statuses);

    List<ReservationEntity> findByGuestIdAndStatusInOrderByStartsAtAsc(String guestId, Collection<Reservation.Status> statuses);

    List<ReservationEntity> findByVehicleIdAndStatus(UUID vehicleId, Reservation.Status status);

    List<ReservationEntity> findByStatusAndStartsAtBefore(Reservation.Status status, Instant instant);

    List<ReservationEntity> findByStatusAndStartsAtLessThanEqualAndExpiresAtGreaterThan(Reservation.Status status, Instant startedBy,
                                                                                    Instant notExpiredAt);

    @Query(value = "select pg_advisory_xact_lock(hashtextextended(cast(:vehicleId as text), 0))", nativeQuery = true)
    void lockVehicle(@Param("vehicleId") UUID vehicleId);
}
