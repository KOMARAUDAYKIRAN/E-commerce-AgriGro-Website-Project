package com.agriBazaar.backend.controllers;

import com.agriBazaar.backend.entities.Product;
import com.agriBazaar.backend.dto.ProductWriteRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import com.agriBazaar.backend.repositories.ProductRepository;
import com.agriBazaar.backend.services.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import com.agriBazaar.backend.entities.User;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private com.agriBazaar.backend.services.ImageUploadService imageUploads;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Product addProduct(@Valid @RequestBody ProductWriteRequest product, Authentication authentication) {
        requireAdmin(authentication);
        return productService.addProduct(product);
    }

    @GetMapping
    public List<Product> getAllProducts() {
        return productService.getAllProducts();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Product> getProductById(@PathVariable Long id) {
        return productService.getProductById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public Product updateProduct(@PathVariable Long id, @Valid @RequestBody ProductWriteRequest updatedProduct, Authentication authentication) {
        requireAdmin(authentication);
        return productService.updateProduct(id, updatedProduct);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id, @RequestParam Long expectedVersion, Authentication authentication) {
        requireAdmin(authentication);
        productService.deleteProduct(id, expectedVersion);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/preOrderUpload",consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Product> uploadProduct(
            @RequestParam String name,
            @RequestParam java.math.BigDecimal expectedPrice,
            @RequestParam("expectedHarvestDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate harvestDate,
            @RequestParam String description,
            @RequestParam("image")MultipartFile image,
            @RequestParam(value="userId",required=false) Long userId, Authentication authentication
    ){
        User actor = com.agriBazaar.backend.config.ActorAccess.farmer(authentication);
        com.agriBazaar.backend.config.ActorAccess.sameUser(actor,userId);
        if (name.isBlank() || name.length()>255 || description.isBlank() || description.length()>255
                || expectedPrice==null || expectedPrice.signum()<=0 || expectedPrice.compareTo(new java.math.BigDecimal("9999999999.99"))>0
                || expectedPrice.stripTrailingZeros().scale()>2
                || !harvestDate.isAfter(LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")))) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,"Valid product, price and future harvest date required");
        }
        String url = imageUploads.store(image);
        try {
            Product product = new Product();
            product.setName(name.trim());
            product.setDescription(description.trim());
            product.setExpectedPrice(expectedPrice.doubleValue());
            product.setExpectedHarvestDate(harvestDate);
            product.setPrice(expectedPrice.doubleValue());
            product.setStock(0);
            product.setFarmer(actor);
            product.setImageUrl(url);
            return ResponseEntity.status(HttpStatus.CREATED).body(productRepository.saveAndFlush(product));
        } catch (RuntimeException ex) {
            imageUploads.discard(url);
            throw ex;
        }
    }
    private User requireUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user))
            throw new AccessDeniedException("Authentication required");
        return user;
    }
    private void requireAdmin(Authentication authentication) {
        if (!"ADMIN".equalsIgnoreCase(requireUser(authentication).getRole()))
            throw new AccessDeniedException("Admin access required");
    }
}
