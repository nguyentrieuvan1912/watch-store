package iuh.fit.watchstore.controller.admin;

import iuh.fit.watchstore.entity.Voucher;
import iuh.fit.watchstore.entity.enums.DiscountType;
import iuh.fit.watchstore.repository.VoucherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Controller
@RequestMapping("/admin/vouchers")
@RequiredArgsConstructor
public class AdminVoucherController {

    private final VoucherRepository voucherRepository;

    @GetMapping
    @Transactional(readOnly = true)
    public String listVouchers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String state,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Model model) {

        String cleanKeyword = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;
        String cleanState = (state != null && !state.isBlank() && !"ALL".equalsIgnoreCase(state))
                ? state.trim().toUpperCase()
                : null;

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 5), 50);
        Pageable pageable = PageRequest.of(safePage, safeSize,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

        LocalDateTime now = LocalDateTime.now();
        Page<Voucher> voucherPage = voucherRepository.searchAdminVouchers(cleanKeyword, cleanState, now, pageable);

        model.addAttribute("voucherPage", voucherPage);
        model.addAttribute("vouchers", voucherPage.getContent());
        model.addAttribute("keyword", keyword);
        model.addAttribute("state", cleanState != null ? cleanState : "ALL");
        model.addAttribute("now", now);
        return "admin/vouchers";
    }

    @PostMapping("/add")
    @Transactional
    public String addVoucher(
            @RequestParam String code,
            @RequestParam(required = false) String description,
            @RequestParam DiscountType discountType,
            @RequestParam BigDecimal discountValue,
            @RequestParam(required = false) BigDecimal maxDiscountAmount,
            @RequestParam(required = false, defaultValue = "0") BigDecimal minOrderAmount,
            @RequestParam Integer usageLimit,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime endDate,
            @RequestParam(defaultValue = "true") Boolean active,
            RedirectAttributes redirectAttributes) {

        String normalizedCode = code != null ? code.trim().toUpperCase() : "";
        String error = validateVoucherParams(normalizedCode, discountType, discountValue, maxDiscountAmount, minOrderAmount, usageLimit, 0, startDate, endDate, null);
        if (error != null) {
            redirectAttributes.addFlashAttribute("errorMessage", error);
            return "redirect:/admin/vouchers";
        }

        Voucher voucher = Voucher.builder()
                .code(normalizedCode)
                .description(description != null ? description.trim() : null)
                .discountType(discountType)
                .discountValue(discountValue)
                .maxDiscountAmount(discountType == DiscountType.PERCENT ? maxDiscountAmount : null)
                .minOrderAmount(minOrderAmount != null ? minOrderAmount : BigDecimal.ZERO)
                .usageLimit(usageLimit)
                .usedCount(0)
                .startDate(startDate)
                .endDate(endDate)
                .active(Boolean.TRUE.equals(active))
                .build();
        voucherRepository.save(voucher);

        redirectAttributes.addFlashAttribute("successMessage", "Đã tạo mã giảm giá \"" + voucher.getCode() + "\" thành công!");
        return "redirect:/admin/vouchers";
    }

    @PostMapping("/update/{id}")
    @Transactional
    public String updateVoucher(
            @PathVariable Long id,
            @RequestParam String code,
            @RequestParam(required = false) String description,
            @RequestParam DiscountType discountType,
            @RequestParam BigDecimal discountValue,
            @RequestParam(required = false) BigDecimal maxDiscountAmount,
            @RequestParam(required = false, defaultValue = "0") BigDecimal minOrderAmount,
            @RequestParam Integer usageLimit,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime endDate,
            @RequestParam(defaultValue = "false") Boolean active,
            RedirectAttributes redirectAttributes) {

        Voucher voucher = voucherRepository.findById(id).orElse(null);
        if (voucher == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không tìm thấy mã giảm giá #" + id);
            return "redirect:/admin/vouchers";
        }

        String normalizedCode = code != null ? code.trim().toUpperCase() : "";
        int usedCount = voucher.getUsedCount() != null ? voucher.getUsedCount() : 0;
        String error = validateVoucherParams(normalizedCode, discountType, discountValue, maxDiscountAmount, minOrderAmount, usageLimit, usedCount, startDate, endDate, id);
        if (error != null) {
            redirectAttributes.addFlashAttribute("errorMessage", error);
            return "redirect:/admin/vouchers";
        }

        voucher.setCode(normalizedCode);
        voucher.setDescription(description != null ? description.trim() : null);
        voucher.setDiscountType(discountType);
        voucher.setDiscountValue(discountValue);
        voucher.setMaxDiscountAmount(discountType == DiscountType.PERCENT ? maxDiscountAmount : null);
        voucher.setMinOrderAmount(minOrderAmount != null ? minOrderAmount : BigDecimal.ZERO);
        voucher.setUsageLimit(usageLimit);
        voucher.setStartDate(startDate);
        voucher.setEndDate(endDate);
        voucher.setActive(Boolean.TRUE.equals(active));
        voucherRepository.save(voucher);

        redirectAttributes.addFlashAttribute("successMessage", "Đã cập nhật mã giảm giá \"" + voucher.getCode() + "\" thành công!");
        return "redirect:/admin/vouchers";
    }

    @PostMapping("/{id}/toggle")
    @Transactional
    public String toggleVoucher(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Voucher voucher = voucherRepository.findById(id).orElse(null);
        if (voucher == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không tìm thấy mã giảm giá #" + id);
            return "redirect:/admin/vouchers";
        }
        boolean next = !Boolean.TRUE.equals(voucher.getActive());
        voucher.setActive(next);
        voucherRepository.save(voucher);

        redirectAttributes.addFlashAttribute("successMessage",
                next
                        ? "Đã kích hoạt lại mã giảm giá \"" + voucher.getCode() + "\"!"
                        : "Đã tạm khóa mã giảm giá \"" + voucher.getCode() + "\"!");
        return "redirect:/admin/vouchers";
    }

    @PostMapping("/delete/{id}")
    @Transactional
    public String deleteVoucher(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Voucher voucher = voucherRepository.findById(id).orElse(null);
        if (voucher == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không tìm thấy mã giảm giá #" + id);
            return "redirect:/admin/vouchers";
        }
        int used = voucher.getUsedCount() != null ? voucher.getUsedCount() : 0;
        if (used > 0) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Không thể xóa mã \"" + voucher.getCode() + "\" vì đã có " + used + " lượt sử dụng. Vui lòng dùng nút Tạm khóa thay thế!");
            return "redirect:/admin/vouchers";
        }

        voucherRepository.delete(voucher);
        redirectAttributes.addFlashAttribute("successMessage", "Đã xóa mã giảm giá \"" + voucher.getCode() + "\" thành công!");
        return "redirect:/admin/vouchers";
    }

    private String validateVoucherParams(String code,
                                         DiscountType discountType,
                                         BigDecimal discountValue,
                                         BigDecimal maxDiscountAmount,
                                         BigDecimal minOrderAmount,
                                         Integer usageLimit,
                                         int usedCount,
                                         LocalDateTime startDate,
                                         LocalDateTime endDate,
                                         Long editingId) {
        if (code.isBlank() || code.length() < 3 || code.length() > 50 || !code.matches("^[A-Z0-9_-]+$")) {
            return "Mã Voucher phải từ 3–50 ký tự, chỉ gồm chữ cái không dấu, số, dấu gạch dưới hoặc gạch ngang.";
        }
        boolean duplicate = (editingId == null)
                ? voucherRepository.existsByCodeIgnoreCase(code)
                : voucherRepository.existsByCodeIgnoreCaseAndIdNot(code, editingId);
        if (duplicate) {
            return "Mã giảm giá \"" + code + "\" đã tồn tại trong hệ thống!";
        }
        if (discountType == null || discountValue == null || discountValue.compareTo(BigDecimal.ZERO) <= 0) {
            return "Giá trị giảm giá phải lớn hơn 0.";
        }
        if (discountType == DiscountType.PERCENT && discountValue.compareTo(BigDecimal.valueOf(100)) > 0) {
            return "Phần trăm giảm giá phải nằm trong khoảng 1% – 100%.";
        }
        if (maxDiscountAmount != null && maxDiscountAmount.compareTo(BigDecimal.ZERO) < 0) {
            return "Mức giảm tối đa không được âm.";
        }
        if (minOrderAmount != null && minOrderAmount.compareTo(BigDecimal.ZERO) < 0) {
            return "Giá trị đơn hàng tối thiểu không được âm.";
        }
        if (usageLimit == null || usageLimit < 1) {
            return "Giới hạn lượt sử dụng phải lớn hơn hoặc bằng 1.";
        }
        if (usageLimit < usedCount) {
            return "Giới hạn lượt sử dụng không được nhỏ hơn số lượt đã dùng (" + usedCount + ").";
        }
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            return "Ngày kết thúc phải sau ngày bắt đầu.";
        }
        return null;
    }
}
