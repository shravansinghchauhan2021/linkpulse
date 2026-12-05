package com.linkpulse.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = {
        "linkpulse.rate-limit.api.capacity=3",
        "linkpulse.rate-limit.api.refill-per-second=0.01"
})
class RateLimitIntegrationTest extends AbstractIntegrationTest {

    @Test
    void fourthRequestInABurstGets429WithRetryAfter() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"url\":\"https://example.com/" + i + "\"}"))
                    .andExpect(status().isCreated());
        }

        mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/blocked\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }
}
