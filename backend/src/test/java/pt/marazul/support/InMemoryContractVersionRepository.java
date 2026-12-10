package pt.marazul.support;

import pt.marazul.contract.application.ContractVersionRepository;
import pt.marazul.contract.domain.ContractHistory;
import pt.marazul.contract.domain.ContractVersion;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class InMemoryContractVersionRepository implements ContractVersionRepository {
    private final List<ContractVersion> versions = new ArrayList<>(List.of(ContractFixtures.v1()));

    @Override
    public List<ContractVersion> findAll() {
        return List.copyOf(versions);
    }

    @Override
    public Optional<ContractVersion> findInForceAt(Instant instant) {
        return new ContractHistory(versions).inForceAt(instant);
    }

    @Override
    public void save(ContractVersion version) {
        versions.add(version);
    }

    public void reset() {
        versions.clear();
        versions.add(ContractFixtures.v1());
    }
}
