package com.urlshortener.service;

import com.urlshortener.dto.AnalyticsResponse;
import com.urlshortener.model.ClickEvent;
import com.urlshortener.model.UrlMapping;
import com.urlshortener.repository.ClickEventRepository;
import com.urlshortener.repository.UrlMappingRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock private ClickEventRepository clickEventRepository;
    @Mock private UrlMappingRepository urlMappingRepository;

    private AnalyticsService analyticsService;
    private UrlMapping mapping;

    @BeforeEach
    void setUp() {
        analyticsService = new AnalyticsService(clickEventRepository, urlMappingRepository);
        mapping = new UrlMapping("abc", "https://example.com", false,
                Instant.now().plusSeconds(86_400));
    }

    @Test
    void recordClick_savesOneClickEvent() {
        analyticsService.recordClick(mapping, "https://google.com", "1.2.3.4");
        verify(clickEventRepository, times(1)).save(any(ClickEvent.class));
    }

    @Test
    void getAnalytics_returnsCorrectTotalClicks() {
        when(urlMappingRepository.findByShortCode("abc")).thenReturn(Optional.of(mapping));
        when(clickEventRepository.countByUrlMapping(mapping)).thenReturn(42L);
        when(clickEventRepository.findTop20ByUrlMappingOrderByTimestampDesc(mapping))
                .thenReturn(List.of());

        AnalyticsResponse resp = analyticsService.getAnalytics("abc");
        assertEquals(42L, resp.getTotalClicks());
    }

    @Test
    void getAnalytics_unknownCode_throwsEntityNotFoundException() {
        when(urlMappingRepository.findByShortCode("zzz")).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> analyticsService.getAnalytics("zzz"));
    }
}
