package iuh.fit.watchstore.exception;

import iuh.fit.watchstore.dto.ApiErrorResponse;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.support.RequestContextUtils;

import java.net.URI;
import java.time.LocalDateTime;

@ControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(OutOfStockException.class)
    public Object handleOutOfStock(OutOfStockException ex, HttpServletRequest request) {
        if (isApiRequest(request)) {
            return buildJsonError(HttpStatus.CONFLICT, ex.getMessage(), request);
        }

        FlashMap flashMap = RequestContextUtils.getOutputFlashMap(request);
        if (flashMap != null) {
            flashMap.put("error", ex.getMessage());
        }
        return "redirect:" + resolveSafeReferer(request);
    }

    @ExceptionHandler({InvalidOperationException.class, InvalidOrderStateException.class})
    public Object handleBusinessExceptions(RuntimeException ex, HttpServletRequest request) {
        if (isApiRequest(request)) {
            return buildJsonError(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
        }

        FlashMap flashMap = RequestContextUtils.getOutputFlashMap(request);
        if (flashMap != null) {
            flashMap.put("error", ex.getMessage());
        }
        return "redirect:" + resolveSafeReferer(request);
    }

    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, OptimisticLockException.class})
    public Object handleOptimisticLock(Exception ex, HttpServletRequest request) {
        String friendlyMessage = "Sản phẩm vừa có thay đổi tồn kho từ một giao dịch khác. Vui lòng thử lại!";
        log.warn("Optimistic locking conflict at {}: {}", request.getRequestURI(), ex.getMessage());

        if (isApiRequest(request)) {
            return buildJsonError(HttpStatus.CONFLICT, friendlyMessage, request);
        }

        FlashMap flashMap = RequestContextUtils.getOutputFlashMap(request);
        if (flashMap != null) {
            flashMap.put("error", friendlyMessage);
        }
        return "redirect:" + resolveSafeReferer(request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Object handleResourceNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        if (isApiRequest(request)) {
            return buildJsonError(HttpStatus.NOT_FOUND, ex.getMessage(), request);
        }

        ModelAndView mav = new ModelAndView("error/404", HttpStatus.NOT_FOUND);
        mav.addObject("error", ex.getMessage());
        return mav;
    }

    @ExceptionHandler(Exception.class)
    public Object handleGeneralException(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception at {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getMessage(), ex);

        if (isApiRequest(request)) {
            return buildJsonError(HttpStatus.INTERNAL_SERVER_ERROR, "Đã xảy ra lỗi hệ thống. Vui lòng thử lại sau.", request);
        }

        ModelAndView mav = new ModelAndView("error/500", HttpStatus.INTERNAL_SERVER_ERROR);
        mav.addObject("error", "Đã xảy ra lỗi ngoài ý muốn. Vui lòng thử lại sau.");
        return mav;
    }

    private boolean isApiRequest(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        String uri = request.getRequestURI();
        if (uri != null && (uri.startsWith("/api/")
                || uri.startsWith("/cart/api/")
                || uri.startsWith("/checkout/api/")
                || uri.startsWith("/compare/api/")
                || uri.startsWith("/admin/ai/"))) {
            return true;
        }
        String accept = request.getHeader("Accept");
        String requestedWith = request.getHeader("X-Requested-With");
        return (accept != null && accept.contains("application/json") && !accept.contains("text/html"))
                || "XMLHttpRequest".equalsIgnoreCase(requestedWith);
    }

    private ResponseEntity<ApiErrorResponse> buildJsonError(HttpStatus status, String message, HttpServletRequest request) {
        ApiErrorResponse body = ApiErrorResponse.builder()
                .success(false)
                .status(status.value())
                .error(status.getReasonPhrase())
                .message(message != null ? message : status.getReasonPhrase())
                .path(request != null ? request.getRequestURI() : "")
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.status(status).body(body);
    }

    private String resolveSafeReferer(HttpServletRequest request) {
        if (request == null) {
            return "/";
        }
        String referer = request.getHeader("Referer");
        if (referer == null || referer.isBlank()) {
            return "/";
        }

        String trimmed = referer.trim();
        if (trimmed.startsWith("/") && !trimmed.startsWith("//")) {
            return trimmed;
        }

        try {
            URI refererUri = URI.create(trimmed);
            String host = refererUri.getHost();
            String scheme = refererUri.getScheme();
            if (host == null || scheme == null) {
                return "/";
            }

            boolean sameScheme = scheme.equalsIgnoreCase(request.getScheme());
            boolean sameHost = host.equalsIgnoreCase(request.getServerName());
            int refererPort = refererUri.getPort() != -1
                    ? refererUri.getPort()
                    : ("https".equalsIgnoreCase(scheme) ? 443 : 80);
            int serverPort = request.getServerPort();

            if (sameScheme && sameHost && refererPort == serverPort) {
                String path = refererUri.getRawPath();
                if (path == null || path.isEmpty() || !path.startsWith("/") || path.startsWith("//")) {
                    return "/";
                }
                String query = refererUri.getRawQuery();
                return query != null && !query.isEmpty() ? path + "?" + query : path;
            }
        } catch (IllegalArgumentException ignored) {
            return "/";
        }

        return "/";
    }
}
