package iuh.fit.watchstore.controller.admin;

import iuh.fit.watchstore.entity.Order;
import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.entity.enums.OrderStatus;
import iuh.fit.watchstore.exception.InvalidOrderStateException;
import iuh.fit.watchstore.repository.OrderDetailRepository;
import iuh.fit.watchstore.repository.OrderRepository;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.service.BrandService;
import iuh.fit.watchstore.service.CategoryService;
import iuh.fit.watchstore.service.OrderService;
import iuh.fit.watchstore.service.ProductRecommendationService;
import iuh.fit.watchstore.service.ProductService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import org.springframework.ui.Model;

import java.util.List;
import java.util.Optional;


import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;


@ExtendWith(MockitoExtension.class)
class AdminControllerUnitTest {
    @Mock ProductService productService;
    @Mock ProductRepository productRepository;
    @Mock CategoryService categoryService;
    @Mock BrandService brandService;
    @Mock ProductRecommendationService productRecommendationService;

    @Mock OrderRepository orderRepository;
    @Mock OrderDetailRepository orderDetailRepository;
    @Mock OrderService orderService;

    @Test
    void adminProductList_returnsViewAndAddsPageToModel() {
        AdminProductController controller = new AdminProductController(
                productService, productRepository, categoryService, brandService, productRecommendationService);
        PageImpl<Product> emptyPage = new PageImpl<>(List.of());
        when(productRepository.searchAdminProducts(eq("Casio"), isNull(), isNull(), isNull(), eq(false), any()))
                .thenReturn(emptyPage);
        when(categoryService.getAllCategories()).thenReturn(List.of());
        when(brandService.getAllBrands()).thenReturn(List.of());
        Model model = new org.springframework.ui.ExtendedModelMap();
        String view = controller.listProducts("  Casio  ", null, null, null, false, -1, 100, model);

        assertEquals("admin/products", view);
        assertSame(emptyPage, model.getAttribute("productPage"));
        assertEquals(List.of(), model.getAttribute("products"));
        verify(productRepository).searchAdminProducts(eq("Casio"), isNull(), isNull(), isNull(), eq(false), any());
    }


    @Test
    void adminOrderDetail_orderExists_addsDetailsToModel() {
        AdminOrderController controller = new AdminOrderController(orderRepository, orderDetailRepository, orderService);
        Order order = Order.builder().id(20L).status(OrderStatus.PENDING).build();
        when(orderRepository.findByIdWithUserAndPayment(20L)).thenReturn(Optional.of(order));
        when(orderDetailRepository.findByOrderIdWithProduct(20L)).thenReturn(List.of());
        when(orderService.getAllowedNextStatuses(OrderStatus.PENDING)).thenReturn(List.of(OrderStatus.CONFIRMED));
        Model model = new org.springframework.ui.ExtendedModelMap();

        String view = controller.orderDetail(20L, model);

        assertEquals("admin/order-detail", view);
        assertSame(order, model.getAttribute("order"));
        assertEquals(List.of(), model.getAttribute("orderDetails"));
        assertEquals(List.of(OrderStatus.CONFIRMED), model.getAttribute("allowedNextStatuses"));
    }

    @Test
    void adminOrderDetail_orderMissing_setsEmptyDetailsAndStatuses() {
        AdminOrderController controller = new AdminOrderController(orderRepository, orderDetailRepository, orderService);
        when(orderRepository.findByIdWithUserAndPayment(404L)).thenReturn(Optional.empty());
        Model model = new org.springframework.ui.ExtendedModelMap();


        String view = controller.orderDetail(404L, model);


        assertEquals("admin/order-detail", view);
        assertNull(model.getAttribute("order"));
        assertEquals(List.of(), model.getAttribute("orderDetails"));
        assertEquals(List.of(), model.getAttribute("allowedNextStatuses"));
        verifyNoInteractions(orderDetailRepository, orderService);
    }


    @Test
    void updateOrderStatus_whenServiceRejectsStatus_redirectsAndAddsError() {
        AdminOrderController controller = new AdminOrderController(orderRepository, orderDetailRepository, orderService);
        doThrow(new InvalidOrderStateException("Invalid status transition"))
                .when(orderService).updateOrderStatus(21L, OrderStatus.SHIPPED);
        RedirectAttributesModelMap redirects = new RedirectAttributesModelMap();


        String view = controller.updateOrderStatus(21L, OrderStatus.SHIPPED, redirects);


        assertEquals("redirect:/admin/orders/21", view);
        assertEquals("Invalid status transition", redirects.getFlashAttributes().get("error"));
        verify(orderService).updateOrderStatus(21L, OrderStatus.SHIPPED);
    }
}
