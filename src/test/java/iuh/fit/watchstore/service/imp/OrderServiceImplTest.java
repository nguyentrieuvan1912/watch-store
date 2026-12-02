package iuh.fit.watchstore.service.imp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import iuh.fit.watchstore.dto.CartItem;
import iuh.fit.watchstore.entity.Order;
import iuh.fit.watchstore.entity.OrderDetail;
import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.entity.enums.OrderStatus;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.exception.InvalidOrderStateException;
import iuh.fit.watchstore.exception.OutOfStockException;
import iuh.fit.watchstore.repository.OrderDetailRepository;
import iuh.fit.watchstore.service.NotificationService;
import iuh.fit.watchstore.service.VoucherService;
import iuh.fit.watchstore.service.impl.OrderServiceImpl;
import iuh.fit.watchstore.repository.OrderRepository;
import iuh.fit.watchstore.repository.ProductRepository;

@ExtendWith(MockitoExtension.class)
public class OrderServiceImplTest {
    @Mock OrderRepository orderRepository;
    @Mock OrderDetailRepository orderDetailRepository;
    @Mock ProductRepository productRepository;
    @Mock NotificationService notificationService;
    @Mock VoucherService voucherService;
    @InjectMocks OrderServiceImpl orderService;

    @Test
    void createOrder_withValidCart_createsOrderAndReducesStock() {
        Product product = Product.builder().id(2L).name("Watch").price(100.0).stock(8).status(true).build();
        Order order = Order.builder().receiverName("Buyer").phone("0900000000").address("Address").totalAmount(0.0).build();
        CartItem item = CartItem.builder().productId(2L).quantity(2).build();
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productRepository.findById(2L)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderDetailRepository.save(any(OrderDetail.class))).thenAnswer(inv -> inv.getArgument(0));

        Order created = orderService.createOrder(order, List.of(item));


        assertEquals(OrderStatus.PENDING, created.getStatus());
        assertEquals(200.0, created.getTotalAmount());
        assertEquals(6, product.getStock());
        verify(orderDetailRepository).save(any(OrderDetail.class));
        verify(notificationService).sendOrderConfirmationEmail(created);
    }


    @Test
    void createOrder_withEmptyCart_throwsInvalidOperation() {
        Order order = new Order();
        assertThrows(InvalidOperationException.class, () -> orderService.createOrder(order, List.of()));
        verifyNoInteractions(orderRepository, productRepository, orderDetailRepository);
    }


    @Test
    void createOrder_withInactiveProduct_throwsInvalidOperation() {
        Product product = Product.builder().id(3L).name("Stopped").price(50.0).stock(5).status(false).build();
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productRepository.findById(3L)).thenReturn(Optional.of(product));
        CartItem item = CartItem.builder().productId(3L).quantity(1).build();
        assertThrows(InvalidOperationException.class,
                () -> orderService.createOrder(new Order(), List.of(item)));
        verify(productRepository, never()).save(any(Product.class));
    }


    @Test
    void createOrder_whenStockInsufficient_throwsOutOfStock() {
        Product product = Product.builder().id(4L).name("Low stock").price(80.0).stock(1).status(true).build();
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productRepository.findById(4L)).thenReturn(Optional.of(product));
        CartItem item = CartItem.builder().productId(4L).quantity(2).build();
        assertThrows(OutOfStockException.class,
                () -> orderService.createOrder(new Order(), List.of(item)));
        verify(productRepository, never()).save(any(Product.class));
    }


    @Test
    void cancelOrder_customerCancelsPendingOrder_restoresStockAndStatus() {
        Order order = Order.builder().id(10L).status(OrderStatus.PENDING).build();
        Product product = Product.builder().id(2L).stock(3).build();
        OrderDetail detail = OrderDetail.builder().product(product).quantity(2).build();
        when(orderRepository.findByIdWithUserAndPayment(10L)).thenReturn(Optional.of(order));
        when(orderDetailRepository.findByOrderIdWithProduct(10L)).thenReturn(List.of(detail));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        orderService.cancelOrder(10L, "CUSTOMER");


        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(5, product.getStock());
        verify(notificationService).notifyOrderStatusChanged(order, OrderStatus.CANCELLED);
    }


    @Test
    void cancelOrder_customerCancelsConfirmedOrder_throwsInvalidOperation() {
        Order order = Order.builder().id(11L).status(OrderStatus.CONFIRMED).build();
        when(orderRepository.findByIdWithUserAndPayment(11L)).thenReturn(Optional.of(order));
        assertThrows(InvalidOperationException.class, () -> orderService.cancelOrder(11L, "CUSTOMER"));
        verify(orderRepository, never()).save(any(Order.class));
    }


    @Test
    void updateOrderStatus_pendingToConfirmed_updatesStatus() {
        Order order = Order.builder().id(12L).status(OrderStatus.PENDING).build();
        when(orderRepository.findByIdWithUserAndPayment(12L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        orderService.updateOrderStatus(12L, OrderStatus.CONFIRMED);


        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        verify(notificationService).notifyOrderStatusChanged(order, OrderStatus.CONFIRMED);
    }


    @Test
    void updateOrderStatus_pendingToShipped_throwsInvalidState() {
        Order order = Order.builder().id(13L).status(OrderStatus.PENDING).build();
        when(orderRepository.findByIdWithUserAndPayment(13L)).thenReturn(Optional.of(order));
        assertThrows(InvalidOrderStateException.class,
                () -> orderService.updateOrderStatus(13L, OrderStatus.SHIPPED));
        verify(orderRepository, never()).save(any(Order.class));
    }


}
