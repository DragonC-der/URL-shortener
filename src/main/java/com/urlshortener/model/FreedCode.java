package com.urlshortener.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * A short code freed up by an expired URL, waiting to be reused. Only
 * auto-generated codes go through this pool - custom aliases don't need
 * it, since deleting their UrlMapping row already makes existsByShortCode()
 * return false again immediately, no pooling required.
 */
@Entity
@Table(name = "freed_codes")
public class FreedCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private Instant freedAt = Instant.now();

    public FreedCode() {}

    public FreedCode(String code) {
        this.code = code;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public Instant getFreedAt() { return freedAt; }
    public void setFreedAt(Instant freedAt) { this.freedAt = freedAt; }
}
