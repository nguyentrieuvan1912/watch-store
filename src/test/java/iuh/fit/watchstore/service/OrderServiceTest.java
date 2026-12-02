package iuh.fit.watchstore.service;

import iuh.fit.watchstore.dto.CartItem;
import iuh.fit.watchstore.entity.Order;
import iuh.fit.watchstore.entity.OrderDetail;
import iuh.fit.watchstore.entity.Payment;
import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.entity.Voucher;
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
import iuh.fit.watchstore.service.impl.OrderServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderDetailRepository orderDetailRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private VoucherService voucherService;

    @InjectMocks
    private OrderServiceImpl orderService;

    @Test
    void createOrder_emptyCart_throwsInvalidOperationException() {
        Order orderInfo = Order.builder().receiverName("Nguyen Van A").phone("0909123456").address("HCM").build();
        assertThrows(InvalidOperationException.class,
                () -> orderService.createOrder(orderInfo, Collections.emptyList()));
    }

    @Test
    void createOrder_productNotFound_throwsResourceNotFoundException() {
        Order orderInfo = Order.builder().receiverName("Nguyen Van A").phone("0909123456").address("HCM").build();
        when(orderRepository.save(any(Order.class))).thenReturn(orderInfo);
        when(productRepository.findById(404L)).thenReturn(Optional.empty());

        CartItem item = CartItem.builder().productId(404L).quantity(1).price(2_000_000.0).build();
        assertThrows(ResourceNotFoundException.class,
                () -> orderService.createOrder(orderInfo, List.of(item)));
    }

    @Test
    void createOrder_quantityExceedsStock_throwsOutOfStockException() {
        Order orderInfo = Order.builder().receiverName("Nguyen Van A").phone("0909123456").address("HCM").build();
        Product watch = Product.builder().id(1L).name("Seiko Presage").price(10_000_000.0).stock(2).status(true).build();
        when(orderRepository.save(any(Order.class))).thenReturn(orderInfo);
        when(productRepository.findById(1L)).thenReturn(Optional.of(watch));

        CartItem item = CartItem.builder().productId(1L).quantity(5).price(10_000_000.0).build();
        assertThrows(OutOfStockException.class,
                () -> orderService.createOrder(orderInfo, List.of(item)));
    }

    @Test
    void createOrder_validWithVoucher_deductsStockAppliesDiscountAndNotifies() {
        Order orderInfo = Order.builder()
                .id(100L)
                .receiverName("Tran Minh")
                .phone("0909000111")
                .address("TP.HCM")
                .voucherCode("WELCOME10")
                .build();
        Product watch = Product.builder().id(1L).name("Tissot PRX").price(10_000_000.0).stock(5).status(true).build();
        Voucher voucher = Voucher.builder().code("WELCOME10").build();

        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productRepository.findById(1L)).thenReturn(Optional.of(watch));
        when(voucherService.applyAndConsume("WELCOME10", BigDecimal.valueOf(20_000_000.0)))
                .thenReturn(new VoucherService.VoucherEvaluation(
                        voucher, BigDecimal.valueOf(1_000_000), BigDecimal.valueOf(19_000_000)));

        CartItem item = CartItem.builder().productId(1L).quantity(2).price(10_000_000.0).build();
        Order created = orderService.createOrder(orderInfo, List.of(item));

        assertEquals(3, watch.getStock());
        assertEquals(19_000_000.0, created.getTotalAmount());
        assertEquals(BigDecimal.valueOf(1_000_000), created.getDiscountAmount());
        assertEquals("WELCOME10", created.getVoucherCode());
        verify(notificationService).sendOrderConfirmationEmail(created);
    }

    @Test
    void cancelOrder_customerWhenPending_restoresStockAndRefundsPaidOrder() {
        Product watch = Product.builder().id(1L).name("Casio G-Shock").stock(4).build();
        Payment payment = Payment.builder().method(PaymentMethod.ONLINE).status(PaymentStatus.PAID).build();
        Order order = Order.builder().id(55L).status(OrderStatus.PENDING).payment(payment).build();
        OrderDetail detail = OrderDetail.builder().order(order).product(watch).quantity(2).build();

        when(orderRepository.findByIdWithUserAndPayment(55L)).thenReturn(Optional.of(order));
        when(orderDetailRepository.findByOrderIdWithProduct(55L)).thenReturn(List.of(detail));

        orderService.cancelOrder(55L, "CUSTOMER");

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(PaymentStatus.REFUNDED, payment.getStatus());
        assertEquals(6, watch.getStock());
        verify(notificationService).notifyOrderStatusChanged(order, OrderStatus.CANCELLED);
    }

    @Test
    void cancelOrder_customerWhenAlreadyShipped_throwsInvalidOperationException() {
        Order order = Order.builder().id(56L).status(OrderStatus.SHIPPED).build();
        when(orderRepository.findByIdWithUserAndPayment(56L)).thenReturn(Optional.of(order));

        assertThrows(InvalidOperationException.class, () -> orderService.cancelOrder(56L, "CUSTOMER"));
    }

    @Test
    void updateOrderStatus_invalidTransitionPendingToCompleted_throwsInvalidOrderStateException() {
        Order order = Order.builder().id(57L).status(OrderStatus.PENDING).build();
        when(orderRepository.findByIdWithUserAndPayment(57L)).thenReturn(Optional.of(order));

        assertThrows(InvalidOrderStateException.class,
                () -> orderService.updateOrderStatus(57L, OrderStatus.COMPLETED));
    }

    @Test
    void updateOrderStatus_shippedToCompleted_marksCodPaymentAsPaid() {
        Payment payment = Payment.builder().method(PaymentMethod.COD).status(PaymentStatus.PENDING).build();
        Order order = Order.builder().id(58L).status(OrderStatus.SHIPPED).payment(payment).build();
        when(orderRepository.findByIdWithUserAndPayment(58L)).thenReturn(Optional.of(order));

        orderService.updateOrderStatus(58L, OrderStatus.COMPLETED);

        assertEquals(OrderStatus.COMPLETED, order.getStatus());
        assertEquals(PaymentStatus.PAID, payment.getStatus());
        verify(notificationService).notifyOrderStatusChanged(order, OrderStatus.COMPLETED);
    }
}
