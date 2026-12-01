package iuh.fit.watchstore.controller.admin;

import iuh.fit.watchstore.entity.Brand;
import iuh.fit.watchstore.entity.Category;
import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.service.BrandService;
import iuh.fit.watchstore.service.CategoryService;
import iuh.fit.watchstore.service.ProductRecommendationService;
import iuh.fit.watchstore.service.ProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

@Controller
@RequestMapping("/admin/products")
@RequiredArgsConstructor
@Slf4j
public class AdminProductController {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".webp", ".gif");

    private final ProductService productService;
    private final ProductRepository productRepository;
    private final CategoryService categoryService;
    private final BrandService brandService;
    private final ProductRecommendationService productRecommendationService;

    @GetMapping
    @Transactional(readOnly = true)
    public String listProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) Boolean status,
            @RequestParam(defaultValue = "false") boolean lowStock,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Model model) {

        String cleanKeyword = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 5), 50);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "id"));

        Page<Product> productPage = productRepository.searchAdminProducts(
                cleanKeyword, categoryId, brandId, status, lowStock, pageable);

        model.addAttribute("productPage", productPage);
        model.addAttribute("products", productPage.getContent());
        model.addAttribute("categories", categoryService.getAllCategories());
        model.addAttribute("brands", brandService.getAllBrands());
        model.addAttribute("keyword", keyword);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("brandId", brandId);
        model.addAttribute("status", status);
        model.addAttribute("lowStock", lowStock);
        return "admin/products";
    }

    @GetMapping("/add")
    public String addProductForm(Model model) {
        Product product = new Product();
        product.setStatus(true);
        product.setCategory(new Category());
        product.setBrand(new Brand());
        model.addAttribute("product", product);
        model.addAttribute("categories", categoryService.getAllCategories());
        model.addAttribute("brands", brandService.getAllBrands());
        return "admin/product-form";
    }

    @PostMapping("/add")
    public String addProduct(@ModelAttribute("product") Product product,
                             @RequestParam(value = "imageFile", required = false) MultipartFile imageFile,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        String validationError = validateProductInput(product, null);
        if (validationError != null) {
            return returnToFormWithError(product, validationError, model);
        }

        try {
            String uploadedUrl = storeUploadedImageIfPresent(imageFile);
            if (uploadedUrl != null) {
                product.setImage(uploadedUrl);
            }
            attachCategoryAndBrand(product);
            if (product.getStatus() == null) {
                product.setStatus(true);
            }
            Product saved = productService.createProduct(product);
            productRecommendationService.syncProductVector(saved.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Đã thêm sản phẩm \"" + saved.getName() + "\" thành công!");
            return "redirect:/admin/products";
        } catch (IllegalArgumentException e) {
            return returnToFormWithError(product, e.getMessage(), model);
        } catch (Exception e) {
            log.error("Lỗi thêm sản phẩm: {}", e.getMessage(), e);
            return returnToFormWithError(product, "Không thể thêm sản phẩm: " + e.getMessage(), model);
        }
    }

    @GetMapping("/edit/{id}")
    @Transactional(readOnly = true)
    public String editProductForm(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        Product product = productRepository.findByIdWithBrandAndCategory(id).orElse(null);
        if (product == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không tìm thấy sản phẩm #" + id);
            return "redirect:/admin/products";
        }
        if (product.getCategory() == null) product.setCategory(new Category());
        if (product.getBrand() == null) product.setBrand(new Brand());
        model.addAttribute("product", product);
        model.addAttribute("categories", categoryService.getAllCategories());
        model.addAttribute("brands", brandService.getAllBrands());
        return "admin/product-form";
    }

    @PostMapping("/edit/{id}")
    public String updateProduct(@PathVariable Long id,
                                @ModelAttribute("product") Product product,
                                @RequestParam(value = "imageFile", required = false) MultipartFile imageFile,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        product.setId(id);
        String validationError = validateProductInput(product, id);
        if (validationError != null) {
            return returnToFormWithError(product, validationError, model);
        }

        try {
            Product existing = productService.getProductById(id);
            String uploadedUrl = storeUploadedImageIfPresent(imageFile);
            if (uploadedUrl != null) {
                product.setImage(uploadedUrl);
            } else if (product.getImage() == null || product.getImage().isBlank()) {
                product.setImage(existing.getImage());
            }
            attachCategoryAndBrand(product);
            if (product.getStatus() == null) {
                product.setStatus(false);
            }

            Product updated = productService.updateProduct(id, product);
            productRecommendationService.syncProductVector(updated.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Đã cập nhật sản phẩm \"" + updated.getName() + "\" thành công!");
            return "redirect:/admin/products";
        } catch (IllegalArgumentException e) {
            return returnToFormWithError(product, e.getMessage(), model);
        } catch (Exception e) {
            log.error("Lỗi cập nhật sản phẩm #{}: {}", id, e.getMessage(), e);
            return returnToFormWithError(product, "Không thể cập nhật sản phẩm: " + e.getMessage(), model);
        }
    }

    @PostMapping("/{id}/toggle-status")
    public String toggleProductStatus(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            Product product = productService.getProductById(id);
            boolean newStatus = !Boolean.TRUE.equals(product.getStatus());
            product.setStatus(newStatus);
            productRepository.save(product);
            productRecommendationService.syncProductVector(id);
            redirectAttributes.addFlashAttribute("successMessage",
                    newStatus
                            ? "Đã mở bán trở lại sản phẩm \"" + product.getName() + "\"!"
                            : "Đã chuyển sản phẩm \"" + product.getName() + "\" sang trạng thái ngừng bán!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không thể thay đổi trạng thái sản phẩm #" + id);
        }
        return "redirect:/admin/products";
    }

    @PostMapping("/delete/{id}")
    public String deleteProduct(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            Product product = productService.getProductById(id);
            String name = product.getName();
            productService.deleteProduct(id);
            productRecommendationService.deleteProductVector(id);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã xóa (hoặc ẩn nếu đã phát sinh đơn hàng) sản phẩm \"" + name + "\" thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không thể xóa sản phẩm #" + id + ": " + e.getMessage());
        }
        return "redirect:/admin/products";
    }

    private String validateProductInput(Product product, Long editingId) {
        if (product.getName() == null || product.getName().isBlank()) {
            return "Vui lòng nhập tên sản phẩm.";
        }
        product.setName(product.getName().trim());

        if (product.getModel() == null || product.getModel().isBlank()) {
            return "Vui lòng nhập mã Model sản phẩm.";
        }
        product.setModel(product.getModel().trim());

        boolean duplicateModel = (editingId == null)
                ? productRepository.existsByModelIgnoreCase(product.getModel())
                : productRepository.existsByModelIgnoreCaseAndIdNot(product.getModel(), editingId);
        if (duplicateModel) {
            return "Mã Model \"" + product.getModel() + "\" đã tồn tại trong hệ thống. Vui lòng nhập mã Model khác!";
        }

        if (product.getCategory() == null || product.getCategory().getId() == null) {
            return "Vui lòng chọn Danh mục đồng hồ.";
        }
        if (product.getBrand() == null || product.getBrand().getId() == null) {
            return "Vui lòng chọn Thương hiệu.";
        }
        if (product.getPrice() == null || product.getPrice() <= 0) {
            return "Đơn giá sản phẩm phải lớn hơn 0.";
        }
        if (product.getStock() == null || product.getStock() < 0) {
            return "Số lượng tồn kho phải lớn hơn hoặc bằng 0.";
        }
        return null;
    }

    private void attachCategoryAndBrand(Product product) {
        if (product.getCategory() != null && product.getCategory().getId() != null) {
            product.setCategory(categoryService.getCategoryById(product.getCategory().getId()));
        }
        if (product.getBrand() != null && product.getBrand().getId() != null) {
            product.setBrand(brandService.getBrandById(product.getBrand().getId()));
        }
    }

    private String returnToFormWithError(Product product, String errorMessage, Model model) {
        if (product.getCategory() == null) product.setCategory(new Category());
        if (product.getBrand() == null) product.setBrand(new Brand());
        model.addAttribute("product", product);
        model.addAttribute("categories", categoryService.getAllCategories());
        model.addAttribute("brands", brandService.getAllBrands());
        model.addAttribute("errorMessage", errorMessage);
        return "admin/product-form";
    }

    private String storeUploadedImageIfPresent(MultipartFile imageFile) throws IOException {
        if (imageFile == null || imageFile.isEmpty()) {
            return null;
        }
        String contentType = imageFile.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
            throw new IllegalArgumentException("Tệp tải lên phải là định dạng hình ảnh hợp lệ (JPG, PNG, WEBP, GIF).");
        }
        String originalName = imageFile.getOriginalFilename();
        String ext = ".jpg";
        if (originalName != null && originalName.contains(".")) {
            ext = originalName.substring(originalName.lastIndexOf('.')).toLowerCase();
        }
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("Chỉ hỗ trợ ảnh định dạng .jpg, .jpeg, .png, .webp hoặc .gif.");
        }

        Path uploadRoot = Paths.get("uploads", "products").toAbsolutePath().normalize();
        Files.createDirectories(uploadRoot);
        String filename = "watch-" + UUID.randomUUID().toString().substring(0, 12) + ext;
        Path targetPath = uploadRoot.resolve(filename).normalize();
        Files.copy(imageFile.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
        return "/uploads/products/" + filename;
    }
}
