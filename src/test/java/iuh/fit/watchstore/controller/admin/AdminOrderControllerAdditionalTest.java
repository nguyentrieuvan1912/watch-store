package iuh.fit.watchstore.controller.admin;

import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.exception.OutOfStockException;
import iuh.fit.watchstore.repository.OrderDetailRepository;
import iuh.fit.watchstore.repository.OrderRepository;
import iuh.fit.watchstore.service.OrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminOrderControllerAdditionalTest {
    @Mock OrderRepository orderRepository;
    @Mock OrderDetailRepository orderDetailRepository;
    @Mock OrderService orderService;

    private AdminOrderController controller() {
        return new AdminOrderController(orderRepository, orderDetailRepository, orderService);
    }

    @Test void confirmPayment_success_redirectsAndAddsSuccessMessage() {
        RedirectAttributesModelMap redirects = new RedirectAttributesModelMap();
        String view = controller().confirmPayment(1L, redirects);
        assertEquals("redirect:/admin/orders/1", view);
        assertTrue(redirects.getFlashAttributes().containsKey("success"));
        verify(orderService).confirmOrderPayment(1L);
    }


    @Test void confirmPayment_serviceThrows_addsErrorMessage() {
        doThrow(new InvalidOperationException("Already paid")).when(orderService).confirmOrderPayment(2L);
        RedirectAttributesModelMap redirects = new RedirectAttributesModelMap();
        String view = controller().confirmPayment(2L, redirects);
        assertEquals("redirect:/admin/orders/2", view);
        assertEquals("Already paid", redirects.getFlashAttributes().get("error"));
    }


    @Test void cancelOrder_success_redirectsAndAddsSuccessMessage() {
        RedirectAttributesModelMap redirects = new RedirectAttributesModelMap();
        String view = controller().cancelOrder(3L, redirects);
        assertEquals("redirect:/admin/orders/3", view);
        assertTrue(redirects.getFlashAttributes().containsKey("success"));
        verify(orderService).cancelOrder(3L, "ADMIN");
    }


    @Test void updateQuantity_success_redirectsAndAddsSuccessMessage() {
        RedirectAttributesModelMap redirects = new RedirectAttributesModelMap();
        String view = controller().updateQuantity(4L, 40L, 2, redirects);
        assertEquals("redirect:/admin/orders/4", view);
        assertTrue(redirects.getFlashAttributes().containsKey("success"));
        verify(orderService).updateOrderDetailQuantity(40L, 2);
    }


    @Test void updateQuantity_whenServiceRejects_addsErrorMessage() {
        doThrow(new OutOfStockException("Insufficient stock")).when(orderService).updateOrderDetailQuantity(41L, 5);
        RedirectAttributesModelMap redirects = new RedirectAttributesModelMap();
        String view = controller().updateQuantity(5L, 41L, 5, redirects);
        assertEquals("redirect:/admin/orders/5", view);
        assertEquals("Insufficient stock", redirects.getFlashAttributes().get("error"));
    }
}
