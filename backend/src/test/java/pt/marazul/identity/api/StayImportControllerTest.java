package pt.marazul.identity.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.identity.application.ImportStays;
import pt.marazul.identity.application.StayImportResult;

import java.sql.SQLException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StayImportController.class)
@AutoConfigureMockMvc(addFilters = false)
class StayImportControllerTest {
    @Autowired
    MockMvc mvc;

    private static final String VALID_BODY = "{\"stays\":[{\"externalRef\":\"RES-1\",\"checkIn\":\"2026-12-01T15:00:00Z\","
            + "\"checkOut\":\"2026-12-05T11:00:00Z\",\"occupants\":[{\"ref\":\"a\",\"name\":\"Marta\","
            + "\"birthDate\":\"1990-04-12\"}]}]}";

    @MockitoBean
    ImportStays importStays;

    @Test
    void importsWithoutAnyKeyHeaderBecauseTheRoleIsCheckedBySecurity() throws Exception {
        when(importStays.importStays(anyList())).thenReturn(new StayImportResult(1, 0, 0, List.of()));
        String body = "{\"stays\":[{\"externalRef\":\"RES-1\",\"checkIn\":\"2026-12-01T15:00:00Z\","
                + "\"checkOut\":\"2026-12-05T11:00:00Z\",\"occupants\":[{\"ref\":\"a\",\"name\":\"Marta\","
                + "\"birthDate\":\"1990-04-12\"}]}]}";

        mvc.perform(post("/api/stays").contentType("application/json").content(body))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.created").value(1));
        verify(importStays).importStays(anyList());
    }

    @Test
    void moreThan500StaysIsABadRequestWithTheErrorsFormat() throws Exception {
        String stay = "{\"externalRef\":\"RES-1\",\"checkIn\":\"2026-12-01T15:00:00Z\","
                + "\"checkOut\":\"2026-12-05T11:00:00Z\",\"occupants\":[{\"ref\":\"a\",\"name\":\"Marta\","
                + "\"birthDate\":\"1990-04-12\"}]}";
        String body = "{\"stays\":[" + String.join(",", java.util.Collections.nCopies(501, stay)) + "]}";

        mvc.perform(post("/api/stays").contentType("application/json").content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("stays"))
                .andExpect(jsonPath("$.errors[0].message").value("No máximo 500 estadias."));
        verifyNoInteractions(importStays);
    }

    @Test
    void moreThan20OccupantsInAStayIsABadRequestWithTheStayIndex() throws Exception {
        String occupant = "{\"ref\":\"a\",\"name\":\"Marta\",\"birthDate\":\"1990-04-12\"}";
        String body = "{\"stays\":[{\"externalRef\":\"RES-1\",\"checkIn\":\"2026-12-01T15:00:00Z\","
                + "\"checkOut\":\"2026-12-05T11:00:00Z\",\"occupants\":["
                + String.join(",", java.util.Collections.nCopies(21, occupant)) + "]}]}";

        mvc.perform(post("/api/stays").contentType("application/json").content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].index").value(0))
                .andExpect(jsonPath("$.errors[0].externalRef").value("RES-1"))
                .andExpect(jsonPath("$.errors[0].field").value("occupants"))
                .andExpect(jsonPath("$.errors[0].message").value("No máximo 20 ocupantes por estadia."));
        verifyNoInteractions(importStays);
    }

    @Test
    void aUniqueViolationIsAConflict() throws Exception {
        when(importStays.importStays(anyList())).thenThrow(new DataIntegrityViolationException("duplicado",
                new SQLException("chave duplicada", "23505")));

        mvc.perform(post("/api/stays").contentType("application/json").content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflito com outra importação"));
    }

    @Test
    void anotherIntegrityViolationIsNotReportedAsAConflict() {
        when(importStays.importStays(anyList())).thenThrow(new DataIntegrityViolationException("nulo",
                new SQLException("valor nulo", "23502")));

        assertThatThrownBy(() -> mvc.perform(post("/api/stays").contentType("application/json").content(VALID_BODY)))
                .hasRootCauseInstanceOf(SQLException.class);
    }
}
