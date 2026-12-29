package com.agriBazaar.backend.services;

import com.agriBazaar.backend.repositories.AuctionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuctionSchedulerService {
    private final AuctionRepository auctionRepository;
    private final AuctionService auctionService;

    @Scheduled(fixedDelay = 60000)
    public void closedExpiredAuctions() {
        // Each close rechecks status and end time under a row lock in its own transaction.
        for(Long id:auctionRepository.expiredIds(AuctionService.now())) {
            try {auctionService.closeAuction(id);}
            catch(RuntimeException ex) {org.slf4j.LoggerFactory.getLogger(AuctionSchedulerService.class).warn("Auction {} close failed: {}",id,ex.getClass().getSimpleName());}
        }
    }
}
