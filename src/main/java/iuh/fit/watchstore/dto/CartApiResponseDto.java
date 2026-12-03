package iuh.fit.watchstore.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CartApiResponseDto {
    private boolean success;
    private String message;
    private Long productId;
    private Integer quantity;
    private Integer stock;
    private Double subtotal;
    private String formattedSubtotal;
    private Integer totalCartItems;
    private Integer cartCount;
    private Double totalAmount;
    private String formattedTotalAmount;
}
