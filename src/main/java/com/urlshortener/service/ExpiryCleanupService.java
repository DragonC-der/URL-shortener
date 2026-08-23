package com.urlshortener.service;

import com.urlshortener.cache.LruCache;
import com.urlshortener.model.FreedCode;
import com.urlshortener.model.UrlMapping;
import com.urlshortener.repository.ClickEventRepository;
import com.urlshortener.repository.FreedCodeRepository;
import com.urlshortener.repository.UrlMappingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Periodically deletes expired UrlMapping rows (freeing DB space) and, for
 * auto-generated codes only, adds the freed code to a reuse pool. Custom
 * aliases are deleted the same way but NOT pooled - once their row is
 * gone, existsByShortCode() already returns false, so they're naturally
 * reusable without needing a pool entry.
 */
@Service
public class ExpiryCleanupService {

    private static final Logger log = LoggerFactory.getLogger(ExpiryCleanupService.class);

    private final UrlMappingRepository urlMappingRepository;
    private final ClickEventRepository clickEventRepository;
    private final FreedCodeRepository freedCodeRepository;
    private final LruCache<String, String> cache;

    public ExpiryCleanupService(UrlMappingRepository urlMappingRepository,
                                 ClickEventRepository clickEventRepository,
                                 FreedCodeRepository freedCodeRepository,
                                 LruCache<String, String> cache) {
        this.urlMappingRepository = urlMappingRepository;
        this.clickEventRepository = clickEventRepository;
        this.freedCodeRepository = freedCodeRepository;
        this.cache = cache;
    }

    // Runs on a fixed interval (default: every hour, configurable via
    // app.cleanup.interval-ms) rather than exactly at each URL's expiry
    // moment - acceptable staleness window in exchange for not needing a
    // per-URL scheduled task, which wouldn't scale with the number of URLs.
    @Scheduled(fixedRateString = "${app.cleanup.interval-ms}")
    @Transactional
    public void purgeExpiredUrls() {
        List<UrlMapping> expired = urlMappingRepository.findByExpiresAtBefore(Instant.now());
        if (expired.isEmpty()) return;

        int pooled = 0;
        for (UrlMapping mapping : expired) {
            cache.invalidate(mapping.getShortCode());
            clickEventRepository.deleteByUrlMapping(mapping);

            if (!mapping.isCustomAlias()) {
                freedCodeRepository.save(new FreedCode(mapping.getShortCode()));
                pooled++;
            }

            urlMappingRepository.delete(mapping);
        }

        log.info("Expiry cleanup: removed {} expired URL(s), {} code(s) returned to the reuse pool",
                expired.size(), pooled);
    }
}
