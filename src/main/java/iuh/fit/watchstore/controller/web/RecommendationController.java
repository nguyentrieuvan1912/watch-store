package iuh.fit.watchstore.controller.web;

import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.service.ProductRecommendationService;
import iuh.fit.watchstore.service.ProductService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final ProductRecommendationService productRecommendationService;
    private final ProductService productService;

    public RecommendationController(ProductRecommendationService productRecommendationService,
                                    ProductService productService) {
        this.productRecommendationService = productRecommendationService;
        this.productService = productService;
    }

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getRecommendationsGet(
            HttpServletRequest request,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) Integer limit) {
        return buildRecommendationsResponse(request, gender, brandId, limit);
    }

    @PostMapping
    public ResponseEntity<List<Map<String, Object>>> getRecommendationsPost(
            HttpServletRequest request,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) Integer limit) {
        return buildRecommendationsResponse(request, gender, brandId, limit);
    }

    private ResponseEntity<List<Map<String, Object>>> buildRecommendationsResponse(
            HttpServletRequest request, String gender, Long brandId, Integer limit) {
        String sessionId = TrackingController.resolveSessionId(request);
        int maxItems = (limit != null && limit > 0 && limit <= 8) ? limit : 4;
        boolean hasGender = gender != null && !gender.isBlank();
        boolean hasBrand = brandId != null;

        List<Product> recommendedProducts;
        if (!hasGender && !hasBrand) {
            recommendedProducts = productRecommendationService.getPersonalizedRecommendations(sessionId, maxItems);
        } else {
            Map<Long, Product> contextualMap = new LinkedHashMap<>();
            List<Product> aiPool = productRecommendationService.getPersonalizedRecommendations(sessionId, 24);
            for (Product p : aiPool) {
                if (matchesContext(p, gender, brandId)) {
                    contextualMap.putIfAbsent(p.getId(), p);
                    if (contextualMap.size() >= maxItems) {
                        break;
                    }
                }
            }
            if (contextualMap.size() < maxItems) {
                List<Product> fallbackPool = productService.getActiveProducts().stream()
                        .filter(p -> matchesContext(p, gender, brandId))
                        .sorted(Comparator
                                .comparing((Product p) -> (p.getStock() != null && p.getStock() > 0) ? 0 : 1)
                                .thenComparing(p -> p.getId() != null ? p.getId() : 0L, Comparator.reverseOrder()))
                        .toList();
                for (Product p : fallbackPool) {
                    contextualMap.putIfAbsent(p.getId(), p);
                    if (contextualMap.size() >= maxItems) {
                        break;
                    }
                }
            }
            recommendedProducts = new ArrayList<>(contextualMap.values());
        }

        DecimalFormat priceFormatter = new DecimalFormat("#,###");
        List<Map<String, Object>> responseList = new ArrayList<>();

        for (Product p : recommendedProducts) {
            Map<String, Object> item = new LinkedHashMap<>();
            double price = p.getPrice() != null ? p.getPrice() : 0.0;
            item.put("id", p.getId());
            item.put("name", p.getName());
            item.put("model", p.getModel());
            item.put("brandName", p.getBrand() != null && p.getBrand().getName() != null ? p.getBrand().getName() : "LUXURY WATCH");
            item.put("gender", p.getGender() != null ? p.getGender() : "Unisex");
            item.put("movement", p.getMovement() != null && !p.getMovement().isBlank() ? p.getMovement() : "Automatic");
            item.put("waterResistance", p.getWaterResistance() != null && !p.getWaterResistance().isBlank() ? p.getWaterResistance() : "50M");
            item.put("price", price);
            item.put("formattedPrice", priceFormatter.format(price) + " ₫");
            item.put("formattedOldPrice", priceFormatter.format(price * 1.18) + " ₫");
            item.put("image", p.getImage());
            item.put("stock", p.getStock() != null ? p.getStock() : 0);
            responseList.add(item);
        }

        return ResponseEntity.ok(responseList);
    }

    private boolean matchesContext(Product p, String gender, Long brandId) {
        if (p == null) {
            return false;
        }
        if (brandId != null) {
            if (p.getBrand() == null || !Objects.equals(p.getBrand().getId(), brandId)) {
                return false;
            }
        }
        if (gender != null && !gender.isBlank()) {
            String g = gender.trim().toLowerCase();
            boolean genderMatch = (p.getGender() != null && p.getGender().toLowerCase().contains(g)) ||
                    (p.getCategory() != null && p.getCategory().getName() != null && p.getCategory().getName().toLowerCase().contains(g));
            if (!genderMatch) {
                return false;
            }
        }
        return true;
    }
}
