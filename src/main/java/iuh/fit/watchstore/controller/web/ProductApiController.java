package iuh.fit.watchstore.controller.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import iuh.fit.watchstore.dto.ProductSummaryDto;
import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@Tag(name = "1. Products API", description = "Tra cứu, lọc đa tiêu chí và xem chi tiết đồng hồ chính hãng (DTO)")
public class ProductApiController {

    private final ProductService productService;

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "Danh sách đồng hồ đang kinh doanh", description = "Hỗ trợ lọc theo từ khóa, thương hiệu, danh mục, giới tính, khoảng giá và sắp xếp.")
    public ResponseEntity<List<ProductSummaryDto>> listActiveProducts(
            @Parameter(description = "Từ khóa tìm kiếm theo tên hoặc mã model") @RequestParam(required = false) String keyword,
            @Parameter(description = "ID thương hiệu") @RequestParam(required = false) Long brandId,
            @Parameter(description = "ID danh mục") @RequestParam(required = false) Long categoryId,
            @Parameter(description = "Giới tính (Nam / Nữ / Unisex)") @RequestParam(required = false) String gender,
            @Parameter(description = "Giá tối thiểu (VNĐ)") @RequestParam(required = false) Double minPrice,
            @Parameter(description = "Giá tối đa (VNĐ)") @RequestParam(required = false) Double maxPrice,
            @Parameter(description = "Sắp xếp: newest, priceAsc, priceDesc, nameAsc") @RequestParam(required = false) String sort) {

        if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
            throw new InvalidOperationException("Giá tối thiểu (minPrice) không được lớn hơn giá tối đa (maxPrice).");
        }

        List<Product> products = productService.getActiveProducts();

        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim().toLowerCase();
            products = products.stream()
                    .filter(p -> (p.getName() != null && p.getName().toLowerCase().contains(kw))
                            || (p.getModel() != null && p.getModel().toLowerCase().contains(kw))
                            || (p.getBrand() != null && p.getBrand().getName() != null && p.getBrand().getName().toLowerCase().contains(kw)))
                    .toList();
        }
        if (brandId != null) {
            products = products.stream()
                    .filter(p -> p.getBrand() != null && Objects.equals(p.getBrand().getId(), brandId))
                    .toList();
        }
        if (categoryId != null) {
            products = products.stream()
                    .filter(p -> p.getCategory() != null && Objects.equals(p.getCategory().getId(), categoryId))
                    .toList();
        }
        if (gender != null && !gender.isBlank()) {
            String g = gender.trim().toLowerCase();
            products = products.stream()
                    .filter(p -> (p.getGender() != null && p.getGender().toLowerCase().contains(g))
                            || (p.getCategory() != null && p.getCategory().getName() != null && p.getCategory().getName().toLowerCase().contains(g)))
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
        if (sort != null && !sort.isBlank()) {
            Comparator<Product> comparator = switch (sort) {
                case "priceAsc" -> Comparator.comparing(p -> p.getPrice() != null ? p.getPrice() : 0.0);
                case "priceDesc" -> Comparator.comparing((Product p) -> p.getPrice() != null ? p.getPrice() : 0.0).reversed();
                case "nameAsc" -> Comparator.comparing(p -> p.getName() != null ? p.getName() : "", String.CASE_INSENSITIVE_ORDER);
                default -> Comparator.comparing((Product p) -> p.getId() != null ? p.getId() : 0L).reversed();
            };
            products = products.stream().sorted(comparator).toList();
        }

        List<ProductSummaryDto> dtos = products.stream()
                .map(ProductSummaryDto::fromEntity)
                .toList();
        return ResponseEntity.ok(dtos);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @Operation(summary = "Chi tiết sản phẩm theo ID", description = "Trả về thông tin đồng hồ dạng DTO; trả về 404 Not Found nếu ID không tồn tại.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tìm thấy sản phẩm"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy sản phẩm với ID đã yêu cầu")
    })
    public ResponseEntity<ProductSummaryDto> getProductDetail(@PathVariable Long id) {
        Product product = productService.getProductById(id);
        return ResponseEntity.ok(ProductSummaryDto.fromEntity(product));
    }
}
