package pt.marazul.identity.api;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class StayImportRequestValidationTest {
    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeFactory() {
        factory.close();
    }

    private static StayImportRequest.OccupantRequest occupant(int n) {
        return new StayImportRequest.OccupantRequest("o" + n, "Hóspede " + n, LocalDate.of(1990, 1, 1), false);
    }

    private static StayImportRequest.StayRequest stay(int n, int occupants) {
        OffsetDateTime in = OffsetDateTime.of(2026, 12, 1, 15, 0, 0, 0, ZoneOffset.UTC);
        return new StayImportRequest.StayRequest("RES-" + n, in, in.plusDays(4),
                IntStream.range(0, occupants).mapToObj(StayImportRequestValidationTest::occupant).toList());
    }

    @ParameterizedTest
    @CsvSource({"500,true", "501,false"})
    void theNumberOfStaysIsLimitedTo500(int stays, boolean valid) {
        List<StayImportRequest.StayRequest> list = IntStream.range(0, stays).mapToObj(n -> stay(n, 1)).toList();

        var violations = validator.validate(new StayImportRequest(list));

        assertThat(violations.isEmpty()).isEqualTo(valid);
        if (!valid) {
            assertThat(violations).singleElement()
                    .satisfies(v -> assertThat(v.getMessage()).isEqualTo("No máximo 500 estadias."));
        }
    }

    @ParameterizedTest
    @CsvSource({"20,true", "21,false"})
    void theNumberOfOccupantsPerStayIsLimitedTo20(int occupants, boolean valid) {
        var violations = validator.validate(new StayImportRequest(List.of(stay(1, occupants))));

        assertThat(violations.isEmpty()).isEqualTo(valid);
        if (!valid) {
            assertThat(violations).singleElement()
                    .satisfies(v -> assertThat(v.getMessage()).isEqualTo("No máximo 20 ocupantes por estadia."));
        }
    }
}
