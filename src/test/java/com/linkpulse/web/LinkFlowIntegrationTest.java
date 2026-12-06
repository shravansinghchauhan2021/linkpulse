package com.linkpulse.web;

import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class LinkFlowIntegrationTest extends AbstractIntegrationTest {

    private String create(String json) throws Exception {
        String body = mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.code");
    }

    @Test
    void createThenRedirectWithCacheMissThenHit() throws Exception {
        String code = create("{\"url\":\"https://example.com/docs\"}");

        mvc.perform(get("/" + code))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/docs"))
                .andExpect(header().string("X-Cache", "MISS"))
                .andExpect(header().string("Server-Timing", containsString("app;dur=")));

        mvc.perform(get("/" + code))
                .andExpect(status().isFound())
                .andExpect(header().string("X-Cache", "HIT"));
    }

    @Test
    void createWithCustomAliasAndShortUrlInResponse() throws Exception {
        mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com\",\"alias\":\"my-link_1\",\"expiresInDays\":3}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("my-link_1"))
                .andExpect(jsonPath("$.shortUrl").value(containsString("/my-link_1")))
                .andExpect(jsonPath("$.expiresAt").exists());

        mvc.perform(get("/api/v1/links/my-link_1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originalUrl").value("https://example.com"));
    }

    @Test
    void duplicateAliasGives409() throws Exception {
        create("{\"url\":\"https://example.com\",\"alias\":\"dup-alias\"}");

        mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://other.com\",\"alias\":\"dup-alias\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("already taken")));
    }

    @Test
    void invalidInputGives400() throws Exception {
        mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON).content("{\"url\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.url").exists());

        mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"javascript:alert(1)\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com\",\"alias\":\"a b\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.alias").exists());
    }

    @Test
    void unknownCodeGives404() throws Exception {
        mvc.perform(get("/doesNotExist1")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/links/doesNotExist1/stats")).andExpect(status().isNotFound());
    }

    @Test
    void expiredLinkGives410() throws Exception {
        String code = create("{\"url\":\"https://example.com\",\"expiresInDays\":1}");
        jdbc.update("UPDATE short_links SET expires_at = UTC_TIMESTAMP(3) - INTERVAL 1 MINUTE WHERE code = ?", code);

        mvc.perform(get("/" + code)).andExpect(status().isGone());
    }

    @Test
    void clicksAreCountedAsynchronouslyAndShownInStats() throws Exception {
        String code = create("{\"url\":\"https://example.com\"}");

        for (int i = 0; i < 3; i++) {
            mvc.perform(get("/" + code).header("Referer", "https://news.ycombinator.com/item?id=1"))
                    .andExpect(status().isFound());
        }
        mvc.perform(get("/" + code)).andExpect(status().isFound());

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                mvc.perform(get("/api/v1/links/" + code + "/stats"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalClicks").value(4)));

        mvc.perform(get("/api/v1/links/" + code + "/stats"))
                .andExpect(jsonPath("$.topReferrers[0].referrer").value("news.ycombinator.com"))
                .andExpect(jsonPath("$.topReferrers[0].clicks").value(3))
                .andExpect(jsonPath("$.topReferrers[1].referrer").value("direct"))
                .andExpect(jsonPath("$.clicksByDay", hasSize(1)))
                .andExpect(jsonPath("$.clicksByDay[0].clicks").value(4));
    }

    @Test
    void rootAddressRedirectsToSwaggerUi() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("/swagger-ui.html")));
    }
}
