package com.agriBazaar.backend.repositories;

import com.agriBazaar.backend.entities.Auction;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AuctionRepository extends JpaRepository<Auction,Long> {
    List<Auction> findByWinnerIdAndStatus(Long userId,String status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Auction a where a.id = :id")
    Optional<Auction> lockById(@Param("id") Long id);
    @Query("select a.id from Auction a where a.status='ONGOING' and a.endTime <= :now order by a.id")
    List<Long> expiredIds(@Param("now") LocalDateTime now);
}
