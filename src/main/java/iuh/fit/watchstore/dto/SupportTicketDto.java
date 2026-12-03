package iuh.fit.watchstore.dto;

import iuh.fit.watchstore.entity.SupportTicket;
import iuh.fit.watchstore.entity.enums.TicketStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.format.DateTimeFormatter;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportTicketDto {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Long id;
    private String customerName;
    private String customerContact;
    private String message;
    private String adminReply;
    private boolean handledByAi;
    private String status;
    private String createdAt;
    private String repliedAt;

    public static SupportTicketDto fromEntity(SupportTicket t) {
        if (t == null) {
            return null;
        }
        return SupportTicketDto.builder()
                .id(t.getId())
                .customerName(t.getCustomerName())
                .customerContact(t.getCustomerContact())
                .message(t.getMessage())
                .adminReply(t.getAdminReply())
                .handledByAi(Boolean.TRUE.equals(t.getHandledByAi()))
                .status(t.getStatus() != null ? t.getStatus().name() : TicketStatus.OPEN.name())
                .createdAt(t.getCreatedAt() != null ? t.getCreatedAt().format(TIME_FMT) : "")
                .repliedAt(t.getRepliedAt() != null ? t.getRepliedAt().format(TIME_FMT) : "")
                .build();
    }
}
