package iuh.fit.watchstore.service;

import iuh.fit.watchstore.entity.Brand;
import iuh.fit.watchstore.entity.Category;
import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.exception.ResourceNotFoundException;
import iuh.fit.watchstore.repository.OrderDetailRepository;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.service.impl.ProductServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private OrderDetailRepository orderDetailRepository;

    @InjectMocks
    private ProductServiceImpl productService;

    private Product sampleProduct;

    @BeforeEach
    void setUp() {
        Brand omega = Brand.builder().id(1L).name("Omega").build();
        Category luxury = Category.builder().id(1L).name("Đồng hồ Cao cấp (Luxury)").build();
        sampleProduct = Product.builder()
                .id(10L)
                .name("Omega Seamaster Diver 300M")
                .model("210.30.42.20.03.001")
                .price(145_000_000.0)
                .stock(5)
                .status(true)
                .brand(omega)
                .category(luxury)
                .build();
    }

    @Test
    void getActiveProducts_returnsFetchedActiveList() {
        when(productRepository.findAllActiveWithBrandAndCategory()).thenReturn(List.of(sampleProduct));

        List<Product> result = productService.getActiveProducts();

        assertEquals(1, result.size());
        assertEquals("Omega", result.get(0).getBrand().getName());
        verify(productRepository).findAllActiveWithBrandAndCategory();
    }

    @Test
    void getProductById_existingId_returnsProduct() {
        when(productRepository.findByIdWithBrandAndCategory(10L)).thenReturn(Optional.of(sampleProduct));

        Product result = productService.getProductById(10L);

        assertNotNull(result);
        assertEquals(10L, result.getId());
        assertEquals("Omega Seamaster Diver 300M", result.getName());
    }

    @Test
    void getProductById_nonExistingId_throwsResourceNotFoundException() {
        when(productRepository.findByIdWithBrandAndCategory(999L)).thenReturn(Optional.empty());
        when(productRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> productService.getProductById(999L));
    }

    @Test
    void updateProduct_existingId_updatesAttributes() {
        when(productRepository.findByIdWithBrandAndCategory(10L)).thenReturn(Optional.of(sampleProduct));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        Product patch = Product.builder()
                .name("Omega Seamaster 300M Blue")
                .model("210.30.42.20.03.001")
                .price(150_000_000.0)
                .stock(8)
                .status(true)
                .build();

        Product updated = productService.updateProduct(10L, patch);

        assertEquals("Omega Seamaster 300M Blue", updated.getName());
        assertEquals(150_000_000.0, updated.getPrice());
        assertEquals(8, updated.getStock());
        verify(productRepository).save(sampleProduct);
    }

    @Test
    void deleteProduct_whenReferencedByOrders_performsSoftDelete() {
        when(productRepository.findByIdWithBrandAndCategory(10L)).thenReturn(Optional.of(sampleProduct));
        when(orderDetailRepository.existsByProduct_Id(10L)).thenReturn(true);

        productService.deleteProduct(10L);

        assertFalse(sampleProduct.getStatus());
        verify(productRepository).save(sampleProduct);
        verify(productRepository, never()).deleteById(10L);
    }

    @Test
    void deleteProduct_whenNotReferencedByOrders_performsHardDelete() {
        when(productRepository.findByIdWithBrandAndCategory(10L)).thenReturn(Optional.of(sampleProduct));
        when(orderDetailRepository.existsByProduct_Id(10L)).thenReturn(false);

        productService.deleteProduct(10L);

        verify(productRepository).deleteById(10L);
        verify(productRepository, never()).save(any());
    }
}
