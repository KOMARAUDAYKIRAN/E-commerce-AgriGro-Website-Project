package com.agriBazaar.backend.dto;

import com.agriBazaar.backend.entities.*;
import java.time.LocalDateTime;

/** No bidder account graphs, credentials or emails. */
public record AuctionResponse(Long id,String title,String status,double startingPrice,double highestBid,
                              boolean hasBids,boolean owned,boolean leading,boolean wonByMe,
                              LocalDateTime startTime,LocalDateTime endTime,String imageUrl) {
    public static AuctionResponse from(Auction auction,Bid top,User actor,LocalDateTime now) {
        String status=auction.getStatus();
        if("ONGOING".equals(status) && (auction.getEndTime()==null || !auction.getEndTime().isAfter(now))) status="CLOSING";
        return new AuctionResponse(auction.getId(),auction.getTitle(),status,auction.getStartingPrice(),
                top==null?auction.getStartingPrice():top.getBidAmount(),top!=null,
                auction.getOwner()!=null && actor.getId().equals(auction.getOwner().getId()),
                top!=null && top.getUser()!=null && actor.getId().equals(top.getUser().getId()),
                "WON".equals(status) && auction.getWinner()!=null && actor.getId().equals(auction.getWinner().getId()),
                auction.getStartTime(),auction.getEndTime(),auction.getImageUrl());
    }
}
