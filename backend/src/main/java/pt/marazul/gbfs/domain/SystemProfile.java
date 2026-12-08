package pt.marazul.gbfs.domain;

public record SystemProfile(String systemId, String name, String language, String openingHours,
                            String feedContactEmail, String timezone) {
}
