package iuh.fit.watchstore.controller.admin;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import iuh.fit.watchstore.entity.Order;
import iuh.fit.watchstore.entity.OrderDetail;
import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.entity.enums.OrderStatus;
import iuh.fit.watchstore.entity.enums.PaymentStatus;
import iuh.fit.watchstore.entity.enums.Role;
import iuh.fit.watchstore.repository.OrderDetailRepository;
import iuh.fit.watchstore.repository.OrderRepository;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.repository.UserRepository;
import iuh.fit.watchstore.repository.UserTrackingRepository;
import iuh.fit.watchstore.service.ProductRecommendationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final OrderRepository orderRepository;
    private final OrderDetailRepository orderDetailRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final UserTrackingRepository userTrackingRepository;
    private final ProductRecommendationService productRecommendationService;
    private final JdbcTemplate jdbcTemplate;

    private static final DateTimeFormatter SHORT_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter CSV_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /**
     * Route 1: Trang Tổng quan vận hành hàng ngày (/admin, /admin/dashboard) — Gọn nhẹ, nhìn nhanh trong 5 giây.
     */
    @GetMapping({"", "/", "/dashboard"})
    @Transactional(readOnly = true)
    public String dashboard(Model model) {
        List<Order> allOrders = orderRepository.findAllWithUserAndPaymentOrderByCreatedAtDesc();
        long totalOrders = allOrders.size();
        long totalProducts = productRepository.count();
        long totalUsers = userRepository.countByRole(Role.CUSTOMER);

        // Chỉ tính doanh thu từ đơn đã COMPLETED hoặc đã PAID (loại trừ đơn PENDING chưa thu tiền và đơn CANCELLED)
        double totalRevenue = allOrders.stream()
                .filter(this::isRevenueEligible)
                .mapToDouble(o -> o.getTotalAmount() != null ? o.getTotalAmount() : 0.0)
                .sum();

        long pendingOrders = allOrders.stream()
                .filter(o -> o.getStatus() == OrderStatus.PENDING)
                .count();

        // Sản phẩm sắp hết hàng (stock <= 5) truy vấn trực tiếp từ SQL
        long lowStockCount = productRepository.countByStatusTrueAndStockLessThanEqual(5);
        List<Product> lowStockProducts = productRepository.findLowStockActiveProducts(5, PageRequest.of(0, 6));

        // Biểu đồ Doanh thu tóm tắt 7 ngày gần nhất
        LocalDate endDay = LocalDate.now();
        LocalDate startDay = endDay.minusDays(6);
        Map<LocalDate, Double> dailyRevMap = buildDailyRevenueMap(allOrders, startDay, endDay);

        List<String> revenueLabels = dailyRevMap.keySet().stream()
                .map(d -> d.format(SHORT_DATE_FMT))
                .toList();
        List<Double> revenueValues = new ArrayList<>(dailyRevMap.values());

        // 5 đơn hàng mới nhất (đã sắp xếp sẵn từ query)
        List<Order> recentOrders = allOrders.stream().limit(5).toList();

        model.addAttribute("totalOrders", totalOrders);
        model.addAttribute("totalRevenue", totalRevenue);
        model.addAttribute("totalProducts", totalProducts);
        model.addAttribute("totalUsers", totalUsers);
        model.addAttribute("pendingOrders", pendingOrders);
        model.addAttribute("lowStockCount", lowStockCount);
        model.addAttribute("lowStockProducts", lowStockProducts);
        model.addAttribute("revenueLabels", revenueLabels);
        model.addAttribute("revenueValues", revenueValues);
        model.addAttribute("recentOrders", recentOrders);

        return "admin/dashboard";
    }

    /**
     * Route 2: Trang Báo cáo & Thống kê chuyên sâu (/admin/reports).
     */
    @GetMapping("/reports")
    @Transactional(readOnly = true)
    public String reports(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            Model model) {

        LocalDateTime startDateTime = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime endDateTime = toDate != null ? toDate.atTime(LocalTime.MAX) : null;

        List<Order> filteredOrders = orderRepository.findInDateRangeWithUserAndPayment(startDateTime, endDateTime);

        long totalOrders = filteredOrders.size();
        double totalRevenue = filteredOrders.stream()
                .filter(this::isRevenueEligible)
                .mapToDouble(o -> o.getTotalAmount() != null ? o.getTotalAmount() : 0.0)
                .sum();

        long pendingOrders = filteredOrders.stream()
                .filter(o -> o.getStatus() == OrderStatus.PENDING)
                .count();
        long shippingOrders = filteredOrders.stream()
                .filter(o -> o.getStatus() == OrderStatus.CONFIRMED
                        || o.getStatus() == OrderStatus.PROCESSING
                        || o.getStatus() == OrderStatus.SHIPPED)
                .count();
        long completedOrders = filteredOrders.stream()
                .filter(o -> o.getStatus() == OrderStatus.COMPLETED)
                .count();
        long cancelledOrders = filteredOrders.stream()
                .filter(o -> o.getStatus() == OrderStatus.CANCELLED)
                .count();

        // 1. Biểu đồ Doanh thu theo khoảng ngày lọc (tối đa 31 ngày trên biểu đồ để tránh chồng nhãn)
        String dateRangeNotice = null;
        LocalDate endDay = (toDate != null) ? toDate : LocalDate.now();
        LocalDate startDay = (fromDate != null) ? fromDate : endDay.minusDays(6);
        if (startDay.isAfter(endDay)) {
            dateRangeNotice = "Ngày bắt đầu lớn hơn ngày kết thúc — hệ thống tự điều chỉnh biểu đồ về 7 ngày gần nhất.";
            startDay = endDay.minusDays(6);
        } else if (startDay.plusDays(30).isBefore(endDay)) {
            startDay = endDay.minusDays(30);
            dateRangeNotice = "Khoảng lọc dài hơn 31 ngày: Các chỉ số KPI và danh sách đơn phản ánh toàn kỳ, riêng biểu đồ theo ngày hiển thị 31 ngày gần nhất ("
                    + startDay.format(SHORT_DATE_FMT) + " – " + endDay.format(SHORT_DATE_FMT) + ").";
        }

        Map<LocalDate, Double> dailyRevMap = buildDailyRevenueMap(filteredOrders, startDay, endDay);
        List<String> revenueLabels = dailyRevMap.keySet().stream()
                .map(d -> d.format(SHORT_DATE_FMT))
                .toList();
        List<Double> revenueValues = new ArrayList<>(dailyRevMap.values());

        // 2. Cơ cấu đơn hàng theo trạng thái (Doughnut)
        List<Long> orderStatusCounts = List.of(pendingOrders, shippingOrders, completedOrders, cancelledOrders);

        // 3. Top 5 sản phẩm bán chạy nhất (tối ưu JOIN FETCH & lọc trực tiếp theo khoảng ngày dưới SQL)
        Map<Long, ProductSalesStat> salesMap = new HashMap<>();
        for (OrderDetail od : orderDetailRepository.findRevenueDetailsInDateRange(startDateTime, endDateTime)) {
            Product p = od.getProduct();
            if (p == null) continue;
            ProductSalesStat stat = salesMap.computeIfAbsent(p.getId(),
                    id -> new ProductSalesStat(p.getId(), p.getName(), p.getModel(), p.getImage(), 0, 0.0));
            int qty = od.getQuantity() != null ? od.getQuantity() : 0;
            double sub = od.getSubtotal() != null ? od.getSubtotal() : (qty * (od.getUnitPrice() != null ? od.getUnitPrice() : 0.0));
            stat.quantitySold += qty;
            stat.revenue += sub;
        }
        List<ProductSalesStat> topSellingProducts = salesMap.values().stream()
                .sorted(Comparator.comparingInt(ProductSalesStat::getQuantitySold).reversed()
                        .thenComparing(Comparator.comparingDouble(ProductSalesStat::getRevenue).reversed()))
                .limit(5)
                .collect(Collectors.toList());

        if (topSellingProducts.isEmpty()) {
            topSellingProducts = productRepository.findLowStockActiveProducts(Integer.MAX_VALUE, PageRequest.of(0, 5)).stream()
                    .map(p -> new ProductSalesStat(p.getId(), p.getName(), p.getModel(), p.getImage(), 0, 0.0))
                    .toList();
        }

        // 4. AI Tracking Insights (tổng hợp trực tiếp dưới SQL & áp dụng đúng bộ lọc fromDate - toDate)
        long totalAiEvents = userTrackingRepository.countEventsInDateRange(startDateTime, endDateTime);

        List<KeywordStat> topSearchKeywords = userTrackingRepository
                .findTopSearchKeywordsInDateRange(startDateTime, endDateTime, PageRequest.of(0, 5))
                .stream()
                .filter(row -> row[0] != null)
                .map(row -> new KeywordStat(row[0].toString(), row[1] != null ? ((Number) row[1]).longValue() : 0L))
                .toList();

        List<Object[]> topViewedRows = userTrackingRepository
                .findTopViewedProductIdsInDateRange(startDateTime, endDateTime, PageRequest.of(0, 10));
        List<Long> viewedProductIds = topViewedRows.stream()
                .map(r -> r[0] != null ? ((Number) r[0]).longValue() : null)
                .filter(Objects::nonNull)
                .toList();

        Map<Long, Product> viewedProductMap = viewedProductIds.isEmpty()
                ? Map.of()
                : productRepository.findByIdsWithBrandAndCategory(viewedProductIds).stream()
                        .collect(Collectors.toMap(Product::getId, p -> p, (a, b) -> a));

        List<ViewedProductStat> topViewedProducts = topViewedRows.stream()
                .map(row -> {
                    Long pid = row[0] != null ? ((Number) row[0]).longValue() : null;
                    long views = row[1] != null ? ((Number) row[1]).longValue() : 0L;
                    Product p = pid != null ? viewedProductMap.get(pid) : null;
                    return p != null ? new ViewedProductStat(p.getId(), p.getName(), p.getModel(), views) : null;
                })
                .filter(Objects::nonNull)
                .limit(5)
                .toList();

        List<Order> reportOrders = filteredOrders.stream().limit(15).toList();

        model.addAttribute("totalOrders", totalOrders);
        model.addAttribute("totalRevenue", totalRevenue);
        model.addAttribute("pendingOrders", pendingOrders);
        model.addAttribute("shippingOrders", shippingOrders);
        model.addAttribute("completedOrders", completedOrders);
        model.addAttribute("cancelledOrders", cancelledOrders);
        model.addAttribute("revenueLabels", revenueLabels);
        model.addAttribute("revenueValues", revenueValues);
        model.addAttribute("orderStatusCounts", orderStatusCounts);
        model.addAttribute("topSellingProducts", topSellingProducts);
        model.addAttribute("topSearchKeywords", topSearchKeywords);
        model.addAttribute("topViewedProducts", topViewedProducts);
        model.addAttribute("totalAiEvents", totalAiEvents);
        model.addAttribute("reportOrders", reportOrders);
        model.addAttribute("fromDate", fromDate);
        model.addAttribute("toDate", toDate);
        model.addAttribute("dateRangeNotice", dateRangeNotice);

        return "admin/reports";
    }

    /**
     * Xuất Báo cáo Doanh thu ra file CSV (kèm UTF-8 BOM để mở trực tiếp trên Excel không lỗi font tiếng Việt).
     */
    @GetMapping("/reports/export")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportRevenueCsv(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {

        LocalDateTime startDateTime = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime endDateTime = toDate != null ? toDate.atTime(LocalTime.MAX) : null;
        List<Order> orders = orderRepository.findInDateRangeWithUserAndPayment(startDateTime, endDateTime);

        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("Mã đơn,Ngày đặt,Khách hàng,Số điện thoại,Trạng thái đơn,Phương thức thanh toán,Trạng thái thanh toán,Tổng tiền (VNĐ)\r\n");

        double grandTotal = 0.0;
        for (Order o : orders) {
            String code = "#" + o.getId();
            String dateStr = o.getCreatedAt() != null ? o.getCreatedAt().format(CSV_DATE_FMT) : "";
            String receiver = escapeCsv(o.getReceiverName());
            String phone = escapeCsv(o.getPhone());
            String status = o.getStatus() != null ? o.getStatus().name() : "";
            String paymentMethod = (o.getPayment() != null && o.getPayment().getMethod() != null)
                    ? o.getPayment().getMethod().name()
                    : "COD";
            String paymentStatus = (o.getPayment() != null && o.getPayment().getStatus() != null)
                    ? o.getPayment().getStatus().name()
                    : "PENDING";
            long amount = o.getTotalAmount() != null ? Math.round(o.getTotalAmount()) : 0L;
            if (isRevenueEligible(o)) {
                grandTotal += amount;
            }

            sb.append(code).append(',')
              .append(escapeCsv(dateStr)).append(',')
              .append(receiver).append(',')
              .append(phone).append(',')
              .append(status).append(',')
              .append(paymentMethod).append(',')
              .append(paymentStatus).append(',')
              .append(amount).append("\r\n");
        }

        sb.append("TỔNG DOANH THU THỰC THU (HOÀN THÀNH / ĐÃ THANH TOÁN),,,,,,,").append(Math.round(grandTotal)).append("\r\n");

        byte[] csvBytes = sb.toString().getBytes(StandardCharsets.UTF_8);
        String filename = "watch-store-revenue-report"
                + (fromDate != null ? "-from-" + fromDate : "")
                + (toDate != null ? "-to-" + toDate : "")
                + ".csv";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csvBytes);
    }

    /**
     * Đồng bộ lại toàn bộ Vector Embeddings trong MariaDB Vector Store.
     */
    @PostMapping("/ai/reindex")
    @ResponseBody
    @Tag(name = "6. Admin Management API", description = "Các API quản trị yêu cầu quyền ROLE_ADMIN")
    @Operation(summary = "Đồng bộ lại toàn bộ Vector Embeddings AI (ADMIN)", description = "Chỉ tài khoản ROLE_ADMIN được phép gọi; trả về 403 Forbidden nếu sai quyền.")
    public Map<String, Object> reindexAiVectorStore() {
        Map<String, Object> res = new HashMap<>();
        try {
            try {
                jdbcTemplate.update("DELETE FROM vector_store");
            } catch (Exception ignored) {
            }
            productRecommendationService.indexAllProducts();
            long activeCount = productRepository.countByStatusTrue();
            res.put("success", true);
            res.put("indexedCount", activeCount);
            res.put("message", "Đã đồng bộ thành công Vector Embeddings cho " + activeCount + " sản phẩm vào MariaDB Vector Store!");
        } catch (Exception e) {
            res.put("success", false);
            res.put("message", "Lỗi khi đồng bộ Vector Store: " + e.getMessage());
        }
        return res;
    }

    private boolean isRevenueEligible(Order o) {
        if (o == null || o.getStatus() == OrderStatus.CANCELLED) {
            return false;
        }
        return o.getStatus() == OrderStatus.COMPLETED
                || (o.getPayment() != null && o.getPayment().getStatus() == PaymentStatus.PAID);
    }

    private Map<LocalDate, Double> buildDailyRevenueMap(List<Order> orders, LocalDate startDay, LocalDate endDay) {
        Map<LocalDate, Double> dailyRevMap = new LinkedHashMap<>();
        for (LocalDate d = startDay; !d.isAfter(endDay); d = d.plusDays(1)) {
            dailyRevMap.put(d, 0.0);
        }
        for (Order o : orders) {
            if (isRevenueEligible(o) && o.getCreatedAt() != null) {
                LocalDate orderDay = o.getCreatedAt().toLocalDate();
                if (dailyRevMap.containsKey(orderDay)) {
                    double prev = dailyRevMap.get(orderDay);
                    dailyRevMap.put(orderDay, prev + (o.getTotalAmount() != null ? o.getTotalAmount() : 0.0));
                }
            }
        }
        return dailyRevMap;
    }

    private boolean isWithinDateRange(Order o, LocalDate fromDate, LocalDate toDate) {
        if (fromDate == null && toDate == null) return true;
        if (o.getCreatedAt() == null) return false;
        LocalDate d = o.getCreatedAt().toLocalDate();
        if (fromDate != null && d.isBefore(fromDate)) return false;
        if (toDate != null && d.isAfter(toDate)) return false;
        return true;
    }

    private List<Order> filterOrdersByDate(List<Order> orders, LocalDate fromDate, LocalDate toDate) {
        if (fromDate == null && toDate == null) {
            return orders;
        }
        return orders.stream()
                .filter(o -> isWithinDateRange(o, fromDate, toDate))
                .toList();
    }

    private int compareOrdersNewestFirst(Order o1, Order o2) {
        if (o1.getCreatedAt() == null || o2.getCreatedAt() == null) return 0;
        return o2.getCreatedAt().compareTo(o1.getCreatedAt());
    }

    private String escapeCsv(String val) {
        if (val == null) return "";
        String cleaned = val.replace("\"", "\"\"");
        if (cleaned.contains(",") || cleaned.contains("\"") || cleaned.contains("\n")) {
            return "\"" + cleaned + "\"";
        }
        return cleaned;
    }

    public static class ProductSalesStat {
        private final Long productId;
        private final String productName;
        private final String model;
        private final String image;
        private int quantitySold;
        private double revenue;

        public ProductSalesStat(Long productId, String productName, String model, String image, int quantitySold, double revenue) {
            this.productId = productId;
            this.productName = productName;
            this.model = model;
            this.image = image;
            this.quantitySold = quantitySold;
            this.revenue = revenue;
        }

        public Long getProductId() { return productId; }
        public String getProductName() { return productName; }
        public String getModel() { return model; }
        public String getImage() { return image; }
        public int getQuantitySold() { return quantitySold; }
        public double getRevenue() { return revenue; }
    }

    public record KeywordStat(String keyword, long count) {}
    public record ViewedProductStat(Long productId, String productName, String model, long views) {}
}
