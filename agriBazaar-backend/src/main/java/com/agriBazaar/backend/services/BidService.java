package com.agriBazaar.backend.services;

import com.agriBazaar.backend.config.ActorAccess;
import com.agriBazaar.backend.dto.*;
import com.agriBazaar.backend.entities.*;
import com.agriBazaar.backend.repositories.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class BidService {
    private final BidRepository bidRepository;
    private final AuctionRepository auctionRepository;

    @Transactional
    public AuctionResponse placeBid(Long id,BidRequest request,User actor) {
        ActorAccess.sameUser(actor,request.userId());
        AuctionService.validateMoney(request.bidAmount());
        Auction auction=auctionRepository.lockById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Auction not found"));
        var now=AuctionService.now();
        if(!"ONGOING".equals(auction.getStatus()) || auction.getEndTime()==null || !auction.getEndTime().isAfter(now)) throw conflict("Auction is closed");
        if(auction.getOwner()==null || actor.getId().equals(auction.getOwner().getId())) throw conflict("Cannot bid on your own auction");
        Bid top=bidRepository.findFirstByAuctionIdOrderByBidAmountDescIdAsc(id).orElse(null);
        BigDecimal minimum=BigDecimal.valueOf(top==null?auction.getStartingPrice():top.getBidAmount());
        int comparison=request.bidAmount().compareTo(minimum);
        if(request.bidAmount().compareTo(BigDecimal.valueOf(auction.getStartingPrice()))<0 || comparison<0 || (top!=null && comparison==0)) throw conflict("Bid does not exceed the current bid");
        double amount=request.bidAmount().doubleValue();
        Bid bid=new Bid();
        bid.setAuction(auction);
        bid.setUser(actor);
        bid.setBidAmount(amount);
        bid.setHighestBid(amount);
        bid.setBidTime(now);
        auction.setHighestBidder(actor.getUsername());
        auction.setHighestBid(amount);
        bidRepository.saveAndFlush(bid);
        return AuctionResponse.from(auction,bid,actor,now);
    }
    private ResponseStatusException conflict(String message) {return new ResponseStatusException(HttpStatus.CONFLICT,message);}
}
