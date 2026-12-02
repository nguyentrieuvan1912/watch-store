package iuh.fit.watchstore.dto;

import iuh.fit.watchstore.entity.Notification;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.format.DateTimeFormatter;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationDto {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Long id;
    private String title;
    private String content;
    private String type;
    private String link;
    private boolean isRead;
    private String createdAt;

    public static NotificationDto fromEntity(Notification n) {
        if (n == null) {
            return null;
        }
        return NotificationDto.builder()
                .id(n.getId())
                .title(n.getTitle())
                .content(n.getContent())
                .type(n.getType() != null ? n.getType().name() : "SYSTEM")
                .link(n.getLink())
                .isRead(Boolean.TRUE.equals(n.getIsRead()))
                .createdAt(n.getCreatedAt() != null ? n.getCreatedAt().format(TIME_FMT) : "")
                .build();
    }
}
