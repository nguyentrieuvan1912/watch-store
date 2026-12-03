package iuh.fit.watchstore.controller.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import iuh.fit.watchstore.dto.ProductSummaryDto;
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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/api/recommendations")
@Tag(name = "4. AI Recommendations & Chat", description = "Gợi ý đồng hồ cá nhân hóa theo ngữ cảnh bằng AI Vector Store và Trợ lý AI Gemini")
public class RecommendationController {

    private final ProductRecommendationService productRecommendationService;
    private final ProductService productService;

    public RecommendationController(ProductRecommendationService productRecommendationService,
                                    ProductService productService) {
        this.productRecommendationService = productRecommendationService;
        this.productService = productService;
    }

    @GetMapping
    @Operation(summary = "Lấy danh sách gợi ý AI (GET)", description = "Gợi ý tối đa 4–8 đồng hồ theo hành vi người dùng, hỗ trợ lọc theo giới tính (gender) và thương hiệu (brandId).")
    public ResponseEntity<List<ProductSummaryDto>> getRecommendationsGet(
            HttpServletRequest request,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) Integer limit) {
        return buildRecommendationsResponse(request, gender, brandId, limit);
    }

    @PostMapping
    @Operation(summary = "Lấy danh sách gợi ý AI (POST)", description = "Endpoint POST tương đương hỗ trợ gọi AJAX kèm CSRF & X-Session-Id.")
    public ResponseEntity<List<ProductSummaryDto>> getRecommendationsPost(
            HttpServletRequest request,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) Integer limit) {
        return buildRecommendationsResponse(request, gender, brandId, limit);
    }

    private ResponseEntity<List<ProductSummaryDto>> buildRecommendationsResponse(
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

        List<ProductSummaryDto> responseList = recommendedProducts.stream()
                .map(ProductSummaryDto::fromEntity)
                .toList();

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
