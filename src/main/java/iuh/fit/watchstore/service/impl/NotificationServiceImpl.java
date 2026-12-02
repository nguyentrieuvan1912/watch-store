package iuh.fit.watchstore.service.impl;

import iuh.fit.watchstore.entity.Notification;
import iuh.fit.watchstore.entity.Order;
import iuh.fit.watchstore.entity.SupportTicket;
import iuh.fit.watchstore.entity.User;
import iuh.fit.watchstore.entity.enums.NotificationType;
import iuh.fit.watchstore.entity.enums.OrderStatus;
import iuh.fit.watchstore.repository.NotificationRepository;
import iuh.fit.watchstore.repository.UserRepository;
import iuh.fit.watchstore.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    @Override
    public void sendRegistrationEmail(String toEmail, String fullName) {
        log.info("Registration Notification -> To: {} ({})", toEmail, fullName);
        try {
            if (toEmail != null && !toEmail.isBlank()) {
                userRepository.findByEmail(toEmail.trim()).ifPresent(user ->
                        createNotification(
                                user,
                                "Chào mừng đến với Watch Store!",
                                "Cảm ơn " + (fullName != null ? fullName : "quý khách") + " đã đăng ký tài khoản. Khám phá ngay bộ sưu tập đồng hồ chính hãng và sử dụng mã WELCOME10 cho đơn đầu tiên!",
                                "/products",
                                NotificationType.SYSTEM
                        )
                );
            }
        } catch (Exception e) {
            log.warn("Không thể lưu thông báo chào mừng cho {}: {}", toEmail, e.getMessage());
        }
    }

    @Override
    public void sendOrderConfirmationEmail(Order order) {
        if (order == null) return;
        log.info("Order Confirmation Notification -> Order #{}", order.getId());
        if (order.getUser() != null) {
            createNotification(
                    order.getUser(),
                    "Đặt hàng thành công #" + order.getId(),
                    "Đơn hàng #" + order.getId() + " của bạn đã được tiếp nhận và đang chờ Watch Store xác nhận.",
                    "/orders/" + order.getId(),
                    NotificationType.ORDER
            );
        }
    }

    @Override
    @Transactional
    public void createNotification(User user, String title, String content, String link, NotificationType type) {
        if (user == null || user.getId() == null || title == null || content == null) {
            return;
        }
        try {
            Notification notification = Notification.builder()
                    .user(user)
                    .title(title.trim())
                    .content(content.trim())
                    .link(link != null ? link.trim() : "/")
                    .type(type != null ? type : NotificationType.SYSTEM)
                    .isRead(false)
                    .build();
            notificationRepository.save(notification);
        } catch (Exception e) {
            log.warn("Không thể lưu thông báo cho user #{}: {}", user.getId(), e.getMessage());
        }
    }

    @Override
    public void notifyOrderStatusChanged(Order order, OrderStatus newStatus) {
        if (order == null || order.getUser() == null || newStatus == null) {
            return;
        }
        String statusText = switch (newStatus) {
            case PENDING -> "Chờ xác nhận";
            case CONFIRMED -> "Đã xác nhận";
            case PROCESSING -> "Đang đóng gói";
            case SHIPPED -> "Đang giao hàng";
            case COMPLETED -> "Hoàn thành";
            case CANCELLED -> "Đã hủy";
        };
        String content = switch (newStatus) {
            case CONFIRMED -> "Đơn hàng #" + order.getId() + " đã được Watch Store xác nhận và sẽ sớm được chuẩn bị.";
            case PROCESSING -> "Đơn hàng #" + order.getId() + " đang được đóng gói cẩn thận tại showroom.";
            case SHIPPED -> "Đơn hàng #" + order.getId() + " đã bàn giao cho đơn vị vận chuyển và đang trên đường tới bạn.";
            case COMPLETED -> "Đơn hàng #" + order.getId() + " đã giao thành công! Hãy bấm vào đơn để đánh giá sản phẩm bạn đã mua nhé.";
            case CANCELLED -> "Đơn hàng #" + order.getId() + " đã chuyển sang trạng thái Đã hủy.";
            default -> "Trạng thái đơn hàng #" + order.getId() + " vừa được cập nhật sang: " + statusText + ".";
        };
        createNotification(
                order.getUser(),
                "Đơn hàng #" + order.getId() + ": " + statusText,
                content,
                "/orders/" + order.getId(),
                NotificationType.ORDER
        );
    }

    @Override
    public void notifySupportTicketReplied(SupportTicket ticket) {
        if (ticket == null || ticket.getUser() == null) {
            return;
        }
        String replyPreview = ticket.getAdminReply() != null ? ticket.getAdminReply().trim() : "Nhân viên CSKH đã gửi phản hồi cho bạn.";
        if (replyPreview.length() > 140) {
            replyPreview = replyPreview.substring(0, 140) + "...";
        }
        createNotification(
                ticket.getUser(),
                "CSKH đã phản hồi yêu cầu #" + ticket.getId(),
                replyPreview,
                "/?openSupport=true",
                NotificationType.SUPPORT
        );
    }
}
