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
public class PaymentStatusDto {
    private boolean success;
    private Long orderId;
    private String status;
    private String paymentStatus;
    private String orderStatus;
    private String message;
}
