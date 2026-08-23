package com.urlshortener.repository;

import com.urlshortener.model.FreedCode;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface FreedCodeRepository extends JpaRepository<FreedCode, Long> {
    // FIFO: reuse the longest-freed code first, not the most recent -
    // arbitrary choice, but at least a deliberate and consistent one.
    Optional<FreedCode> findFirstByOrderByFreedAtAsc();
}
