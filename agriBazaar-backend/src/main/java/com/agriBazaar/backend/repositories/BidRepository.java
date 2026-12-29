package com.agriBazaar.backend.repositories;

import com.agriBazaar.backend.entities.Bid;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BidRepository extends JpaRepository<Bid,Long> {
    Optional<Bid> findFirstByAuctionIdOrderByBidAmountDescIdAsc(Long auctionId);
    List<Bid> findByAuctionIdOrderByBidAmountDesc(Long auctionId);
}
