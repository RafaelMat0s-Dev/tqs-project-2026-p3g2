package pt.marazul.booking.application;

import pt.marazul.booking.domain.HubVehicle;

import java.util.List;

public interface HubVehicleCatalog {
    List<HubVehicle> availableAt(String hubId);
}
