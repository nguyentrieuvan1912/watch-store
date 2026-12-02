package iuh.fit.watchstore.service.imp;

import iuh.fit.watchstore.entity.Order;
import iuh.fit.watchstore.entity.OrderDetail;
import iuh.fit.watchstore.entity.Payment;
import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.entity.enums.OrderStatus;
import iuh.fit.watchstore.entity.enums.PaymentMethod;
import iuh.fit.watchstore.entity.enums.PaymentStatus;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.exception.OutOfStockException;
import iuh.fit.watchstore.exception.ResourceNotFoundException;
import iuh.fit.watchstore.repository.OrderDetailRepository;
import iuh.fit.watchstore.repository.OrderRepository;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.service.NotificationService;
import iuh.fit.watchstore.service.OrderService;
import iuh.fit.watchstore.service.VoucherService;
import iuh.fit.watchstore.service.impl.OrderServiceImpl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.BeforeEach;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceAdditionalTest {
    @Mock OrderRepository orderRepository;
    @Mock OrderDetailRepository orderDetailRepository;
    @Mock ProductRepository productRepository;
    @Mock NotificationService notificationService;
    @Mock VoucherService voucherService;
    OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderServiceImpl(
                orderRepository,
                orderDetailRepository,
                productRepository,
                notificationService,
                voucherService);
    }

    @Test
    void allowedStatuses_coverAllOrderStates() {
        assertEquals(List.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED),
                orderService.getAllowedNextStatuses(OrderStatus.PENDING));
        assertEquals(List.of(OrderStatus.PROCESSING, OrderStatus.CANCELLED),
                orderService.getAllowedNextStatuses(OrderStatus.CONFIRMED));
        assertEquals(List.of(OrderStatus.SHIPPED, OrderStatus.CANCELLED),
                orderService.getAllowedNextStatuses(OrderStatus.PROCESSING));
        assertEquals(List.of(OrderStatus.COMPLETED), orderService.getAllowedNextStatuses(OrderStatus.SHIPPED));
        assertTrue(orderService.getAllowedNextStatuses(OrderStatus.COMPLETED).isEmpty());
        assertTrue(orderService.getAllowedNextStatuses(OrderStatus.CANCELLED).isEmpty());
        assertTrue(orderService.getAllowedNextStatuses(null).isEmpty());
    }

    @Test
    void confirmPayment_pendingCodPayment_marksPaidAndCreatesTransactionId() {
        Payment payment = Payment.builder().method(PaymentMethod.COD).status(PaymentStatus.PENDING).build();
        Order order = Order.builder().id(30L).status(OrderStatus.PENDING).payment(payment).build();
        when(orderRepository.findByIdWithUserAndPayment(30L)).thenReturn(Optional.of(order));
        when(orderRepository.save(order)).thenReturn(order);
        orderService.confirmOrderPayment(30L);
        assertEquals(PaymentStatus.PAID, payment.getStatus());
        assertTrue(payment.getTransactionId().startsWith("COD-30-"));
        verify(orderRepository).save(order);
    }

    @Test
    void confirmPayment_orderMissing_throwsNotFound() {
        when(orderRepository.findByIdWithUserAndPayment(31L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> orderService.confirmOrderPayment(31L));
    }

    @Test
    void confirmPayment_orderHasNoPayment_throwsInvalidOperation() {
        Order order = Order.builder().id(32L).status(OrderStatus.PENDING).payment(null).build();
        when(orderRepository.findByIdWithUserAndPayment(32L)).thenReturn(Optional.of(order));
        assertThrows(InvalidOperationException.class, () -> orderService.confirmOrderPayment(32L));
    }

    @Test
    void confirmPayment_alreadyPaid_throwsInvalidOperation() {
        Payment payment = Payment.builder().method(PaymentMethod.ONLINE).status(PaymentStatus.PAID)
                .transactionId("existing").build();
        Order order = Order.builder().id(33L).status(OrderStatus.PENDING).payment(payment).build();
        when(orderRepository.findByIdWithUserAndPayment(33L)).thenReturn(Optional.of(order));
        assertThrows(InvalidOperationException.class, () -> orderService.confirmOrderPayment(33L));
    }

    @Test
    void updateDetailQuantity_increaseQuantity_updatesStockSubtotalAndOrderTotal() {
        Product product = Product.builder().id(1L).name("Watch").stock(5).build();
        Order order = Order.builder().id(34L).status(OrderStatus.PENDING).totalAmount(100.0).build();
        OrderDetail detail = OrderDetail.builder().id(1L).order(order).product(product).quantity(1).unitPrice(100.0)
                .subtotal(100.0).build();
        when(orderDetailRepository.findById(1L)).thenReturn(Optional.of(detail));
        when(productRepository.save(product)).thenReturn(product);
        when(orderDetailRepository.save(detail)).thenReturn(detail);
        when(orderRepository.save(order)).thenReturn(order);
        orderService.updateOrderDetailQuantity(1L, 3);
        assertEquals(3, detail.getQuantity());
        assertEquals(300.0, detail.getSubtotal(), 0.001);
        assertEquals(300.0, order.getTotalAmount(), 0.001);
        assertEquals(3, product.getStock());
    }

    @Test
    void updateDetailQuantity_decreaseQuantity_restoresStock() {
        Product product = Product.builder().id(2L).name("Watch").stock(2).build();
        Order order = Order.builder().id(35L).status(OrderStatus.PENDING).totalAmount(300.0).build();
        OrderDetail detail = OrderDetail.builder().id(2L).order(order).product(product).quantity(3).unitPrice(100.0)
                .subtotal(300.0).build();
        when(orderDetailRepository.findById(2L)).thenReturn(Optional.of(detail));
        when(productRepository.save(product)).thenReturn(product);
        when(orderDetailRepository.save(detail)).thenReturn(detail);
        when(orderRepository.save(order)).thenReturn(order);
        orderService.updateOrderDetailQuantity(2L, 1);
        assertEquals(1, detail.getQuantity());
        assertEquals(100.0, detail.getSubtotal(), 0.001);
        assertEquals(100.0, order.getTotalAmount(), 0.001);
        assertEquals(4, product.getStock());
    }

    @Test
    void updateDetailQuantity_invalidQuantity_throwsBeforeLookup() {
        assertThrows(InvalidOperationException.class, () -> orderService.updateOrderDetailQuantity(99L, 0));
        verifyNoInteractions(orderDetailRepository, productRepository, orderRepository);
    }

    @Test
    void updateDetailQuantity_increaseExceedsStock_throwsOutOfStock() {
        Product product = Product.builder().id(3L).name("Watch").stock(1).build();
        Order order = Order.builder().id(36L).status(OrderStatus.PENDING).totalAmount(100.0).build();
        OrderDetail detail = OrderDetail.builder().id(3L).order(order).product(product).quantity(1).unitPrice(100.0)
                .subtotal(100.0).build();
        when(orderDetailRepository.findById(3L)).thenReturn(Optional.of(detail));
        assertThrows(OutOfStockException.class, () -> orderService.updateOrderDetailQuantity(3L, 4));
        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void updateDetailQuantity_orderNotPending_throwsInvalidOperation() {
        Product product = Product.builder().id(4L).stock(5).build();
        Order order = Order.builder().id(37L).status(OrderStatus.CONFIRMED).totalAmount(100.0).build();
        OrderDetail detail = OrderDetail.builder().id(4L).order(order).product(product).quantity(1).unitPrice(100.0)
                .subtotal(100.0).build();
        when(orderDetailRepository.findById(4L)).thenReturn(Optional.of(detail));
        assertThrows(InvalidOperationException.class, () -> orderService.updateOrderDetailQuantity(4L, 2));
        verify(productRepository, never()).save(any(Product.class));
    }
}
