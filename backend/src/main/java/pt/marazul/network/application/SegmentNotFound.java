package pt.marazul.network.application;

public class SegmentNotFound extends RuntimeException {
    public SegmentNotFound(String fromCode, String toCode) {
        super("Não existe nenhum troço entre " + fromCode + " e " + toCode + ".");
    }
}
