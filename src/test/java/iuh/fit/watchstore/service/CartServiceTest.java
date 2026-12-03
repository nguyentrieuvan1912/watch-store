package iuh.fit.watchstore.service;

import iuh.fit.watchstore.dto.CartItem;
import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.exception.OutOfStockException;
import iuh.fit.watchstore.exception.ResourceNotFoundException;
import iuh.fit.watchstore.repository.CartRepository;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.repository.UserRepository;
import iuh.fit.watchstore.service.impl.CartServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CartRepository cartRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CartServiceImpl cartService;

    private MockHttpSession session;
    private Product watch;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        session = new MockHttpSession();
        watch = Product.builder()
                .id(1L)
                .name("Orient Bambino Gen 2")
                .price(4_500_000.0)
                .stock(3)
                .status(true)
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void addToCart_validProduct_addsItemToGuestSession() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(watch));

        cartService.addToCart(session, 1L, 2);

        List<CartItem> items = cartService.getCartItems(session);
        assertEquals(1, items.size());
        assertEquals(2, items.get(0).getQuantity());
    }

    @Test
    void addToCart_nonPositiveQuantity_throwsInvalidOperationException() {
        assertThrows(InvalidOperationException.class, () -> cartService.addToCart(session, 1L, 0));
        assertThrows(InvalidOperationException.class, () -> cartService.addToCart(session, 1L, -1));
    }

    @Test
    void addToCart_nonExistingProduct_throwsResourceNotFoundException() {
        when(productRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> cartService.addToCart(session, 999L, 1));
    }

    @Test
    void addToCart_quantityExceedsStock_throwsOutOfStockException() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(watch));
        assertThrows(OutOfStockException.class, () -> cartService.addToCart(session, 1L, 5));
    }

    @Test
    void updateQuantity_zeroRemovesItemFromCart() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(watch));
        cartService.addToCart(session, 1L, 1);

        cartService.updateQuantity(session, 1L, 0);

        assertTrue(cartService.getCartItems(session).isEmpty());
    }

    @Test
    void updateQuantity_exceedingStock_throwsOutOfStockException() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(watch));
        cartService.addToCart(session, 1L, 1);

        assertThrows(OutOfStockException.class, () -> cartService.updateQuantity(session, 1L, 10));
    }
}
