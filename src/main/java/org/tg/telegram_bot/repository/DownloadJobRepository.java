package org.tg.telegram_bot.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.tg.telegram_bot.entity.DownloadJob;

import java.util.List;
import java.util.Optional;

public interface DownloadJobRepository extends JpaRepository<DownloadJob, Long> {
    List<DownloadJob> findTop20ByUsernameOrderByCreatedAtDesc(String username);
    List<DownloadJob> findByUsernameOrderByCreatedAtDesc(String username);
    Optional<DownloadJob> findByIdAndUsername(Long id, String username);
    List<DownloadJob> findByUsernameAndStatusIn(String username, List<org.tg.telegram_bot.entity.DownloadStatus> statuses);
    void deleteAllByUsername(String username);
}
