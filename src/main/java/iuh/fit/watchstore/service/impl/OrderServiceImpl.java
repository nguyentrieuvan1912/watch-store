package iuh.fit.watchstore.service.impl;

import iuh.fit.watchstore.dto.CartItem;
import iuh.fit.watchstore.entity.Order;
import iuh.fit.watchstore.entity.OrderDetail;
import iuh.fit.watchstore.entity.Payment;
import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.entity.enums.OrderStatus;
import iuh.fit.watchstore.entity.enums.PaymentMethod;
import iuh.fit.watchstore.entity.enums.PaymentStatus;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.exception.InvalidOrderStateException;
import iuh.fit.watchstore.exception.OutOfStockException;
import iuh.fit.watchstore.exception.ResourceNotFoundException;
import iuh.fit.watchstore.repository.OrderDetailRepository;
import iuh.fit.watchstore.repository.OrderRepository;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.service.NotificationService;
import iuh.fit.watchstore.service.OrderService;
import iuh.fit.watchstore.service.VoucherService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

@Service
public class OrderServiceImpl implements OrderService {
    private final OrderRepository orderRepository;
    private final OrderDetailRepository orderDetailRepository;
    private final ProductRepository productRepository;
    private final NotificationService notificationService;
    private final VoucherService voucherService;

    public OrderServiceImpl(OrderRepository orderRepository,
                            OrderDetailRepository orderDetailRepository,
                            ProductRepository productRepository,
                            NotificationService notificationService,
                            VoucherService voucherService) {
        this.orderRepository = orderRepository;
        this.orderDetailRepository = orderDetailRepository;
        this.productRepository = productRepository;
        this.notificationService = notificationService;
        this.voucherService = voucherService;
    }

    @Override
    @Transactional
    public Order createOrder(Order orderInfo, List<CartItem> cartItems) {
        if (cartItems == null || cartItems.isEmpty()) {
            throw new InvalidOperationException("Cart cannot be empty");
        }

        double totalAmount = 0;
        orderInfo.setStatus(OrderStatus.PENDING);
        orderInfo.setTotalAmount(0.0);
        Order savedOrder = orderRepository.save(orderInfo);

        for (CartItem item : cartItems) {
            Product product = productRepository.findById(item.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm: " + item.getProductId()));

            if (!Boolean.TRUE.equals(product.getStatus())) {
                throw new InvalidOperationException("Sản phẩm '" + product.getName() + "' hiện đã ngừng kinh doanh. Vui lòng loại khỏi giỏ hàng trước khi đặt.");
            }

            if (product.getStock() < item.getQuantity()) {
                throw new OutOfStockException("Sản phẩm '" + product.getName() + "' không đủ tồn kho (chỉ còn " + product.getStock() + ").");
            }

            product.setStock(product.getStock() - item.getQuantity());
            productRepository.save(product);

            double unitPrice = product.getPrice();
            double subtotal = unitPrice * item.getQuantity();
            totalAmount += subtotal;

            OrderDetail orderDetail = OrderDetail.builder()
                    .order(savedOrder)
                    .product(product)
                    .quantity(item.getQuantity())
                    .unitPrice(unitPrice)
                    .subtotal(subtotal)
                    .build();
            
            orderDetailRepository.save(orderDetail);
        }

        String rawVoucherCode = orderInfo.getVoucherCode();
        if (rawVoucherCode != null && !rawVoucherCode.isBlank()) {
            VoucherService.VoucherEvaluation evaluation = voucherService.applyAndConsume(
                    rawVoucherCode, BigDecimal.valueOf(totalAmount));
            savedOrder.setVoucherCode(evaluation.voucher().getCode());
            savedOrder.setDiscountAmount(evaluation.discountAmount());
            savedOrder.setTotalAmount(evaluation.finalAmount().doubleValue());
        } else {
            savedOrder.setVoucherCode(null);
            savedOrder.setDiscountAmount(BigDecimal.ZERO);
            savedOrder.setTotalAmount(totalAmount);
        }

        savedOrder = orderRepository.save(savedOrder);
        notificationService.sendOrderConfirmationEmail(savedOrder);
        return savedOrder;
    }

    @Override
    @Transactional
    public void cancelOrder(Long orderId, String role) {
        Order order = orderRepository.findByIdWithUserAndPayment(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));

        OrderStatus currentStatus = order.getStatus();

        if ("CUSTOMER".equalsIgnoreCase(role)) {
            if (currentStatus != OrderStatus.PENDING) {
                throw new InvalidOperationException("Bạn chỉ có thể tự hủy đơn hàng khi đơn đang ở trạng thái Chờ xác nhận.");
            }
        } else if ("ADMIN".equalsIgnoreCase(role)) {
            if (currentStatus == OrderStatus.COMPLETED || currentStatus == OrderStatus.CANCELLED) {
                throw new InvalidOperationException("Không thể hủy đơn hàng đã ở trạng thái " + currentStatus + ".");
            }
        } else {
            throw new InvalidOperationException("Vai trò thao tác không hợp lệ.");
        }

        order.setStatus(OrderStatus.CANCELLED);

        Payment payment = order.getPayment();
        if (payment != null && payment.getStatus() == PaymentStatus.PAID) {
            payment.setStatus(PaymentStatus.REFUNDED);
        }

        orderRepository.save(order);

        List<OrderDetail> orderDetails = orderDetailRepository.findByOrderIdWithProduct(orderId);
        for (OrderDetail detail : orderDetails) {
            Product product = detail.getProduct();
            if (product != null) {
                product.setStock(product.getStock() + detail.getQuantity());
                productRepository.save(product);
            }
        }

        notificationService.notifyOrderStatusChanged(order, OrderStatus.CANCELLED);
    }

    @Override
    public List<OrderStatus> getAllowedNextStatuses(OrderStatus currentStatus) {
        if (currentStatus == null) {
            return Collections.emptyList();
        }
        return switch (currentStatus) {
            case PENDING -> List.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED);
            case CONFIRMED -> List.of(OrderStatus.PROCESSING, OrderStatus.CANCELLED);
            case PROCESSING -> List.of(OrderStatus.SHIPPED, OrderStatus.CANCELLED);
            case SHIPPED -> List.of(OrderStatus.COMPLETED);
            case COMPLETED, CANCELLED -> Collections.emptyList();
        };
    }

    @Override
    @Transactional
    public void updateOrderStatus(Long orderId, OrderStatus nextStatus) {
        if (nextStatus == null) {
            throw new InvalidOrderStateException("Trạng thái cần chuyển không hợp lệ.");
        }

        Order order = orderRepository.findByIdWithUserAndPayment(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));

        OrderStatus currentStatus = order.getStatus();
        if (currentStatus == OrderStatus.COMPLETED || currentStatus == OrderStatus.CANCELLED) {
            throw new InvalidOrderStateException("Đơn hàng đã ở trạng thái cuối (" + currentStatus + "), không thể thay đổi.");
        }

        List<OrderStatus> allowed = getAllowedNextStatuses(currentStatus);
        if (!allowed.contains(nextStatus)) {
            throw new InvalidOrderStateException("Không thể chuyển đơn hàng từ " + currentStatus + " sang " + nextStatus + ".");
        }

        if (nextStatus == OrderStatus.CANCELLED) {
            cancelOrder(orderId, "ADMIN");
            return;
        }

        order.setStatus(nextStatus);

        if (nextStatus == OrderStatus.COMPLETED) {
            Payment payment = order.getPayment();
            if (payment != null && payment.getStatus() != PaymentStatus.PAID) {
                payment.setStatus(PaymentStatus.PAID);
                if (payment.getTransactionId() == null || payment.getTransactionId().isBlank()) {
                    String prefix = payment.getMethod() == PaymentMethod.ONLINE ? "ONLINE-" : "COD-";
                    payment.setTransactionId(prefix + order.getId() + "-" + System.currentTimeMillis());
                }
            }
        }

        orderRepository.save(order);
        notificationService.notifyOrderStatusChanged(order, nextStatus);
    }

    @Override
    @Transactional
    public void confirmOrderPayment(Long orderId) {
        Order order = orderRepository.findByIdWithUserAndPayment(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));

        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new InvalidOperationException("Không thể xác nhận thu tiền cho đơn hàng đã bị hủy.");
        }

        Payment payment = order.getPayment();
        if (payment == null) {
            throw new InvalidOperationException("Đơn hàng không có thông tin thanh toán.");
        }
        if (payment.getStatus() == PaymentStatus.PAID) {
            throw new InvalidOperationException("Đơn hàng #" + orderId + " đã được ghi nhận thanh toán trước đó.");
        }
        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            throw new InvalidOperationException("Đơn hàng #" + orderId + " đã hoàn tiền, không thể xác nhận thu tiền.");
        }

        payment.setStatus(PaymentStatus.PAID);
        if (payment.getTransactionId() == null || payment.getTransactionId().isBlank()) {
            String prefix = payment.getMethod() == PaymentMethod.ONLINE ? "ONLINE-" : "COD-";
            payment.setTransactionId(prefix + order.getId() + "-" + System.currentTimeMillis());
        }
        orderRepository.save(order);
    }

    @Override
    @Transactional
    public void updateOrderDetailQuantity(Long orderDetailId, int newQuantity) {
        if (newQuantity <= 0) {
            throw new InvalidOperationException("Quantity must be greater than 0");
        }

        OrderDetail orderDetail = orderDetailRepository.findById(orderDetailId)
                .orElseThrow(() -> new ResourceNotFoundException("OrderDetail not found: " + orderDetailId));

        Order order = orderDetail.getOrder();
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new InvalidOperationException("Can only update quantity when order is PENDING");
        }

        Product product = orderDetail.getProduct();
        int oldQuantity = orderDetail.getQuantity();
        int diff = newQuantity - oldQuantity;

        if (diff > 0) {
            if (product.getStock() < diff) {
                throw new OutOfStockException("Not enough stock for product: " + product.getName());
            }
            product.setStock(product.getStock() - diff);
        } else if (diff < 0) {
            product.setStock(product.getStock() - diff); // diff is negative, so this adds to stock
        }

        productRepository.save(product);

        orderDetail.setQuantity(newQuantity);
        double oldSubtotal = orderDetail.getSubtotal();
        double newSubtotal = orderDetail.getUnitPrice() * newQuantity;
        orderDetail.setSubtotal(newSubtotal);
        orderDetailRepository.save(orderDetail);

        double totalAmountDiff = newSubtotal - oldSubtotal;
        order.setTotalAmount(order.getTotalAmount() + totalAmountDiff);
        orderRepository.save(order);
    }
}
