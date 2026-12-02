package iuh.fit.watchstore.service.imp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.mock.web.MockHttpSession;

import iuh.fit.watchstore.dto.CartItem;
import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.exception.OutOfStockException;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.repository.UserRepository;
import iuh.fit.watchstore.service.impl.CartServiceImpl;
import jakarta.servlet.http.HttpSession;

@ExtendWith(MockitoExtension.class)
public class CartServiceImplTest {
    @Mock ProductRepository productRepository;
    @Mock UserRepository userRepository;
    @Mock HttpSession session;
    @InjectMocks CartServiceImpl cartServiceImpl;

    @BeforeEach
    void setUpSession() {
        SecurityContextHolder.clearContext();
        session = new MockHttpSession();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void addToCart_validProduct_addsItemToSession() {
        Product product = Product.builder().id(1L).name("Casio").price(100.0).stock(5).status(true).image("image.png")
                .build();
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        cartServiceImpl.addToCart(session, 1L, 2);

        List<CartItem> items = cartServiceImpl.getCartItems(session);
        assertEquals(1, items.size());
        assertEquals(1L, items.get(0).getProductId());
        assertEquals(2, items.get(0).getQuantity());
        assertEquals("Casio", items.get(0).getProductName());
    }

    @Test
    void addToCart_nonPositiveQuantity_throwsInvalidOperation() {
        assertThrows(InvalidOperationException.class, () -> cartServiceImpl.addToCart(session, 1L, 0));
        assertThrows(InvalidOperationException.class, () -> cartServiceImpl.addToCart(session, 1L, -1));
        verifyNoInteractions(productRepository);
    }

    @Test
    void addToCart_quantityGreaterThanStock_throwsOutOfStock() {
        Product product = Product.builder().id(2L).name("Watch").stock(1).status(true).build();
        when(productRepository.findById(2L)).thenReturn(Optional.of(product));
        assertThrows(OutOfStockException.class, () -> cartServiceImpl.addToCart(session, 2L, 2));
    }

    @Test
    void updateQuantity_validQuantity_updatesExistingCartItem() {
        Product product = Product.builder().id(3L).name("Watch").price(120.0).stock(6).status(true).build();
        CartItem existing = CartItem.builder().productId(3L).productName("Watch").quantity(1).stock(4).build();
        session.setAttribute("CART_SESSION", new ArrayList<>(List.of(existing)));
        when(productRepository.findById(3L)).thenReturn(Optional.of(product));

        cartServiceImpl.updateQuantity(session, 3L, 4);

        List<CartItem> items = cartServiceImpl.getCartItems(session);
        assertEquals(4, items.get(0).getQuantity());
        assertEquals(6, items.get(0).getStock());
    }

    @Test
    void removeFromCart_removesRequestedItem() {
        CartItem first = CartItem.builder().productId(1L).quantity(1).build();
        CartItem second = CartItem.builder().productId(2L).quantity(2).build();
        session.setAttribute("CART_SESSION", new ArrayList<>(List.of(first, second)));

        cartServiceImpl.removeFromCart(session, 1L);

        List<CartItem> items = cartServiceImpl.getCartItems(session);
        assertEquals(1, items.size());
        assertEquals(2L, items.get(0).getProductId());
    }

}
