
package iuh.fit.watchstore.controller.admin;

import iuh.fit.watchstore.entity.Order;
import iuh.fit.watchstore.entity.User;
import iuh.fit.watchstore.entity.enums.OrderStatus;
import iuh.fit.watchstore.entity.enums.PaymentStatus;
import iuh.fit.watchstore.entity.enums.Role;
import iuh.fit.watchstore.repository.OrderRepository;
import iuh.fit.watchstore.repository.UserRepository;
import iuh.fit.watchstore.service.UserService;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserService userService;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;

    @GetMapping
    @Transactional(readOnly = true)
    public String listUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Model model) {

        String cleanKeyword = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 5), 50);
        Pageable pageable = PageRequest.of(safePage, safeSize,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

        Page<User> userPage = userRepository.searchUsersByRole(Role.CUSTOMER, status, cleanKeyword, pageable);
        List<User> users = userPage.getContent();

        Map<Long, Long> orderCounts = new HashMap<>();
        Map<Long, Double> totalSpents = new HashMap<>();

        if (!users.isEmpty()) {
            List<Long> userIds = users.stream().map(User::getId).toList();
            for (Object[] row : orderRepository.summarizeOrderStatsByUserIds(userIds)) {
                if (row[0] != null) {
                    Long uid = ((Number) row[0]).longValue();
                    long cnt = row[1] != null ? ((Number) row[1]).longValue() : 0L;
                    double spent = row[2] != null ? ((Number) row[2]).doubleValue() : 0.0;
                    orderCounts.put(uid, cnt);
                    totalSpents.put(uid, spent);
                }
            }
        }

        model.addAttribute("userPage", userPage);
        model.addAttribute("users", users);
        model.addAttribute("orderCounts", orderCounts);
        model.addAttribute("totalSpents", totalSpents);
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);

        return "admin/users";
    }

    @GetMapping("/{id}/orders")
    @Transactional(readOnly = true)
    public String viewPurchaseHistory(
            @PathVariable Long id,
            Model model,
            RedirectAttributes redirectAttributes) {

        User user = userService.getUserById(id);

        if (user.getRole() != Role.CUSTOMER) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không tìm thấy khách hàng!");
            return "redirect:/admin/users";
        }

        List<Order> orders = orderRepository.findByUserIdWithPaymentOrderByCreatedAtDesc(id);
        double totalSpent = orders.stream()
                .filter(o -> o.getStatus() != OrderStatus.CANCELLED
                        && (o.getStatus() == OrderStatus.COMPLETED
                        || (o.getPayment() != null && o.getPayment().getStatus() == PaymentStatus.PAID)))
                .mapToDouble(o -> o.getTotalAmount() != null ? o.getTotalAmount() : 0.0)
                .sum();

        model.addAttribute("users", List.of(user));
        model.addAttribute("orderCounts", Map.of(user.getId(), (long) orders.size()));
        model.addAttribute("totalSpents", Map.of(user.getId(), totalSpent));
        model.addAttribute("selectedUser", user);
        model.addAttribute("orders", orders);

        return "admin/users";
    }

    @PostMapping("/toggle-status/{id}")
    public String toggleUserStatus(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        try {
            User user = userService.getUserById(id);

            if (user.getRole() != Role.CUSTOMER) {
                redirectAttributes.addFlashAttribute("errorMessage", "Không thể thay đổi trạng thái tài khoản quản trị!");
                return "redirect:/admin/users";
            }

            boolean newStatus = !Boolean.TRUE.equals(user.getStatus());
            userService.updateUserStatus(id, newStatus);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    newStatus
                            ? "Đã mở khóa tài khoản khách hàng \"" + user.getFullName() + "\"!"
                            : "Đã khóa tài khoản khách hàng \"" + user.getFullName() + "\"!"
            );

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không thể cập nhật trạng thái tài khoản!");
        }

        return "redirect:/admin/users";
    }
}
