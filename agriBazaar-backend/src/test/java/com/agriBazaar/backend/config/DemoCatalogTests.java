package com.agriBazaar.backend.config;

import com.agriBazaar.backend.entities.Product;
import com.agriBazaar.backend.repositories.ProductRepository;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class DemoCatalogTests {
    @Test
    void existingProductsAreUntouched() {
        var repo = mock(ProductRepository.class);
        when(repo.count()).thenReturn(1L);
        new DemoCatalog(repo).run(null);
        verify(repo).count();
        verifyNoMoreInteractions(repo);
    }

    @Test
    void insertsOnlyLabelledSamples() {
        var repo = mock(ProductRepository.class);
        new DemoCatalog(repo).run(null);
        verify(repo).saveAll(org.mockito.ArgumentMatchers.<Iterable<Product>>argThat(items -> {
            int count = 0;
            for (Product p : items) {
                assertTrue(p.getName().startsWith("[Demo] "));
                assertTrue(p.getPrice() > 0 && p.getStock() > 0);
                assertNull(p.getFarmer());
                count++;
            }
            return count == 8;
        }));
    }
}
