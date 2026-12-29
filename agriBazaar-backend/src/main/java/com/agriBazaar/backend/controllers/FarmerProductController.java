package com.agriBazaar.backend.controllers;

import com.agriBazaar.backend.config.ActorAccess;
import com.agriBazaar.backend.dto.ProductWriteRequest;
import com.agriBazaar.backend.entities.Product;
import com.agriBazaar.backend.services.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/farmer/products")
@RequiredArgsConstructor
public class FarmerProductController {
    private final ProductService products;
    @GetMapping
    public List<Product> mine(Authentication auth) {return products.farmerProducts(ActorAccess.farmer(auth));}
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Product create(@Valid @RequestBody ProductWriteRequest request, Authentication auth) {
        return products.addFarmerProduct(request,ActorAccess.farmer(auth));
    }
    @PutMapping("/{id}")
    public Product edit(@PathVariable Long id,@Valid @RequestBody ProductWriteRequest request,Authentication auth) {
        return products.updateFarmerProduct(id,request,ActorAccess.farmer(auth));
    }
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id,@RequestParam Long expectedVersion,Authentication auth) {
        products.deleteFarmerProduct(id,expectedVersion,ActorAccess.farmer(auth));
    }
}
