package com.agriBazaar.backend.services;

import com.agriBazaar.backend.config.ActorAccess;
import com.agriBazaar.backend.dto.*;
import com.agriBazaar.backend.entities.*;
import com.agriBazaar.backend.repositories.*;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
@RequiredArgsConstructor
public class PreOrderService {
    private static final Logger log = LoggerFactory.getLogger(PreOrderService.class);
    private static final int LIMIT = 5;
    private final PreOrderRepository repository;
    private final EmailServices emailServices;
    private final ProductRepository productRepository;

    @Transactional
    public PreorderResponse createPreOrder(PreorderRequest request,User actor) {
        Long productId = request.productId()!=null?request.productId():request.product()==null?null:request.product().id();
        if (request.product()!=null && !Objects.equals(productId,request.product().id())) throw bad("Conflicting product IDs");
        if (request.buyer()!=null) ActorAccess.sameUser(actor,request.buyer().id());
        if (productId==null || productId<=0) throw bad("Product ID required");
        Product product = locked(productId);
        if (product.getFarmer()==null || product.getExpectedHarvestDate()==null
                || !product.getExpectedHarvestDate().isAfter(today()) || product.getExpectedPrice()==null
                || !Double.isFinite(product.getExpectedPrice()) || product.getExpectedPrice()<=0) {
            throw conflict("Preorder is not available");
        }
        if (actor.getId().equals(product.getFarmer().getId())) throw conflict("Cannot reserve your own listing");
        // All booking, cancellation and withdrawal operations lock the same product row first.
        if (repository.existsByProduct_IdAndBuyer_Id(productId,actor.getId())) throw conflict("Preorder already exists");
        if (repository.countByProduct_Id(productId)>=LIMIT) throw conflict("All five preorder places are reserved");
        PreOrder order = new PreOrder();
        order.setBuyer(actor);
        order.setBuyerEmail(actor.getEmail());
        order.setProduct(product);
        PreOrder saved=repository.saveAndFlush(order);
        afterCommit(()->emailServices.sendConfirmationEmail(saved));
        return PreorderResponse.from(saved);
    }

    @Transactional(readOnly=true)
    public List<PreorderResponse> mine(User actor) {
        return repository.findByBuyerIdOrderByIdDesc(actor.getId()).stream().map(PreorderResponse::from).toList();
    }

    @Transactional(readOnly=true)
    public Optional<PreorderResponse> getPreorderById(Long id,User actor) {
        return repository.findById(id).filter(order -> order.getBuyer()!=null
                && (actor.getId().equals(order.getBuyer().getId()) || "ADMIN".equalsIgnoreCase(actor.getRole())))
                .map(PreorderResponse::from);
    }

    @Transactional
    public void cancelPreorder(Long productId,User actor) {
        locked(productId);
        if(!repository.existsByProduct_IdAndBuyer_Id(productId,actor.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Preorder not found");
        }
        repository.deleteByProduct_IdAndBuyer_Id(productId,actor.getId());
    }

    @Transactional
    public void deletePreorderByUploader(Long productId,User actor,Long version) {
        Product product = locked(productId);
        owner(product,actor,version);
        if (repository.countByProduct_Id(productId)>0) throw conflict("Existing reservations must be cancelled by their buyers before withdrawal");
        try {
            productRepository.delete(product);
            productRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw conflict("Listing is referenced by existing records");
        }
    }

    @Transactional
    public void updateHarvestDate(Long productId,LocalDate newDate,Long version,User actor) {
        if(newDate==null || !newDate.isAfter(today())) throw bad("Future harvest date required");
        Product product = locked(productId);
        owner(product,actor,version);
        String oldDate=product.getExpectedHarvestDate().toString();
        String name=product.getName();
        if(newDate.equals(product.getExpectedHarvestDate())) return;
        List<String> emails=repository.findByProductId(productId).stream()
                .map(PreOrder::getBuyerEmail).filter(e->e!=null && !e.isBlank()).distinct().toList();
        product.setExpectedHarvestDate(newDate);
        productRepository.saveAndFlush(product);
        for (String email:emails) afterCommit(()->emailServices.sendHarvestDateChangeEmail(email,name,oldDate,newDate.toString()));
    }

    @Transactional(readOnly=true)
    public long countPeople(Long productId) {return repository.countByProduct_Id(productId);}

    private Product locked(Long id) {
        return productRepository.findByIdForUpdate(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Product not found"));
    }
    private void owner(Product product,User actor,Long version) {
        ActorAccess.requireFarmer(actor);
        if(product.getFarmer()==null || !actor.getId().equals(product.getFarmer().getId())) throw new AccessDeniedException("Listing owner required");
        if(product.getExpectedHarvestDate()==null) throw conflict("Not a preorder listing");
        if(version==null || !version.equals(product.getVersion())) throw conflict("Listing changed. Refresh before editing");
    }
    private LocalDate today(){return LocalDate.now(ZoneId.of("Asia/Kolkata"));}
    private void afterCommit(Runnable mail) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() {
                try {mail.run();} catch(RuntimeException ex) {log.warn("Preorder notification failed after commit: {}",ex.getClass().getSimpleName());}
            }
        });
    }
    private ResponseStatusException conflict(String message){return new ResponseStatusException(HttpStatus.CONFLICT,message);}
    private ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
}
