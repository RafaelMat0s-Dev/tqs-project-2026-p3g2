package pt.marazul.contract.application;

import pt.marazul.contract.domain.ContractVersion;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ContractVersionRepository {
    List<ContractVersion> findAll();

    Optional<ContractVersion> findInForceAt(Instant instant);

    void save(ContractVersion version);
}
