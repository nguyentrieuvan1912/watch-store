package iuh.fit.watchstore.controller.web;

import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.entity.ProductReview;
import iuh.fit.watchstore.repository.ProductReviewRepository;
import iuh.fit.watchstore.service.BrandService;
import iuh.fit.watchstore.service.CategoryService;
import iuh.fit.watchstore.service.ProductService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.Collections;
import java.util.List;

@Controller
public class HomeController {

    private final ProductService productService;
    private final CategoryService categoryService;
    private final BrandService brandService;
    private final ProductReviewRepository productReviewRepository;

    public HomeController(ProductService productService,
                          CategoryService categoryService,
                          BrandService brandService,
                          ProductReviewRepository productReviewRepository) {
        this.productService = productService;
        this.categoryService = categoryService;
        this.brandService = brandService;
        this.productReviewRepository = productReviewRepository;
    }

    @GetMapping("/")
    @Transactional(readOnly = true)
    public String home(Model model) {
        List<Product> products = productService.getActiveProducts();
        var categories = categoryService.getAllCategories();
        var brands = brandService.getAllBrands();

        Product heroWatch = products.stream()
                .filter(p -> p.getImage() != null && !p.getImage().isBlank() && p.getStock() != null && p.getStock() > 0)
                .filter(p -> p.getPrice() != null && p.getPrice() >= 8_000_000)
                .findFirst()
                .orElseGet(() -> products.stream()
                        .filter(p -> p.getImage() != null && !p.getImage().isBlank())
                        .findFirst()
                        .orElse(null));

        Product menHeroWatch = products.stream()
                .filter(p -> p.getImage() != null && !p.getImage().isBlank() && p.getStock() != null && p.getStock() > 0)
                .filter(p -> (p.getGender() != null && p.getGender().toLowerCase().contains("nam")) ||
                             (p.getCategory() != null && p.getCategory().getName() != null && p.getCategory().getName().toLowerCase().contains("nam")))
                .filter(p -> heroWatch == null || !p.getId().equals(heroWatch.getId()))
                .findFirst()
                .orElse(heroWatch);

        Product womenHeroWatch = products.stream()
                .filter(p -> p.getImage() != null && !p.getImage().isBlank() && p.getStock() != null && p.getStock() > 0)
                .filter(p -> (p.getGender() != null && (p.getGender().toLowerCase().contains("nữ") || p.getGender().toLowerCase().contains("nu"))) ||
                             (p.getCategory() != null && p.getCategory().getName() != null && p.getCategory().getName().toLowerCase().contains("nữ")))
                .findFirst()
                .orElse(heroWatch);

        List<ProductReview> featuredReviews = Collections.emptyList();
        try {
            featuredReviews = productReviewRepository.findFeaturedApprovedReviews(PageRequest.of(0, 3));
        } catch (Exception ignored) {
        }

        model.addAttribute("products", products);
        model.addAttribute("categories", categories);
        model.addAttribute("brands", brands);
        model.addAttribute("heroWatch", heroWatch);
        model.addAttribute("menHeroWatch", menHeroWatch);
        model.addAttribute("womenHeroWatch", womenHeroWatch);
        model.addAttribute("featuredReviews", featuredReviews);
        return "web/home";
    }

    @GetMapping("/about")
    public String about(Model model) {
        model.addAttribute("pageTitle", "Giới thiệu - Watch Store");
        return "web/about";
    }

    @GetMapping("/contact")
    public String contact(Model model) {
        model.addAttribute("pageTitle", "Liên hệ - Watch Store");
        return "web/contact";
    }

    @GetMapping("/size-guide")
    public String sizeGuide(Model model) {
        model.addAttribute("pageTitle", "Hướng dẫn chọn size - Watch Store");
        return "web/size-guide";
    }
}
