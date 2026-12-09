package pt.marazul.maintenance.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.identity.api.StaffDirectory;
import pt.marazul.identity.api.StaffMember;
import pt.marazul.maintenance.application.TechnicianDirectory;
import pt.marazul.maintenance.domain.Technician;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
class IdentityTechnicianDirectoryAdapter implements TechnicianDirectory {
    private final StaffDirectory staff;

    IdentityTechnicianDirectoryAdapter(StaffDirectory staff) {
        this.staff = staff;
    }

    @Override
    public List<Technician> active() {
        return staff.activeTechnicians().stream().map(IdentityTechnicianDirectoryAdapter::toTechnician).toList();
    }

    @Override
    public Optional<Technician> findActive(UUID id) {
        return staff.findActiveTechnician(id).map(IdentityTechnicianDirectoryAdapter::toTechnician);
    }

    @Override
    public Optional<Technician> findActiveByEmail(String email) {
        return staff.findActiveTechnicianByEmail(email).map(IdentityTechnicianDirectoryAdapter::toTechnician);
    }

    private static Technician toTechnician(StaffMember member) {
        return new Technician(member.id(), member.displayName());
    }
}
