package iuh.fit.watchstore.controller.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import iuh.fit.watchstore.dto.CartItem;
import iuh.fit.watchstore.dto.PaymentStatusDto;
import iuh.fit.watchstore.dto.VoucherEvaluationDto;
import iuh.fit.watchstore.entity.Order;
import iuh.fit.watchstore.entity.Payment;
import iuh.fit.watchstore.entity.User;
import iuh.fit.watchstore.entity.enums.OrderStatus;
import iuh.fit.watchstore.entity.enums.PaymentMethod;
import iuh.fit.watchstore.entity.enums.PaymentStatus;
import iuh.fit.watchstore.entity.enums.Role;
import iuh.fit.watchstore.exception.ResourceNotFoundException;
import iuh.fit.watchstore.repository.OrderRepository;
import iuh.fit.watchstore.repository.PaymentRepository;
import iuh.fit.watchstore.repository.UserRepository;
import iuh.fit.watchstore.security.CustomUserDetails;
import iuh.fit.watchstore.service.CartService;
import iuh.fit.watchstore.service.OrderService;
import iuh.fit.watchstore.service.VoucherService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
@RequestMapping("/checkout")
public class CheckoutController {

    private final CartService cartService;
    private final OrderService orderService;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final VoucherService voucherService;

    @Value("${app.payment.webhook-secret:watchstore-dev-webhook-secret-2026}")
    private String webhookSecret;

    public CheckoutController(CartService cartService, 
                              OrderService orderService, 
                              OrderRepository orderRepository, 
                              PaymentRepository paymentRepository, 
                              UserRepository userRepository,
                              VoucherService voucherService) {
        this.cartService = cartService;
        this.orderService = orderService;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.userRepository = userRepository;
        this.voucherService = voucherService;
    }

    @SuppressWarnings("unchecked")
    private List<CartItem> getCheckoutItems(HttpSession session) {
        List<CartItem> allItems = cartService.getCartItems(session);
        List<Long> selectedIds = (List<Long>) session.getAttribute(CartController.SELECTED_CART_ITEMS_KEY);
        if (selectedIds == null || selectedIds.isEmpty()) {
            return allItems;
        }
        List<CartItem> filtered = new ArrayList<>();
        for (CartItem item : allItems) {
            if (selectedIds.contains(item.getProductId())) {
                filtered.add(item);
            }
        }
        return filtered.isEmpty() ? allItems : filtered;
    }

    private User resolveUser(Object principal) {
        if (principal instanceof CustomUserDetails customUserDetails) {
            return customUserDetails.getUser();
        }
        if (principal instanceof OAuth2User oauth2User) {
            String email = oauth2User.getAttribute("email");
            if (email != null && !email.trim().isEmpty()) {
                return userRepository.findByEmail(email.trim()).orElse(null);
            }
        }
        if (principal instanceof UserDetails userDetails) {
            return userRepository.findByEmail(userDetails.getUsername()).orElse(null);
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return userRepository.findByEmail(auth.getName()).orElse(null);
        }
        return null;
    }

    @GetMapping
    public String checkoutPage(HttpSession session, Model model, @AuthenticationPrincipal Object principal) {
        List<CartItem> checkoutItems = getCheckoutItems(session);
        if (checkoutItems.isEmpty()) {
            return "redirect:/cart";
        }

        Order order = new Order();
        String userProvince = "";
        String userDistrict = "";
        String userWard = "";
        String userStreetAddress = "";

        User user = resolveUser(principal);
        if (user != null) {
            user = userRepository.findById(user.getId()).orElse(user);
            order.setReceiverName(user.getFullName());
            order.setPhone(user.getPhone());
            userProvince = user.getProvince() != null ? user.getProvince() : "";
            userDistrict = user.getDistrict() != null ? user.getDistrict() : "";
            userWard = user.getWard() != null ? user.getWard() : "";
            userStreetAddress = user.getStreetAddress() != null ? user.getStreetAddress() : "";
            
            // Fallback if hierarchical fields were not saved but legacy address exists
            if (userStreetAddress.isEmpty() && user.getAddress() != null) {
                userStreetAddress = user.getAddress();
            }
        }

        double totalAmount = checkoutItems.stream()
                .mapToDouble(i -> i.getPrice() * i.getQuantity())
                .sum();

        model.addAttribute("order", order);
        model.addAttribute("cartItems", checkoutItems);
        model.addAttribute("totalAmount", totalAmount);
        model.addAttribute("userProvince", userProvince);
        model.addAttribute("userDistrict", userDistrict);
        model.addAttribute("userWard", userWard);
        model.addAttribute("userStreetAddress", userStreetAddress);
        return "web/checkout";
    }

    @PostMapping
    public String processCheckout(@ModelAttribute("order") Order order,
                                  @RequestParam(value = "province", required = false) String province,
                                  @RequestParam(value = "district", required = false) String district,
                                  @RequestParam(value = "ward", required = false) String ward,
                                  @RequestParam(value = "streetAddress", required = false) String streetAddress,
                                  @RequestParam(value = "saveDefaultAddress", defaultValue = "false") boolean saveDefaultAddress,
                                  @RequestParam(value = "paymentMethod", defaultValue = "COD") String paymentMethodStr,
                                  @RequestParam(value = "voucherCode", required = false) String voucherCode,
                                  HttpSession session,
                                  @AuthenticationPrincipal Object principal,
                                  RedirectAttributes redirectAttributes) {
        List<CartItem> checkoutItems = getCheckoutItems(session);
        if (checkoutItems.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "Giỏ hàng không có sản phẩm nào để thanh toán!");
            return "redirect:/cart";
        }

        User currentUser = resolveUser(principal);
        if (currentUser == null) {
            redirectAttributes.addFlashAttribute("error", "Vui lòng đăng nhập để tiến hành thanh toán!");
            return "redirect:/login";
        }

        try {
            // Build Hierarchical Address Snapshot
            StringBuilder fullAddress = new StringBuilder();
            if (streetAddress != null && !streetAddress.trim().isEmpty()) {
                fullAddress.append(streetAddress.trim());
            }
            if (ward != null && !ward.trim().isEmpty()) {
                if (fullAddress.length() > 0) fullAddress.append(", ");
                fullAddress.append(ward.trim());
            }
            if (district != null && !district.trim().isEmpty()) {
                if (fullAddress.length() > 0) fullAddress.append(", ");
                fullAddress.append(district.trim());
            }
            if (province != null && !province.trim().isEmpty()) {
                if (fullAddress.length() > 0) fullAddress.append(", ");
                fullAddress.append(province.trim());
            }

            String snapshotAddress = fullAddress.length() > 0 ? fullAddress.toString() : order.getAddress();
            order.setAddress(snapshotAddress);

            // Save default address into User Entity if requested
            if (saveDefaultAddress) {
                User userToUpdate = userRepository.findById(currentUser.getId()).orElse(currentUser);
                userToUpdate.setProvince(province != null ? province.trim() : null);
                userToUpdate.setDistrict(district != null ? district.trim() : null);
                userToUpdate.setWard(ward != null ? ward.trim() : null);
                userToUpdate.setStreetAddress(streetAddress != null ? streetAddress.trim() : null);
                userToUpdate.setAddress(snapshotAddress);
                if (order.getReceiverName() != null && !order.getReceiverName().trim().isEmpty()) {
                    userToUpdate.setFullName(order.getReceiverName().trim());
                }
                if (order.getPhone() != null && !order.getPhone().trim().isEmpty()) {
                    userToUpdate.setPhone(order.getPhone().trim());
                }
                userRepository.save(userToUpdate);
            }

            order.setUser(currentUser);

            PaymentMethod paymentMethod = "ONLINE".equalsIgnoreCase(paymentMethodStr) 
                    ? PaymentMethod.ONLINE 
                    : PaymentMethod.COD;

            Payment payment = Payment.builder()
                    .method(paymentMethod)
                    .status(PaymentStatus.PENDING)
                    .build();
            order.setPayment(payment);
            order.setVoucherCode(voucherCode != null && !voucherCode.isBlank() ? voucherCode.trim().toUpperCase() : null);

            // Create Order and deduct stock (cùng xác thực & trừ Voucher phía server)
            Order savedOrder = orderService.createOrder(order, checkoutItems);

            // Remove only checkout items from cart
            for (CartItem item : checkoutItems) {
                cartService.removeFromCart(session, item.getProductId());
            }
            session.removeAttribute(CartController.SELECTED_CART_ITEMS_KEY);

            // Route based on payment method
            if (paymentMethod == PaymentMethod.ONLINE) {
                return "redirect:/checkout/payment-qr/" + savedOrder.getId();
            } else {
                redirectAttributes.addFlashAttribute("success", "Đặt hàng thành công! Mã đơn hàng #" + savedOrder.getId());
                return "redirect:/orders/" + savedOrder.getId();
            }

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Lỗi tạo đơn hàng: " + e.getMessage());
            return "redirect:/checkout";
        }
    }

    private boolean isOwnerOrAdmin(User currentUser, Order order) {
        if (currentUser == null || order == null || order.getUser() == null) {
            return false;
        }
        return order.getUser().getId().equals(currentUser.getId()) || currentUser.getRole() == Role.ADMIN;
    }

    private boolean isValidWebhookSecret(String providedSecret) {
        if (providedSecret == null || providedSecret.isBlank() || webhookSecret == null || webhookSecret.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                webhookSecret.getBytes(StandardCharsets.UTF_8),
                providedSecret.trim().getBytes(StandardCharsets.UTF_8)
        );
    }

    @GetMapping("/payment-qr/{orderId}")
    @Transactional(readOnly = true)
    public String showPaymentQr(@PathVariable Long orderId,
                                Model model,
                                @AuthenticationPrincipal Object principal,
                                RedirectAttributes redirectAttributes) {
        User currentUser = resolveUser(principal);
        if (currentUser == null) {
            return "redirect:/login";
        }

        Order order = orderRepository.findByIdWithUserAndPayment(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));

        if (!isOwnerOrAdmin(currentUser, order)) {
            redirectAttributes.addFlashAttribute("error", "Bạn không có quyền truy cập trang thanh toán của đơn hàng này!");
            return "redirect:/orders";
        }

        if (order.getPayment() != null && order.getPayment().getStatus() == PaymentStatus.PAID) {
            return "redirect:/orders/" + orderId;
        }
        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.COMPLETED) {
            redirectAttributes.addFlashAttribute("error", "Đơn hàng #" + orderId + " không còn ở trạng thái chờ thanh toán.");
            return "redirect:/orders/" + orderId;
        }

        long amountLong = order.getTotalAmount() != null ? order.getTotalAmount().longValue() : 0L;
        String vietQrUrl = "https://img.vietqr.io/image/BIDV-0777505730-compact2.png?amount="
                + amountLong + "&addInfo=WATCH" + orderId + "&accountName=WATCH%20STORE";

        model.addAttribute("order", order);
        model.addAttribute("vietQrUrl", vietQrUrl);
        model.addAttribute("bankName", "BIDV (Ngân hàng TMCP Đầu tư và Phát triển Việt Nam)");
        model.addAttribute("accountNo", "0777505730");
        model.addAttribute("accountName", "WATCH STORE");
        model.addAttribute("transferContent", "WATCH" + orderId);
        model.addAttribute("totalAmountLong", amountLong);
        return "web/payment-qr";
    }

    @PostMapping("/payment-qr/{orderId}/confirm")
    @Transactional
    public String confirmPayment(@PathVariable Long orderId,
                                 @AuthenticationPrincipal Object principal,
                                 RedirectAttributes redirectAttributes) {
        User currentUser = resolveUser(principal);
        if (currentUser == null) {
            return "redirect:/login";
        }

        Order order = orderRepository.findByIdWithUserAndPayment(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));

        if (!isOwnerOrAdmin(currentUser, order)) {
            redirectAttributes.addFlashAttribute("error", "Bạn không có quyền xác nhận thanh toán cho đơn hàng này!");
            return "redirect:/orders";
        }
        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.COMPLETED) {
            redirectAttributes.addFlashAttribute("error", "Không thể xác nhận thanh toán cho đơn hàng ở trạng thái " + order.getStatus());
            return "redirect:/orders/" + orderId;
        }

        if (order.getPayment() != null) {
            order.getPayment().setStatus(PaymentStatus.PAID);
            order.getPayment().setTransactionId("SIM-" + System.currentTimeMillis());
            paymentRepository.save(order.getPayment());
        }
        order.setStatus(OrderStatus.CONFIRMED);
        orderRepository.save(order);

        redirectAttributes.addFlashAttribute("success", "Xác nhận thanh toán thành công! Đơn hàng #" + orderId + " đã được chuyển sang trạng thái ĐÃ XÁC NHẬN.");
        return "redirect:/orders/" + orderId;
    }

    @PostMapping("/payment-qr/{orderId}/cancel")
    @Transactional
    public String cancelPayment(@PathVariable Long orderId,
                                @AuthenticationPrincipal Object principal,
                                RedirectAttributes redirectAttributes) {
        User currentUser = resolveUser(principal);
        if (currentUser == null) {
            return "redirect:/login";
        }

        Order order = orderRepository.findByIdWithUserAndPayment(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));

        if (!isOwnerOrAdmin(currentUser, order)) {
            redirectAttributes.addFlashAttribute("error", "Bạn không có quyền hủy giao dịch thanh toán của đơn hàng này!");
            return "redirect:/orders";
        }

        if (order.getStatus() == OrderStatus.PENDING) {
            if (order.getPayment() != null && order.getPayment().getStatus() == PaymentStatus.PENDING) {
                order.getPayment().setStatus(PaymentStatus.FAILED);
                paymentRepository.save(order.getPayment());
            }
            orderService.cancelOrder(orderId, "CUSTOMER");
            redirectAttributes.addFlashAttribute("error", "Đã hủy giao dịch thanh toán. Đơn hàng #" + orderId + " đã bị hủy và tồn kho đã được hoàn lại.");
        }
        return "redirect:/orders";
    }

    @GetMapping("/api/payment-status/{orderId}")
    @ResponseBody
    @Transactional(readOnly = true)
    @Tag(name = "3. Checkout, Voucher & Payment API", description = "Áp mã giảm giá, kiểm tra trạng thái thanh toán VietQR và webhook xác nhận thanh toán")
    @Operation(summary = "Kiểm tra trạng thái thanh toán đơn hàng", description = "Yêu cầu đăng nhập đúng chủ đơn hàng hoặc ADMIN.")
    public ResponseEntity<PaymentStatusDto> getPaymentStatus(@PathVariable Long orderId,
                                                             @AuthenticationPrincipal Object principal) {
        User currentUser = resolveUser(principal);
        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(PaymentStatusDto.builder()
                    .success(false)
                    .message("Vui lòng đăng nhập để kiểm tra trạng thái thanh toán.")
                    .build());
        }

        Optional<Order> orderOpt = orderRepository.findByIdWithUserAndPayment(orderId);
        if (orderOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(PaymentStatusDto.builder()
                    .success(false)
                    .message("Không tìm thấy đơn hàng #" + orderId)
                    .build());
        }

        Order order = orderOpt.get();
        if (!isOwnerOrAdmin(currentUser, order)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(PaymentStatusDto.builder()
                    .success(false)
                    .message("Bạn không có quyền xem trạng thái thanh toán của đơn hàng #" + orderId)
                    .build());
        }

        String paymentStatus = order.getPayment() != null ? order.getPayment().getStatus().name() : "PENDING";
        String orderStatus = order.getStatus() != null ? order.getStatus().name() : "PENDING";

        return ResponseEntity.ok(PaymentStatusDto.builder()
                .success(true)
                .orderId(orderId)
                .status(paymentStatus)
                .paymentStatus(paymentStatus)
                .orderStatus(orderStatus)
                .build());
    }

    @PostMapping("/api/mock-webhook/{orderId}")
    @ResponseBody
    @Transactional
    @Tag(name = "3. Checkout, Voucher & Payment API")
    @Operation(summary = "Webhook ngân hàng xác nhận thanh toán VietQR", description = "Yêu cầu header X-Webhook-Secret hợp lệ hoặc quyền ADMIN.")
    public ResponseEntity<PaymentStatusDto> mockWebhookPayment(
            @PathVariable Long orderId,
            @RequestHeader(value = "X-Webhook-Secret", required = false) String providedSecret,
            @AuthenticationPrincipal Object principal) {
        User currentUser = resolveUser(principal);
        boolean authorizedByAdmin = currentUser != null && currentUser.getRole() == Role.ADMIN;
        boolean authorizedBySecret = isValidWebhookSecret(providedSecret);

        if (!authorizedBySecret && !authorizedByAdmin) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(PaymentStatusDto.builder()
                    .success(false)
                    .message("Truy cập bị từ chối: Thiếu hoặc sai khóa xác thực X-Webhook-Secret (hoặc yêu cầu quyền Quản trị viên).")
                    .build());
        }

        Optional<Order> orderOpt = orderRepository.findByIdWithUserAndPayment(orderId);
        if (orderOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(PaymentStatusDto.builder()
                    .success(false)
                    .message("Không tìm thấy đơn hàng #" + orderId)
                    .build());
        }

        Order order = orderOpt.get();
        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.COMPLETED) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(PaymentStatusDto.builder()
                    .success(false)
                    .message("Đơn hàng #" + orderId + " đã ở trạng thái " + order.getStatus() + ", không thể ghi nhận webhook thanh toán.")
                    .build());
        }

        if (order.getPayment() != null) {
            order.getPayment().setStatus(PaymentStatus.PAID);
            order.getPayment().setTransactionId("WEBHOOK-" + System.currentTimeMillis());
            paymentRepository.save(order.getPayment());
        }
        if (order.getStatus() == OrderStatus.PENDING) {
            order.setStatus(OrderStatus.CONFIRMED);
        }
        orderRepository.save(order);

        return ResponseEntity.ok(PaymentStatusDto.builder()
                .success(true)
                .message("Webhook ngân hàng giả lập thành công! Đơn hàng #" + orderId + " đã chuyển sang PAID và CONFIRMED.")
                .orderId(orderId)
                .status(PaymentStatus.PAID.name())
                .paymentStatus(PaymentStatus.PAID.name())
                .orderStatus(order.getStatus().name())
                .build());
    }

    @PostMapping("/api/apply-voucher")
    @ResponseBody
    @Tag(name = "3. Checkout, Voucher & Payment API")
    @Operation(summary = "Kiểm tra & tính giảm giá mã Voucher", description = "Trả về 200 kèm số tiền giảm nếu hợp lệ, 400 Bad Request nếu mã hết hạn/chưa đạt tối thiểu/không tồn tại.")
    public ResponseEntity<VoucherEvaluationDto> applyVoucherApi(
            @RequestParam String code,
            HttpSession session,
            @AuthenticationPrincipal Object principal) {
        User currentUser = resolveUser(principal);
        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(VoucherEvaluationDto.builder()
                    .success(false)
                    .message("Vui lòng đăng nhập để áp dụng mã giảm giá.")
                    .build());
        }

        List<CartItem> checkoutItems = getCheckoutItems(session);
        if (checkoutItems.isEmpty()) {
            return ResponseEntity.badRequest().body(VoucherEvaluationDto.builder()
                    .success(false)
                    .message("Giỏ hàng hiện đang trống.")
                    .build());
        }

        double subtotalDouble = checkoutItems.stream()
                .mapToDouble(i -> i.getPrice() * i.getQuantity())
                .sum();
        BigDecimal subtotal = BigDecimal.valueOf(subtotalDouble);

        try {
            VoucherService.VoucherEvaluation eval = voucherService.validateAndCalculate(code, subtotal);
            return ResponseEntity.ok(VoucherEvaluationDto.builder()
                    .success(true)
                    .code(eval.voucher().getCode())
                    .description(eval.voucher().getDescription())
                    .subtotal(subtotal.longValue())
                    .discountAmount(eval.discountAmount().longValue())
                    .finalTotal(eval.finalAmount().longValue())
                    .formattedSubtotal(voucherService.formatVnd(subtotal))
                    .formattedDiscount("-" + voucherService.formatVnd(eval.discountAmount()))
                    .formattedFinalTotal(voucherService.formatVnd(eval.finalAmount()))
                    .message("Áp dụng mã " + eval.voucher().getCode() + " thành công! Bạn được giảm " + voucherService.formatVnd(eval.discountAmount()) + ".")
                    .build());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(VoucherEvaluationDto.builder()
                    .success(false)
                    .message(e.getMessage())
                    .build());
        }
    }
}
