package iuh.fit.watchstore.controller;

import iuh.fit.watchstore.controller.web.ProductApiController;
import iuh.fit.watchstore.entity.Brand;
import iuh.fit.watchstore.entity.Category;
import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.exception.GlobalApiExceptionHandler;
import iuh.fit.watchstore.exception.ResourceNotFoundException;
import iuh.fit.watchstore.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class ProductApiControllerTest {

    @Mock
    private ProductService productService;

    @InjectMocks
    private ProductApiController productApiController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(productApiController)
                .setControllerAdvice(new GlobalApiExceptionHandler())
                .build();
    }

    @Test
    void listActiveProducts_returnsDtoListFilteredByKeyword() throws Exception {
        Brand tissot = Brand.builder().id(5L).name("Tissot").build();
        Category classic = Category.builder().id(5L).name("Classic Nam").build();
        Product prx = Product.builder()
                .id(1L).name("Tissot PRX Powermatic 80").model("T137.407.11.041.00")
                .price(18_500_000.0).stock(10).gender("Nam").movement("Automatic")
                .waterResistance("100m").status(true).brand(tissot).category(classic)
                .build();
        when(productService.getActiveProducts()).thenReturn(List.of(prx));

        mockMvc.perform(get("/api/products").param("keyword", "PRX"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].brandName").value("Tissot"))
                .andExpect(jsonPath("$[0].name").value("Tissot PRX Powermatic 80"));
    }

    @Test
    void listActiveProducts_minPriceGreaterThanMaxPrice_returns400BadRequest() throws Exception {
        mockMvc.perform(get("/api/products")
                        .param("minPrice", "20000000")
                        .param("maxPrice", "5000000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void getProductDetail_nonExistingId_returns404NotFoundJson() throws Exception {
        when(productService.getProductById(9999L))
                .thenThrow(new ResourceNotFoundException("Product not found with id: 9999"));

        mockMvc.perform(get("/api/products/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Product not found with id: 9999"));
    }

    @Test
    void getProductDetail_invalidTypeId_returns400BadRequestJson() throws Exception {
        mockMvc.perform(get("/api/products/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(400));
    }
}
