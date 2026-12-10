package pt.marazul.maintenance.application;

import pt.marazul.maintenance.domain.Severity;

public interface SlaHours {
    int hoursFor(Severity severity);
}
