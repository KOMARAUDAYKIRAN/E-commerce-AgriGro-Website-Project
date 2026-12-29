package com.agriBazaar.backend.controllers;

import com.agriBazaar.backend.config.ActorAccess;
import com.agriBazaar.backend.dto.*;
import com.agriBazaar.backend.services.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/auctions")
@RequiredArgsConstructor
public class AuctionController {
    private final AuctionService auctionService;
    private final BidService bidService;
    private final ImageUploadService imageUploads;

    @GetMapping("/getAll")
    public List<AuctionResponse> getAllAuctions(Authentication auth){return auctionService.getAllAuctions(ActorAccess.user(auth));}

    @PostMapping("/upload")
    @ResponseStatus(HttpStatus.CREATED)
    public AuctionResponse createAuction(@RequestParam String title,@RequestParam BigDecimal startingPrice,
                                         @RequestParam MultipartFile imageFile,@RequestParam(required=false) Long userId,
                                         Authentication auth) {
        var actor=ActorAccess.farmer(auth);
        ActorAccess.sameUser(actor,userId);
        AuctionService.validateMoney(startingPrice);
        String url=imageUploads.store(imageFile);
        try {return auctionService.createAuction(title,startingPrice,url,actor);}
        catch(RuntimeException ex){imageUploads.discard(url);throw ex;}
    }

    @PostMapping("/bid/{id}")
    @ResponseStatus(HttpStatus.CREATED)
    public AuctionResponse placeBid(@PathVariable Long id,@RequestBody BidRequest request,Authentication auth){
        return bidService.placeBid(id,request,ActorAccess.user(auth));
    }

    @GetMapping("/auctions/won/{userId}")
    public List<AuctionResponse> getWonAuction(@PathVariable Long userId,Authentication auth){
        var actor=ActorAccess.user(auth);
        ActorAccess.sameUser(actor,userId);
        return auctionService.getWonAuctions(actor);
    }
    @GetMapping("/won")
    public List<AuctionResponse> myWins(Authentication auth){return auctionService.getWonAuctions(ActorAccess.user(auth));}
}
