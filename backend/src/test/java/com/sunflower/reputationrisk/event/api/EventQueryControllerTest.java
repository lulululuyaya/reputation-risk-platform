package com.sunflower.reputationrisk.event.api;

import com.sunflower.reputationrisk.event.query.EventQueryService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EventQueryControllerTest {
    @Test
    void returnsFormalErrorEnvelopeForInvalidRequestAndMissingEvent() throws Exception {
        EventQueryService service = mock(EventQueryService.class);
        when(service.list(any())).thenThrow(new IllegalArgumentException("sortBy is not supported"));
        when(service.get("EVT-0000000000404")).thenThrow(new EventNotFoundException("EVT-0000000000404"));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new EventQueryController(service))
                .setControllerAdvice(new EventQueryExceptionHandler()).build();

        mvc.perform(get("/api/v1/events?sortBy=INVALID"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("请求参数不合法。"));

        mvc.perform(get("/api/v1/events/EVT-0000000000404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        when(service.get("EVT-0000000000500")).thenThrow(new IllegalStateException("mapper unavailable"));
        mvc.perform(get("/api/v1/events/EVT-0000000000500"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));
    }
}
