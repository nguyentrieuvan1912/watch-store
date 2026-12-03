package iuh.fit.watchstore.controller.web;

import iuh.fit.watchstore.entity.Brand;
import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.entity.ProductReview;
import iuh.fit.watchstore.entity.User;
import iuh.fit.watchstore.entity.UserTracking;
import iuh.fit.watchstore.entity.enums.ActionType;
import iuh.fit.watchstore.repository.OrderDetailRepository;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.repository.ProductReviewRepository;
import iuh.fit.watchstore.repository.UserRepository;
import iuh.fit.watchstore.repository.UserTrackingRepository;
import iuh.fit.watchstore.security.CustomUserDetails;
import iuh.fit.watchstore.service.BrandService;
import iuh.fit.watchstore.service.CategoryService;
import iuh.fit.watchstore.service.ProductRecommendationService;
import iuh.fit.watchstore.service.ProductService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/products")
public class ProductController {

    private final ProductService productService;
    private final ProductRepository productRepository;
    private final CategoryService categoryService;
    private final BrandService brandService;
    private final ProductRecommendationService productRecommendationService;
    private final UserTrackingRepository userTrackingRepository;
    private final ProductReviewRepository productReviewRepository;
    private final OrderDetailRepository orderDetailRepository;
    private final UserRepository userRepository;

    public ProductController(ProductService productService,
                             ProductRepository productRepository,
                             CategoryService categoryService,
                             BrandService brandService,
                             ProductRecommendationService productRecommendationService,
                             UserTrackingRepository userTrackingRepository,
                             ProductReviewRepository productReviewRepository,
                             OrderDetailRepository orderDetailRepository,
                             UserRepository userRepository) {
        this.productService = productService;
        this.productRepository = productRepository;
        this.categoryService = categoryService;
        this.brandService = brandService;
        this.productRecommendationService = productRecommendationService;
        this.userTrackingRepository = userTrackingRepository;
        this.productReviewRepository = productReviewRepository;
        this.orderDetailRepository = orderDetailRepository;
        this.userRepository = userRepository;
    }

    @GetMapping
    public String listProducts(Model model,
                               HttpServletRequest request,
                               @RequestParam(required = false) Long categoryId,
                               @RequestParam(value = "brandId", required = false) List<Long> brandIds,
                               @RequestParam(required = false) String keyword,
                               @RequestParam(required = false) String priceRange,
                               @RequestParam(required = false) Double minPrice,
                               @RequestParam(required = false) Double maxPrice,
                               @RequestParam(required = false) String gender,
                               @RequestParam(required = false) String movement,
                               @RequestParam(required = false) String sort,
                               @RequestParam(required = false) String tab,
                               @RequestParam(required = false) String style) {

        List<Long> cleanBrandIds = (brandIds != null)
                ? brandIds.stream().filter(Objects::nonNull).distinct().toList()
                : Collections.emptyList();

        List<Product> allActiveProducts = productService.getActiveProducts();
        Map<Long, Long> brandProductCounts = allActiveProducts.stream()
                .filter(p -> p.getBrand() != null && p.getBrand().getId() != null)
                .collect(Collectors.groupingBy(p -> p.getBrand().getId(), Collectors.counting()));
        long totalActiveProducts = allActiveProducts.size();

        List<Product> products = !cleanBrandIds.isEmpty()
                ? productRepository.findActiveByBrandIds(cleanBrandIds)
                : allActiveProducts;

        if (categoryId != null) {
            products = products.stream()
                    .filter(p -> p.getCategory() != null && p.getCategory().getId().equals(categoryId))
                    .toList();
        }
        if (keyword != null && !keyword.isBlank()) {
            String trimmedKeyword = keyword.trim();
            String kw = trimmedKeyword.toLowerCase();

            // Tự động ghi nhận hành vi SEARCH nếu chưa được gửi từ TrackingJS trong 3 giây qua
            recordSearchTrackingIfNeeded(request, trimmedKeyword);

            // 1. Kết quả tìm kiếm truyền thống (JPA / Substring LIKE)
            List<Product> traditionalMatches = products.stream()
                    .filter(p -> (p.getName() != null && p.getName().toLowerCase().contains(kw)) ||
                                 (p.getModel() != null && p.getModel().toLowerCase().contains(kw)))
                    .toList();

            // 2. Kết quả Tìm kiếm ngữ nghĩa (AI Semantic Search qua VectorStore)
            Set<Long> candidateIds = products.stream().map(Product::getId).collect(Collectors.toSet());
            List<Product> semanticMatches = productRecommendationService.semanticSearch(trimmedKeyword, 8).stream()
                    .filter(p -> candidateIds.contains(p.getId()))
                    .toList();

            // 3. Merge kết quả: Ưu tiên khớp chính xác lên đầu, nối tiếp bằng kết quả ngữ nghĩa AI (loại trùng)
            Map<Long, Product> mergedMap = new LinkedHashMap<>();
            for (Product p : traditionalMatches) {
                mergedMap.put(p.getId(), p);
            }
            for (Product p : semanticMatches) {
                mergedMap.putIfAbsent(p.getId(), p);
            }
            products = new ArrayList<>(mergedMap.values());
        }
        if (priceRange != null && !priceRange.isBlank()) {
            products = products.stream()
                    .filter(p -> {
                        double price = p.getPrice() != null ? p.getPrice() : 0.0;
                        return switch (priceRange) {
                            case "under2m" -> price < 2_000_000;
                            case "2m-5m" -> price >= 2_000_000 && price <= 5_000_000;
                            case "5m-10m" -> price > 5_000_000 && price <= 10_000_000;
                            case "over10m" -> price > 10_000_000;
                            default -> true;
                        };
                    })
                    .toList();
        }
        if (minPrice != null && minPrice >= 0) {
            products = products.stream()
                    .filter(p -> p.getPrice() != null && p.getPrice() >= minPrice)
                    .toList();
        }
        if (maxPrice != null && maxPrice > 0) {
            products = products.stream()
                    .filter(p -> p.getPrice() != null && p.getPrice() <= maxPrice)
                    .toList();
        }
        if (gender != null && !gender.isBlank()) {
            String g = gender.trim().toLowerCase();
            products = products.stream()
                    .filter(p -> (p.getGender() != null && p.getGender().toLowerCase().contains(g)) ||
                                 (p.getCategory() != null && p.getCategory().getName() != null && p.getCategory().getName().toLowerCase().contains(g)))
                    .toList();
        }
        if (movement != null && !movement.isBlank()) {
            String m = movement.trim().toLowerCase();
            products = products.stream()
                    .filter(p -> p.getMovement() != null && p.getMovement().toLowerCase().contains(m))
                    .toList();
        }
        if (style != null && !style.isBlank()) {
            String st = style.trim().toLowerCase();
            products = products.stream()
                    .filter(p -> matchesCuratorStyle(p, st))
                    .toList();
        }
        if (sort != null && !sort.isBlank()) {
            Comparator<Product> comparator = switch (sort) {
                case "priceAsc" -> Comparator.comparing(p -> p.getPrice() != null ? p.getPrice() : 0.0);
                case "priceDesc" -> Comparator.comparing((Product p) -> p.getPrice() != null ? p.getPrice() : 0.0).reversed();
                case "nameAsc" -> Comparator.comparing(p -> p.getName() != null ? p.getName() : "", String.CASE_INSENSITIVE_ORDER);
                default -> Comparator.comparing((Product p) -> p.getId() != null ? p.getId() : 0L).reversed();
            };
            products = products.stream().sorted(comparator).toList();
        }

        List<Brand> allBrands = brandService.getAllBrands();
        String pageMode = resolvePageMode(tab, gender, cleanBrandIds);
        Long singleBrandId = cleanBrandIds.size() == 1 ? cleanBrandIds.get(0) : null;
        String activeBrandName = singleBrandId != null
                ? allBrands.stream()
                        .filter(b -> Objects.equals(b.getId(), singleBrandId))
                        .map(Brand::getName)
                        .findFirst()
                        .orElse(null)
                : null;

        int priceFilterCount = ((priceRange != null && !priceRange.isBlank()) || minPrice != null || maxPrice != null) ? 1 : 0;
        int brandFilterCount = cleanBrandIds.size();
        int categoryGenderFilterCount = (categoryId != null ? 1 : 0) + ((gender != null && !gender.isBlank()) ? 1 : 0);
        int movementFilterCount = (movement != null && !movement.isBlank()) ? 1 : 0;

        model.addAttribute("products", products);
        model.addAttribute("categories", categoryService.getAllCategories());
        model.addAttribute("brands", allBrands);
        model.addAttribute("brandProductCounts", brandProductCounts);
        model.addAttribute("totalActiveProducts", totalActiveProducts);
        model.addAttribute("selectedCategoryId", categoryId);
        model.addAttribute("selectedBrandIds", cleanBrandIds);
        model.addAttribute("selectedBrandId", singleBrandId);
        model.addAttribute("activeBrandName", activeBrandName);
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedPriceRange", priceRange);
        model.addAttribute("minPrice", minPrice != null ? minPrice.longValue() : null);
        model.addAttribute("maxPrice", maxPrice != null ? maxPrice.longValue() : null);
        model.addAttribute("selectedGender", gender);
        model.addAttribute("selectedMovement", movement);
        model.addAttribute("selectedSort", sort);
        model.addAttribute("selectedTab", tab);
        model.addAttribute("selectedStyle", style);
        model.addAttribute("pageMode", pageMode);
        model.addAttribute("priceFilterCount", priceFilterCount);
        model.addAttribute("brandFilterCount", brandFilterCount);
        model.addAttribute("categoryGenderFilterCount", categoryGenderFilterCount);
        model.addAttribute("movementFilterCount", movementFilterCount);
        return "web/products";
    }

    private String resolvePageMode(String tab, String gender, List<Long> cleanBrandIds) {
        if ("brands".equalsIgnoreCase(tab)) {
            return "brands";
        }
        if (gender != null && !gender.isBlank()) {
            String g = gender.trim().toLowerCase();
            if (g.contains("nữ") || g.contains("nu")) {
                return "women";
            }
            if (g.contains("nam")) {
                return "men";
            }
        }
        if (cleanBrandIds != null && !cleanBrandIds.isEmpty()) {
            return "brands";
        }
        return "all";
    }

    private boolean matchesCuratorStyle(Product p, String style) {
        String name = p.getName() != null ? p.getName().toLowerCase() : "";
        String desc = p.getDescription() != null ? p.getDescription().toLowerCase() : "";
        String cat = (p.getCategory() != null && p.getCategory().getName() != null)
                ? p.getCategory().getName().toLowerCase() : "";
        String movement = p.getMovement() != null ? p.getMovement().toLowerCase() : "";
        String strap = p.getStrapMaterial() != null ? p.getStrapMaterial().toLowerCase() : "";
        String water = p.getWaterResistance() != null ? p.getWaterResistance().toLowerCase() : "";
        String combined = name + " " + desc + " " + cat;

        return switch (style) {
            case "business" -> cat.contains("classic") || cat.contains("luxury") ||
                    combined.contains("doanh nhân") || combined.contains("công sở") ||
                    combined.contains("lịch lãm") || combined.contains("dress") ||
                    combined.contains("bambino") || combined.contains("prx") ||
                    combined.contains("presage") || combined.contains("le locle") ||
                    combined.contains("flagship") || combined.contains("de ville") ||
                    combined.contains("jazzmaster") || combined.contains("master");
            case "sport" -> cat.contains("thể thao") || cat.contains("diver") || cat.contains("sport") ||
                    water.contains("100m") || water.contains("200m") || water.contains("300m") ||
                    water.contains("10 atm") || water.contains("20 atm") || water.contains("30 atm") ||
                    water.contains("10 bar") || water.contains("20 bar") ||
                    combined.contains("thể thao") || combined.contains("sport") ||
                    combined.contains("diver") || combined.contains("g-shock") ||
                    combined.contains("garmin") || combined.contains("chronograph") ||
                    combined.contains("prospex") || combined.contains("aquaracer") ||
                    combined.contains("seamaster");
            case "automatic" -> movement.contains("automatic") || movement.contains("cơ");
            case "leather" -> strap.contains("da") || strap.contains("leather") || combined.contains("dây da");
            case "office" -> cat.contains("luxury") || cat.contains("thời trang") || cat.contains("classic") ||
                    combined.contains("công sở") || combined.contains("thanh lịch") ||
                    combined.contains("tinh tế") || combined.contains("dự tiệc") ||
                    combined.contains("petite") || combined.contains("lady") ||
                    combined.contains("elegant") || combined.contains("classic");
            case "metal" -> strap.contains("kim loại") || strap.contains("thép") ||
                    strap.contains("lưới") || strap.contains("mesh") ||
                    strap.contains("titanium") || strap.contains("mạ vàng") ||
                    strap.contains("steel") || strap.contains("vàng");
            case "quartz" -> movement.contains("quartz") || movement.contains("pin") ||
                    movement.contains("eco-drive") || movement.contains("solar");
            default -> true;
        };
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public String productDetail(@PathVariable Long id, Model model) {
        Product product = productRepository.findByIdWithBrandAndCategory(id)
                .orElseGet(() -> productService.getProductById(id));
        model.addAttribute("product", product);
        List<Product> relatedProducts = productRecommendationService.getRelatedProducts(product, 4);
        model.addAttribute("relatedProducts", relatedProducts);

        // Dữ liệu đánh giá sản phẩm thực tế
        List<ProductReview> reviews = productReviewRepository.findApprovedByProductIdWithUser(id);
        long reviewCount = productReviewRepository.countByProduct_IdAndApprovedTrue(id);
        Double avgRaw = productReviewRepository.findAverageRatingByProductId(id);
        double avgRating = avgRaw != null ? Math.round(avgRaw * 10.0) / 10.0 : 0.0;

        Map<Integer, Long> ratingCounts = new HashMap<>();
        Map<Integer, Integer> ratingPercents = new HashMap<>();
        for (int star = 1; star <= 5; star++) {
            ratingCounts.put(star, 0L);
            ratingPercents.put(star, 0);
        }
        for (Object[] row : productReviewRepository.countApprovedGroupByRating(id)) {
            if (row[0] != null && row[1] != null) {
                int star = ((Number) row[0]).intValue();
                long cnt = ((Number) row[1]).longValue();
                ratingCounts.put(star, cnt);
                if (reviewCount > 0) {
                    ratingPercents.put(star, (int) Math.round((cnt * 100.0) / reviewCount));
                }
            }
        }

        User currentUser = resolveCurrentUser();
        boolean isLoggedIn = currentUser != null;
        boolean hasPurchased = isLoggedIn && orderDetailRepository.existsCompletedPurchase(currentUser.getId(), id);
        boolean alreadyReviewed = isLoggedIn && productReviewRepository.existsByUser_IdAndProduct_Id(currentUser.getId(), id);
        boolean canReview = hasPurchased && !alreadyReviewed;

        model.addAttribute("reviews", reviews);
        model.addAttribute("reviewCount", reviewCount);
        model.addAttribute("avgRating", avgRating);
        model.addAttribute("ratingCounts", ratingCounts);
        model.addAttribute("ratingPercents", ratingPercents);
        model.addAttribute("isLoggedIn", isLoggedIn);
        model.addAttribute("hasPurchased", hasPurchased);
        model.addAttribute("alreadyReviewed", alreadyReviewed);
        model.addAttribute("canReview", canReview);
        return "web/product-detail";
    }

    @PostMapping("/{id}/reviews")
    @Transactional
    public String submitReview(@PathVariable Long id,
                               @RequestParam Integer rating,
                               @RequestParam String comment,
                               RedirectAttributes redirectAttributes) {
        User currentUser = resolveCurrentUser();
        if (currentUser == null) {
            redirectAttributes.addFlashAttribute("error", "Vui lòng đăng nhập để gửi đánh giá sản phẩm.");
            return "redirect:/login";
        }

        Product product = productService.getProductById(id);

        if (!orderDetailRepository.existsCompletedPurchase(currentUser.getId(), id)) {
            redirectAttributes.addFlashAttribute("error", "Bạn chỉ có thể đánh giá sản phẩm sau khi đã mua và nhận hàng thành công!");
            return "redirect:/products/" + id + "#reviews";
        }

        if (productReviewRepository.existsByUser_IdAndProduct_Id(currentUser.getId(), id)) {
            redirectAttributes.addFlashAttribute("error", "Bạn đã gửi đánh giá cho sản phẩm này trước đó.");
            return "redirect:/products/" + id + "#reviews";
        }

        if (rating == null || rating < 1 || rating > 5) {
            redirectAttributes.addFlashAttribute("error", "Vui lòng chọn số sao đánh giá hợp lệ từ 1 đến 5.");
            return "redirect:/products/" + id + "#reviews";
        }

        String cleanComment = comment != null ? comment.trim() : "";
        if (cleanComment.length() < 5) {
            redirectAttributes.addFlashAttribute("error", "Vui lòng nhập nhận xét chi tiết ít nhất 5 ký tự.");
            return "redirect:/products/" + id + "#reviews";
        }
        if (cleanComment.length() > 1500) {
            cleanComment = cleanComment.substring(0, 1500);
        }

        ProductReview review = ProductReview.builder()
                .product(product)
                .user(currentUser)
                .rating(rating)
                .comment(cleanComment)
                .approved(true)
                .build();
        productReviewRepository.save(review);

        redirectAttributes.addFlashAttribute("success", "Cảm ơn bạn đã gửi đánh giá xác thực cho đồng hồ \"" + product.getName() + "\"!");
        return "redirect:/products/" + id + "#reviews";
    }

    private User resolveCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof CustomUserDetails details && details.getUser() != null) {
            return userRepository.findById(details.getUser().getId()).orElse(details.getUser());
        }
        if (principal instanceof OAuth2User oauth2User) {
            String email = oauth2User.getAttribute("email");
            if (email != null && !email.isBlank()) {
                return userRepository.findByEmail(email.trim()).orElse(null);
            }
        }
        if (auth.getName() != null && !auth.getName().isBlank()) {
            return userRepository.findByEmail(auth.getName().trim()).orElse(null);
        }
        return null;
    }

    private void recordSearchTrackingIfNeeded(HttpServletRequest request, String keyword) {
        try {
            String sessionId = TrackingController.resolveSessionId(request);
            List<UserTracking> recent = userTrackingRepository.findTop20BySessionIdOrderByCreatedAtDesc(sessionId);
            LocalDateTime cutoff = LocalDateTime.now().minusSeconds(4);
            boolean alreadyLogged = recent.stream().anyMatch(t ->
                    t.getActionType() == ActionType.SEARCH
                    && keyword.equalsIgnoreCase(t.getSearchKeyword())
                    && t.getCreatedAt() != null
                    && t.getCreatedAt().isAfter(cutoff));

            if (!alreadyLogged) {
                UserTracking tracking = UserTracking.builder()
                        .userId(TrackingController.resolveCurrentUserId())
                        .sessionId(sessionId)
                        .actionType(ActionType.SEARCH)
                        .searchKeyword(keyword)
                        .build();
                userTrackingRepository.save(tracking);
            }
        } catch (Exception ignored) {}
    }
}
