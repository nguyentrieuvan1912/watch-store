package iuh.fit.watchstore.service;

import iuh.fit.watchstore.entity.Order;
import iuh.fit.watchstore.entity.SupportTicket;
import iuh.fit.watchstore.entity.User;
import iuh.fit.watchstore.entity.enums.NotificationType;
import iuh.fit.watchstore.entity.enums.OrderStatus;

public interface NotificationService {
    void sendRegistrationEmail(String toEmail, String fullName);
    void sendOrderConfirmationEmail(Order order);
    void createNotification(User user, String title, String content, String link, NotificationType type);
    void notifyOrderStatusChanged(Order order, OrderStatus newStatus);
    void notifySupportTicketReplied(SupportTicket ticket);
}
