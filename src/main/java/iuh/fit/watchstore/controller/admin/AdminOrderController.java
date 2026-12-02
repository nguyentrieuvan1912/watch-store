package iuh.fit.watchstore.controller.admin;

import iuh.fit.watchstore.entity.Order;
import iuh.fit.watchstore.entity.enums.OrderStatus;
import iuh.fit.watchstore.entity.enums.PaymentMethod;
import iuh.fit.watchstore.entity.enums.PaymentStatus;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.exception.InvalidOrderStateException;
import iuh.fit.watchstore.exception.OutOfStockException;
import iuh.fit.watchstore.exception.ResourceNotFoundException;
import iuh.fit.watchstore.repository.OrderDetailRepository;
import iuh.fit.watchstore.repository.OrderRepository;
import iuh.fit.watchstore.service.OrderService;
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

import java.util.Collections;

@Controller
@RequestMapping("/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {

    private final OrderRepository orderRepository;
    private final OrderDetailRepository orderDetailRepository;
    private final OrderService orderService;

    @GetMapping
    @Transactional(readOnly = true)
    public String listOrders(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) PaymentStatus paymentStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Model model) {

        String cleanKeyword = (keyword != null && !keyword.isBlank()) ? keyword.trim().replace("#", "") : null;
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 5), 50);
        Pageable pageable = PageRequest.of(safePage, safeSize,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

        Page<Order> orderPage = orderRepository.searchAdminOrders(
                cleanKeyword, status, paymentMethod, paymentStatus, pageable);

        model.addAttribute("orderPage", orderPage);
        model.addAttribute("orders", orderPage.getContent());
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        model.addAttribute("paymentMethod", paymentMethod);
        model.addAttribute("paymentStatus", paymentStatus);
        model.addAttribute("orderStatuses", OrderStatus.values());
        model.addAttribute("paymentMethods", PaymentMethod.values());
        model.addAttribute("paymentStatuses", PaymentStatus.values());
        return "admin/orders";
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public String orderDetail(@PathVariable Long id, Model model) {
        Order order = orderRepository.findByIdWithUserAndPayment(id).orElse(null);
        model.addAttribute("order", order);
        if (order != null) {
            model.addAttribute("orderDetails", orderDetailRepository.findByOrderIdWithProduct(id));
            model.addAttribute("allowedNextStatuses", orderService.getAllowedNextStatuses(order.getStatus()));
        } else {
            model.addAttribute("orderDetails", Collections.emptyList());
            model.addAttribute("allowedNextStatuses", Collections.emptyList());
        }
        return "admin/order-detail";
    }

    @PostMapping("/update-status/{id}")
    public String updateOrderStatus(@PathVariable Long id, @RequestParam OrderStatus status, RedirectAttributes redirectAttributes) {
        try {
            orderService.updateOrderStatus(id, status);
            redirectAttributes.addFlashAttribute("success", "Đã cập nhật trạng thái đơn hàng #" + id + " thành công!");
        } catch (InvalidOrderStateException | InvalidOperationException | ResourceNotFoundException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Không thể cập nhật trạng thái đơn hàng: " + e.getMessage());
        }
        return "redirect:/admin/orders/" + id;
    }

    @PostMapping("/{id}/confirm-payment")
    public String confirmPayment(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            orderService.confirmOrderPayment(id);
            redirectAttributes.addFlashAttribute("success", "Đã xác nhận thu tiền thành công cho đơn hàng #" + id + "!");
        } catch (InvalidOperationException | ResourceNotFoundException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Không thể xác nhận thanh toán: " + e.getMessage());
        }
        return "redirect:/admin/orders/" + id;
    }

    @PostMapping("/cancel/{id}")
    public String cancelOrder(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            orderService.cancelOrder(id, "ADMIN");
            redirectAttributes.addFlashAttribute("success", "Đã hủy đơn hàng #" + id + " và hoàn lại tồn kho thành công!");
        } catch (InvalidOperationException | ResourceNotFoundException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/orders/" + id;
    }

    @PostMapping("/update-quantity")
    public String updateQuantity(@RequestParam Long orderId, @RequestParam Long orderDetailId, @RequestParam int newQuantity, RedirectAttributes redirectAttributes) {
        try {
            orderService.updateOrderDetailQuantity(orderDetailId, newQuantity);
            redirectAttributes.addFlashAttribute("success", "Đã cập nhật số lượng sản phẩm thành công!");
        } catch (OutOfStockException | InvalidOperationException | ResourceNotFoundException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/orders/" + orderId;
    }
}
