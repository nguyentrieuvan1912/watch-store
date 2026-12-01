package iuh.fit.watchstore.controller.admin;

import iuh.fit.watchstore.entity.Brand;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.exception.ResourceNotFoundException;
import iuh.fit.watchstore.repository.BrandRepository;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.service.BrandService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.Map;

@Controller
@RequestMapping("/admin/brands")
@RequiredArgsConstructor
public class AdminBrandController {

    private final BrandService brandService;
    private final BrandRepository brandRepository;
    private final ProductRepository productRepository;

    @GetMapping
    @Transactional(readOnly = true)
    public String listBrands(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Model model) {

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 5), 50);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "id"));

        Page<Brand> brandPage = (keyword != null && !keyword.isBlank())
                ? brandRepository.findByNameContainingIgnoreCase(keyword.trim(), pageable)
                : brandRepository.findAll(pageable);

        Map<Long, Long> productCounts = new HashMap<>();
        for (Object[] row : productRepository.countProductsGroupByBrand()) {
            if (row[0] != null && row[1] != null) {
                productCounts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
            }
        }

        model.addAttribute("brandPage", brandPage);
        model.addAttribute("brands", brandPage.getContent());
        model.addAttribute("productCounts", productCounts);
        model.addAttribute("keyword", keyword);
        return "admin/brands";
    }

    @PostMapping("/add")
    public String addBrand(@ModelAttribute Brand brand, RedirectAttributes redirectAttributes) {
        try {
            Brand created = brandService.createBrand(brand);
            redirectAttributes.addFlashAttribute("successMessage", "Đã thêm thương hiệu \"" + created.getName() + "\" thành công!");
        } catch (InvalidOperationException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/brands";
    }

    @PostMapping("/update/{id}")
    public String updateBrand(@PathVariable Long id, @ModelAttribute Brand brand, RedirectAttributes redirectAttributes) {
        try {
            Brand updated = brandService.updateBrand(id, brand);
            redirectAttributes.addFlashAttribute("successMessage", "Đã cập nhật thương hiệu thành \"" + updated.getName() + "\" thành công!");
        } catch (InvalidOperationException | ResourceNotFoundException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/brands";
    }

    @PostMapping("/delete/{id}")
    public String deleteBrand(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            brandService.deleteBrand(id);
            redirectAttributes.addFlashAttribute("successMessage", "Đã xóa thương hiệu thành công!");
        } catch (InvalidOperationException | ResourceNotFoundException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/brands";
    }
}
