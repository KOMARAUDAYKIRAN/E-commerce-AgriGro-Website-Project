package com.agriBazaar.backend.config;

import com.agriBazaar.backend.entities.Product;
import com.agriBazaar.backend.repositories.ProductRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@ConditionalOnProperty(name = "agrigro.demo.catalog", havingValue = "true")
public class DemoCatalog implements ApplicationRunner {
    private final ProductRepository products;

    public DemoCatalog(ProductRepository products) {
        this.products = products;
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void run(ApplicationArguments args) {
        if (products.count() != 0) return;
        products.saveAll(List.of(
            sample("Coriander seeds · 50 g", "Seeds for a kitchen garden or balcony planter.", 55, 28),
            sample("Okra seeds · 25 g", "A small packet for a warm-season vegetable bed.", 75, 20),
            sample("Vermicompost · 5 kg", "Organic fertilizer for vegetable beds and pots.", 180, 15),
            sample("Neem cake · 1 kg", "Plant-based fertilizer for garden soil.", 95, 22),
            sample("Garden trowel", "Hand equipment for transplanting seedlings and filling pots.", 145, 14),
            sample("Watering can · 5 L", "Garden equipment with a sprinkler head for gentle watering.", 325, 9),
            sample("Tomatoes · 1 kg", "Fresh produce for curries, chutneys and salads.", 45, 30),
            sample("Carrots · 500 g", "Root vegetable produce for soups and stir-fries.", 38, 24)
        ));
    }

    private static Product sample(String name, String detail, int price, int stock) {
        Product item = new Product();
        item.setName("[Demo] " + name);
        item.setDescription(detail + " Sample listing only. No delivery or charge.");
        item.setPrice(price);
        item.setStock(stock);
        return item;
    }
}
