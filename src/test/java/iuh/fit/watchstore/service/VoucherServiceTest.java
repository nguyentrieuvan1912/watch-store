package iuh.fit.watchstore.service;

import iuh.fit.watchstore.entity.Voucher;
import iuh.fit.watchstore.entity.enums.DiscountType;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.repository.VoucherRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoucherServiceTest {

    @Mock
    private VoucherRepository voucherRepository;

    @InjectMocks
    private VoucherService voucherService;

    private Voucher buildPercentVoucher() {
        return Voucher.builder()
                .id(1L)
                .code("WELCOME10")
                .discountType(DiscountType.PERCENT)
                .discountValue(BigDecimal.valueOf(10))
                .maxDiscountAmount(BigDecimal.valueOf(1_000_000))
                .minOrderAmount(BigDecimal.valueOf(2_000_000))
                .usageLimit(100)
                .usedCount(5)
                .startDate(LocalDateTime.now().minusDays(2))
                .endDate(LocalDateTime.now().plusDays(10))
                .active(true)
                .build();
    }

    @Test
    void validateAndCalculate_validPercentVoucherWithinCap_returnsExactDiscount() {
        Voucher voucher = buildPercentVoucher();
        when(voucherRepository.findByCodeIgnoreCase("WELCOME10")).thenReturn(Optional.of(voucher));

        VoucherService.VoucherEvaluation eval = voucherService.validateAndCalculate("  welcome10 ", BigDecimal.valueOf(5_000_000));

        assertEquals(BigDecimal.valueOf(500_000), eval.discountAmount());
        assertEquals(BigDecimal.valueOf(4_500_000), eval.finalAmount());
    }

    @Test
    void validateAndCalculate_percentVoucherExceedingCap_capsAtMaxDiscount() {
        Voucher voucher = buildPercentVoucher();
        when(voucherRepository.findByCodeIgnoreCase("WELCOME10")).thenReturn(Optional.of(voucher));

        VoucherService.VoucherEvaluation eval = voucherService.validateAndCalculate("WELCOME10", BigDecimal.valueOf(25_000_000));

        assertEquals(BigDecimal.valueOf(1_000_000), eval.discountAmount());
        assertEquals(BigDecimal.valueOf(24_000_000), eval.finalAmount());
    }

    @Test
    void validateAndCalculate_fixedVoucher_returnsExactDiscount() {
        Voucher fixed = Voucher.builder()
                .code("LUXURY500K")
                .discountType(DiscountType.FIXED)
                .discountValue(BigDecimal.valueOf(500_000))
                .minOrderAmount(BigDecimal.valueOf(5_000_000))
                .usageLimit(50)
                .usedCount(0)
                .startDate(LocalDateTime.now().minusDays(1))
                .endDate(LocalDateTime.now().plusDays(30))
                .active(true)
                .build();
        when(voucherRepository.findByCodeIgnoreCase("LUXURY500K")).thenReturn(Optional.of(fixed));

        VoucherService.VoucherEvaluation eval = voucherService.validateAndCalculate("LUXURY500K", BigDecimal.valueOf(6_000_000));

        assertEquals(BigDecimal.valueOf(500_000), eval.discountAmount());
        assertEquals(BigDecimal.valueOf(5_500_000), eval.finalAmount());
    }

    @Test
    void validateAndCalculate_fixedDiscountExceedingSubtotal_capsAtSubtotal() {
        Voucher fixed = Voucher.builder()
                .code("FIXED500")
                .discountType(DiscountType.FIXED)
                .discountValue(BigDecimal.valueOf(500_000))
                .minOrderAmount(BigDecimal.ZERO)
                .usageLimit(10)
                .usedCount(0)
                .active(true)
                .build();
        when(voucherRepository.findByCodeIgnoreCase("FIXED500")).thenReturn(Optional.of(fixed));

        VoucherService.VoucherEvaluation eval = voucherService.validateAndCalculate("FIXED500", BigDecimal.valueOf(300_000));

        assertEquals(BigDecimal.valueOf(300_000), eval.discountAmount());
        assertEquals(BigDecimal.ZERO, eval.finalAmount());
    }

    @Test
    void validateAndCalculate_blankCode_throwsInvalidOperationException() {
        assertThrows(InvalidOperationException.class,
                () -> voucherService.validateAndCalculate("   ", BigDecimal.valueOf(5_000_000)));
    }

    @Test
    void validateAndCalculate_unknownCode_throwsInvalidOperationException() {
        when(voucherRepository.findByCodeIgnoreCase("NOTEXIST")).thenReturn(Optional.empty());

        assertThrows(InvalidOperationException.class,
                () -> voucherService.validateAndCalculate("NOTEXIST", BigDecimal.valueOf(5_000_000)));
    }

    @Test
    void validateAndCalculate_expiredVoucher_throwsInvalidOperationException() {
        Voucher expired = buildPercentVoucher();
        expired.setEndDate(LocalDateTime.now().minusHours(1));
        when(voucherRepository.findByCodeIgnoreCase("WELCOME10")).thenReturn(Optional.of(expired));

        InvalidOperationException ex = assertThrows(InvalidOperationException.class,
                () -> voucherService.validateAndCalculate("WELCOME10", BigDecimal.valueOf(5_000_000)));
        assertTrue(ex.getMessage().contains("hết hạn"));
    }

    @Test
    void validateAndCalculate_usageLimitReached_throwsInvalidOperationException() {
        Voucher exhausted = buildPercentVoucher();
        exhausted.setUsedCount(100);
        when(voucherRepository.findByCodeIgnoreCase("WELCOME10")).thenReturn(Optional.of(exhausted));

        InvalidOperationException ex = assertThrows(InvalidOperationException.class,
                () -> voucherService.validateAndCalculate("WELCOME10", BigDecimal.valueOf(5_000_000)));
        assertTrue(ex.getMessage().contains("hết lượt"));
    }

    @Test
    void validateAndCalculate_belowMinimumOrderAmount_throwsInvalidOperationException() {
        Voucher voucher = buildPercentVoucher();
        when(voucherRepository.findByCodeIgnoreCase("WELCOME10")).thenReturn(Optional.of(voucher));

        InvalidOperationException ex = assertThrows(InvalidOperationException.class,
                () -> voucherService.validateAndCalculate("WELCOME10", BigDecimal.valueOf(1_500_000)));
        assertTrue(ex.getMessage().contains("tối thiểu"));
    }

    @Test
    void validateAndCalculate_inactiveVoucher_throwsInvalidOperationException() {
        Voucher inactive = buildPercentVoucher();
        inactive.setActive(false);
        when(voucherRepository.findByCodeIgnoreCase("WELCOME10")).thenReturn(Optional.of(inactive));

        assertThrows(InvalidOperationException.class,
                () -> voucherService.validateAndCalculate("WELCOME10", BigDecimal.valueOf(5_000_000)));
    }

    @Test
    void applyAndConsume_validVoucher_incrementsUsedCountAndSaves() {
        Voucher voucher = buildPercentVoucher();
        when(voucherRepository.findByCodeIgnoreCase("WELCOME10")).thenReturn(Optional.of(voucher));

        VoucherService.VoucherEvaluation eval = voucherService.applyAndConsume("WELCOME10", BigDecimal.valueOf(5_000_000));

        assertEquals(6, voucher.getUsedCount());
        assertEquals(BigDecimal.valueOf(4_500_000), eval.finalAmount());
        verify(voucherRepository).save(voucher);
    }
}
