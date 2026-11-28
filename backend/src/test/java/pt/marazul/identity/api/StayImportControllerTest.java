package pt.marazul.identity.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.identity.application.ImportStays;
import pt.marazul.identity.application.StayImportResult;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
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
}
