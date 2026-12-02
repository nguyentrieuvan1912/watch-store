package iuh.fit.watchstore.controller.admin;

import iuh.fit.watchstore.entity.ProductReview;
import iuh.fit.watchstore.repository.ProductReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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

@Controller
@RequestMapping("/admin/reviews")
@RequiredArgsConstructor
public class AdminReviewController {

    private final ProductReviewRepository productReviewRepository;

    @GetMapping
    @Transactional(readOnly = true)
    public String listReviews(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer rating,
            @RequestParam(required = false) Boolean approved,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Model model) {

        String cleanKeyword = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;
        Integer validRating = (rating != null && rating >= 1 && rating <= 5) ? rating : null;
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 5), 50);
        Pageable pageable = PageRequest.of(safePage, safeSize,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

        Page<ProductReview> reviewPage = productReviewRepository.searchAdminReviews(
                cleanKeyword, validRating, approved, pageable);

        model.addAttribute("reviewPage", reviewPage);
        model.addAttribute("reviews", reviewPage.getContent());
        model.addAttribute("keyword", keyword);
        model.addAttribute("rating", validRating);
        model.addAttribute("approved", approved);
        return "admin/reviews";
    }

    @PostMapping("/{id}/toggle")
    @Transactional
    public String toggleApproval(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        ProductReview review = productReviewRepository.findById(id).orElse(null);
        if (review == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không tìm thấy đánh giá #" + id);
            return "redirect:/admin/reviews";
        }
        boolean nextState = !Boolean.TRUE.equals(review.getApproved());
        review.setApproved(nextState);
        productReviewRepository.save(review);

        redirectAttributes.addFlashAttribute("successMessage",
                nextState
                        ? "Đã bật hiển thị đánh giá #" + id + " trên cửa hàng!"
                        : "Đã ẩn đánh giá #" + id + " khỏi cửa hàng!");
        return "redirect:/admin/reviews";
    }

    @PostMapping("/{id}/reply")
    @Transactional
    public String replyReview(@PathVariable Long id,
                              @RequestParam String adminReply,
                              RedirectAttributes redirectAttributes) {
        if (adminReply == null || adminReply.isBlank()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Vui lòng nhập nội dung phản hồi trước khi gửi.");
            return "redirect:/admin/reviews";
        }

        ProductReview review = productReviewRepository.findById(id).orElse(null);
        if (review == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không tìm thấy đánh giá #" + id);
            return "redirect:/admin/reviews";
        }

        review.setAdminReply(adminReply.trim());
        review.setRepliedAt(LocalDateTime.now());
        productReviewRepository.save(review);

        redirectAttributes.addFlashAttribute("successMessage", "Đã lưu phản hồi của Watch Store cho đánh giá #" + id + "!");
        return "redirect:/admin/reviews";
    }
}
