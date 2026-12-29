package com.agriBazaar.backend.services;

import com.agriBazaar.backend.dto.ProductWriteRequest;
import com.agriBazaar.backend.entities.Product;
import com.agriBazaar.backend.entities.User;
import com.agriBazaar.backend.config.ActorAccess;
import org.springframework.security.access.AccessDeniedException;
import com.agriBazaar.backend.repositories.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ProductService {
    private final ProductRepository productRepository;

    @Transactional
    public Product addProduct(ProductWriteRequest request) {
        if (request.expectedVersion() != null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"New product must not specify a version");
        Product product = new Product();
        apply(product,request);
        return productRepository.saveAndFlush(product);
    }

    public List<Product> getAllProducts() {
        return productRepository.findAll(Sort.by(Sort.Direction.DESC,"id"));
    }

    public Optional<Product> getProductById(Long id) {
        return productRepository.findById(id);
    }

    @Transactional
    public Product updateProduct(Long id, ProductWriteRequest request) {
        Product product = locked(id, request.expectedVersion());
        if (product.getExpectedHarvestDate()!=null && request.stock()!=0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Preorder products cannot have ordinary checkout stock");
        }
        apply(product,request);
        return productRepository.saveAndFlush(product);
    }

    public List<Product> farmerProducts(User actor) {
        ActorAccess.requireFarmer(actor);
        return productRepository.findByFarmerIdOrderByIdDesc(actor.getId());
    }

    @Transactional
    public Product addFarmerProduct(ProductWriteRequest request, User actor) {
        ActorAccess.requireFarmer(actor);
        if (request.expectedVersion()!=null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"New product cannot specify a version");
        Product product = new Product();
        apply(product,request);
        product.setFarmer(actor);
        return productRepository.saveAndFlush(product);
    }

    @Transactional
    public Product updateFarmerProduct(Long id, ProductWriteRequest request, User actor) {
        Product product = locked(id,request.expectedVersion());
        requireFarmerOwner(product,actor);
        if(product.getExpectedHarvestDate()!=null) throw new ResponseStatusException(HttpStatus.CONFLICT,"Manage preorder listings on the preorder page");
        apply(product,request);
        return productRepository.saveAndFlush(product);
    }

    @Transactional
    public void deleteFarmerProduct(Long id, Long version, User actor) {
        Product product = locked(id,version);
        requireFarmerOwner(product,actor);
        if(product.getExpectedHarvestDate()!=null) throw new ResponseStatusException(HttpStatus.CONFLICT,"Manage preorder listings on the preorder page");
        remove(product);
    }

    private void requireFarmerOwner(Product product, User actor) {
        ActorAccess.requireFarmer(actor);
        if(product.getFarmer()==null || !actor.getId().equals(product.getFarmer().getId())) throw new AccessDeniedException("Product owner required");
    }

    @Transactional
    public void deleteProduct(Long id, Long expectedVersion) {
        Product product = locked(id,expectedVersion);
        remove(product);
    }

    private void remove(Product product) {
        try {
            productRepository.delete(product);
            productRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Product is referenced by existing carts or orders. Set stock to zero instead.");
        }
    }

    private Product locked(Long id, Long expected) {
        Product product = productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Product not found"));
        if (expected == null || !expected.equals(product.getVersion())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Product changed. Refresh and review current stock");
        }
        return product;
    }

    private void apply(Product product, ProductWriteRequest request) {
        String image = request.imageUrl();
        if (image != null && !image.isBlank()) {
            try {
                URI uri = URI.create(image);
                if (!(("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                        && uri.getHost() != null && uri.getUserInfo() == null)
                    && !(image.startsWith("/") && !image.startsWith("//") && !image.contains("\\"))) {
                    throw new IllegalArgumentException();
                }
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Image must use HTTP(S) or a root-relative path");
            }
        }
        product.setName(request.name().trim());
        product.setDescription(request.description().trim());
        product.setPrice(request.price().doubleValue());
        product.setStock(request.stock());
        // Omission means preserve; an explicit empty string clears the image.
        if (image != null) product.setImageUrl(image.isBlank() ? null : image);
    }
}
