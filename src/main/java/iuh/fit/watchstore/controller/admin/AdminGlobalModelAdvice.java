package iuh.fit.watchstore.controller.admin;

import iuh.fit.watchstore.entity.User;
import iuh.fit.watchstore.entity.enums.OrderStatus;
import iuh.fit.watchstore.entity.enums.TicketStatus;
import iuh.fit.watchstore.repository.OrderRepository;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.repository.SupportTicketRepository;
import iuh.fit.watchstore.repository.UserRepository;
import iuh.fit.watchstore.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@ControllerAdvice(basePackages = "iuh.fit.watchstore.controller.admin")
@RequiredArgsConstructor
public class AdminGlobalModelAdvice {

    private final SupportTicketRepository supportTicketRepository;
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    @ModelAttribute("openSupportTicketsCount")
    public long openSupportTicketsCount() {
        try {
            return supportTicketRepository.countByStatus(TicketStatus.OPEN);
        } catch (Exception e) {
            return 0L;
        }
    }

    @ModelAttribute("pendingOrdersCount")
    public long pendingOrdersCount() {
        try {
            return orderRepository.countByStatus(OrderStatus.PENDING);
        } catch (Exception e) {
            return 0L;
        }
    }

    @ModelAttribute("lowStockProductsCount")
    public long lowStockProductsCount() {
        try {
            return productRepository.countByStatusTrueAndStockLessThanEqual(5);
        } catch (Exception e) {
            return 0L;
        }
    }

    @ModelAttribute("currentAdminName")
    public String currentAdminName() {
        User admin = resolveCurrentAdmin();
        if (admin != null && admin.getFullName() != null && !admin.getFullName().isBlank()) {
            return admin.getFullName();
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            return auth.getName();
        }
        return "Quản trị viên";
    }

    @ModelAttribute("currentAdminEmail")
    public String currentAdminEmail() {
        User admin = resolveCurrentAdmin();
        if (admin != null && admin.getEmail() != null) {
            return admin.getEmail();
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            return auth.getName();
        }
        return "admin@watchstore.vn";
    }

    /**
     * Giữ nguyên toàn bộ tham số lọc/tìm kiếm hiện tại trên URL (trừ 'page') cho fragment phân trang dùng chung.
     */
    @ModelAttribute("paginationQuerySuffix")
    public String paginationQuerySuffix(HttpServletRequest request) {
        if (request == null || request.getParameterMap() == null || request.getParameterMap().isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
            String key = entry.getKey();
            if (key == null || key.equals("page") || entry.getValue() == null) {
                continue;
            }
            for (String val : entry.getValue()) {
                if (val != null && !val.isBlank()) {
                    sb.append('&')
                      .append(URLEncoder.encode(key, StandardCharsets.UTF_8))
                      .append('=')
                      .append(URLEncoder.encode(val, StandardCharsets.UTF_8));
                }
            }
        }
        return sb.toString();
    }

    private User resolveCurrentAdmin() {
        try {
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
        } catch (Exception ignored) {
        }
        return null;
    }
}
