package com.agriBazaar.backend.controllers;

import com.agriBazaar.backend.config.ActorAccess;
import com.agriBazaar.backend.dto.*;
import com.agriBazaar.backend.services.PreOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/preorders")
@RequiredArgsConstructor
public class PreOrderController {
    private final PreOrderService service;
    public record HarvestRequest(LocalDate harvestDate,Long expectedVersion){}

    @PostMapping("/submitPreorder")
    @ResponseStatus(HttpStatus.CREATED)
    public PreorderResponse submitPreorder(@RequestBody PreorderRequest request,Authentication auth) {
        return service.createPreOrder(request,ActorAccess.user(auth));
    }
    @GetMapping
    public List<PreorderResponse> getAllPreorders(Authentication auth){return service.mine(ActorAccess.user(auth));}
    @GetMapping("/{id}")
    public ResponseEntity<PreorderResponse> getPreorderById(@PathVariable Long id,Authentication auth){
        return service.getPreorderById(id,ActorAccess.user(auth)).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }
    @DeleteMapping("/cancel/{productId}/{buyerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelPreorder(@PathVariable Long productId,@PathVariable Long buyerId,Authentication auth) {
        var actor=ActorAccess.user(auth);
        ActorAccess.sameUser(actor,buyerId);
        service.cancelPreorder(productId,actor);
    }
    @DeleteMapping("/deleteByUploader/{productId}/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePreorderByUploader(@PathVariable Long productId,@PathVariable Long userId,
                                        @RequestParam Long expectedVersion,Authentication auth) {
        var actor=ActorAccess.farmer(auth);
        ActorAccess.sameUser(actor,userId);
        service.deletePreorderByUploader(productId,actor,expectedVersion);
    }
    @PatchMapping("/updateHarvestDate/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateHarvestDate(@PathVariable Long productId,@RequestBody HarvestRequest request,Authentication auth){
        service.updateHarvestDate(productId,request.harvestDate(),request.expectedVersion(),ActorAccess.farmer(auth));
    }
    @GetMapping("/countPeople/{productId}")
    public long countPeople(@PathVariable Long productId,Authentication auth){
        ActorAccess.user(auth);return service.countPeople(productId);
    }
}
