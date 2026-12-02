package iuh.fit.watchstore.controller.web;

import iuh.fit.watchstore.entity.Notification;
import iuh.fit.watchstore.entity.User;
import iuh.fit.watchstore.repository.NotificationRepository;
import iuh.fit.watchstore.repository.UserRepository;
import iuh.fit.watchstore.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Collections;
import java.util.List;

@ControllerAdvice(basePackages = "iuh.fit.watchstore.controller.web")
@RequiredArgsConstructor
public class WebGlobalModelAdvice {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    @ModelAttribute("headerNotifications")
    public List<Notification> headerNotifications() {
        try {
            User user = resolveCurrentUser();
            if (user == null || user.getId() == null) {
                return Collections.emptyList();
            }
            return notificationRepository.findTop10ByUser_IdOrderByCreatedAtDesc(user.getId());
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    @ModelAttribute("unreadNotificationsCount")
    public long unreadNotificationsCount() {
        try {
            User user = resolveCurrentUser();
            if (user == null || user.getId() == null) {
                return 0L;
            }
            return notificationRepository.countByUser_IdAndIsReadFalse(user.getId());
        } catch (Exception e) {
            return 0L;
        }
    }

    private User resolveCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof CustomUserDetails details && details.getUser() != null) {
            return details.getUser();
        }
        if (principal instanceof OAuth2User oauth2User) {
            String email = oauth2User.getAttribute("email");
            if (email != null && !email.isBlank()) {
                return userRepository.findByEmail(email.trim()).orElse(null);
            }
        }
        if (auth.getName() != null && !auth.getName().isBlank()) {
            return userRepository.findByEmail(auth.getName().trim()).orElse(null);
        }
        return null;
    }
}
