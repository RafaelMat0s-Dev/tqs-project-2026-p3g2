package pt.marazul.identity.application;

public record IssuedCode(String externalRef, String ref, String name, String code) {
    @Override
    public String toString() {
        return "IssuedCode[externalRef=" + externalRef + ", ref=" + ref + ", code=***]";
    }
}
