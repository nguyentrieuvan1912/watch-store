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
public class VoucherEvaluationDto {
    private boolean success;
    private String code;
    private String description;
    private Long subtotal;
    private Long discountAmount;
    private Long finalTotal;
    private String formattedSubtotal;
    private String formattedDiscount;
    private String formattedFinalTotal;
    private String message;
}
