package pt.marazul.identity.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Read-only view of the active technicians, for other modules. */
public interface StaffDirectory {
    List<StaffMember> activeTechnicians();

    Optional<StaffMember> findActiveTechnician(UUID id);

    Optional<StaffMember> findActiveTechnicianByEmail(String email);
}
