package com.momez.papugym.api.config;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class ApiKeyAuthFilterTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Test
    void allowsRequestWithValidApiKey() throws Exception {
        ApiKeyAuthFilter filter = new ApiKeyAuthFilter(new SecurityProperties("secret-123", false), objectMapper);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/plans/active");
        request.setServletPath("/api/v1/plans/active");
        request.addHeader(ApiKeyAuthFilter.API_KEY_HEADER, "secret-123");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void rejectsRequestWithMissingOrInvalidApiKeyAsProblemDetail() throws Exception {
        ApiKeyAuthFilter filter = new ApiKeyAuthFilter(new SecurityProperties("secret-123", false), objectMapper);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/plans/active");
        request.setServletPath("/api/v1/plans/active");
        request.addHeader(ApiKeyAuthFilter.API_KEY_HEADER, "wrong-key");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString()).contains("Unauthorized");
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void allowsActuatorHealthWithoutApiKey() throws Exception {
        ApiKeyAuthFilter filter = new ApiKeyAuthFilter(new SecurityProperties("secret-123", false), objectMapper);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/health");
        request.setServletPath("/actuator/health");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void allowsSwaggerOnlyWhenSwaggerPublicIsEnabled() throws Exception {
        ApiKeyAuthFilter devFilter = new ApiKeyAuthFilter(new SecurityProperties("secret-123", true), objectMapper);
        MockHttpServletRequest devRequest = new MockHttpServletRequest("GET", "/swagger-ui/index.html");
        devRequest.setServletPath("/swagger-ui/index.html");
        MockHttpServletResponse devResponse = new MockHttpServletResponse();
        MockFilterChain devChain = new MockFilterChain();

        devFilter.doFilter(devRequest, devResponse, devChain);

        assertThat(devResponse.getStatus()).isEqualTo(200);
        assertThat(devChain.getRequest()).isNotNull();

        ApiKeyAuthFilter prodFilter = new ApiKeyAuthFilter(new SecurityProperties("secret-123", false), objectMapper);
        MockHttpServletRequest prodRequest = new MockHttpServletRequest("GET", "/swagger-ui/index.html");
        prodRequest.setServletPath("/swagger-ui/index.html");
        MockHttpServletResponse prodResponse = new MockHttpServletResponse();
        MockFilterChain prodChain = new MockFilterChain();

        prodFilter.doFilter(prodRequest, prodResponse, prodChain);

        assertThat(prodResponse.getStatus()).isEqualTo(401);
        assertThat(prodChain.getRequest()).isNull();
    }
}
