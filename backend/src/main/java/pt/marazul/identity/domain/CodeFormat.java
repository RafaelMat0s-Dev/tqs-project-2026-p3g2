package pt.marazul.identity.domain;

public final class CodeFormat {
    public static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    public static final int LENGTH = 8;

    private CodeFormat() { }

    public static String format(char[] chars) {
        if (chars.length != LENGTH) {
            throw new IllegalArgumentException("O código tem de ter " + LENGTH + " caracteres.");
        }
        return new String(chars, 0, 4) + "-" + new String(chars, 4, 4);
    }
}
