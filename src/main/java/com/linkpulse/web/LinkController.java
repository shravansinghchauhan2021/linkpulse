package com.linkpulse.web;

import com.linkpulse.service.LinkService;
import com.linkpulse.service.StatsService;
import com.linkpulse.web.dto.CreateLinkRequest;
import com.linkpulse.web.dto.LinkResponse;
import com.linkpulse.web.dto.StatsResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/links")
@Tag(name = "Links", description = "Create short links and read their details and statistics")
public class LinkController {

    private final LinkService links;
    private final StatsService stats;

    public LinkController(LinkService links, StatsService stats) {
        this.links = links;
        this.stats = stats;
    }

    @Operation(summary = "Create a short link",
            description = "Optionally give a custom alias and an expiry in days. Returns 409 if the alias is taken.")
    @ApiResponse(responseCode = "201", description = "Short link created")
    @ApiResponse(responseCode = "400", description = "Invalid URL or alias")
    @ApiResponse(responseCode = "409", description = "Alias already taken")
    @ApiResponse(responseCode = "429", description = "Rate limit exceeded")
    @PostMapping
    public ResponseEntity<LinkResponse> create(@Valid @RequestBody CreateLinkRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(links.create(request));
    }

    @Operation(summary = "Get details of a short link")
    @GetMapping("/{code}")
    public LinkResponse get(@PathVariable String code) {
        return links.get(code);
    }

    @Operation(summary = "Click statistics",
            description = "Total clicks, clicks per day for the last 30 days and the top 5 referrers.")
    @GetMapping("/{code}/stats")
    public StatsResponse stats(@PathVariable String code) {
        return stats.stats(code);
    }
}
