package com.agriBazaar.backend.services;

import com.agriBazaar.backend.dto.ProductWriteRequest;
import com.agriBazaar.backend.entities.Product;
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
        apply(product,request);
        return productRepository.saveAndFlush(product);
    }

    @Transactional
    public void deleteProduct(Long id, Long expectedVersion) {
        Product product = locked(id,expectedVersion);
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
