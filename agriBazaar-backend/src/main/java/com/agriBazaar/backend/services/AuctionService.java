package com.agriBazaar.backend.services;

import com.agriBazaar.backend.config.ActorAccess;
import com.agriBazaar.backend.dto.AuctionResponse;
import com.agriBazaar.backend.entities.*;
import com.agriBazaar.backend.repositories.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuctionService {
    private final AuctionRepository auctionRepository;
    private final BidRepository bidRepository;

    @Transactional
    public AuctionResponse createAuction(String title,BigDecimal startingPrice,String image,User actor) {
        ActorAccess.requireFarmer(actor);
        if(title==null || title.isBlank() || title.length()>255) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Valid title required");
        validateMoney(startingPrice);
        Auction auction=new Auction();
        auction.setTitle(title.trim());
        auction.setOwner(actor);
        auction.setStartingPrice(startingPrice.doubleValue());
        auction.setHighestBid(startingPrice.doubleValue());
        auction.setImageUrl(image);
        auction.setStartTime(now());
        auction.setEndTime(auction.getStartTime().plusDays(1));
        auction.setStatus("ONGOING");
        auction=auctionRepository.saveAndFlush(auction);
        return AuctionResponse.from(auction,null,actor,now());
    }

    @Transactional(readOnly=true)
    public List<AuctionResponse> getAllAuctions(User actor) {
        return auctionRepository.findAll(Sort.by(Sort.Direction.DESC,"id")).stream()
                .map(a->response(a,actor)).toList();
    }

    @Transactional(readOnly=true)
    public List<AuctionResponse> getWonAuctions(User actor) {
        return auctionRepository.findByWinnerIdAndStatus(actor.getId(),"WON").stream().map(a->response(a,actor)).toList();
    }

    @Transactional
    public void closeAuction(Long id) {
        Auction auction=auctionRepository.lockById(id).orElse(null);
        if(auction==null || !"ONGOING".equals(auction.getStatus()) || auction.getEndTime()==null || auction.getEndTime().isAfter(now())) return;
        Bid top=bidRepository.findFirstByAuctionIdOrderByBidAmountDescIdAsc(id).orElse(null);
        if(top!=null && top.getUser()!=null && top.getBidAmount()>=auction.getStartingPrice()) {
            auction.setWinner(top.getUser());
            auction.setHighestBid(top.getBidAmount());
            auction.setStatus("WON");
        } else {
            auction.setStatus("EXPIRED");
        }
    }

    private AuctionResponse response(Auction auction,User actor) {
        return AuctionResponse.from(auction,bidRepository.findFirstByAuctionIdOrderByBidAmountDescIdAsc(auction.getId()).orElse(null),actor,now());
    }

    // Preserve existing auction timestamp semantics; all comparisons use the same server clock.
    public static LocalDateTime now() {return LocalDateTime.now();}
    public static void validateMoney(BigDecimal amount) {
        if(amount==null || amount.signum()<=0 || amount.compareTo(new BigDecimal("9999999999.99"))>0
                || amount.stripTrailingZeros().scale()>2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Positive INR price with at most two decimal places required");
        }
    }
}
