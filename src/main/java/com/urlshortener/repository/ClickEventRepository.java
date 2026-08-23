package com.urlshortener.repository;

import com.urlshortener.model.ClickEvent;
import com.urlshortener.model.UrlMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ClickEventRepository extends JpaRepository<ClickEvent, Long> {
    List<ClickEvent> findTop20ByUrlMappingOrderByTimestampDesc(UrlMapping urlMapping);
    long countByUrlMapping(UrlMapping urlMapping);

    // click_events.url_mapping_id is NOT NULL, so these must be deleted
    // before the parent UrlMapping row can be deleted (both here and by
    // the scheduled expiry cleanup job).
    void deleteByUrlMapping(UrlMapping urlMapping);
}
