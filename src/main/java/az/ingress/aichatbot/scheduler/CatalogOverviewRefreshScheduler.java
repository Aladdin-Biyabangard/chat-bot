package az.ingress.aichatbot.scheduler;

import az.ingress.aichatbot.service.ai.CatalogOverviewContextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Gündəlik vektor mağazasından kataloq xülasəsi oxuyub ümumi kontekst sənədlərini yeniləyir.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "catalog-overview.enabled", havingValue = "true", matchIfMissing = true)
public class CatalogOverviewRefreshScheduler {

    private final CatalogOverviewContextService catalogOverviewContextService;

    @Scheduled(cron = "${catalog-overview.cron:0 0 3 * * *}")
    public void refreshCatalogOverviewDaily() {
        log.info("ActionLog.CatalogOverviewRefreshScheduler.tick.STARTED");
        catalogOverviewContextService.refreshCatalogOverviewDocuments();
        log.info("ActionLog.CatalogOverviewRefreshScheduler.tick.SUBMITTED_ASYNC");
    }
}
