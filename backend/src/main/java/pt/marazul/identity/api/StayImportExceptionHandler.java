package pt.marazul.identity.api;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import pt.marazul.identity.application.InvalidStayImport;
import pt.marazul.identity.domain.ImportError;
import tools.jackson.databind.DatabindException;

import java.net.URI;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestControllerAdvice(assignableTypes = StayImportController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class StayImportExceptionHandler {
    private static final String UNIQUE_VIOLATION = "23505";
    private static final Pattern PATH = Pattern.compile("stays\\[(\\d+)]\\.?(.*)");

    public record ErrorItem(Integer index, String externalRef, String field, String message) {
        static ErrorItem from(ImportError error) {
            return new ErrorItem(error.index(), error.externalRef(), error.field(), error.message());
        }
    }

    @ExceptionHandler(InvalidStayImport.class)
    ProblemDetail rejected(InvalidStayImport exception, HttpServletRequest request) {
        ProblemDetail problem = problem(HttpStatus.UNPROCESSABLE_CONTENT, "Importação recusada",
                "O ficheiro tem erros e nada foi importado.", request);
        problem.setProperty("errors", exception.errors().stream().map(ErrorItem::from).toList());
        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail invalid(MethodArgumentNotValidException exception, HttpServletRequest request) {
        Object target = exception.getBindingResult().getTarget();
        List<ErrorItem> items = new ArrayList<>();
        exception.getBindingResult().getFieldErrors().forEach(error -> {
            Matcher matcher = PATH.matcher(error.getField());
            if (matcher.matches() && target instanceof StayImportRequest body) {
                int index = Integer.parseInt(matcher.group(1));
                String externalRef = index < body.stays().size() && body.stays().get(index) != null
                        ? body.stays().get(index).externalRef() : null;
                items.add(new ErrorItem(index, externalRef, matcher.group(2), error.getDefaultMessage()));
            } else {
                items.add(new ErrorItem(null, null, error.getField(), error.getDefaultMessage()));
            }
        });
        return badRequest(items, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail unreadable(HttpMessageNotReadableException exception, HttpServletRequest request) {
        Throwable cause = exception.getCause();
        while (cause != null && !(cause instanceof DatabindException)) {
            cause = cause.getCause();
        }
        if (cause instanceof DatabindException databind) {
            Integer index = null;
            String field = null;
            boolean afterStays = false;
            for (var reference : databind.getPath()) {
                if (reference.getPropertyName() != null && "stays".equals(reference.getPropertyName()) && index == null) {
                    afterStays = true;
                } else if (afterStays && index == null && reference.getIndex() >= 0) {
                    index = reference.getIndex();
                } else if (index != null && reference.getPropertyName() != null) {
                    field = field == null ? reference.getPropertyName() : field + "." + reference.getPropertyName();
                }
            }
            return badRequest(List.of(new ErrorItem(index, null, field,
                    "Valor inválido: as datas precisam de fuso horário (por exemplo 2026-12-01T15:00:00Z).")), request);
        }
        return badRequest(List.of(new ErrorItem(null, null, null, "O ficheiro não é um JSON válido.")), request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail conflict(DataIntegrityViolationException exception, HttpServletRequest request) {
        if (!UNIQUE_VIOLATION.equals(sqlState(exception))) {
            throw exception;
        }
        return problem(HttpStatus.CONFLICT, "Conflito com outra importação",
                "Outra importação alterou os mesmos dados. Tente novamente.", request);
    }

    private static String sqlState(DataIntegrityViolationException exception) {
        return exception.getMostSpecificCause() instanceof SQLException sql ? sql.getSQLState() : null;
    }

    private ProblemDetail badRequest(List<ErrorItem> items, HttpServletRequest request) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Pedido inválido",
                "O pedido não tem o formato esperado.", request);
        problem.setProperty("errors", items);
        return problem;
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }
}
