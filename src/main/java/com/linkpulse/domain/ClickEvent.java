package com.linkpulse.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** One row per redirect. Used only for analytics. */
@Entity
@Table(name = "click_events")
public class ClickEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 32)
    private String code;

    @Column(name = "clicked_at", nullable = false)
    private Instant clickedAt;

    @Column(length = 255)
    private String referrer;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    protected ClickEvent() {
        // required by JPA
    }

    public ClickEvent(String code, Instant clickedAt, String referrer, String userAgent) {
        this.code = code;
        this.clickedAt = clickedAt;
        this.referrer = referrer;
        this.userAgent = userAgent;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public Instant getClickedAt() { return clickedAt; }
    public String getReferrer() { return referrer; }
    public String getUserAgent() { return userAgent; }
}
