package pt.marazul.identity.application;

import pt.marazul.identity.domain.ImportError;

import java.util.List;

public class InvalidStayImport extends RuntimeException {
    private final transient List<ImportError> errors;

    public InvalidStayImport(List<ImportError> errors) {
        super("Importação recusada: o ficheiro tem " + errors.size() + " erro(s).");
        this.errors = List.copyOf(errors);
    }

    public List<ImportError> errors() {
        return errors;
    }
}
