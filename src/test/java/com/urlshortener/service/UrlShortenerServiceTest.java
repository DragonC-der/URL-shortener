package com.urlshortener.service;

import com.urlshortener.cache.LruCache;
import com.urlshortener.dto.ShortenRequest;
import com.urlshortener.dto.ShortenResponse;
import com.urlshortener.model.UrlMapping;
import com.urlshortener.repository.FreedCodeRepository;
import com.urlshortener.repository.UrlMappingRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// @Mock creates a fake — methods return null/0/false until configured with when()
@ExtendWith(MockitoExtension.class)
class UrlShortenerServiceTest {

    @Mock private UrlMappingRepository urlMappingRepository;
    @Mock private FreedCodeRepository  freedCodeRepository;

    private UrlShortenerService service;

    @BeforeEach
    void setUp() {
        service = new UrlShortenerService(
                urlMappingRepository,
                freedCodeRepository,
                new LruCache<>(100),
                "https://short.ly",
                30
        );
    }

    @Test
    void resolveOriginalUrl_cacheHit_neverCallsRepository() {
        // Pre-warm the cache as a previous request would have done
        // Expect: DB is skipped entirely (cache-aside pattern)
        LruCache<String, String> cache = new LruCache<>(100);
        cache.put("abc", "https://example.com");

        UrlShortenerService serviceWithCache = new UrlShortenerService(
                urlMappingRepository, freedCodeRepository, cache, "https://short.ly", 30);

        assertEquals("https://example.com", serviceWithCache.resolveOriginalUrl("abc"));
        verify(urlMappingRepository, never()).findByShortCode(any());
    }

    @Test
    void resolveOriginalUrl_unknownCode_throwsEntityNotFoundException() {
        when(urlMappingRepository.findByShortCode("ghost")).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> service.resolveOriginalUrl("ghost"));
    }

    @Test
    void resolveOriginalUrl_expiredMapping_throwsGone() {
        // expiresAt in the past → mapping.isExpired() returns true
        UrlMapping expired = new UrlMapping(
                "old", "https://expired.com", false,
                Instant.now().minusSeconds(1)
        );
        when(urlMappingRepository.findByShortCode("old")).thenReturn(Optional.of(expired));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.resolveOriginalUrl("old"));
        assertEquals(HttpStatus.GONE, ex.getStatusCode());
    }

    @Test
    void createShortUrl_duplicateAlias_throwsConflict() {
        when(urlMappingRepository.existsByShortCode("taken")).thenReturn(true);

        ShortenRequest req = new ShortenRequest();
        req.setOriginalUrl("https://example.com");
        req.setCustomAlias("taken");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.createShortUrl(req));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(urlMappingRepository, never()).save(any()); // must not write to DB
    }
}
