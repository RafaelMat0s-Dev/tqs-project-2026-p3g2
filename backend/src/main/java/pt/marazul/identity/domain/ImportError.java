package pt.marazul.identity.domain;

public record ImportError(Integer index, String externalRef, String field, String message) { }
