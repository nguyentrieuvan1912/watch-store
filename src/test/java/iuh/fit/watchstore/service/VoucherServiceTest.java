package iuh.fit.watchstore.service;

import iuh.fit.watchstore.entity.Voucher;
import iuh.fit.watchstore.entity.enums.DiscountType;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.repository.VoucherRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoucherServiceTest {
    @Mock VoucherRepository voucherRepository;

    private VoucherService service() { return new VoucherService(voucherRepository); }

    @Test void validate_percentDiscount_respectsMaximumDiscount() {
        Voucher voucher = Voucher.builder().code("SALE10").discountType(DiscountType.PERCENT)
                .discountValue(new BigDecimal("10")).maxDiscountAmount(new BigDecimal("150"))
                .minOrderAmount(BigDecimal.ZERO).usageLimit(10).usedCount(0).active(true).build();
        when(voucherRepository.findByCodeIgnoreCase("SALE10")).thenReturn(Optional.of(voucher));
        VoucherService.VoucherEvaluation result = service().validateAndCalculate(" sale10 ", new BigDecimal("2000"));
        assertEquals(new BigDecimal("150"), result.discountAmount());
        assertEquals(new BigDecimal("1850"), result.finalAmount());
    }


    @Test void validate_fixedDiscount_doesNotExceedSubtotal() {
        Voucher voucher = Voucher.builder().code("FIXED").discountType(DiscountType.FIXED)
                .discountValue(new BigDecimal("500")).minOrderAmount(BigDecimal.ZERO).usageLimit(10).usedCount(0).active(true).build();
        when(voucherRepository.findByCodeIgnoreCase("FIXED")).thenReturn(Optional.of(voucher));
        VoucherService.VoucherEvaluation result = service().validateAndCalculate("FIXED", new BigDecimal("300"));
        assertEquals(new BigDecimal("300"), result.discountAmount());
        assertEquals(BigDecimal.ZERO, result.finalAmount());
    }


    @Test void validate_unknownCode_throwsInvalidOperation() {
        when(voucherRepository.findByCodeIgnoreCase("BAD")).thenReturn(Optional.empty());
        assertThrows(InvalidOperationException.class, () -> service().validateAndCalculate("bad", new BigDecimal("100")));
    }


    @Test void validate_inactiveVoucher_throwsInvalidOperation() {
        Voucher voucher = Voucher.builder().code("OFF").discountType(DiscountType.FIXED).discountValue(BigDecimal.TEN).active(false).build();
        when(voucherRepository.findByCodeIgnoreCase("OFF")).thenReturn(Optional.of(voucher));
        assertThrows(InvalidOperationException.class, () -> service().validateAndCalculate("OFF", new BigDecimal("100")));
    }


    @Test void validate_usageLimitReached_throwsInvalidOperation() {
        Voucher voucher = Voucher.builder().code("LIMIT").discountType(DiscountType.FIXED).discountValue(BigDecimal.TEN)
                .active(true).usageLimit(2).usedCount(2).minOrderAmount(BigDecimal.ZERO).build();
        when(voucherRepository.findByCodeIgnoreCase("LIMIT")).thenReturn(Optional.of(voucher));
        assertThrows(InvalidOperationException.class, () -> service().validateAndCalculate("LIMIT", new BigDecimal("100")));
    }


    @Test void validate_minimumOrderNotReached_throwsInvalidOperation() {
        Voucher voucher = Voucher.builder().code("MIN").discountType(DiscountType.FIXED).discountValue(BigDecimal.TEN)
                .active(true).usageLimit(10).usedCount(0).minOrderAmount(new BigDecimal("500" )).build();
        when(voucherRepository.findByCodeIgnoreCase("MIN")).thenReturn(Optional.of(voucher));
        assertThrows(InvalidOperationException.class, () -> service().validateAndCalculate("MIN", new BigDecimal("100")));
    }


    @Test void applyAndConsume_incrementsUsageAndSavesVoucher() {
        Voucher voucher = Voucher.builder().code("SAVE").discountType(DiscountType.FIXED).discountValue(new BigDecimal("50"))
                .active(true).usageLimit(10).usedCount(3).minOrderAmount(BigDecimal.ZERO).build();
        when(voucherRepository.findByCodeIgnoreCase("SAVE")).thenReturn(Optional.of(voucher));
        when(voucherRepository.save(voucher)).thenReturn(voucher);
        VoucherService.VoucherEvaluation result = service().applyAndConsume("SAVE", new BigDecimal("200"));
        assertEquals(4, voucher.getUsedCount());
        assertEquals(new BigDecimal("150"), result.finalAmount());
        verify(voucherRepository).save(voucher);
    }
}
