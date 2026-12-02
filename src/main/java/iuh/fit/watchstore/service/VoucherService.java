package iuh.fit.watchstore.service;

import iuh.fit.watchstore.entity.Voucher;
import iuh.fit.watchstore.entity.enums.DiscountType;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.repository.VoucherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class VoucherService {

    private final VoucherRepository voucherRepository;

    public record VoucherEvaluation(Voucher voucher, BigDecimal discountAmount, BigDecimal finalAmount) {}

    @Transactional(readOnly = true)
    public VoucherEvaluation validateAndCalculate(String rawCode, BigDecimal subtotal) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new InvalidOperationException("Vui lòng nhập mã giảm giá.");
        }
        BigDecimal safeSubtotal = (subtotal != null && subtotal.compareTo(BigDecimal.ZERO) > 0)
                ? subtotal
                : BigDecimal.ZERO;

        String normalizedCode = rawCode.trim().toUpperCase();
        Voucher voucher = voucherRepository.findByCodeIgnoreCase(normalizedCode)
                .orElseThrow(() -> new InvalidOperationException("Mã giảm giá \"" + normalizedCode + "\" không tồn tại."));

        LocalDateTime now = LocalDateTime.now();

        if (!Boolean.TRUE.equals(voucher.getActive())) {
            throw new InvalidOperationException("Mã giảm giá \"" + voucher.getCode() + "\" hiện đang tạm khóa.");
        }
        if (voucher.getStartDate() != null && now.isBefore(voucher.getStartDate())) {
            throw new InvalidOperationException("Mã giảm giá \"" + voucher.getCode() + "\" chưa đến thời gian áp dụng.");
        }
        if (voucher.getEndDate() != null && now.isAfter(voucher.getEndDate())) {
            throw new InvalidOperationException("Mã giảm giá \"" + voucher.getCode() + "\" đã hết hạn sử dụng.");
        }
        int used = voucher.getUsedCount() != null ? voucher.getUsedCount() : 0;
        if (voucher.getUsageLimit() != null && used >= voucher.getUsageLimit()) {
            throw new InvalidOperationException("Mã giảm giá \"" + voucher.getCode() + "\" đã hết lượt sử dụng.");
        }
        if (voucher.getMinOrderAmount() != null && safeSubtotal.compareTo(voucher.getMinOrderAmount()) < 0) {
            throw new InvalidOperationException("Đơn hàng chưa đạt giá trị tối thiểu " + formatVnd(voucher.getMinOrderAmount()) + " để áp dụng mã \"" + voucher.getCode() + "\".");
        }

        BigDecimal discount;
        if (voucher.getDiscountType() == DiscountType.PERCENT) {
            discount = safeSubtotal
                    .multiply(voucher.getDiscountValue())
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
            if (voucher.getMaxDiscountAmount() != null
                    && voucher.getMaxDiscountAmount().compareTo(BigDecimal.ZERO) > 0
                    && discount.compareTo(voucher.getMaxDiscountAmount()) > 0) {
                discount = voucher.getMaxDiscountAmount();
            }
        } else {
            discount = voucher.getDiscountValue() != null ? voucher.getDiscountValue() : BigDecimal.ZERO;
        }

        if (discount.compareTo(safeSubtotal) > 0) {
            discount = safeSubtotal;
        }
        if (discount.compareTo(BigDecimal.ZERO) < 0) {
            discount = BigDecimal.ZERO;
        }

        BigDecimal finalAmount = safeSubtotal.subtract(discount).max(BigDecimal.ZERO);
        return new VoucherEvaluation(voucher, discount.setScale(0, RoundingMode.HALF_UP), finalAmount.setScale(0, RoundingMode.HALF_UP));
    }

    @Transactional
    public VoucherEvaluation applyAndConsume(String rawCode, BigDecimal subtotal) {
        VoucherEvaluation eval = validateAndCalculate(rawCode, subtotal);
        Voucher voucher = eval.voucher();
        int used = voucher.getUsedCount() != null ? voucher.getUsedCount() : 0;
        voucher.setUsedCount(used + 1);
        voucherRepository.save(voucher);
        return eval;
    }

    public String formatVnd(BigDecimal amount) {
        long val = amount != null ? amount.setScale(0, RoundingMode.HALF_UP).longValue() : 0L;
        return NumberFormat.getNumberInstance(Locale.US).format(val) + " đ";
    }
}
