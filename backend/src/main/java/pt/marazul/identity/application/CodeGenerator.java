package pt.marazul.identity.application;

public interface CodeGenerator {
    String codeFor(String externalRef, String occupantRef);
}
