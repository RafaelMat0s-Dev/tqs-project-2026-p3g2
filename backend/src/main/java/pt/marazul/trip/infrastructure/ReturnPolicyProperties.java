package pt.marazul.trip.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("marazul.trip.returns")
record ReturnPolicyProperties(long alternativeHubRadiusMeters, String operatorContact) { }
