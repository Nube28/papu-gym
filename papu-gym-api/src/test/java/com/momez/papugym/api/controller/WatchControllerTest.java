package com.momez.papugym.api.controller;

import com.momez.papugym.api.config.ApiKeyAuthFilter;
import com.momez.papugym.api.config.SecurityProperties;
import com.momez.papugym.api.dto.watch.WatchDayResponse;
import com.momez.papugym.api.dto.watch.WatchDaySummary;
import com.momez.papugym.api.dto.watch.WatchExerciseItem;
import com.momez.papugym.api.dto.watch.WatchFinishSessionResponse;
import com.momez.papugym.api.dto.watch.WatchPlanResponse;
import com.momez.papugym.api.dto.watch.WatchSetResponse;
import com.momez.papugym.api.exception.GlobalExceptionHandler;
import com.momez.papugym.api.service.WatchWorkoutService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = WatchController.class)
@Import({ApiKeyAuthFilter.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties(SecurityProperties.class)
@TestPropertySource(properties = {
        "app.security.api-key=test-api-key",
        "app.security.swagger-public=false"
})
class WatchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WatchWorkoutService watchWorkoutService;

    @Test
    void getWatchDayReturnsCompactPayloadUnder2Kb() throws Exception {
        WatchDayResponse dayResponse = new WatchDayResponse(
                2L,
                "Day 2",
                8,
                14L,
                List.of(
                        new WatchExerciseItem(1L, "Asst Pull-Up", true, 3, "8-10", 120, new BigDecimal("-24.00"), 10, 2),
                        new WatchExerciseItem(2L, "Inc DB Press", false, 3, "8-10", 120, new BigDecimal("22.50"), 10, 1),
                        new WatchExerciseItem(3L, "Leg Press", false, 3, "10-12", 120, new BigDecimal("140.00"), 12, 0),
                        new WatchExerciseItem(4L, "Cable Row", false, 3, "10-12", 90, new BigDecimal("55.00"), 10, 0),
                        new WatchExerciseItem(5L, "RDL", false, 3, "8-10", 120, new BigDecimal("80.00"), 8, 0),
                        new WatchExerciseItem(6L, "Lat Raises", false, 3, "12-15", 60, new BigDecimal("10.00"), 15, 0),
                        new WatchExerciseItem(7L, "Tri Pushdown", false, 3, "10-12", 60, new BigDecimal("30.00"), 12, 0)
                )
        );
        when(watchWorkoutService.getWatchDay(2L)).thenReturn(dayResponse);

        MvcResult result = mockMvc.perform(get("/api/v1/watch/day/2")
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, "test-api-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.day").value("Day 2"))
                .andExpect(jsonPath("$.week").value(8))
                .andExpect(jsonPath("$.ex[0].asst").value(true))
                .andExpect(jsonPath("$.ex[0].lw").value(-24.00))
                .andExpect(jsonPath("$.ex[0].dn").value(2))
                .andReturn();

        int payloadBytes = result.getResponse().getContentAsString(StandardCharsets.UTF_8)
                .getBytes(StandardCharsets.UTF_8).length;
        assertThat(payloadBytes).isLessThan(2048);
    }

    @Test
    void recordWatchSetAcceptsNegativeWeightAndReturnsMinimalResponse() throws Exception {
        when(watchWorkoutService.recordWatchSet(any()))
                .thenReturn(new WatchSetResponse(99L, 14L, 1, true));

        mockMvc.perform(post("/api/v1/watch/sets")
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, "test-api-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sid":14,"eid":1,"w":-24.00,"r":10,"wu":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(99))
                .andExpect(jsonPath("$.sid").value(14))
                .andExpect(jsonPath("$.n").value(1))
                .andExpect(jsonPath("$.ok").value(true));
    }

    @Test
    void recordWatchSetRejectsInvalidPayloadWithProblemDetail() throws Exception {
        mockMvc.perform(post("/api/v1/watch/sets")
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, "test-api-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sid":14,"w":20.0,"r":0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.errors.exerciseId").exists())
                .andExpect(jsonPath("$.errors.reps").exists());
    }

    @Test
    void rejectsWatchEndpointWithoutApiKey() throws Exception {
        mockMvc.perform(get("/api/v1/watch/day/2"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void getWatchPlanReturnsCompactDaySelectorUnder1Kb() throws Exception {
        when(watchWorkoutService.getWatchPlan()).thenReturn(new WatchPlanResponse(
                1L,
                "Full body",
                8,
                14L,
                2L,
                List.of(
                        new WatchDaySummary(1L, "Day 1", 6),
                        new WatchDaySummary(2L, "Day 2", 7)
                )
        ));

        MvcResult result = mockMvc.perform(get("/api/v1/watch/plan")
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, "test-api-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan").value("Full body"))
                .andExpect(jsonPath("$.week").value(8))
                .andExpect(jsonPath("$.activeSid").value(14))
                .andExpect(jsonPath("$.days[1].n").value("Day 2"))
                .andReturn();

        int bytes = result.getResponse().getContentAsString(StandardCharsets.UTF_8)
                .getBytes(StandardCharsets.UTF_8).length;
        assertThat(bytes).isLessThan(1024);
    }

    @Test
    void finishWatchSessionReturnsHttp200WithMinimalPayload() throws Exception {
        when(watchWorkoutService.finishWatchSession(14L))
                .thenReturn(new WatchFinishSessionResponse(14L, true));

        mockMvc.perform(post("/api/v1/watch/sessions/14/finish")
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, "test-api-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sid").value(14))
                .andExpect(jsonPath("$.ok").value(true));
    }
}
